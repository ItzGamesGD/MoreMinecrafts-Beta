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
        registerGroup(List.of(NewMobEntities.ABYSSAL_TRIDENT_GUARD, NewMobEntities.ABYSSAL_CRAB_JUGGERNAUT),
                true, Biomes.DEEP_OCEAN);
        registerGroup(List.of(NewMobEntities.BASALT_COLOSSUS_GOLEM, NewMobEntities.CRIMSON_PYRE_EXECUTIONER,
                        NewMobEntities.MAGMA_WYRM_GUARD, NewMobEntities.MAGMA_CORE_SIEGE_GOLEM),
                false, Biomes.BASALT_DELTAS, Biomes.CRIMSON_FOREST);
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
                    (t, level, reason, pos, random) -> allowed(level, pos, index, count, t));
            BiomeModifications.addSpawn(BiomeSelectors.includeByKey(biomes), MobCategory.MONSTER, type, 1, 1, 1);
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static boolean allowed(LevelAccessor level, BlockPos pos, int index, int count, EntityType<?> type) {
        if (!(level instanceof ServerLevelAccessor access)) return false;
        ServerLevel server = access.getLevel();
        long seed = server.getSeed();
        int cx = pos.getX() >> 4, cz = pos.getZ() >> 4;
        return EliteSpawnRoll.chunkRolled(seed, cx, cz)
                && EliteSpawnRoll.speciesIndex(seed, cx, cz, count) == index
                && Monster.checkMonsterSpawnRules((EntityType) type, access, EntitySpawnReason.NATURAL, pos, access.getRandom());
    }
}
