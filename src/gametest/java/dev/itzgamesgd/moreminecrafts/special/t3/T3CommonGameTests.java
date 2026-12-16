package dev.itzgamesgd.moreminecrafts.special.t3;

import dev.itzgamesgd.moreminecrafts.enhancement.EnhancementCatalog;
import dev.itzgamesgd.moreminecrafts.enhancement.EnhancementCategory;
import dev.itzgamesgd.moreminecrafts.enhancement.EnhancementOperation;
import dev.itzgamesgd.moreminecrafts.registry.ModItems;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** T3 shared base: the F key, registration and the Enhancement exclusion. */
public final class T3CommonGameTests {
    private static void pressF(ServerPlayer p) {
        p.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
        p.connection.handlePlayerAction(new ServerboundPlayerActionPacket(
                ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND, BlockPos.ZERO, Direction.DOWN));
    }

    @GameTest(padding = 32)
    public void t3_fKey_mainHandT3CancelsSwapAndCastsFSkill(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        ServerPlayer p = T3TestSupport.player(ctx, ModItems.FLAME_AXE, 4.5, 4.5, 0.0F);
        p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TORCH));
        T3TestSupport.dummy(ctx, EntityTypes.HUSK, 4.5, 7.0);
        FlameAxeItem axe = (FlameAxeItem) ModItems.FLAME_AXE;
        pressF(p);
        ctx.assertTrue(p.getMainHandItem().is(ModItems.FLAME_AXE), "the T3 weapon stays in the main hand");
        ctx.assertTrue(p.getOffhandItem().is(Items.TORCH), "the off hand is not swapped");
        ctx.assertTrue(axe.pillarAbility().remainingTicks(p) > 0, "F started the Flame Axe F skill (its cooldown runs)");
        ctx.succeed();
    }

    @GameTest(padding = 32)
    public void t3_fKey_nonT3MainHandKeepsVanillaSwap(GameTestHelper ctx) {
        ServerPlayer p = T3TestSupport.player(ctx, Items.DIAMOND_SWORD, 4.5, 4.5, 0.0F);
        p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.THUNDER_GODS_AXE));
        pressF(p);
        ctx.assertTrue(p.getMainHandItem().is(ModItems.THUNDER_GODS_AXE) && p.getOffhandItem().is(Items.DIAMOND_SWORD),
                "with no T3 weapon in the main hand vanilla swaps hands (a T3 weapon in the off hand comes to the main hand)");
        ThunderGodsAxeItem axe = (ThunderGodsAxeItem) ModItems.THUNDER_GODS_AXE;
        ctx.assertTrue(axe.burstAbility().remainingTicks(p) == 0, "no T3 skill was cast");
        pressF(p);
        ctx.assertTrue(p.getMainHandItem().is(ModItems.THUNDER_GODS_AXE), "now the T3 weapon is in the main hand, F is taken");
        ctx.assertTrue(axe.burstAbility().remainingTicks(p) > 0, "and the second F cast its skill");
        ctx.succeed();
    }

    @GameTest
    public void t3_items_registeredUnbreakableSingleStack(GameTestHelper ctx) {
        ctx.assertTrue(T3Weapons.items().size() == 3, "batch 1 registers three T3 weapons");
        for (Item item : T3Weapons.items()) {
            ItemStack stack = new ItemStack(item);
            String id = BuiltInRegistries.ITEM.getKey(item).getPath();
            ctx.assertTrue(item instanceof T3Weapon w && w.weaponId().equals(id), "weapon id matches registry path " + id);
            ctx.assertTrue(T3Weapons.ALL_IDS.contains(id), id + " is one of the seven LOCKED T3 weapons");
            ctx.assertTrue(stack.getMaxStackSize() == 1, id + " stacks to 1");
            ctx.assertTrue(stack.has(net.minecraft.core.component.DataComponents.UNBREAKABLE), id + " is unbreakable");
        }
        ctx.succeed();
    }

    @GameTest
    public void t3_anvil_enhancementRefusedAsSpecial(GameTestHelper ctx) {
        ItemStack stones = new ItemStack(ModItems.ENHANCEMENT_STONE, 64);
        for (Item item : T3Weapons.items()) {
            ItemStack weapon = new ItemStack(item);
            ctx.assertTrue(EnhancementCatalog.definition(item).orElseThrow().category() == EnhancementCategory.SPECIAL,
                    item + " is catalogued SPECIAL");
            ctx.assertTrue(EnhancementOperation.preview(weapon, stones).isEmpty(), item + " cannot be enhanced at the anvil");
            ctx.assertTrue(EnhancementOperation.requirement(weapon).isEmpty(), item + " shows no enhancement requirement");
        }
        ctx.succeed();
    }
}
