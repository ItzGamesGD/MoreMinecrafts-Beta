package dev.itzgamesgd.moreminecrafts.boss;

import com.mojang.math.Transformation;
import dev.itzgamesgd.moreminecrafts.mob.bone.BoneMobs;
import dev.itzgamesgd.moreminecrafts.registry.ModItems;
import dev.itzgamesgd.moreminecrafts.vfx.VfxCues;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Crying Obsidian Rift-Weaver summoning ritual on the End's central island (owner 2026-12-14, design authority
 * docs/design/MOB_EXPANSION_PHASE1_2_2026-12-08.md "오너 결정 2026-12-14" item 1 and the catalyst option A):
 * <ol>
 *   <li>After the Ender Dragon is dead (the return portal is open), a rift eye is placed on the bedrock rim at each of the
 *       portal's four sides, like the end crystals of the dragon respawn. All four are needed; the fourth starts the
 *       ritual and all four are used up. They are not returned if the fight is lost (owner 2026-12-14).</li>
 *   <li>The return portal disappears. Planet-ring shaped giant rings (item displays) appear around the island, spin at
 *       random, then line up vertically over the central altar. A vertical laser goes up through the rings' centres and
 *       lasers go to the foot of every obsidian pillar; a few ticks later each pillar fires a laser into the sky.</li>
 *   <li>With purple and enchanting-glyph particles, the island surface and the pillars are remade block by block, one
 *       ring of columns per tick, from the centre outwards. Far decorative islands and crying obsidian crystals float
 *       around. When the remake reaches the edge, the Rift-Weaver appears over the altar.</li>
 *   <li>When the Rift-Weaver dies, every changed block is put back, the displays go and the return portal opens again.</li>
 * </ol>
 * Every block change is recorded in {@link RiftArenaData}, so the island is restored exactly, also after a restart. A
 * block the players changed in the meantime is left as they left it.
 */
public final class RiftWeaverRitual {
    private RiftWeaverRitual() {}

    public static final class Tuning {
        private Tuning() {}
        // --- PROVISIONAL (owner 2026-12-14 approved the sequence; timings, sizes and palette are test values)
        /** Horizontal radius of the island remake around the portal; the vanilla main island is about 90-100 wide. */
        public static final int ARENA_RADIUS = 96;
        public static final int SPIN_END = 60, ALIGN_END = 90, PILLAR_BEAMS = 100, REMAKE_START = 110;
        /** Columns are scanned from this far above the portal down to this far below it. */
        public static final int SCAN_UP = 72, SCAN_DOWN = 24;
        /** A living Ender Dragon this close to the altar blocks the ritual (the vanilla fight area is 192 blocks). */
        public static final double DRAGON_CHECK_RADIUS = 256.0;
        /** Share of the remade end stone surface that becomes crying obsidian (the rest becomes obsidian). */
        public static final double CRYING_SHARE = 0.3;
        public static final int RESTORE_PER_TICK = 4000;
        public static final double[] RING_RADIUS = {22.0, 30.0, 38.0};
        public static final double[] RING_HEIGHT = {26.0, 40.0, 54.0};
        public static final int RING_SEGMENTS = 32;
        public static final double RING_START_DISTANCE = 112.0;
        public static final int DECOR_ISLANDS = 7;
        public static final double DECOR_DISTANCE = 140.0;
    }

    public enum Result { NOT_HERE, DRAGON_ALIVE, BUSY, OCCUPIED, PLACED, STARTED, PORTAL_CLOSED }

    /** Read by the dragon-respawn guard: true while a ritual or fight runs in the End. */
    public static volatile boolean endArenaActive;

    private static final Set<ResourceKey<Level>> ACTIVE = new HashSet<>();
    private static final DustParticleOptions RIFT = new DustParticleOptions(0xB040FF, 1.6F);
    /** All ritual displays except the eyes hang on one anchor above the altar; their shapes are drawn by translation. */
    private static final double ANCHOR_UP = 5.0;

    public static void initialize() {
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            ACTIVE.clear();
            ServerLevel end = server.getLevel(Level.END);
            if (end != null) {
                RiftArenaData data = data(end);
                if (data.phase != RiftArenaData.IDLE || data.eyes != 0) ACTIVE.add(Level.END);
            }
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            ACTIVE.clear();
            endArenaActive = false;
        });
        ServerTickEvents.END_SERVER_TICK.register(RiftWeaverRitual::tickServer);
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof CryingObsidianRiftWeaver && entity.level() instanceof ServerLevel level) bossDied(level, entity.getUUID());
        });
    }

    public static RiftArenaData data(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(RiftArenaData.TYPE);
    }

    // ------------------------------------------------------------------------------------------------ eye placement

    /** Item entry point: only in the End, at the open return portal. */
    public static Result placeEye(ServerLevel level, BlockPos clicked) {
        if (level.dimension() != Level.END) return Result.NOT_HERE;
        return placeEye(level, clicked, Tuning.ARENA_RADIUS);
    }

    /** Places an eye at the socket {@code clicked}; the fourth eye starts the ritual with the given remake radius. */
    static Result placeEye(ServerLevel level, BlockPos clicked, int radius) {
        return placeEye(level, clicked, radius, Tuning.SCAN_UP);
    }

    /** As above, with the column scan starting {@code scanUp} blocks over the altar (GameTests keep it inside their structure). */
    static Result placeEye(ServerLevel level, BlockPos clicked, int radius, int scanUp) {
        if (!level.getBlockState(clicked).is(Blocks.BEDROCK)) return Result.NOT_HERE;
        Direction side = null;
        BlockPos centre = null;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos c = clicked.relative(d.getOpposite(), 3);
            if (level.getBlockState(c).is(Blocks.BEDROCK) && level.getBlockState(c.relative(d)).is(Blocks.END_PORTAL)) {
                side = d;
                centre = c;
                break;
            }
        }
        if (side == null) return Result.NOT_HERE;
        // A living Ender Dragon over this island (the whole End fight area) blocks the ritual. Only the End has the
        // dragon fight; GameTests run elsewhere next to other tests' dragons.
        if (level.dimension() == Level.END && !level.getEntities(net.minecraft.world.entity.EntityTypes.ENDER_DRAGON, new AABB(centre).inflate(Tuning.DRAGON_CHECK_RADIUS),
                LivingEntity::isAlive).isEmpty()) return Result.DRAGON_ALIVE;
        RiftArenaData data = data(level);
        if (data.phase != RiftArenaData.IDLE) return Result.BUSY;
        if (data.hasCenter && data.eyes != 0 && !data.center().equals(centre)) return Result.BUSY;
        data.hasCenter = true;
        data.cx = centre.getX();
        data.cy = centre.getY();
        data.cz = centre.getZ();
        int bit = 1 << side.get2DDataValue();
        if ((data.eyes & bit) != 0) return Result.OCCUPIED;
        data.eyes |= bit;
        data.changed();
        ACTIVE.add(level.dimension());
        spawnEye(level, centre, side);
        level.playSound(null, clicked.getX() + 0.5, clicked.getY() + 1.0, clicked.getZ() + 0.5,
                SoundEvents.ENDERMAN_TELEPORT, SoundSource.BLOCKS, 1.0F, 0.6F);
        if (data.eyes != 0b1111) return Result.PLACED;
        data.scanUp = scanUp;
        return start(level, data, radius) ? Result.STARTED : Result.PORTAL_CLOSED;
    }

    static int placedEyes(RiftArenaData data) {
        return Integer.bitCount(data.eyes);
    }

    private static Vec3 socketPoint(BlockPos centre, Direction side) {
        BlockPos s = centre.relative(side, 3);
        return new Vec3(s.getX() + 0.5, s.getY() + 1.6, s.getZ() + 0.5);
    }

    private static void spawnEye(ServerLevel level, BlockPos centre, Direction side) {
        RiftArenaDisplay.spawn(level, socketPoint(centre, side), ModItems.RIFT_EYE, RiftArenaDisplay.ROLE_EYE,
                side.get2DDataValue(), new Transformation(new Vector3f(), null, new Vector3f(1.0F, 1.0F, 1.0F), null));
    }

    private static List<RiftArenaDisplay> displays(ServerLevel level, BlockPos centre, int role) {
        AABB box = new AABB(centre).inflate(8.0);
        return level.getEntitiesOfClass(RiftArenaDisplay.class, box, d -> d.isAlive() && d.role() == role);
    }

    // ------------------------------------------------------------------------------------------------ ritual start

    private static boolean start(ServerLevel level, RiftArenaData data, int radius) {
        BlockPos c = data.center();
        List<BlockPos> portal = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-3, 0, -3), c.offset(3, 0, 3)))
            if (level.getBlockState(p).is(Blocks.END_PORTAL)) portal.add(p.immutable());
        if (portal.isEmpty()) return false;
        for (BlockPos p : portal) {
            level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            data.portal.add(p.asLong());
        }
        for (RiftArenaDisplay eye : displays(level, c, RiftArenaDisplay.ROLE_EYE)) eye.discard();
        data.eyes = 0;
        data.phase = RiftArenaData.TRANSFORMING;
        data.tick = 0;
        data.radius = radius;
        data.doneRadius = 0;
        data.changed();
        if (level.dimension() == Level.END) endArenaActive = true;
        Vec3 at = Vec3.atCenterOf(c);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.BEACON_DEACTIVATE, SoundSource.HOSTILE, 4.0F, 0.5F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 4.0F, 0.6F);
        for (var player : level.players())
            if (player.distanceToSqr(at) < 300.0 * 300.0)
                player.sendSystemMessage(Component.translatable("moreminecrafts.rift_eye.started"));
        spawnVisuals(level, data);
        return true;
    }

    // ------------------------------------------------------------------------------------------------ ticking

    private static void tickServer(MinecraftServer server) {
        if (ACTIVE.isEmpty()) return;
        for (ResourceKey<Level> key : List.copyOf(ACTIVE)) {
            ServerLevel level = server.getLevel(key);
            if (level == null) {
                ACTIVE.remove(key);
                continue;
            }
            tickLevel(level);
        }
    }

    static void tickLevel(ServerLevel level) {
        RiftArenaData data = data(level);
        if (level.dimension() == Level.END) endArenaActive = data.phase != RiftArenaData.IDLE;
        if (!data.hasCenter) {
            ACTIVE.remove(level.dimension());
            return;
        }
        BlockPos c = data.center();
        if (!level.isLoaded(c)) return;
        switch (data.phase) {
            case RiftArenaData.IDLE -> {
                if (data.eyes == 0) {
                    ACTIVE.remove(level.dimension());
                    return;
                }
                if (level.getGameTime() % 20 == 0) respawnMissingEyes(level, data);
            }
            case RiftArenaData.TRANSFORMING -> tickTransforming(level, data);
            case RiftArenaData.FIGHT -> tickFight(level, data);
            case RiftArenaData.RESTORING -> tickRestoring(level, data);
            default -> data.reset();
        }
    }

    private static void respawnMissingEyes(ServerLevel level, RiftArenaData data) {
        List<RiftArenaDisplay> eyes = displays(level, data.center(), RiftArenaDisplay.ROLE_EYE);
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if ((data.eyes & (1 << d.get2DDataValue())) == 0) continue;
            if (eyes.stream().noneMatch(e -> e.index() == d.get2DDataValue())) spawnEye(level, data.center(), d);
        }
    }

    private static void tickTransforming(ServerLevel level, RiftArenaData data) {
        ensureVisuals(level, data);
        int t = data.tick;
        if (t <= Tuning.ALIGN_END && t % 4 == 0) moveRings(level, data, Math.min(t + 4, Tuning.ALIGN_END), 4);
        if (t == Tuning.ALIGN_END) spawnCentreBeams(level, data);
        if (t == Tuning.PILLAR_BEAMS) spawnPillarBeams(level, data);
        if (t >= Tuning.REMAKE_START) {
            if (data.doneRadius < data.radius) {
                if (!remakeRing(level, data, data.doneRadius)) return; // wait until the wavefront's chunks are loaded
                data.doneRadius++;
            } else {
                spawnBoss(level, data);
                return;
            }
        }
        data.tick++;
        data.changed();
    }

    private static void tickFight(ServerLevel level, RiftArenaData data) {
        ensureVisuals(level, data);
        data.tick++;
        if (data.tick % 10 == 0) moveRings(level, data, data.tick + 10, 10);
        if (data.tick % 100 == 0) data.changed();
    }

    // ------------------------------------------------------------------------------------------------ island remake

    private static final Set<String> PASS_THROUGH_IDS = Set.of("torch", "wall_torch", "iron_bars", "fire", "dragon_egg", "end_rod");

    private static boolean passThrough(BlockState s) {
        if (s.isAir() || s.is(Blocks.BEDROCK) || s.is(Blocks.END_PORTAL)) return true;
        // Water or lava lying on the island does not hide the surface under it.
        if (s.getBlock() instanceof net.minecraft.world.level.block.LiquidBlock) return true;
        // The podium torches, the dragon egg, the pillar cages and their fire do not stop a column scan.
        return PASS_THROUGH_IDS.contains(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath());
    }

    /** The block the remake puts on an end stone surface block; fixed per position, so the restore can tell it apart. */
    static BlockState surfaceReplacement(BlockPos p) {
        long h = p.asLong() * 0x9E3779B97F4A7C15L;
        h ^= h >>> 29;
        double u = (h & 0xFFFFL) / 65536.0;
        return (u < Tuning.CRYING_SHARE ? Blocks.CRYING_OBSIDIAN : Blocks.OBSIDIAN).defaultBlockState();
    }

    /** Remakes the columns whose distance from the centre is in [r, r+1). False if one of them is not loaded yet. */
    private static boolean remakeRing(ServerLevel level, RiftArenaData data, int r) {
        List<int[]> columns = new ArrayList<>();
        int reach = r + 1;
        for (int dx = -reach; dx <= reach; dx++)
            for (int dz = -reach; dz <= reach; dz++) {
                double dist = Math.sqrt((double) dx * dx + (double) dz * dz);
                if (dist >= r && dist < r + 1) columns.add(new int[]{data.cx + dx, data.cz + dz});
            }
        BlockPos.MutableBlockPos probe = new BlockPos.MutableBlockPos();
        for (int[] col : columns)
            if (!level.isLoaded(probe.set(col[0], data.cy, col[1]))) return false;
        int top = data.cy + data.scanUp, bottom = data.cy - Tuning.SCAN_DOWN;
        for (int[] col : columns) {
            for (int y = top; y >= bottom; y--) {
                BlockPos p = new BlockPos(col[0], y, col[1]);
                BlockState s = level.getBlockState(p);
                if (s.is(Blocks.OBSIDIAN)) {
                    level.setBlock(p, Blocks.CRYING_OBSIDIAN.defaultBlockState(), Block.UPDATE_CLIENTS);
                    data.obsidian.add(p.asLong());
                    continue;
                }
                if (passThrough(s)) continue;
                if (s.is(Blocks.END_STONE)) {
                    level.setBlock(p, surfaceReplacement(p), Block.UPDATE_CLIENTS);
                    data.endStone.add(p.asLong());
                }
                break;
            }
        }
        // Wavefront: purple dust and enchanting-table glyphs running outwards over the surface.
        int points = Math.max(8, Math.min(48, r * 2));
        for (int i = 0; i < points; i++) {
            double a = 2.0 * Math.PI * i / points;
            double x = data.cx + 0.5 + Math.cos(a) * (r + 0.5), z = data.cz + 0.5 + Math.sin(a) * (r + 0.5);
            VfxCues.emit(level, VfxCues.Cue.RIFT_RITUAL_WAVEFRONT, RIFT, x, data.cy + 1.0, z, 2, 0.3, 0.4, 0.3, 0.0);
            VfxCues.emit(level, VfxCues.Cue.RIFT_RITUAL_WAVEFRONT, ParticleTypes.ENCHANT, x, data.cy + 1.5, z, 3, 0.3, 0.6, 0.3, 0.4);
        }
        return true;
    }

    // ------------------------------------------------------------------------------------------------ boss and restore

    private static void spawnBoss(ServerLevel level, RiftArenaData data) {
        for (RiftArenaDisplay beam : displays(level, data.center(), RiftArenaDisplay.ROLE_BEAM)) beam.discard();
        CryingObsidianRiftWeaver boss = BoneMobs.CRYING_OBSIDIAN_RIFT_WEAVER.create(level, EntitySpawnReason.TRIGGERED);
        data.phase = RiftArenaData.FIGHT;
        if (boss != null) {
            boss.snapTo(data.cx + 0.5, data.cy + 6.0, data.cz + 0.5, 0.0F, 0.0F);
            level.addFreshEntity(boss);
            data.boss = boss.getUUID().toString();
        }
        Vec3 at = new Vec3(data.cx + 0.5, data.cy + 6.0, data.cz + 0.5);
        VfxCues.emit(level, VfxCues.Cue.RIFT_RITUAL_SUMMON, RIFT, at.x, at.y, at.z, 120, 2.0, 3.0, 2.0, 0.0);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 3.0F, 0.5F);
        data.changed();
        if (boss == null) bossDied(level, null);
    }

    static void bossDied(ServerLevel level, UUID id) {
        if (!ACTIVE.contains(level.dimension())) return;
        RiftArenaData data = data(level);
        if (data.phase != RiftArenaData.FIGHT) return;
        if (id != null && !data.boss.equals(id.toString())) return;
        data.phase = RiftArenaData.RESTORING;
        data.changed();
    }

    private static void tickRestoring(ServerLevel level, RiftArenaData data) {
        int budget = Tuning.RESTORE_PER_TICK;
        // Only where the block the remake put there is still there: a player's obsidian <-> crying obsidian swap during
        // the fight stays as the player left it.
        budget = restore(level, data.endStone, budget, (p, s) -> s.is(surfaceReplacement(p).getBlock()),
                Blocks.END_STONE.defaultBlockState());
        if (budget < 0) return;
        budget = restore(level, data.obsidian, budget, (p, s) -> s.is(Blocks.CRYING_OBSIDIAN), Blocks.OBSIDIAN.defaultBlockState());
        if (budget < 0) return;
        // The portal comes back where its hole is still open: air, or water or lava that ran into it.
        if (restore(level, data.portal, Integer.MAX_VALUE, (p, s) -> s.isAir() || s.getBlock() instanceof net.minecraft.world.level.block.LiquidBlock,
                Blocks.END_PORTAL.defaultBlockState()) < 0) return;
        BlockPos c = data.center();
        List<RiftArenaDisplay> all = level.getEntitiesOfClass(RiftArenaDisplay.class, new AABB(c).inflate(8.0), RiftArenaDisplay::isAlive);
        for (RiftArenaDisplay d : all) d.discard();
        Vec3 at = Vec3.atCenterOf(c);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.CONDUIT_ACTIVATE, SoundSource.BLOCKS, 3.0F, 0.8F);
        data.reset();
        if (level.dimension() == Level.END) endArenaActive = false;
        ACTIVE.remove(level.dimension());
    }

    /**
     * Puts back up to {@code budget} recorded blocks, last first, only where the block the remake put there is still there. Returns the
     * budget left, or -1 when the list is not finished this tick (budget spent or an unloaded chunk).
     */
    private static int restore(ServerLevel level, List<Long> list, int budget, java.util.function.BiPredicate<BlockPos, BlockState> stillRemade,
                               BlockState original) {
        while (!list.isEmpty()) {
            if (budget <= 0) return -1;
            BlockPos p = BlockPos.of(list.get(list.size() - 1));
            if (!level.isLoaded(p)) return -1;
            if (stillRemade.test(p, level.getBlockState(p))) level.setBlock(p, original, Block.UPDATE_CLIENTS);
            list.remove(list.size() - 1);
            budget--;
        }
        return budget;
    }

    // ------------------------------------------------------------------------------------------------ visuals

    private static Vec3 anchor(RiftArenaData data) {
        return new Vec3(data.cx + 0.5, data.cy + ANCHOR_UP, data.cz + 0.5);
    }

    private static boolean wholeIsland(RiftArenaData data) {
        return data.radius >= 42;
    }

    /** After a restart the displays (never saved) are spawned again in the pose for the current tick. */
    private static void ensureVisuals(ServerLevel level, RiftArenaData data) {
        if (data.tick == 0 && data.phase == RiftArenaData.TRANSFORMING) return; // spawned by start()
        if (level.getGameTime() % 20 != 0) return;
        if (!displays(level, data.center(), RiftArenaDisplay.ROLE_RING).isEmpty()) return;
        spawnVisuals(level, data);
    }

    private static void spawnVisuals(ServerLevel level, RiftArenaData data) {
        Vec3 a = anchor(data);
        int t = data.phase == RiftArenaData.TRANSFORMING ? Math.min(data.tick, Tuning.ALIGN_END) : data.tick;
        for (int ring = 0; ring < Tuning.RING_RADIUS.length; ring++)
            for (int k = 0; k < Tuning.RING_SEGMENTS; k++)
                RiftArenaDisplay.spawn(level, a, item("crying_obsidian"), RiftArenaDisplay.ROLE_RING,
                        ring * 1000 + k, ringSegment(data, ring, k, t));
        spawnDecor(level, data);
        if (data.phase == RiftArenaData.TRANSFORMING) {
            if (data.tick >= Tuning.ALIGN_END) spawnCentreBeams(level, data);
            if (data.tick >= Tuning.PILLAR_BEAMS) spawnPillarBeams(level, data);
        }
    }

    private static Random ringRandom(RiftArenaData data, int ring) {
        return new Random(BlockPos.asLong(data.cx, data.cy, data.cz) * 31L + ring * 7919L);
    }

    private static double smooth(double s) {
        s = Math.max(0.0, Math.min(1.0, s));
        return s * s * (3.0 - 2.0 * s);
    }

    /** Pose of one ring segment at tick {@code t}: spin at the island's edge, then rise into the stack over the altar. */
    static Transformation ringSegment(RiftArenaData data, int ring, int k, int t) {
        Random random = ringRandom(data, ring);
        double startAngle = random.nextDouble() * Math.PI * 2.0;
        double startUp = -ANCHOR_UP + 8.0 + random.nextDouble() * 24.0;
        Vector3f axis = new Vector3f((float) random.nextGaussian(), (float) random.nextGaussian(), (float) random.nextGaussian());
        if (axis.lengthSquared() < 1.0E-4F) axis.set(1.0F, 0.0F, 0.0F);
        axis.normalize();
        float spinSpeed = (float) (0.05 + random.nextDouble() * 0.07) * (random.nextBoolean() ? 1.0F : -1.0F);
        double startDistance = data.radius >= 42 ? Tuning.RING_START_DISTANCE : data.radius + 6.0;
        double scaleDown = data.radius >= 42 ? 1.0 : 0.25;

        Vector3f from = new Vector3f((float) (Math.cos(startAngle) * startDistance), (float) startUp,
                (float) (Math.sin(startAngle) * startDistance));
        Vector3f to = new Vector3f(0.0F, (float) ((Tuning.RING_HEIGHT[ring] - ANCHOR_UP) * scaleDown), 0.0F);
        Quaternionf spin = new Quaternionf().rotationAxis(spinSpeed * Math.min(t, Tuning.ALIGN_END), axis);
        float s = (float) smooth((t - Tuning.SPIN_END) / (double) (Tuning.ALIGN_END - Tuning.SPIN_END));
        Vector3f centre = new Vector3f(from).lerp(to, s);
        Quaternionf orient = new Quaternionf(spin).slerp(new Quaternionf(), s);
        if (t > Tuning.ALIGN_END) orient = new Quaternionf().rotationY((ring % 2 == 0 ? 1 : -1) * 0.01F * (t - Tuning.ALIGN_END));

        double radius = Tuning.RING_RADIUS[ring] * scaleDown;
        float theta = (float) (2.0 * Math.PI * k / Tuning.RING_SEGMENTS);
        Quaternionf rot = new Quaternionf(orient).mul(new Quaternionf().rotationY(theta));
        Vector3f offset = rot.transform(new Vector3f((float) radius, 0.0F, 0.0F)).add(centre);
        float chord = (float) (2.0 * Math.PI * radius / Tuning.RING_SEGMENTS * 1.15);
        float thick = (float) Math.max(0.4, 1.6 * scaleDown), tall = (float) Math.max(0.3, 0.7 * scaleDown);
        return new Transformation(offset, rot, new Vector3f(thick, tall, chord), null);
    }

    private static void moveRings(ServerLevel level, RiftArenaData data, int t, int ticks) {
        for (RiftArenaDisplay d : displays(level, data.center(), RiftArenaDisplay.ROLE_RING))
            d.moveTo(ringSegment(data, d.index() / 1000, d.index() % 1000, t), ticks);
    }

    /** A thin glowing box from {@code from} to {@code to}, both relative to the anchor. */
    private static Transformation beam(Vector3f from, Vector3f to, float width) {
        Vector3f dir = new Vector3f(to).sub(from);
        float len = dir.length();
        Quaternionf rot = new Quaternionf().rotationTo(new Vector3f(0.0F, 1.0F, 0.0F), dir.normalize());
        Vector3f mid = new Vector3f(from).add(to).mul(0.5F);
        return new Transformation(mid, rot, new Vector3f(width, len, width), null);
    }

    private static void spawnBeam(ServerLevel level, RiftArenaData data, Vector3f from, Vector3f to, float width, Item item, int index) {
        RiftArenaDisplay.spawn(level, anchor(data), item, RiftArenaDisplay.ROLE_BEAM, index, beam(from, to, width));
    }

    private static Item item(String vanillaId) {
        return net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse("minecraft:" + vanillaId));
    }

    /** Vanilla End spike centres: ten pillars on a radius-42 circle around the world origin. */
    static List<BlockPos> pillarCentres(RiftArenaData data) {
        List<BlockPos> out = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            int x = (int) Math.floor(42.0 * Math.cos(2.0 * (-Math.PI + Math.PI / 10.0 * i)));
            int z = (int) Math.floor(42.0 * Math.sin(2.0 * (-Math.PI + Math.PI / 10.0 * i)));
            double dx = x - data.cx, dz = z - data.cz;
            if (dx * dx + dz * dz <= (double) data.radius * data.radius) out.add(new BlockPos(x, data.cy, z));
        }
        return out;
    }

    private static Vector3f rel(RiftArenaData data, double x, double y, double z) {
        Vec3 a = anchor(data);
        return new Vector3f((float) (x - a.x), (float) (y - a.y), (float) (z - a.z));
    }

    private static void spawnCentreBeams(ServerLevel level, RiftArenaData data) {
        double top = (Tuning.RING_HEIGHT[Tuning.RING_HEIGHT.length - 1] + 120.0) * (wholeIsland(data) ? 1.0 : 0.25);
        spawnBeam(level, data, new Vector3f(0.0F, 0.0F, 0.0F), new Vector3f(0.0F, (float) top, 0.0F), 1.4F,
                item("amethyst_block"), 0);
        int i = 1;
        for (BlockPos p : pillarCentres(data))
            spawnBeam(level, data, new Vector3f(0.0F, 0.0F, 0.0F), rel(data, p.getX() + 0.5, data.cy + 1.0, p.getZ() + 0.5),
                    0.6F, item("amethyst_block"), i++);
        Vec3 a = anchor(data);
        level.playSound(null, a.x, a.y, a.z, SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.HOSTILE, 4.0F, 0.6F);
    }

    private static void spawnPillarBeams(ServerLevel level, RiftArenaData data) {
        int i = 100;
        for (BlockPos p : pillarCentres(data)) {
            double dx = p.getX() + 0.5 - (data.cx + 0.5), dz = p.getZ() + 0.5 - (data.cz + 0.5);
            double len = Math.max(1.0, Math.sqrt(dx * dx + dz * dz));
            double sx = p.getX() + 0.5 + dx / len * 6.0, sz = p.getZ() + 0.5 + dz / len * 6.0;
            spawnBeam(level, data, rel(data, sx, data.cy + 1.0, sz), rel(data, sx, data.cy + 180.0, sz), 0.8F,
                    item("amethyst_block"), i++);
        }
        Vec3 a = anchor(data);
        level.playSound(null, a.x, a.y, a.z, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 4.0F, 0.7F);
    }

    /** Floating end stone islands and leaning crying obsidian crystals far outside the island (visual only). */
    private static void spawnDecor(ServerLevel level, RiftArenaData data) {
        if (!wholeIsland(data)) return;
        Vec3 a = anchor(data);
        Random random = new Random(BlockPos.asLong(data.cx, data.cy, data.cz) ^ 0x5DEECE66DL);
        for (int i = 0; i < Tuning.DECOR_ISLANDS; i++) {
            double ang = 2.0 * Math.PI * (i + random.nextDouble() * 0.6) / Tuning.DECOR_ISLANDS;
            double dist = Tuning.DECOR_DISTANCE + random.nextDouble() * 30.0;
            float x = (float) (Math.cos(ang) * dist), z = (float) (Math.sin(ang) * dist);
            float y = (float) (random.nextDouble() * 40.0 - 10.0);
            float w = (float) (10.0 + random.nextDouble() * 8.0);
            Quaternionf yaw = new Quaternionf().rotationY((float) (random.nextDouble() * Math.PI));
            RiftArenaDisplay.spawn(level, a, item("end_stone"), RiftArenaDisplay.ROLE_DECOR, i * 10,
                    new Transformation(new Vector3f(x, y, z), yaw, new Vector3f(w, w * 0.45F, w * 0.8F), null));
            RiftArenaDisplay.spawn(level, a, item("end_stone"), RiftArenaDisplay.ROLE_DECOR, i * 10 + 1,
                    new Transformation(new Vector3f(x, y - w * 0.35F, z), yaw, new Vector3f(w * 0.55F, w * 0.4F, w * 0.45F), null));
            for (int c = 0; c < 2; c++) {
                float cx = x + (float) (random.nextGaussian() * w * 0.25), cz = z + (float) (random.nextGaussian() * w * 0.25);
                float h = (float) (5.0 + random.nextDouble() * 6.0);
                Quaternionf lean = new Quaternionf().rotationY((float) (random.nextDouble() * Math.PI))
                        .rotateZ((float) (random.nextGaussian() * 0.3)).rotateY((float) (Math.PI / 4.0));
                RiftArenaDisplay.spawn(level, a, item("crying_obsidian"), RiftArenaDisplay.ROLE_DECOR, i * 10 + 2 + c,
                        new Transformation(new Vector3f(cx, y + w * 0.22F + h * 0.5F, cz), lean, new Vector3f(1.6F, h, 1.6F), null));
            }
        }
    }
}
