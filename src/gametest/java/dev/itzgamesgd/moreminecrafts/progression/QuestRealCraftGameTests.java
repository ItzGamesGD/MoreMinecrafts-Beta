package dev.itzgamesgd.moreminecrafts.progression;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Live result-slot craft gate (Q1B blocker) for {@code xpq.cft.sleeping_bag}, {@code xpq.frm.composite_foods}
 * and {@code xpq.cft.mm_blocks}: every approved item is crafted through a real {@link CraftingMenu} result
 * slot by a player, and only that player is credited.
 */
public final class QuestRealCraftGameTests {
    private static XpQuestCatalogData.Spec spec(String id) {
        return XpQuestCatalogData.catalog().quests().stream()
                .filter(q -> q.id().equals(id)).findFirst().orElseThrow();
    }

    private static Item item(String id) {
        return BuiltInRegistries.ITEM.getOptional(Identifier.parse(id)).orElseThrow(
                () -> new IllegalStateException("Missing item " + id));
    }

    /** Fills the 3x3 grid row by row ('.' = empty) from the given items and takes the result like a player. */
    private static ItemStack craft(GameTestHelper ctx, ServerPlayer player, String shape, Item... items) {
        List<ItemStack> cells = new ArrayList<>();
        int next = 0;
        for (char ch : shape.toCharArray()) cells.add(ch == '.' ? ItemStack.EMPTY : new ItemStack(items[next++]));
        CraftingMenu menu = new CraftingMenu(1, player.getInventory(),
                ContainerLevelAccess.create(ctx.getLevel(), ctx.absolutePos(new BlockPos(1, 1, 1))));
        for (int i = 0; i < 9; i++) menu.getSlot(1 + i).set(cells.get(i));
        menu.slotsChanged(menu.getSlot(1).container);
        if (menu.getSlot(0).getItem().isEmpty()) return ItemStack.EMPTY;
        menu.clicked(0, 0, ContainerInput.PICKUP, player);
        return menu.getCarried();
    }

    private static void expect(GameTestHelper ctx, ItemStack result, Item expected, String what) {
        ctx.assertTrue(result.is(expected), what + " must be crafted through the result slot, got " + result);
    }

    @GameTest
    public void sleepingBagCraftedByPlayerCompletesOnlyThatPlayer(GameTestHelper ctx) {
        String id = "xpq.cft.sleeping_bag";
        XpQuestTracking.register(spec(id));
        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        ServerPlayer other = ctx.makeMockServerPlayerInLevel();
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(id), id + " starts incomplete");

        expect(ctx, craft(ctx, player, "WW.PP....", Items.WOOL.white(), Items.WOOL.white(), Items.OAK_PLANKS, Items.OAK_PLANKS),
                item("moreminecrafts:exploration_sleeping_bag"), "exploration sleeping bag");
        XpQuestTracking.reconcile(player);
        XpQuestTracking.reconcile(other);
        ctx.assertTrue(KnowledgeRuntime.state(player).questComplete(id), id + " completes after the real craft");
        ctx.assertTrue(!KnowledgeRuntime.state(other).questComplete(id), id + " does not credit another player");
        ctx.succeed();
    }

    @GameTest
    public void compositeFoodsNeedFiveDistinctCraftedFoods(GameTestHelper ctx) {
        String id = "xpq.frm.composite_foods";
        XpQuestTracking.register(spec(id));
        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        ServerPlayer other = ctx.makeMockServerPlayerInLevel();

        expect(ctx, craft(ctx, player, "AAABEBCCC", Items.MILK_BUCKET, Items.MILK_BUCKET, Items.MILK_BUCKET,
                Items.SUGAR, Items.EGG, Items.SUGAR, Items.WHEAT, Items.WHEAT, Items.WHEAT), Items.CAKE, "cake");
        expect(ctx, craft(ctx, player, "PSE......", Items.PUMPKIN, Items.SUGAR, Items.EGG), Items.PUMPKIN_PIE, "pumpkin pie");
        expect(ctx, craft(ctx, player, "WCW......", Items.WHEAT, Items.COCOA_BEANS, Items.WHEAT), Items.COOKIE, "cookie");
        expect(ctx, craft(ctx, player, "WWW......", Items.WHEAT, Items.WHEAT, Items.WHEAT), Items.BREAD, "bread");
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(id)
                && KnowledgeRuntime.state(player).questProgress(id) == 4, id + " incomplete at four foods");

        expect(ctx, craft(ctx, player, "BPCRM....", Items.BOWL, Items.BAKED_POTATO, Items.CARROT, Items.COOKED_RABBIT,
                Items.RED_MUSHROOM), Items.RABBIT_STEW, "rabbit stew");
        XpQuestTracking.reconcile(player);
        XpQuestTracking.reconcile(other);
        ctx.assertTrue(KnowledgeRuntime.state(player).questComplete(id), id + " completes at five foods");
        ctx.assertTrue(KnowledgeRuntime.state(other).questProgress(id) == 0, id + " does not credit another player");
        ctx.succeed();
    }

    @GameTest
    public void metalBlocksNeedAllFourCraftedBlocks(GameTestHelper ctx) {
        String id = "xpq.cft.mm_blocks";
        XpQuestTracking.register(spec(id));
        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        ServerPlayer other = ctx.makeMockServerPlayerInLevel();
        String[][] pairs = {{"titanium_ingot", "titanium_block"}, {"mythril", "mythril_block"},
                {"etherium", "etherium_block"}, {"adamantium_ingot", "adamantium_block"}};
        for (int i = 0; i < pairs.length; i++) {
            Item input = item("moreminecrafts:" + pairs[i][0]);
            expect(ctx, craft(ctx, player, "#########", input, input, input, input, input, input, input, input, input),
                    item("moreminecrafts:" + pairs[i][1]), pairs[i][1]);
            XpQuestTracking.reconcile(player);
            boolean last = i == pairs.length - 1;
            ctx.assertTrue(KnowledgeRuntime.state(player).questComplete(id) == last,
                    id + (last ? " completes at four blocks" : " incomplete before the fourth block"));
        }
        XpQuestTracking.reconcile(other);
        ctx.assertTrue(KnowledgeRuntime.state(other).questProgress(id) == 0, id + " does not credit another player");
        ctx.succeed();
    }
}
