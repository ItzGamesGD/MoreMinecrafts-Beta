package dev.itzgamesgd.moreminecrafts.special.t3;

import dev.itzgamesgd.moreminecrafts.sfx.SfxCues;
import dev.itzgamesgd.moreminecrafts.vfx.VfxCues;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Server-tick and SavedData manager for Frozen Sword Absolute Zero glacier domains (T3 design §2.7).
 * Restoration is owned exclusively by this manager and {@link FrostDomainData} (never {@link T3Scheduler}),
 * so domains always restore on time even if the caster disconnects, dies, changes dimension, unloads chunks, or the
 * server restarts.
 */
public final class FrostDomainManager {
    private static final Set<ResourceKey<Level>> ACTIVE_DIMENSIONS = new HashSet<>();

    private FrostDomainManager() {}

    static void initialize() {
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            ACTIVE_DIMENSIONS.clear();
            for (ServerLevel level : server.getAllLevels()) {
                FrostDomainData data = data(level);
                if (!data.domains.isEmpty()) ACTIVE_DIMENSIONS.add(level.dimension());
            }
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> ACTIVE_DIMENSIONS.clear());
        ServerTickEvents.END_SERVER_TICK.register(FrostDomainManager::tickServer);
        ServerChunkEvents.CHUNK_LOAD.register(FrostDomainManager::onChunkLoad);
    }

    public static FrostDomainData data(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FrostDomainData.TYPE);
    }

    /** Creates an Absolute Zero glacier domain centered at {@code center} with the given radius and duration. */
    static FrostDomainData.DomainEntry createDomain(ServerPlayer caster, BlockPos center, int radius, int durationTicks) {
        ServerLevel level = caster.level();
        FrostDomainData data = data(level);
        List<FrostDomainData.SavedCell> cells = new ArrayList<>();
        Set<Long> locallyClaimed = new HashSet<>();

        int r2 = radius * radius;
        BlockState packedIce = Blocks.PACKED_ICE.defaultBlockState();
        BlockState blueIce = Blocks.BLUE_ICE.defaultBlockState();

        // 1. Replace safe full-block ground surface inside the horizontal circle with packed/blue ice.
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                int dist2 = dx * dx + dz * dz;
                if (dist2 > r2) continue;
                BlockPos surface = findSurface(level, center.getX() + dx, center.getY(), center.getZ() + dz);
                if (surface == null) continue;
                long key = surface.asLong();
                if (locallyClaimed.contains(key) || data.isClaimed(key)) continue;
                if (!canReplaceGroundBlock(level, caster, surface)) continue;

                BlockState original = level.getBlockState(surface);
                // Outer ring & deterministic accents use blue ice; inner floor uses packed ice (never melts).
                BlockState ice = (dist2 >= (radius - 2) * (radius - 2) || ((dx * 31 + dz * 17) & 7) == 0)
                        ? blueIce : packedIce;
                level.setBlock(surface, ice, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                cells.add(new FrostDomainData.SavedCell(key, original, ice));
                locallyClaimed.add(key);
            }
        }

        // 2. Raise jagged glacier spikes into safe empty air cells (never suffocating entities).
        int rimSpikes = Math.max(4, radius);
        for (int i = 0; i < rimSpikes; i++) {
            double angle = Math.PI * 2.0 * i / rimSpikes;
            int sx = center.getX() + (int) Math.round(Math.cos(angle) * Math.max(2, radius - 1));
            int sz = center.getZ() + (int) Math.round(Math.sin(angle) * Math.max(2, radius - 1));
            BlockPos base = findSurface(level, sx, center.getY(), sz);
            if (base == null) continue;
            int height = 2 + (i % 3); // 2..4 blocks tall
            placeAirSpike(level, caster, data, locallyClaimed, cells, base.above(), height, blueIce);
        }
        if (radius >= 6) {
            for (int i = 0; i < 4; i++) {
                double angle = Math.PI * 0.25 + Math.PI * 0.5 * i;
                int sx = center.getX() + (int) Math.round(Math.cos(angle) * (radius * 0.55));
                int sz = center.getZ() + (int) Math.round(Math.sin(angle) * (radius * 0.55));
                BlockPos base = findSurface(level, sx, center.getY(), sz);
                if (base != null) {
                    placeAirSpike(level, caster, data, locallyClaimed, cells, base.above(), 2, blueIce);
                }
            }
        }

        long expireTick = level.getGameTime() + durationTicks;
        FrostDomainData.DomainEntry entry = new FrostDomainData.DomainEntry(
                UUID.randomUUID(), caster.getUUID(),
                center.getX(), center.getY(), center.getZ(), radius, expireTick, false, cells);
        data.addDomain(entry);
        ACTIVE_DIMENSIONS.add(level.dimension());
        return entry;
    }

    private static void placeAirSpike(ServerLevel level, ServerPlayer caster, FrostDomainData data,
                                      Set<Long> locallyClaimed, List<FrostDomainData.SavedCell> cells,
                                      BlockPos start, int height, BlockState iceState) {
        for (int y = 0; y < height; y++) {
            BlockPos pos = start.above(y);
            long key = pos.asLong();
            if (locallyClaimed.contains(key) || data.isClaimed(key)) break;
            if (!canPlaceAirSpikeBlock(level, caster, pos)) break;
            level.setBlock(pos, iceState, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            cells.add(new FrostDomainData.SavedCell(key, Blocks.AIR.defaultBlockState(), iceState));
            locallyClaimed.add(key);
        }
    }

    private static @Nullable BlockPos findSurface(ServerLevel level, int x, int baseY, int z) {
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos(x, baseY + 3, z);
        for (int dy = 0; dy <= 6; dy++) {
            cursor.setY(baseY + 3 - dy);
            if (!level.hasChunkAt(cursor)) return null;
            BlockState state = level.getBlockState(cursor);
            if (state.isAir() || !state.getFluidState().isEmpty()) continue;
            BlockState above = level.getBlockState(cursor.above());
            if (!above.isCollisionShapeFullBlock(level, cursor.above())) {
                return cursor.immutable();
            }
        }
        return null;
    }

    /**
     * Safety rules for replacing an existing ground block with temporary ice:
     * never replaces air, fluids (source/flowing/waterlogged), block entities, unbreakable blocks, portals,
     * multi-block/support-dependent blocks (non-full collision shape), protected/out-of-bounds blocks, or blocks
     * directly supporting crops/plants/doors/beds.
     */
    static boolean canReplaceGroundBlock(ServerLevel level, ServerPlayer caster, BlockPos pos) {
        if (!level.hasChunkAt(pos) || !level.getWorldBorder().isWithinBounds(pos)) return false;
        if (!caster.mayBuild() || !level.mayInteract(caster, pos)) return false;
        BlockState state = level.getBlockState(pos);
        if (state.isAir()) return false;
        if (!state.getFluidState().isEmpty()) return false;
        if (state.hasBlockEntity()) return false;
        if (state.getDestroySpeed(level, pos) < 0.0F) return false;
        if (state.is(Blocks.NETHER_PORTAL) || state.is(Blocks.END_PORTAL) || state.is(Blocks.END_GATEWAY)) return false;
        if (state.getBlock() instanceof DoorBlock || state.getBlock() instanceof BedBlock
                || state.getBlock() instanceof DoublePlantBlock) return false;
        if (!state.isCollisionShapeFullBlock(level, pos)) return false;
        BlockState above = level.getBlockState(pos.above());
        if (above.is(BlockTags.CROPS) || above.is(BlockTags.SAPLINGS) || above.is(BlockTags.FLOWERS)
                || above.is(Blocks.SUGAR_CANE) || above.is(Blocks.CACTUS)
                || above.getBlock() instanceof DoublePlantBlock || above.getBlock() instanceof BedBlock
                || above.getBlock() instanceof DoorBlock) return false;
        return true;
    }

    /** Safety rules for raising an ice spike block into empty air: must be air, editable, and contain NO entity. */
    static boolean canPlaceAirSpikeBlock(ServerLevel level, ServerPlayer caster, BlockPos pos) {
        if (!level.hasChunkAt(pos) || !level.getWorldBorder().isWithinBounds(pos)) return false;
        if (!caster.mayBuild() || !level.mayInteract(caster, pos)) return false;
        if (!level.getBlockState(pos).isAir()) return false;
        return level.getEntities(null, new AABB(pos)).isEmpty();
    }

    // ------------------------------------------------------------------ ticking & restoration

    private static void tickServer(MinecraftServer server) {
        if (ACTIVE_DIMENSIONS.isEmpty()) return;
        for (ResourceKey<Level> key : List.copyOf(ACTIVE_DIMENSIONS)) {
            ServerLevel level = server.getLevel(key);
            if (level == null) {
                ACTIVE_DIMENSIONS.remove(key);
                continue;
            }
            tickLevel(level);
        }
    }

    static void tickLevel(ServerLevel level) {
        FrostDomainData data = data(level);
        if (data.domains.isEmpty()) {
            ACTIVE_DIMENSIONS.remove(level.dimension());
            return;
        }
        long now = level.getGameTime();
        boolean dirty = false;

        Iterator<FrostDomainData.DomainEntry> it = data.domains.iterator();
        while (it.hasNext()) {
            FrostDomainData.DomainEntry domain = it.next();
            if (!domain.expired && now >= domain.expireGameTime) {
                domain.expired = true;
                dirty = true;
                // Owner 2026-12-19: new F-class sound when the domain ends on time and its blocks are restored.
                SfxCues.play(level, SfxCues.Cue.T3_FROST_DOMAIN_END, Vec3.atBottomCenterOf(domain.center()));
            }
            if (domain.expired) {
                if (restoreLoadedCells(level, domain, null) > 0) dirty = true;
                if (domain.cells.isEmpty()) {
                    it.remove();
                    dirty = true;
                }
                continue;
            }

            // Active domain: apply ambient field cue and enemy glacial freeze.
            if (now % 10 == 0) {
                Vec3 center = Vec3.atBottomCenterOf(domain.center());
                double progress = 1.0 - Math.max(0.0, (domain.expireGameTime - now) / (double) FrozenSwordItem.Tuning.DOMAIN_DURATION);
                VfxCues.play(level, VfxCues.Cue.T3_FROST_DOMAIN_FIELD, center, domain.radius, progress);
            }
            applyDomainEnemyEffects(level, domain, now);
        }

        if (dirty) data.rebuildClaimed();
        if (data.domains.isEmpty()) ACTIVE_DIMENSIONS.remove(level.dimension());
    }

    private static void applyDomainEnemyEffects(ServerLevel level, FrostDomainData.DomainEntry domain, long now) {
        if (now % 5 != 0) return;
        ServerPlayer caster = level.getServer().getPlayerList().getPlayer(domain.casterId);
        if (caster == null && level.getEntity(domain.casterId) instanceof ServerPlayer mock) caster = mock;
        if (caster == null || !caster.isAlive() || caster.level() != level) return;
        Vec3 center = Vec3.atBottomCenterOf(domain.center());
        AABB box = new AABB(center, center).inflate(domain.radius, FrozenSwordItem.Tuning.DOMAIN_HALF_HEIGHT, domain.radius);
        for (LivingEntity enemy : T3Combat.enemiesIn(caster, box)) {
            if (!domain.containsHorizontal(enemy.getX(), enemy.getY(), enemy.getZ())) continue;
            FrozenSwordItem.applyChill(enemy, FrozenSwordItem.Tuning.DOMAIN_CHILL_TICKS, FrozenSwordItem.Tuning.DOMAIN_SLOWNESS_LEVEL);
            FrozenSwordItem.applyRoot(enemy, 10, true);
            if (now % 20 == 0) {
                T3Combat.hit(caster, enemy, FrozenSwordItem.Tuning.DOMAIN_TICK_DAMAGE);
            }
        }
    }

    private static void onChunkLoad(ServerLevel level, LevelChunk chunk, boolean newlyGenerated) {
        FrostDomainData data = data(level);
        if (data.domains.isEmpty()) return;
        ChunkPos chunkPos = chunk.getPos();
        boolean dirty = false;
        Iterator<FrostDomainData.DomainEntry> it = data.domains.iterator();
        while (it.hasNext()) {
            FrostDomainData.DomainEntry domain = it.next();
            if (!domain.expired && level.getGameTime() >= domain.expireGameTime) {
                domain.expired = true;
                dirty = true;
            }
            if (domain.expired) {
                if (restoreLoadedCells(level, domain, chunkPos) > 0) dirty = true;
                if (domain.cells.isEmpty()) {
                    it.remove();
                    dirty = true;
                }
            }
        }
        if (dirty) data.rebuildClaimed();
        if (!data.domains.isEmpty()) ACTIVE_DIMENSIONS.add(level.dimension());
    }

    /**
     * Restores all loaded cells of {@code domain} (optionally filtered to {@code onlyChunk}).
     * Temporary interpretation: restores when the block is still the temporary ice OR was broken to air (for
     * non-air originals); leaves any different block placed by a player untouched. Never triggers item drops.
     */
    static int restoreLoadedCells(ServerLevel level, FrostDomainData.DomainEntry domain, @Nullable ChunkPos onlyChunk) {
        int restored = 0;
        List<FrostDomainData.SavedCell> remaining = new ArrayList<>();
        for (FrostDomainData.SavedCell cell : domain.cells) {
            BlockPos pos = BlockPos.of(cell.posLong());
            if (onlyChunk != null && (pos.getX() >> 4 != onlyChunk.x() || pos.getZ() >> 4 != onlyChunk.z())) {
                remaining.add(cell);
                continue;
            }
            if (!level.isLoaded(pos)) {
                remaining.add(cell);
                continue;
            }
            BlockState current = level.getBlockState(pos);
            boolean stillTemporaryIce = current.equals(cell.placedState());
            boolean brokenTemporaryIce = current.isAir() && !cell.originalState().isAir();
            if (stillTemporaryIce || brokenTemporaryIce) {
                level.setBlock(pos, cell.originalState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
            restored++;
        }
        if (restored > 0) {
            domain.cells.clear();
            domain.cells.addAll(remaining);
        }
        return restored;
    }

    /** Restores every expired domain in a decoded {@link FrostDomainData} (restart / reload verification seam). */
    public static int restoreAllInData(ServerLevel level, FrostDomainData data, boolean forceExpire) {
        return restoreCasterInData(level, data, null, forceExpire);
    }

    /** Restores domains in {@code data} matching {@code onlyCaster} (or all domains when {@code onlyCaster} is null). */
    public static int restoreCasterInData(ServerLevel level, FrostDomainData data, @Nullable UUID onlyCaster, boolean forceExpire) {
        int restored = 0;
        Iterator<FrostDomainData.DomainEntry> it = data.domains.iterator();
        while (it.hasNext()) {
            FrostDomainData.DomainEntry d = it.next();
            if (onlyCaster != null && !onlyCaster.equals(d.casterId)) continue;
            if (forceExpire) d.expired = true;
            if (d.expired || level.getGameTime() >= d.expireGameTime) {
                d.expired = true;
                restored += restoreLoadedCells(level, d, null);
                if (d.cells.isEmpty()) it.remove();
            }
        }
        data.rebuildClaimed();
        return restored;
    }

    /** Operator emergency command {@code /mmt3 frost restore}: expires and restores all loaded glacier domains now. */
    public static int forceRestoreLevel(ServerLevel level) {
        FrostDomainData data = data(level);
        int restored = restoreAllInData(level, data, true);
        if (data.domains.isEmpty()) ACTIVE_DIMENSIONS.remove(level.dimension());
        else ACTIVE_DIMENSIONS.add(level.dimension());
        // Sync caster domain buffs immediately for online players in this level.
        for (ServerPlayer player : level.players()) {
            FrozenSwordItem.syncDomainBuff(player);
        }
        return restored;
    }

    /** Test cleanup helper: expires and restores only domains owned by {@code casterId} in {@code level}. */
    public static int forceRestoreForCaster(ServerLevel level, UUID casterId) {
        FrostDomainData data = data(level);
        int restored = restoreCasterInData(level, data, casterId, true);
        if (data.domains.isEmpty()) ACTIVE_DIMENSIONS.remove(level.dimension());
        else ACTIVE_DIMENSIONS.add(level.dimension());
        for (ServerPlayer player : level.players()) {
            if (casterId.equals(player.getUUID())) FrozenSwordItem.syncDomainBuff(player);
        }
        return restored;
    }

    /** Finds the active (non-expired) glacier domain owned by {@code caster} that currently contains them, or null. */
    static @Nullable FrostDomainData.DomainEntry activeDomainContaining(ServerPlayer caster) {
        FrostDomainData data = data(caster.level());
        long now = caster.level().getGameTime();
        for (FrostDomainData.DomainEntry d : data.domains) {
            if (!d.expired && now < d.expireGameTime && d.casterId.equals(caster.getUUID())
                    && d.containsHorizontal(caster.getX(), caster.getY(), caster.getZ())) {
                return d;
            }
        }
        return null;
    }

    static boolean hasActiveDomainFor(ServerPlayer caster) {
        FrostDomainData data = data(caster.level());
        long now = caster.level().getGameTime();
        for (FrostDomainData.DomainEntry d : data.domains) {
            if (!d.expired && now < d.expireGameTime && d.casterId.equals(caster.getUUID())) return true;
        }
        return false;
    }
}
