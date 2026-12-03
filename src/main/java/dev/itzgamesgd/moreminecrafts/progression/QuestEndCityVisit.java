package dev.itzgamesgd.moreminecrafts.progression;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Shulker;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/**
 * Chapter 3 T2: tracks Shulker kills inside an End City or within a 2-chunk (32-block) radius of it
 * during a single visit. Leaving that End City's 2-chunk visit region, switching cities, changing
 * dimensions, or dying resets the active visit counter.
 */
public final class QuestEndCityVisit {
    static final String SHULKER_COUNTER = "end_city_visit_shulkers";
    static final int VISIT_RADIUS_BLOCKS = 32;
    private static final String ACTIVE_KEY = "quest.meta.end_city_visit_active";
    private static final String DIM_KEY = "quest.meta.end_city_visit_dim";
    private static final String CX_KEY = "quest.meta.end_city_visit_cx";
    private static final String CZ_KEY = "quest.meta.end_city_visit_cz";
    private static final ResourceKey<Structure> END_CITY_KEY =
            ResourceKey.create(Registries.STRUCTURE, Identifier.withDefaultNamespace("end_city"));
    private static final int RECENT_LIMIT = 512;
    private static final Set<UUID> RECENT = new LinkedHashSet<>();

    private QuestEndCityVisit() {}

    public static void initialize() {
        ServerLivingEntityEvents.AFTER_DEATH.register(QuestEndCityVisit::died);
    }

    static List<StructureStart> endCitiesNear(ServerLevel level, BlockPos pos) {
        Structure endCity = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getValue(END_CITY_KEY);
        if (endCity == null) return List.of();
        int minCx = (pos.getX() - VISIT_RADIUS_BLOCKS) >> 4;
        int maxCx = (pos.getX() + VISIT_RADIUS_BLOCKS) >> 4;
        int minCz = (pos.getZ() - VISIT_RADIUS_BLOCKS) >> 4;
        int maxCz = (pos.getZ() + VISIT_RADIUS_BLOCKS) >> 4;
        LongOpenHashSet refs = new LongOpenHashSet();
        for (int cx = minCx; cx <= maxCx; cx++) {
            for (int cz = minCz; cz <= maxCz; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                refs.addAll(chunk.getReferencesForStructure(endCity));
            }
        }
        if (refs.isEmpty()) return List.of();
        List<StructureStart> matches = new ArrayList<>();
        level.structureManager().fillStartsForStructure(endCity, refs, start -> {
            if (start.isValid() && start.getBoundingBox().inflatedBy(VISIT_RADIUS_BLOCKS).isInside(pos)) {
                matches.add(start);
            }
        });
        return matches;
    }

    static ResearchProgressState updateVisit(ServerPlayer player, ResearchProgressState state) {
        if (!player.isAlive()) return clearVisit(state);
        if (player.isSpectator() || player.hasDisconnected()) return state;
        if (!(player.level() instanceof ServerLevel level)) return state;
        List<StructureStart> nearby = endCitiesNear(level, player.blockPosition());
        if (nearby.isEmpty()) return clearVisit(state);
        int dimHash = level.dimension().identifier().toString().hashCode();
        if (state.get(ACTIVE_KEY) == 1 && state.get(DIM_KEY) == dimHash) {
            int cx = state.get(CX_KEY);
            int cz = state.get(CZ_KEY);
            for (StructureStart start : nearby) {
                if (start.getChunkPos().x() == cx && start.getChunkPos().z() == cz) return state;
            }
        }
        return startVisit(state, dimHash, nearby.getFirst());
    }

    private static ResearchProgressState clearVisit(ResearchProgressState state) {
        if (state.get(ACTIVE_KEY) == 0 && QuestRules.counter(state, SHULKER_COUNTER) == 0) return state;
        return state.with(ACTIVE_KEY, 0).with(QuestRules.counterKey(SHULKER_COUNTER), 0);
    }

    private static ResearchProgressState startVisit(ResearchProgressState state, int dimHash, StructureStart city) {
        return state.with(ACTIVE_KEY, 1)
                .with(DIM_KEY, dimHash)
                .with(CX_KEY, city.getChunkPos().x())
                .with(CZ_KEY, city.getChunkPos().z())
                .with(QuestRules.counterKey(SHULKER_COUNTER), 0);
    }

    static void died(LivingEntity victim, DamageSource source) {
        if (victim.level().isClientSide()) return;
        if (victim instanceof ServerPlayer player) {
            ResearchProgressState before = KnowledgeRuntime.state(player);
            ResearchProgressState next = clearVisit(before);
            if (!next.equals(before)) KnowledgeRuntime.updateState(player, next);
            return;
        }
        if (!(victim instanceof Shulker shulker)) return;
        if (!(shulker.getKillCredit() instanceof ServerPlayer player)) return;
        if (!player.isAlive() || player.isSpectator() || player.level() != shulker.level()) return;
        if (!firstTime(shulker.getUUID())) return;
        ServerLevel level = (ServerLevel) shulker.level();
        List<StructureStart> playerCities = endCitiesNear(level, player.blockPosition());
        if (playerCities.isEmpty()) return;
        List<StructureStart> shulkerCities = endCitiesNear(level, shulker.blockPosition());
        if (shulkerCities.isEmpty()) return;

        StructureStart sharedCity = null;
        for (StructureStart pCity : playerCities) {
            for (StructureStart sCity : shulkerCities) {
                if (pCity.getChunkPos().equals(sCity.getChunkPos())) {
                    sharedCity = pCity;
                    break;
                }
            }
            if (sharedCity != null) break;
        }
        if (sharedCity == null) return;

        int dimHash = level.dimension().identifier().toString().hashCode();
        ResearchProgressState before = KnowledgeRuntime.state(player);
        ResearchProgressState next = before;
        if (next.get(ACTIVE_KEY) != 1 || next.get(DIM_KEY) != dimHash
                || next.get(CX_KEY) != sharedCity.getChunkPos().x()
                || next.get(CZ_KEY) != sharedCity.getChunkPos().z()) {
            next = startVisit(next, dimHash, sharedCity);
        }
        next = QuestRules.addCounter(next, SHULKER_COUNTER, 1);
        if (!next.equals(before)) {
            KnowledgeRuntime.updateState(player, next);
            XpQuestTracking.reconcile(player);
        }
    }

    private static boolean firstTime(UUID victim) {
        if (!RECENT.add(victim)) return false;
        if (RECENT.size() > RECENT_LIMIT) {
            Iterator<UUID> oldest = RECENT.iterator();
            oldest.next();
            oldest.remove();
        }
        return true;
    }
}
