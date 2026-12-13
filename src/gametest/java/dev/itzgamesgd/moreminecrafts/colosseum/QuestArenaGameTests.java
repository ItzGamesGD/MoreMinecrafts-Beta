package dev.itzgamesgd.moreminecrafts.colosseum;

import dev.itzgamesgd.moreminecrafts.progression.KnowledgeRuntime;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;

/**
 * Gate for the chapter 7 arena quests: each arena event credits the right flag once, a completed run's facts decide
 * the deathless, 30-minute and solo challenges, and a failed run credits nothing.
 */
public final class QuestArenaGameTests {
    private static int counter(ServerPlayer player, String key) {
        return KnowledgeRuntime.state(player).get("quest.counter." + key);
    }

    private static final ArenaAttempt.End SUCCESS = new ArenaAttempt.End(ArenaAttempt.Outcome.SUCCESS, true);

    @GameTest
    public void arenaEventsCreditEntryRoundsAndTheGladiator(GameTestHelper ctx) {
        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        QuestArena.credit(player, new ArenaAttempt.RoundStart(1, 1, 10), null);
        QuestArena.credit(player, new ArenaAttempt.RoundStart(2, 1, 10), null);
        ctx.assertTrue(counter(player, QuestArena.ENTERED) == 1, "entering counts once");

        QuestArena.credit(player, new ArenaAttempt.DropKey(1, false, "r1"), null);
        QuestArena.credit(player, new ArenaAttempt.DropKey(3, false, "r3"), null);
        ctx.assertTrue(counter(player, QuestArena.ROUND_PREFIX + 1) == 1 && counter(player, QuestArena.ROUND_PREFIX + 3) == 1
                && counter(player, QuestArena.ROUND_PREFIX + 5) == 0, "each cleared round is recorded separately");
        QuestArena.credit(player, new ArenaAttempt.DropKey(7, true, "r7"), null);
        ctx.assertTrue(counter(player, QuestArena.ROUND_PREFIX + 7) == 0, "the ominous round-7 key is not a wave clear");

        QuestArena.credit(player, new ArenaAttempt.End(ArenaAttempt.Outcome.TIMED_OUT, false),
                new QuestArena.RunFacts(false, 1_000L, 1, 1));
        ctx.assertTrue(counter(player, QuestArena.GLADIATOR) == 0 && counter(player, QuestArena.FULL_CLEARS) == 0,
                "a failed run credits nothing");
        ctx.succeed();
    }

    @GameTest
    public void completedRunFactsDecideTheChallenges(GameTestHelper ctx) {
        ServerPlayer team = ctx.makeMockServerPlayerInLevel();
        QuestArena.credit(team, SUCCESS, new QuestArena.RunFacts(true, QuestArena.FAST_MILLIS + 1, 3, 3));
        ctx.assertTrue(counter(team, QuestArena.GLADIATOR) == 1 && counter(team, QuestArena.FULL_CLEARS) == 1,
                "a completed run defeats the gladiator and counts as one full clear");
        ctx.assertTrue(counter(team, QuestArena.NO_DOWN) == 0 && counter(team, QuestArena.FAST) == 0
                && counter(team, QuestArena.SOLO) == 0, "a slow team run with a death earns no challenge");

        ServerPlayer solo = ctx.makeMockServerPlayerInLevel();
        for (int i = 0; i < 3; i++)
            QuestArena.credit(solo, SUCCESS, new QuestArena.RunFacts(false, QuestArena.FAST_MILLIS, 1, 1));
        ctx.assertTrue(counter(solo, QuestArena.NO_DOWN) == 1 && counter(solo, QuestArena.FAST) == 1
                && counter(solo, QuestArena.SOLO) == 1, "a deathless 30-minute solo run earns all three challenges once");
        ctx.assertTrue(counter(solo, QuestArena.FULL_CLEARS) == 3, "three completed runs count three times");
        ctx.succeed();
    }
}
