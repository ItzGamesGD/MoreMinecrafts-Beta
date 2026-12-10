package dev.itzgamesgd.moreminecrafts.mob.elite;

import dev.itzgamesgd.moreminecrafts.mixin.SpawnPlacementsInvoker;
import dev.itzgamesgd.moreminecrafts.mob.NewMobEntities;
import java.util.List;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Natural spawns for the roster. Placement is decided by biome only (sea: deep ocean; hell: basalt deltas, crimson forest,
 * plus nether wastes for the hound), never by a fluid or floor test. Per chunk, {@link EliteSpawnRoll} rolls 1 in
 * {@link EliteSpawnRoll#ODDS}; a rolled chunk gets one elite species, and only that species passes the check there.
 * Weights (owner decision 2026-12-04): elites {@link #ELITE_WEIGHT}, harpooner {@link #HARPOONER_WEIGHT}, hound
 * {@link #HOUND_WEIGHT}.
 */
public final class EliteSpawns {
    /** Spawn-list weights; vanilla's most common monsters weigh 100 in the same biomes. */
    public static final int ELITE_WEIGHT = 12;
    public static final int HARPOONER_WEIGHT = 24;
    public static final int HOUND_WEIGHT = 20;

    private EliteSpawns() {}

    public static void initialize() {
        // Regular roster mobs: ordinary weighted spawns (no chunk gate). Weights are the design baseline split per species.
        registerRegular(NewMobEntities.CORAL_CRESTED_HARPOONER, HARPOONER_WEIGHT, 1, 2, true, Biomes.DEEP_OCEAN);
        registerRegular(NewMobEntities.EMBER_BLAZE_HOUND, HOUND_WEIGHT, 1, 3, false, Biomes.BASALT_DELTAS, Biomes.CRIMSON_FOREST, Biomes.NETHER_WASTES);
        registerRegular(NewMobEntities.PIGLIN_BASTION_EXECUTIONER, 8, 1, 1, false, Biomes.CRIMSON_FOREST);
        registerGroup(List.of(NewMobEntities.ABYSSAL_TRIDENT_GUARD, NewMobEntities.ABYSSAL_CRAB_JUGGERNAUT,
                        NewMobEntities.ABYSSAL_DIVING_BELL_AUTOMATON),
                true, Biomes.DEEP_OCEAN);
        registerGroup(List.of(NewMobEntities.BASALT_COLOSSUS_GOLEM, NewMobEntities.CRIMSON_PYRE_EXECUTIONER,
                        NewMobEntities.MAGMA_WYRM_GUARD, NewMobEntities.MAGMA_CORE_SIEGE_GOLEM,
                        NewMobEntities.CRIMSON_NETHER_GOLEM),
                false, Biomes.BASALT_DELTAS, Biomes.CRIMSON_FOREST);
    }

    @SafeVarargs
    @SuppressWarnings("unchecked")
    private static void registerRegular(EntityType<? extends EliteMob> type, int weight, int minGroup, int maxGroup,
                                        boolean water, net.minecraft.resources.ResourceKey<net.minecraft.world.level.biome.Biome>... biomes) {
        EntityType<EliteMob> t = (EntityType<EliteMob>) type;
        SpawnPlacementsInvoker.moreminecrafts$register(t,
                water ? SpawnPlacementTypes.IN_WATER : SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (ty, level, reason, pos, random) -> inBiomes(level, pos, biomes));
        BiomeModifications.addSpawn(BiomeSelectors.includeByKey(biomes), MobCategory.MONSTER, t, weight, minGroup, maxGroup);
    }

    @SafeVarargs
    @SuppressWarnings("unchecked")
    private static void registerGroup(List<? extends EntityType<? extends EliteMob>> species, boolean water,
                                      net.minecraft.resources.ResourceKey<net.minecraft.world.level.biome.Biome>... biomes) {
        int count = species.size();
        for (int i = 0; i < count; i++) {
            EntityType<EliteMob> type = (EntityType<EliteMob>) species.get(i);
            int index = i;
            SpawnPlacementsInvoker.moreminecrafts$register(type,
                    water ? SpawnPlacementTypes.IN_WATER : SpawnPlacementTypes.ON_GROUND,
                    Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    (t, level, reason, pos, random) -> allowed(level, pos, index, count, biomes));
            BiomeModifications.addSpawn(BiomeSelectors.includeByKey(biomes), MobCategory.MONSTER, type, ELITE_WEIGHT, 1, 1);
        }
    }

    /** The only placement condition: the position's biome is one of the species' biomes (and the world is not peaceful). */
    private static boolean inBiomes(LevelAccessor level, BlockPos pos,
                                    net.minecraft.resources.ResourceKey<net.minecraft.world.level.biome.Biome>[] biomes) {
        if (level.getDifficulty() == net.minecraft.world.Difficulty.PEACEFUL) return false;
        var biome = level.getBiome(pos);
        for (var key : biomes) if (biome.is(key)) return true;
        return false;
    }

    private static boolean allowed(LevelAccessor level, BlockPos pos, int index, int count,
                                   net.minecraft.resources.ResourceKey<net.minecraft.world.level.biome.Biome>[] biomes) {
        if (!(level instanceof ServerLevelAccessor access)) return false;
        ServerLevel server = access.getLevel();
        long seed = server.getSeed();
        int cx = pos.getX() >> 4, cz = pos.getZ() >> 4;
        return inBiomes(access, pos, biomes)
                && EliteSpawnRoll.chunkRolled(seed, cx, cz)
                && EliteSpawnRoll.speciesIndex(seed, cx, cz, count) == index;
    }
}
