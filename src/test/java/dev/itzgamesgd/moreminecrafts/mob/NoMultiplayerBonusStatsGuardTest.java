package dev.itzgamesgd.moreminecrafts.mob;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.itzgamesgd.moreminecrafts.boss.TombGuardianTuning;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Guard unit tests enforcing the owner invariant (2026-12-06):
 * no boss, elite, or mob may receive multiplayer player-count bonus stats
 * (HP, damage, armor, or reward multipliers).
 *
 * <p>NOTE ON PRE-EXISTING LEGACY EXCEPTION: the exhaustive 2026-12-06 audit found one pre-existing
 * ST-05 Q22/Q79 boss HP scaling helper ({@code colosseum/RoundPlan.bossMaxHp(int n)} called by
 * {@code colosseum/ArenaAttempt.java}) in {@code src/main}. Per task scope, {@code src/main} is not
 * altered in this audit PR; {@link #noNewPlayerCountStatScalingOutsideTrackedLegacyColosseumBossHp()}
 * explicitly pins that sole legacy call chain so no new player-count stat/reward scaling can enter
 * anywhere else, and can be tightened to an empty set once the owner approves removing {@code bossMaxHp}.
 */
class NoMultiplayerBonusStatsGuardTest {
    private static final Path MAIN_JAVA_ROOT = Path.of("src/main/java/dev/itzgamesgd/moreminecrafts");
    private static final Path ENTITY_LOOT_ROOT = Path.of("src/main/resources/data/moreminecrafts/loot_table/entities");

    private static final List<Path> BOSS_ELITE_MOB_DIRS = List.of(
            MAIN_JAVA_ROOT.resolve("boss"),
            MAIN_JAVA_ROOT.resolve("mob"),
            MAIN_JAVA_ROOT.resolve("skeleton")
    );

    private static final List<Path> EXTRA_MOB_STAT_FILES = List.of(
            MAIN_JAVA_ROOT.resolve("mixin/CustomMobStatsMixin.java"),
            MAIN_JAVA_ROOT.resolve("mixin/SkeletonMixin.java"),
            MAIN_JAVA_ROOT.resolve("colosseum/ImmortalGladiator.java")
    );

    /**
     * Explicit identifier / formula patterns indicating player-count stat or reward scaling.
     * Crafted to avoid false positives on unrelated per-player quest/progression tracking or size scaling.
     */
    private static final Pattern FORBIDDEN_STAT_SCALING_IDENTIFIERS = Pattern.compile(
            "(?i)\\b("
                    + "playerCount(?:Scale|Scaling|Bonus|Multiplier|Hp|Health|Damage|Armor|Reward)"
                    + "|multiplayer(?:Scale|Scaling|Bonus|Multiplier|Hp|Health|Damage|Armor|Reward|Stat)"
                    + "|perPlayer(?:Bonus|Multiplier|Hp|Health|Damage|Armor|Stat|RewardMultiplier)"
                    + "|perAdditionalPlayer|additionalPlayer(?:Hp|Health|Damage|Armor|Bonus|Multiplier)"
                    + "|partySize(?:Scale|Scaling|Bonus|Multiplier|Hp|Damage|Armor)"
                    + "|participant(?:Hp|Health|Damage|Armor|Stat|Reward)(?:Scale|Scaling|Bonus|Multiplier)"
                    + "|scale(?:Stats|Hp|Health|Damage|Armor|Reward)ByPlayers?"
                    + "|bossMaxHp"
                    + ")\\b"
    );

    /** Detects player-count expressions combined on the same line with mob/boss stat attributes or damage/armor/reward math. */
    private static final Pattern PLAYER_COUNT_EXPRESSION = Pattern.compile(
            "(?i)(players\\(\\)\\.size\\(\\)|getPlayerCount\\(\\)|nearbyPlayers\\.size\\(\\)|playerCount|participantCount|partySize)"
    );

    private static final Pattern STAT_OR_REWARD_TARGET = Pattern.compile(
            "(?i)(Attributes\\.(MAX_HEALTH|ATTACK_DAMAGE|ARMOR|ARMOR_TOUGHNESS)|setBaseValue|setHealth|addPermanentModifier|addTransientModifier|rewardMultiplier|dropMultiplier|lootMultiplier)"
    );

    /** Detects player-count multiplier fields in entity loot table JSON files. */
    private static final Pattern FORBIDDEN_LOOT_SCALING = Pattern.compile(
            "(?i)(player_count|per_player|party_size|multiplayer|participant_count|bonus_per_player)"
    );

    private static final Set<String> TRACKED_LEGACY_BOSS_HP_SCALING_FILES = Set.of(
            "colosseum/RoundPlan.java",
            "colosseum/ArenaAttempt.java"
    );

    @Test
    void bossEliteAndMobStatSourcesContainNoPlayerCountScaling() throws IOException {
        List<Path> files = new ArrayList<>();
        for (Path dir : BOSS_ELITE_MOB_DIRS) {
            assertTrue(Files.isDirectory(dir), "Expected source directory to exist: " + dir);
            try (Stream<Path> walk = Files.walk(dir)) {
                walk.filter(p -> Files.isRegularFile(p) && p.toString().endsWith(".java"))
                        .sorted()
                        .forEach(files::add);
            }
        }
        for (Path extra : EXTRA_MOB_STAT_FILES) {
            assertTrue(Files.isRegularFile(extra), "Expected mob/boss file to exist: " + extra);
            files.add(extra);
        }

        assertTrue(files.size() >= 15, "Guard test expected at least 15 boss/elite/mob source files, found " + files.size());

        List<String> violations = new ArrayList<>();
        for (Path file : files) {
            List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
            for (int i = 0; i < lines.size(); i++) {
                String line = lines.get(i);
                if (FORBIDDEN_STAT_SCALING_IDENTIFIERS.matcher(line).find()) {
                    violations.add(file + ":" + (i + 1) + " forbidden stat-scaling identifier: " + line.trim());
                }
                if (PLAYER_COUNT_EXPRESSION.matcher(line).find() && STAT_OR_REWARD_TARGET.matcher(line).find()) {
                    violations.add(file + ":" + (i + 1) + " player-count expression coupled with stat/reward target: " + line.trim());
                }
            }
        }

        assertTrue(violations.isEmpty(), "Multiplayer bonus stat logic found in boss/elite/mob code:\n" + String.join("\n", violations));
    }

    @Test
    void bossFixedHealthDefinitionsHaveNoPlayerCountMultiplier() throws IOException {
        // Tomb Guardian (ST-01): pure constant tuning class
        assertEquals(300.0D, TombGuardianTuning.MAX_HEALTH, 1e-9D);
        assertEquals(12.0D, TombGuardianTuning.ARMOR, 1e-9D);

        // Piglin Forgemaster (2026-11-15 owner decision: fixed HP 240, no multiplayer multiplier)
        String forgemaster = Files.readString(MAIN_JAVA_ROOT.resolve("boss/PiglinForgemaster.java"), StandardCharsets.UTF_8);
        assertTrue(forgemaster.contains("public static final double MAX_HEALTH = 240.0;"),
                "PiglinForgemaster must keep fixed MAX_HEALTH = 240.0 without multiplayer scaling");

        // Deep Sea Poseidon (2026-11-15 owner decision: fixed HP 140, no multiplayer multiplier)
        String poseidon = Files.readString(MAIN_JAVA_ROOT.resolve("boss/DeepSeaPoseidon.java"), StandardCharsets.UTF_8);
        assertTrue(poseidon.contains("public static final double MAX_HEALTH = 140.0;"),
                "DeepSeaPoseidon must keep fixed MAX_HEALTH = 140.0 without multiplayer scaling");

        // Immortal Gladiator base attributes stay fixed at 300 HP / 10 attack damage
        String gladiator = Files.readString(MAIN_JAVA_ROOT.resolve("colosseum/ImmortalGladiator.java"), StandardCharsets.UTF_8);
        assertTrue(gladiator.contains(".add(Attributes.MAX_HEALTH,300).add(Attributes.ATTACK_DAMAGE,10)"),
                "ImmortalGladiator base attributes must remain fixed (300 HP, 10 attack damage)");

        // CustomMobStats and EliteMob must never query server/level player counts
        String customStats = Files.readString(MAIN_JAVA_ROOT.resolve("mob/CustomMobStats.java"), StandardCharsets.UTF_8);
        String eliteMob = Files.readString(MAIN_JAVA_ROOT.resolve("mob/elite/EliteMob.java"), StandardCharsets.UTF_8);
        assertTrue(!PLAYER_COUNT_EXPRESSION.matcher(customStats).find(),
                "CustomMobStats must not reference player counts");
        assertTrue(!PLAYER_COUNT_EXPRESSION.matcher(eliteMob).find(),
                "EliteMob must not reference player counts");
    }

    @Test
    void entityLootTablesContainNoPlayerCountRewardMultiplier() throws IOException {
        assertTrue(Files.isDirectory(ENTITY_LOOT_ROOT), "Expected entity loot table directory: " + ENTITY_LOOT_ROOT);
        List<Path> lootFiles;
        try (Stream<Path> walk = Files.walk(ENTITY_LOOT_ROOT)) {
            lootFiles = walk.filter(p -> Files.isRegularFile(p) && p.toString().endsWith(".json"))
                    .sorted()
                    .toList();
        }
        assertTrue(!lootFiles.isEmpty(), "Expected at least one entity loot table JSON");

        List<String> violations = new ArrayList<>();
        for (Path file : lootFiles) {
            List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
            for (int i = 0; i < lines.size(); i++) {
                String line = lines.get(i);
                if (FORBIDDEN_LOOT_SCALING.matcher(line).find()) {
                    violations.add(file + ":" + (i + 1) + " forbidden loot multiplier pattern: " + line.trim());
                }
            }
        }
        assertTrue(violations.isEmpty(), "Player-count reward multiplier found in entity loot tables:\n" + String.join("\n", violations));
    }

    @Test
    void noNewPlayerCountStatScalingOutsideTrackedLegacyColosseumBossHp() throws IOException {
        Set<String> matchedRelativePaths = new TreeSet<>();
        List<String> unexpectedViolations = new ArrayList<>();

        try (Stream<Path> walk = Files.walk(MAIN_JAVA_ROOT)) {
            List<Path> allJava = walk.filter(p -> Files.isRegularFile(p) && p.toString().endsWith(".java"))
                    .sorted()
                    .toList();
            for (Path file : allJava) {
                String rel = MAIN_JAVA_ROOT.relativize(file).toString().replace('\\', '/');
                List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
                for (int i = 0; i < lines.size(); i++) {
                    String line = lines.get(i);
                    if (FORBIDDEN_STAT_SCALING_IDENTIFIERS.matcher(line).find()) {
                        matchedRelativePaths.add(rel);
                        if (!TRACKED_LEGACY_BOSS_HP_SCALING_FILES.contains(rel)) {
                            unexpectedViolations.add(rel + ":" + (i + 1) + " " + line.trim());
                        }
                    }
                }
            }
        }

        assertTrue(unexpectedViolations.isEmpty(),
                "New multiplayer bonus stat scaling detected outside tracked legacy ST-05 bossMaxHp:\n"
                        + String.join("\n", unexpectedViolations));
        assertTrue(TRACKED_LEGACY_BOSS_HP_SCALING_FILES.containsAll(matchedRelativePaths),
                "Unexpected files matched forbidden stat scaling patterns: " + matchedRelativePaths);
    }
}
