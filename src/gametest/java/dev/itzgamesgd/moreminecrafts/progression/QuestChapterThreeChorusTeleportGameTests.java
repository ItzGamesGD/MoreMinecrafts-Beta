package dev.itzgamesgd.moreminecrafts.progression;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.consume_effects.TeleportRandomlyConsumeEffect;
import net.minecraft.world.level.block.Blocks;

/**
 * Chapter 3 E3 (코러스 순간이동 3회): verifies {@link TeleportRandomlyConsumeEffect} increments
 * {@code chorus_teleports} by 1 when {@code apply} returns {@code true}, leaves it unchanged on {@code false},
 * and completes the quest at 3 successful teleports.
 */
public final class QuestChapterThreeChorusTeleportGameTests {
    private static final String QUEST = "xpq.dim.chorus_teleports_3";
    private static final String COUNTER = "chorus_teleports";

    private static void fillBox(ServerLevel level, BlockPos center, int dyMin, int dyMax, net.minecraft.world.level.block.Block block) {
        var state = block.defaultBlockState();
        for (int dx = -9; dx <= 9; dx++)
            for (int dy = dyMin; dy <= dyMax; dy++)
                for (int dz = -9; dz <= 9; dz++)
                    level.setBlock(center.offset(dx, dy, dz), state, 3);
    }

    @GameTest
    public void chorusTeleportCountsOnlySuccessfulTeleportsAndCompletesE3(GameTestHelper ctx) {
        var spec = XpQuestCatalogData.catalog().quests().stream().filter(q -> q.id().equals(QUEST)).findFirst().orElseThrow();
        XpQuestTracking.register(spec);
        ServerLevel level = ctx.getLevel();
        BlockPos center = ctx.absolutePos(new BlockPos(10, 20, 10));
        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(QUEST), "starts incomplete");
        ctx.assertTrue(QuestRules.counter(KnowledgeRuntime.state(player), COUNTER) == 0, "counter starts at 0");

        var effect = new TeleportRandomlyConsumeEffect();
        var chorus = new ItemStack(Items.CHORUS_FRUIT);

        // Enclosed solid cube + water at player position forces randomTeleport to return false on every attempt.
        fillBox(level, center, -9, 9, Blocks.STONE);
        level.setBlock(center, Blocks.WATER.defaultBlockState(), 3);
        level.setBlock(center.above(), Blocks.WATER.defaultBlockState(), 3);
        player.setPos(center.getX() + 0.5D, center.getY(), center.getZ() + 0.5D);

        boolean failed = effect.apply(level, chorus, player);
        ctx.assertTrue(!failed, "blocked surroundings cause apply to return false");
        ctx.assertTrue(QuestRules.counter(KnowledgeRuntime.state(player), COUNTER) == 0, "failed teleport does not increment counter");
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(QUEST), "stays incomplete after failed teleport");

        // Open air above a solid floor at dy=-9 guarantees randomTeleport succeeds.
        fillBox(level, center, -8, 9, Blocks.AIR);

        for (int expected = 1; expected <= 3; expected++) {
            player.setPos(center.getX() + 0.5D, center.getY(), center.getZ() + 0.5D);
            boolean moved = effect.apply(level, chorus, player);
            ctx.assertTrue(moved, "open arena allows apply to return true (attempt " + expected + ")");
            ctx.assertTrue(QuestRules.counter(KnowledgeRuntime.state(player), COUNTER) == expected,
                    "successful teleport increments counter to " + expected);
            if (expected < 3) {
                ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(QUEST),
                        "stays incomplete below target at " + expected);
            }
        }

        XpQuestTracking.reconcile(player);
        ctx.assertTrue(KnowledgeRuntime.state(player).questComplete(QUEST), "completes at 3 successful teleports");
        ResearchProgressState settled = KnowledgeRuntime.state(player);
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(KnowledgeRuntime.state(player) == settled, "reconciles idempotently");
        ctx.succeed();
    }
}
