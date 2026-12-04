package dev.itzgamesgd.moreminecrafts.mob.elite;

import dev.itzgamesgd.moreminecrafts.mixin.SpawnPlacementsInvoker;
import dev.itzgamesgd.moreminecrafts.mob.NewMobEntities;
import java.util.List;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Natural spawns for the six elites. Per chunk, {@link EliteSpawnRoll} rolls 1 in {@link EliteSpawnRoll#ODDS}; a rolled
 * chunk gets one species chosen by biome, and only that species passes the placement check there.
 * Regular roster mobs (harpooner, blaze hound) are not spawned naturally here.
 */
public final class EliteSpawns {
    private EliteSpawns() {}

    public static void initialize() {
        // Regular roster mobs: ordinary weighted spawns (no chunk gate). Weights are the design baseline split per species.
        registerRegular(NewMobEntities.CORAL_CRESTED_HARPOONER, 6, 1, 2, true, Biomes.DEEP_OCEAN);
        registerRegular(NewMobEntities.EMBER_BLAZE_HOUND, 5, 1, 3, false, Biomes.BASALT_DELTAS, Biomes.CRIMSON_FOREST, Biomes.NETHER_WASTES);
        registerGroup(List.of(NewMobEntities.ABYSSAL_TRIDENT_GUARD, NewMobEntities.ABYSSAL_CRAB_JUGGERNAUT),
                true, Biomes.DEEP_OCEAN);
        registerGroup(List.of(NewMobEntities.BASALT_COLOSSUS_GOLEM, NewMobEntities.CRIMSON_PYRE_EXECUTIONER,
                        NewMobEntities.MAGMA_WYRM_GUARD, NewMobEntities.MAGMA_CORE_SIEGE_GOLEM),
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
                (ty, level, reason, pos, random) -> water
                        ? level.getFluidState(pos).is(net.minecraft.tags.FluidTags.WATER)
                        : Monster.checkMonsterSpawnRules((EntityType) ty, level, reason, pos, random));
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
                    (t, level, reason, pos, random) -> allowed(level, pos, index, count, t, water));
            BiomeModifications.addSpawn(BiomeSelectors.includeByKey(biomes), MobCategory.MONSTER, type, 1, 1, 1);
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static boolean allowed(LevelAccessor level, BlockPos pos, int index, int count, EntityType<?> type,
                                   boolean water) {
        if (!(level instanceof ServerLevelAccessor access)) return false;
        ServerLevel server = access.getLevel();
        long seed = server.getSeed();
        int cx = pos.getX() >> 4, cz = pos.getZ() >> 4;
        return EliteSpawnRoll.chunkRolled(seed, cx, cz)
                && EliteSpawnRoll.speciesIndex(seed, cx, cz, count) == index
                && (water
                        // Water species are placed IN_WATER: Monster.checkMonsterSpawnRules needs a solid block below, which only
                        // the single layer above the sea floor has, so open water would never pass. Same test as the harpooner.
                        ? access.getFluidState(pos).is(net.minecraft.tags.FluidTags.WATER)
                        : Monster.checkMonsterSpawnRules((EntityType) type, access, EntitySpawnReason.NATURAL, pos, access.getRandom()));
    }
}
