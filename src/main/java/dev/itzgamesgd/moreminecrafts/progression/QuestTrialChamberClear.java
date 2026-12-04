package dev.itzgamesgd.moreminecrafts.progression;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.TrialSpawnerBlockEntity;
import net.minecraft.world.level.block.entity.trialspawner.TrialSpawnerState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/**
 * Chapter 5 K1 ({@code xpq.dim.trial_chamber_clear}, OWNER_DECISIONS sections Z and Z12):
 * completes when every loaded Trial Spawner in a {@code minecraft:trial_chambers} structure is in
 * {@link TrialSpawnerState#COOLDOWN} and the player participated without dying in that chamber.
 */
public final class QuestTrialChamberClear {
    static final String CLEAR_COUNTER = "trial_chamber_cleared_no_death";
    private static final int PLAYER_RANGE_BLOCKS = 32;
    private static final ResourceKey<Structure> TRIAL_CHAMBERS_KEY =
            ResourceKey.create(Registries.STRUCTURE, Identifier.withDefaultNamespace("trial_chambers"));
    /** Per-player set of Trial Chamber keys ({@code dim:chunkLong}) where the player died. */
    private static final Map<UUID, Set<String>> TAINTED = new ConcurrentHashMap<>();

    private QuestTrialChamberClear() {}

    public static void initialize() {
        ServerLivingEntityEvents.AFTER_DEATH.register(QuestTrialChamberClear::onEntityDeath);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> TAINTED.remove(handler.player.getUUID()));
    }

    private static void onEntityDeath(LivingEntity victim, DamageSource source) {
        if (!(victim instanceof ServerPlayer player) || victim.level().isClientSide()) return;
        if (!(player.level() instanceof ServerLevel level)) return;
        StructureStart start = findChamber(level, player.blockPosition());
        if (start != null) {
            markTainted(player, chamberKey(level, start));
        }
    }

    static void markTainted(ServerPlayer player, String chamberKey) {
        TAINTED.computeIfAbsent(player.getUUID(), ignored -> ConcurrentHashMap.newKeySet()).add(chamberKey);
    }

    static boolean isTainted(ServerPlayer player, String chamberKey) {
        Set<String> set = TAINTED.get(player.getUUID());
        return set != null && set.contains(chamberKey);
    }

    /** Called when a Trial Spawner finishes a cycle and enters COOLDOWN. */
    public static void onSpawnerCooldown(ServerLevel level, BlockPos spawnerPos) {
        if (level == null || spawnerPos == null) return;
        StructureStart start = findChamber(level, spawnerPos);
        if (start == null) return;
        BoundingBox box = start.getBoundingBox();
        if (!allSpawnersCleared(level, box)) return;

        String key = chamberKey(level, start);
        BoundingBox playerArea = box.inflatedBy(PLAYER_RANGE_BLOCKS);
        for (ServerPlayer player : level.players()) {
            if (!player.isAlive() || player.isSpectator() || player.hasDisconnected()) continue;
            if (!playerArea.isInside(player.blockPosition())) continue;
            if (isTainted(player, key)) continue;
            ResearchProgressState before = KnowledgeRuntime.state(player);
            ResearchProgressState next = QuestRules.seedCounter(before, CLEAR_COUNTER, 1);
            if (!next.equals(before)) {
                KnowledgeRuntime.updateState(player, next);
                XpQuestTracking.reconcile(player);
            }
        }
    }

    private static boolean allSpawnersCleared(ServerLevel level, BoundingBox box) {
        int total = 0;
        int minCx = box.minX() >> 4;
        int maxCx = box.maxX() >> 4;
        int minCz = box.minZ() >> 4;
        int maxCz = box.maxZ() >> 4;
        for (int cx = minCx; cx <= maxCx; cx++) {
            for (int cz = minCz; cz <= maxCz; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (!(be instanceof TrialSpawnerBlockEntity spawner)) continue;
                    if (!box.isInside(be.getBlockPos())) continue;
                    total++;
                    if (spawner.getTrialSpawner().getState() != TrialSpawnerState.COOLDOWN) {
                        return false;
                    }
                }
            }
        }
        return total > 0;
    }

    static StructureStart findChamber(ServerLevel level, BlockPos pos) {
        Structure structure = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getValue(TRIAL_CHAMBERS_KEY);
        if (structure == null) return null;
        StructureStart pieceMatch = level.structureManager().getStructureWithPieceAt(pos.getX(), pos.getY(), pos.getZ(), structure);
        if (pieceMatch.isValid()) return pieceMatch;
        // Also check inflated chunk references in case pos is within the chamber bounding box near a piece.
        int minCx = (pos.getX() - PLAYER_RANGE_BLOCKS) >> 4;
        int maxCx = (pos.getX() + PLAYER_RANGE_BLOCKS) >> 4;
        int minCz = (pos.getZ() - PLAYER_RANGE_BLOCKS) >> 4;
        int maxCz = (pos.getZ() + PLAYER_RANGE_BLOCKS) >> 4;
        it.unimi.dsi.fastutil.longs.LongOpenHashSet refs = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
        for (int cx = minCx; cx <= maxCx; cx++) {
            for (int cz = minCz; cz <= maxCz; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk != null) refs.addAll(chunk.getReferencesForStructure(structure));
            }
        }
        if (refs.isEmpty()) return null;
        Set<StructureStart> found = new HashSet<>();
        level.structureManager().fillStartsForStructure(structure, refs, start -> {
            if (start.isValid() && start.getBoundingBox().inflatedBy(PLAYER_RANGE_BLOCKS).isInside(pos)) {
                found.add(start);
            }
        });
        return found.isEmpty() ? null : found.iterator().next();
    }

    static String chamberKey(ServerLevel level, StructureStart start) {
        return level.dimension().identifier() + ":" + start.getChunkPos().pack();
    }
}
