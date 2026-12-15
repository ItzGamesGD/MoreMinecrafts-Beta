package dev.itzgamesgd.moreminecrafts.progression;

import dev.itzgamesgd.moreminecrafts.equipment.EquipmentAttachments;
import dev.itzgamesgd.moreminecrafts.equipment.ThrownPickaxeRuntime;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Real-path gates for the Throwable Pickaxe research (checkpoint 2026-10-17 section 6) and its quest
 * {@code xpq.grw.throwable_pickaxe}: the throw needs the research and an empty off hand, mines the connected ore vein it
 * hits, counts the blocks it mined, and hands the single tool back exactly once (landing, logout/restart, death).
 */
public final class ThrownPickaxeGameTests {
    private static final String QUEST = "xpq.grw.throwable_pickaxe";

    private static void research(ServerPlayer player) {
        KnowledgeRuntime.updateState(player, KnowledgeRuntime.state(player).with("research." + ThrownPickaxeRuntime.RESEARCH_ID, 1));
    }

    private static int pickaxes(ServerPlayer player) {
        int count = 0;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++)
            if (player.getInventory().getItem(slot).is(Items.IRON_PICKAXE)) count += player.getInventory().getItem(slot).getCount();
        return count;
    }

    private static ItemStack stored(ServerPlayer player) {
        return player.getAttachedOrElse(EquipmentAttachments.THROWN_PICKAXE, ItemStack.EMPTY);
    }

    private static ServerPlayer thrower(GameTestHelper ctx) {
        return thrower(ctx, new BlockPos(1, 2, 1), new ItemStack(Items.IRON_PICKAXE));
    }

    private static ServerPlayer thrower(GameTestHelper ctx, BlockPos at, ItemStack tool) {
        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        Vec3 feet = Vec3.atBottomCenterOf(ctx.absolutePos(at));
        player.setPos(feet.x, feet.y, feet.z);
        player.setItemInHand(InteractionHand.MAIN_HAND, tool);
        return player;
    }

    @GameTest
    public void thrownPickaxeMinesTheVeinCountsAndReturnsOnce(GameTestHelper ctx) {
        XpQuestTracking.register(XpQuestCatalogData.catalog().quests().stream()
                .filter(q -> q.id().equals(QUEST)).findFirst().orElseThrow());
        BlockPos[] vein = {new BlockPos(6, 2, 1), new BlockPos(6, 3, 1), new BlockPos(6, 2, 2)};
        for (BlockPos pos : vein) ctx.setBlock(pos, Blocks.IRON_ORE);
        ServerPlayer player = thrower(ctx);
        player.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(ctx.absolutePos(vein[0])));

        ctx.assertTrue(!ThrownPickaxeRuntime.throwFromHand(player) && player.getMainHandItem().is(Items.IRON_PICKAXE),
                "no research, no throw");
        research(player);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TORCH));
        ctx.assertTrue(!ThrownPickaxeRuntime.throwFromHand(player) && player.getMainHandItem().is(Items.IRON_PICKAXE),
                "an item in the off hand keeps its own right-click use");
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);

        ctx.assertTrue(ThrownPickaxeRuntime.throwFromHand(player), "a researched right-click throws the pickaxe");
        ctx.assertTrue(player.getMainHandItem().isEmpty() && stored(player).is(Items.IRON_PICKAXE) && pickaxes(player) == 0,
                "while it flies the single tool exists only in the server-held slot");
        ctx.assertTrue(!ThrownPickaxeRuntime.throwFromHand(player), "only one pickaxe can be in the air");
        ctx.assertTrue(ThrownPickaxeRuntime.displayShown(player), "the spinning pickaxe stays visible after it joins the world");
        ThrownPickaxeRuntime.advance(player);
        ctx.assertTrue(ThrownPickaxeRuntime.displayShown(player), "the spinning pickaxe is still shown in flight");

        for (int i = 0; i < 200 && ThrownPickaxeRuntime.advance(player); i++) { }
        ctx.assertTrue(!ThrownPickaxeRuntime.flying(player), "the flight ends");
        for (BlockPos pos : vein) ctx.assertBlockPresent(Blocks.AIR, pos);
        ctx.assertTrue(QuestRules.counter(KnowledgeRuntime.state(player), ThrownPickaxeRuntime.BLOCKS_COUNTER) == vein.length,
                "every block the throw mined counts once");
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(KnowledgeRuntime.state(player).questProgress(QUEST) == vein.length, QUEST + " shows the mined blocks");
        ctx.assertTrue(pickaxes(player) == 1 && stored(player).isEmpty(), "the pickaxe comes back exactly once");
        ctx.succeed();
    }

    @GameTest
    public void veinMiningOnTheThrownPickaxeStaysWithinTheSixteenBlockLimit(GameTestHelper ctx) {
        int placed = 0;
        for (int x = 4; x <= 6; x++) for (int y = 1; y <= 3; y++) for (int z = 1; z <= 3; z++) {
            ctx.setBlock(new BlockPos(x, y, z), Blocks.IRON_ORE);
            placed++;
        }
        ItemStack tool = new ItemStack(Items.DIAMOND_PICKAXE);
        tool.enchant(ctx.getLevel().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                .getOrThrow(dev.itzgamesgd.moreminecrafts.enchantment.ModEnchantments.VEIN_MINING), 1);
        ServerPlayer player = thrower(ctx, new BlockPos(1, 2, 2), tool);
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        research(player);
        player.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(ctx.absolutePos(new BlockPos(4, 2, 2))));

        ctx.assertTrue(ThrownPickaxeRuntime.throwFromHand(player), "the enchanted pickaxe is thrown");
        for (int i = 0; i < 200 && ThrownPickaxeRuntime.advance(player); i++) { }
        int left = 0;
        for (int x = 4; x <= 6; x++) for (int y = 1; y <= 3; y++) for (int z = 1; z <= 3; z++)
            if (ctx.getBlockState(new BlockPos(x, y, z)).is(Blocks.IRON_ORE)) left++;
        int counted = QuestRules.counter(KnowledgeRuntime.state(player), ThrownPickaxeRuntime.BLOCKS_COUNTER);
        ctx.assertTrue(placed - left == ThrownPickaxeRuntime.VEIN_LIMIT,
                "Vein Mining does not chain past the throw's limit, mined " + (placed - left));
        ctx.assertTrue(counted == ThrownPickaxeRuntime.VEIN_LIMIT, "the count matches the blocks really removed, got " + counted);
        ctx.assertTrue(QuestRules.counter(KnowledgeRuntime.state(player),
                dev.itzgamesgd.moreminecrafts.enchantment.EnchantmentRuntime.VEIN_EXTRA_BLOCKS) == 0,
                "the enchantment's own chain did not run");
        ctx.succeed();
    }

    @GameTest
    public void aLostFlightIsRecoveredOnceAndDeathDropsTheTool(GameTestHelper ctx) {
        ServerPlayer player = thrower(ctx);
        research(player);
        player.setXRot(-90.0F);   // straight up into open air: a miss that still has to come back

        ctx.assertTrue(ThrownPickaxeRuntime.throwFromHand(player), "a throw at nothing still starts a flight");
        // Logout or restart mid-flight: the in-memory flight is gone, the server-held tool is returned on join.
        ThrownPickaxeRuntime.restore(player);
        ThrownPickaxeRuntime.restore(player);
        ctx.assertTrue(!ThrownPickaxeRuntime.flying(player) && pickaxes(player) == 1 && stored(player).isEmpty(),
                "a lost flight hands the tool back once, never twice");

        player.getInventory().clearContent();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
        ctx.assertTrue(ThrownPickaxeRuntime.throwFromHand(player), "second throw");
        ThrownPickaxeRuntime.died(player);
        AABB around = player.getBoundingBox().inflate(2.0D);
        long dropped = player.level().getEntitiesOfClass(ItemEntity.class, around).stream()
                .filter(item -> item.getItem().is(Items.IRON_PICKAXE)).count();
        ctx.assertTrue(dropped == 1 && stored(player).isEmpty() && !ThrownPickaxeRuntime.flying(player),
                "on death the tool drops where the player died, once");
        ctx.succeed();
    }
}
