package dev.itzgamesgd.moreminecrafts.progression;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;

/**
 * Real-path gates for the movement research quests: {@code xpq.grw.wall_jump_50} (successful wall jumps),
 * {@code xpq.grw.fall_roll_20} (fall rolls that actually reduce a landing) and {@code xpq.grw.climbing_100}
 * (blocks climbed with the climbing research). Each counter only moves when the research effect really fires.
 */
public final class QuestMovementResearchGameTests {
    private static XpQuestCatalogData.Spec spec(String id) {
        return XpQuestCatalogData.catalog().quests().stream()
                .filter(q -> q.id().equals(id)).findFirst().orElseThrow();
    }

    private static int counter(ServerPlayer player, String key) {
        return QuestRules.counter(KnowledgeRuntime.state(player), key);
    }

    private static void research(ServerPlayer player, String id) {
        KnowledgeRuntime.updateState(player, KnowledgeRuntime.state(player).with("research." + id, 1));
    }

    @GameTest
    public void wallJumpCountsOnlySuccessfulResearchedJumps(GameTestHelper ctx) {
        XpQuestTracking.register(spec("xpq.grw.wall_jump_50"));
        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        player.setOnGround(false);

        // Without the research the jump is not consumed and nothing counts.
        ResearchMovementRuntime.observeWallContact(player, true);
        ctx.assertTrue(!ResearchMovementRuntime.onJump(player) && counter(player, ResearchMovementRuntime.WALL_JUMPS) == 0,
                "no research, no wall jump");

        research(player, "wall_jump");
        ResearchMovementRuntime.observeWallContact(player, true);
        ctx.assertTrue(ResearchMovementRuntime.onJump(player), "a researched jump inside the wall grace window succeeds");
        ctx.assertTrue(counter(player, ResearchMovementRuntime.WALL_JUMPS) == 1, "a successful wall jump counts once");

        // Without fresh wall contact the grace window is closed and nothing more counts.
        ctx.assertTrue(!ResearchMovementRuntime.onJump(player)
                && counter(player, ResearchMovementRuntime.WALL_JUMPS) == 1, "a jump without wall contact does not count");
        ctx.succeed();
    }

    @GameTest
    public void fallRollCountsOnlyConsumedRolls(GameTestHelper ctx) {
        XpQuestTracking.register(spec("xpq.grw.fall_roll_20"));
        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        research(player, "fall_roll");
        ctx.assertTrue(!ResearchMovementRuntime.consumeFallRoll(player)
                && counter(player, ResearchMovementRuntime.FALL_ROLLS) == 0, "no armed roll, no count");

        player.setDeltaMovement(0.0D, -0.6D, 0.0D);
        player.fallDistance = 4.0F;
        ResearchMovementRuntime.observeFallRollInput(player, false);
        ResearchMovementRuntime.observeFallRollInput(player, true);
        ctx.assertTrue(ResearchMovementRuntime.consumeFallRoll(player), "a shift press while falling arms one roll");
        ctx.assertTrue(counter(player, ResearchMovementRuntime.FALL_ROLLS) == 1, "the consumed roll counts once");
        ctx.assertTrue(!ResearchMovementRuntime.consumeFallRoll(player)
                && counter(player, ResearchMovementRuntime.FALL_ROLLS) == 1, "a roll is consumed only once");
        ctx.succeed();
    }

    @GameTest
    public void climbingCountsWholeBlocksClimbed(GameTestHelper ctx) {
        String id = "xpq.grw.climbing_100";
        XpQuestTracking.register(spec(id));
        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        ServerPlayer other = ctx.makeMockServerPlayerInLevel();
        int ticksPerBlock = (int) Math.ceil(1000.0D / ResearchMovementRuntime.CLIMB_MM_PER_TICK);

        for (int i = 0; i < ticksPerBlock - 1; i++) ResearchMovementRuntime.recordClimbTick(player);
        ctx.assertTrue(counter(player, ResearchMovementRuntime.CLIMB_MM) == 0, "less than one block is not flushed yet");
        ResearchMovementRuntime.recordClimbTick(player);
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(KnowledgeRuntime.state(player).questProgress(id) == 1, id + " shows one whole block climbed");

        for (int i = 0; i < ticksPerBlock * 100; i++) ResearchMovementRuntime.recordClimbTick(player);
        XpQuestTracking.reconcile(player);
        XpQuestTracking.reconcile(other);
        ctx.assertTrue(KnowledgeRuntime.state(player).questComplete(id), id + " completes after one hundred blocks");
        ctx.assertTrue(KnowledgeRuntime.state(other).questProgress(id) == 0, id + " stays isolated per player");
        ctx.succeed();
    }
}
