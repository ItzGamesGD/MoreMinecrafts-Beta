package dev.itzgamesgd.moreminecrafts.boss;

import dev.itzgamesgd.moreminecrafts.mob.bone.BoneMobs;
import java.util.function.Supplier;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Temporary, never-saved 3D VFX entity rendered on the client via {@code BossVfxRenderer} (converted .bbmodel +
 * BoneAnimations + _e.png emissive layer, or dual-layer 3D laser beam). The server decides only when, where and what
 * clip/scale plays; the client drives all animation and rendering.
 */
public final class BossVfxEntity extends Entity {
    public static final String BEAM_PURPLE = "beam_purple";
    public static final String BEAM_CYAN = "beam_cyan";

    private static final EntityDataAccessor<String> MODEL =
            SynchedEntityData.defineId(BossVfxEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> CLIP =
            SynchedEntityData.defineId(BossVfxEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Float> START_SCALE =
            SynchedEntityData.defineId(BossVfxEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> END_SCALE =
            SynchedEntityData.defineId(BossVfxEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> YAW =
            SynchedEntityData.defineId(BossVfxEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> PITCH =
            SynchedEntityData.defineId(BossVfxEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> SPEED =
            SynchedEntityData.defineId(BossVfxEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> BEAM_LENGTH =
            SynchedEntityData.defineId(BossVfxEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> LIFETIME =
            SynchedEntityData.defineId(BossVfxEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> CLIP_START_TICK =
            SynchedEntityData.defineId(BossVfxEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> FADE_IN =
            SynchedEntityData.defineId(BossVfxEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> FADE_OUT =
            SynchedEntityData.defineId(BossVfxEntity.class, EntityDataSerializers.INT);

    private int age;
    private int lifetime = 20;
    @Nullable private Supplier<Vec3> tracker;
    @Nullable private Vec3 lerpFrom;
    @Nullable private Vec3 lerpTo;
    private boolean easeInMove;
    @Nullable private String nextClip;
    private int switchClipAt = -1;

    public BossVfxEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public static BossVfxEntity spawn(ServerLevel level, String model, String clip, Vec3 pos,
                                      float yaw, float pitch, float startScale, float endScale,
                                      int lifetime, float speed) {
        BossVfxEntity e = new BossVfxEntity(BoneMobs.BOSS_VFX, level);
        e.setPos(pos.x, pos.y, pos.z);
        e.setOldPosAndRot();
        e.lifetime = Math.max(1, lifetime);
        e.entityData.set(MODEL, model);
        e.entityData.set(CLIP, clip);
        e.entityData.set(YAW, yaw);
        e.entityData.set(PITCH, pitch);
        e.entityData.set(START_SCALE, startScale);
        e.entityData.set(END_SCALE, endScale);
        e.entityData.set(SPEED, speed);
        e.entityData.set(LIFETIME, e.lifetime);
        e.entityData.set(CLIP_START_TICK, 0);
        int defIn = Math.min(5, Math.max(1, e.lifetime / 5));
        int defOut = Math.min(7, Math.max(1, e.lifetime / 4));
        e.entityData.set(FADE_IN, defIn);
        e.entityData.set(FADE_OUT, defOut);
        level.addFreshEntity(e);
        return e;
    }

    public static BossVfxEntity spawn(ServerLevel level, String model, String clip, Vec3 pos,
                                      float yaw, float scale, int lifetime) {
        return spawn(level, model, clip, pos, yaw, 0.0F, scale, scale, lifetime, 1.0F);
    }

    /** Spawns a dual-layer glowing 3D laser beam from {@code from} to {@code to}. */
    public static BossVfxEntity spawnBeam(ServerLevel level, String beamModel, Vec3 from, Vec3 to,
                                          float radius, int lifetime) {
        Vec3 d = to.subtract(from);
        double len = d.length();
        double horiz = Math.sqrt(d.x * d.x + d.z * d.z);
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, horiz));
        BossVfxEntity e = spawn(level, beamModel, "", from, yaw, pitch, radius, radius, lifetime, 1.0F);
        e.entityData.set(BEAM_LENGTH, (float) Math.max(0.2, len));
        e.entityData.set(FADE_IN, Math.min(2, Math.max(1, lifetime / 4)));
        e.entityData.set(FADE_OUT, Math.min(4, Math.max(1, lifetime / 3)));
        return e;
    }

    public BossVfxEntity fade(int inTicks, int outTicks) {
        entityData.set(FADE_IN, Math.max(0, inTicks));
        entityData.set(FADE_OUT, Math.max(0, outTicks));
        return this;
    }

    public BossVfxEntity track(Supplier<Vec3> positionSupplier) {
        this.tracker = positionSupplier;
        return this;
    }

    public BossVfxEntity moveLinear(Vec3 from, Vec3 to) {
        this.lerpFrom = from;
        this.lerpTo = to;
        this.easeInMove = false;
        return this;
    }

    /** Accelerating drop (quadratic ease-in) for heavy falling objects like the Soul Core. */
    public BossVfxEntity moveAccelerate(Vec3 from, Vec3 to) {
        this.lerpFrom = from;
        this.lerpTo = to;
        this.easeInMove = true;
        return this;
    }

    public BossVfxEntity switchClipAt(int tick, String clipName) {
        this.switchClipAt = tick;
        this.nextClip = clipName;
        return this;
    }

    public void setOrientation(float yaw, float pitch) {
        entityData.set(YAW, yaw);
        entityData.set(PITCH, pitch);
    }

    public String modelId() { return entityData.get(MODEL); }
    public String clipName() { return entityData.get(CLIP); }
    public float startScale() { return entityData.get(START_SCALE); }
    public float endScale() { return entityData.get(END_SCALE); }
    public float vfxYaw() { return entityData.get(YAW); }
    public float vfxPitch() { return entityData.get(PITCH); }
    public float animSpeed() { return entityData.get(SPEED); }
    public float beamLength() { return entityData.get(BEAM_LENGTH); }
    public int vfxLifetime() { return Math.max(1, entityData.get(LIFETIME)); }
    public int clipStartTick() { return entityData.get(CLIP_START_TICK); }
    public int fadeInTicks() { return entityData.get(FADE_IN); }
    public int fadeOutTicks() { return entityData.get(FADE_OUT); }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(MODEL, "");
        builder.define(CLIP, "");
        builder.define(START_SCALE, 1.0F);
        builder.define(END_SCALE, 1.0F);
        builder.define(YAW, 0.0F);
        builder.define(PITCH, 0.0F);
        builder.define(SPEED, 1.0F);
        builder.define(BEAM_LENGTH, 0.0F);
        builder.define(LIFETIME, 20);
        builder.define(CLIP_START_TICK, 0);
        builder.define(FADE_IN, 4);
        builder.define(FADE_OUT, 6);
    }

    @Override
    public void tick() {
        setOldPosAndRot();
        super.tick();
        if (level().isClientSide()) return;
        age++;
        if (age >= lifetime) {
            discard();
            return;
        }
        if (switchClipAt > 0 && age == switchClipAt && nextClip != null) {
            entityData.set(CLIP, nextClip);
            entityData.set(CLIP_START_TICK, tickCount);
        }
        if (tracker != null) {
            Vec3 p = tracker.get();
            if (p != null) {
                setDeltaMovement(p.subtract(position()));
                setPos(p.x, p.y, p.z);
            }
        } else if (lerpFrom != null && lerpTo != null) {
            double raw = Math.min(1.0, age / (double) lifetime);
            double t = easeInMove ? raw * raw : raw;
            Vec3 p = lerpFrom.lerp(lerpTo, t);
            setDeltaMovement(p.subtract(position()));
            setPos(p.x, p.y, p.z);
        }
    }

    @Override
    protected net.minecraft.world.phys.AABB makeBoundingBox(Vec3 position) {
        return new net.minecraft.world.phys.AABB(
                position.x - 16.0, position.y - 16.0, position.z - 16.0,
                position.x + 16.0, position.y + 16.0, position.z + 16.0);
    }

    @Override
    public boolean isPickable() { return false; }

    @Override
    public boolean isPushable() { return false; }

    @Override
    public PushReaction getPistonPushReaction() { return PushReaction.IMMOVEABLE; }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) { return false; }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {}

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {}

    @Override
    public boolean shouldBeSaved() { return false; }
}
