package dev.itzgamesgd.moreminecrafts.boss;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * One of the two pieces of the Crying Obsidian Rift-Weaver's floating arm (owner 2026-12-09: the arm that hangs apart
 * from the body is split into an upper piece and a gauntlet, and those two pieces break off to attack; the slender arm
 * on the other side stays on the body). Hitting either piece lowers the shared damage gauge, also while it is in place. The arm has no health of its own: every hit is
 * forwarded to its owner's gauge. The owner moves the arm every tick; an arm without a live owner removes itself.
 * Not saved: the owner recreates its arms after a reload.
 */
public final class RiftWeaverArm extends Mob {
    /** The two pieces of the floating arm: the lower gauntlet and the upper-arm monolith. */
    public static final int GAUNTLET = 0, UPPER = 1;
    /** Blocks from the piece's lowest point (entity position) up to its top pivot, at the boss scale. */
    public static final float[] HANG = {3.24F, 1.4F};

    private static final EntityDataAccessor<Integer> OWNER =
            SynchedEntityData.defineId(RiftWeaverArm.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> SIDE =
            SynchedEntityData.defineId(RiftWeaverArm.class, EntityDataSerializers.INT);

    private CryingObsidianRiftWeaver owner;
    private int orphanTicks;

    public RiftWeaverArm(EntityType<? extends RiftWeaverArm> type, Level level) {
        super(type, level);
        setNoAi(true);
        setNoGravity(true);
        noPhysics = true;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 1000.0).add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    static RiftWeaverArm create(ServerLevel level, CryingObsidianRiftWeaver owner, int side) {
        RiftWeaverArm arm = new RiftWeaverArm(dev.itzgamesgd.moreminecrafts.mob.bone.BoneMobs.RIFT_WEAVER_ARM, level);
        arm.owner = owner;
        arm.entityData.set(OWNER, owner.getId());
        arm.entityData.set(SIDE, side);
        arm.setPos(owner.getX(), owner.getY(), owner.getZ());
        level.addFreshEntity(arm);
        return arm;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(OWNER, -1);
        builder.define(SIDE, GAUNTLET);
    }

    public int side() {
        return entityData.get(SIDE);
    }

    /** Client: the owning boss, if loaded. */
    public Entity ownerEntity() {
        return level().getEntity(entityData.get(OWNER));
    }

    /** Server: move to {@code at} (the arm's lowest point) facing {@code yaw}. */
    void place(Vec3 at, float yaw) {
        setPos(at.x, at.y, at.z);
        setDeltaMovement(Vec3.ZERO);
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) return;
        if (owner == null || !owner.isAlive() || owner.isRemoved()) {
            if (++orphanTicks > 20) discard();
        } else {
            orphanTicks = 0;
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (owner == null || !owner.isAlive() || isInvulnerableTo(level, source)) return false;
        Entity attacker = source.getEntity();
        if (attacker == owner || attacker instanceof RiftWeaverArm) return false;
        if (attacker == null && source.getDirectEntity() == null) return false; // environment (fall, suffocation, fire)
        owner.onArmHit(level, this, amount);
        level.broadcastDamageEvent(this, source);
        return true;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity entity) {}

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }
}
