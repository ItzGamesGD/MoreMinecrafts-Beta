package dev.itzgamesgd.moreminecrafts.colosseum;

import dev.itzgamesgd.moreminecrafts.progression.XpQuestTracking;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * XP quest evidence for chapter 7 (ST-05 Ancient Colosseum). Every flag is recorded once and never revoked:
 * entering an attempt, clearing rounds, the round-7 Immortal Gladiator, completed runs (and whether they were
 * deathless, within 30 minutes, or solo), and opening an ominous vault inside an arena site.
 */
public final class QuestArena {
    public static final String ENTERED = "arena_entered";
    public static final String ROUND_PREFIX = "arena_round_";
    public static final String GLADIATOR = "arena_gladiator_defeated";
    public static final String FULL_CLEARS = "arena_full_clears";
    public static final String NO_DOWN = "arena_no_down";
    public static final String FAST = "arena_30min";
    public static final String SOLO = "arena_solo";
    public static final String VAULT = "arena_vault_opened";
    public static final long FAST_MILLIS = 30L * 60L * 1000L;

    /** Facts about the attempt when it ended, for crediting its roster. */
    public record RunFacts(boolean anyDeath, long elapsedMillis, int peakPlayers, int rosterSize) {}

    private QuestArena() {}

    static void onActions(ServerLevel level, ArenaAttempt attempt, List<ArenaAttempt.Action> actions, long nowMillis) {
        for (ArenaAttempt.Action action : actions) {
            switch (action) {
                case ArenaAttempt.RoundStart start -> {
                    if (attempt.snapshot() != null)
                        for (UUID member : attempt.snapshot().locked()) credit(level, member, action, null);
                }
                case ArenaAttempt.DropKey key -> {
                    if (key.ominous() || attempt.snapshot() == null) continue;
                    for (UUID member : attempt.snapshot().locked()) {
                        ArenaAttempt.Member m = attempt.roster.get(member);
                        if (m != null && !m.dead) credit(level, member, action, null);
                    }
                }
                case ArenaAttempt.End end -> {
                    if (end.outcome() != ArenaAttempt.Outcome.SUCCESS) continue;
                    RunFacts facts = new RunFacts(attempt.anyMemberDied, nowMillis - attempt.startMillis,
                            attempt.peak, attempt.roster.size());
                    for (UUID member : attempt.roster.keySet()) credit(level, member, action, facts);
                }
                default -> { }
            }
        }
    }

    private static void credit(ServerLevel level, UUID member, ArenaAttempt.Action action, RunFacts facts) {
        ServerPlayer player = level.getServer().getPlayerList().getPlayer(member);
        if (player != null) credit(player, action, facts);
    }

    /** Applies one arena event to one roster member. */
    public static void credit(ServerPlayer player, ArenaAttempt.Action action, RunFacts facts) {
        switch (action) {
            case ArenaAttempt.RoundStart start -> seed(player, ENTERED);
            case ArenaAttempt.DropKey key -> { if (!key.ominous()) seed(player, ROUND_PREFIX + key.round()); }
            case ArenaAttempt.End end -> {
                if (end.outcome() != ArenaAttempt.Outcome.SUCCESS || facts == null) return;
                seed(player, GLADIATOR);
                XpQuestTracking.addCounter(player, FULL_CLEARS, 1);
                if (!facts.anyDeath()) seed(player, NO_DOWN);
                if (facts.elapsedMillis() <= FAST_MILLIS) seed(player, FAST);
                if (facts.peakPlayers() <= 1 && facts.rosterSize() == 1) seed(player, SOLO);
            }
            default -> { }
        }
    }

    /** The central ominous vault: an ominous vault opened inside a registered arena site. */
    public static void vaultOpened(ServerPlayer player, ServerLevel level, BlockPos pos, boolean ominous) {
        if (!ominous || level.getServer() == null || !level.dimension().equals(net.minecraft.world.level.Level.OVERWORLD)) return;
        for (ColosseumData.Site site : ColosseumRuntime.data(level.getServer()).sites().values()) {
            long dx = pos.getX() - site.cx(), dz = pos.getZ() - site.cz();
            if (dx * dx + dz * dz <= (long) ArenaGeometry.EXT_R * ArenaGeometry.EXT_R) { seed(player, VAULT); return; }
        }
    }

    private static void seed(ServerPlayer player, String key) {
        if (dev.itzgamesgd.moreminecrafts.progression.KnowledgeRuntime.state(player).get("quest.counter." + key) == 0)
            XpQuestTracking.addCounter(player, key, 1);
    }
}
