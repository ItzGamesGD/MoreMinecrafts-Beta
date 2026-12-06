package dev.itzgamesgd.moreminecrafts.progression;

import dev.itzgamesgd.moreminecrafts.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;

/**
 * Chapter 3 U1 (큰 배낭): verifies the owner-approved 3-tier backpack recipes (OWNER_DECISIONS sections O, P)
 * and that crafting {@code moreminecrafts:large_backpack} completes {@code xpq.cft.backpack_large}.
 */
public final class QuestChapterThreeBackpackGameTests {
    private static final String QUEST = "xpq.cft.backpack_large";

    private static List<ItemStack> grid(String[] rows, Map<Character, Item> key) {
        List<ItemStack> cells = new ArrayList<>();
        for (String row : rows)
            for (char ch : row.toCharArray())
                cells.add(ch == ' ' ? ItemStack.EMPTY : new ItemStack(key.get(ch)));
        return cells;
    }

    private static ItemStack assemble(GameTestHelper ctx, List<ItemStack> grid) {
        CraftingInput input = CraftingInput.of(3, 3, grid);
        return ctx.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, ctx.getLevel())
                .map(holder -> holder.value().assemble(input))
                .orElse(ItemStack.EMPTY);
    }

    private static ItemStack craftInMenu(GameTestHelper ctx, ServerPlayer player, List<ItemStack> grid) {
        CraftingMenu menu = new CraftingMenu(1, player.getInventory(),
                ContainerLevelAccess.create(ctx.getLevel(), ctx.absolutePos(new BlockPos(1, 1, 1))));
        for (int i = 0; i < 9; i++) menu.getSlot(1 + i).set(grid.get(i).copy());
        menu.slotsChanged(menu.getSlot(1).container);
        ItemStack preview = menu.getSlot(0).getItem();
        if (preview.isEmpty()) return ItemStack.EMPTY;
        menu.clicked(0, 0, ContainerInput.PICKUP, player);
        return menu.getCarried();
    }

    @GameTest
    public void approvedBackpackRecipesCraftAllThreeTiersAndRejectInvalidGrids(GameTestHelper ctx) {
        Map<Character, Item> smallKey = Map.of('L', Items.LEATHER, 'S', Items.STRING, 'B', Items.BUNDLE);
        ItemStack small = assemble(ctx, grid(new String[] {"LSL", "LBL", "LSL"}, smallKey));
        ctx.assertTrue(small.is(ModItems.SMALL_BACKPACK) && small.getCount() == 1, "small_backpack recipe crafts 1 Small Backpack");
        ctx.assertTrue(assemble(ctx, grid(new String[] {"LSL", "L L", "LSL"}, smallKey)).isEmpty(),
                "small_backpack requires bundle");

        Map<Character, Item> midKey = Map.of('I', Items.IRON_INGOT, 'C', Items.CHEST, 'S', ModItems.SMALL_BACKPACK);
        ItemStack mid = assemble(ctx, grid(new String[] {"ICI", " S ", "I I"}, midKey));
        ctx.assertTrue(mid.is(ModItems.BACKPACK) && mid.getCount() == 1, "backpack recipe crafts 1 Backpack");
        ctx.assertTrue(assemble(ctx, grid(new String[] {"ICI", " S ", "I I"},
                Map.of('I', Items.IRON_INGOT, 'C', Items.ENDER_PEARL, 'S', ModItems.SMALL_BACKPACK))).isEmpty(),
                "backpack rejects Ender Pearl in place of Chest");

        Map<Character, Item> largeKey = Map.of('D', Items.DIAMOND, 'H', Items.SHULKER_SHELL, 'P', ModItems.BACKPACK);
        ItemStack large = assemble(ctx, grid(new String[] {"DHD", "DPD", "DHD"}, largeKey));
        ctx.assertTrue(large.is(ModItems.LARGE_BACKPACK) && large.getCount() == 1, "large_backpack recipe crafts 1 Large Backpack");
        ctx.assertTrue(assemble(ctx, grid(new String[] {"DHD", "DPD", "D D"}, largeKey)).isEmpty(),
                "large_backpack requires both Shulker Shells");
        ctx.succeed();
    }

    @GameTest
    public void craftingLargeBackpackCompletesU1QuestThroughRealCraftingMenu(GameTestHelper ctx) {
        var spec = XpQuestCatalogData.catalog().quests().stream().filter(q -> q.id().equals(QUEST)).findFirst().orElseThrow();
        XpQuestTracking.register(spec);
        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(QUEST), "starts incomplete");

        ItemStack small = craftInMenu(ctx, player, grid(new String[] {"LSL", "LBL", "LSL"},
                Map.of('L', Items.LEATHER, 'S', Items.STRING, 'B', Items.BUNDLE)));
        ctx.assertTrue(small.is(ModItems.SMALL_BACKPACK), "menu crafts Small Backpack");
        ItemStack mid = craftInMenu(ctx, player, grid(new String[] {"ICI", " S ", "I I"},
                Map.of('I', Items.IRON_INGOT, 'C', Items.CHEST, 'S', ModItems.SMALL_BACKPACK)));
        ctx.assertTrue(mid.is(ModItems.BACKPACK), "menu crafts Backpack");

        XpQuestTracking.reconcile(player);
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(QUEST),
                "crafting lower-tier backpacks leaves U1 incomplete");

        ItemStack large = craftInMenu(ctx, player, grid(new String[] {"DHD", "DPD", "DHD"},
                Map.of('D', Items.DIAMOND, 'H', Items.SHULKER_SHELL, 'P', ModItems.BACKPACK)));
        ctx.assertTrue(large.is(ModItems.LARGE_BACKPACK), "menu crafts Large Backpack");

        XpQuestTracking.reconcile(player);
        ctx.assertTrue(KnowledgeRuntime.state(player).questComplete(QUEST),
                "crafting Large Backpack completes U1 through stat_crafted_distinct");
        ResearchProgressState settled = KnowledgeRuntime.state(player);
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(KnowledgeRuntime.state(player) == settled, "reconciles idempotently");
        ctx.succeed();
    }
}
