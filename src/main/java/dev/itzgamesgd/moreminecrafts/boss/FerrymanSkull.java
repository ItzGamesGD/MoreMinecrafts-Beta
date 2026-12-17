package dev.itzgamesgd.moreminecrafts.boss;

import dev.itzgamesgd.moreminecrafts.vfx.VfxCues;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Homing soul skull of the Soul-Lantern Ferryman (skill 1). Owner-approved: each skull has 7 health and can be shot
 * down. It waits on the magic circle behind the Ferryman until launched, then homes in on its target and bursts on
 * contact. Rendered as a placeholder cube (owner: test-only low-budget shapes are enough for now). Not saved.
 */
public final class FerrymanSkull extends Mob {
    public static final double MAX_HEALTH = 7.0;          // AUTHORITY (owner 2026-12-09)
    static final float CONTACT_DAMAGE = 4.0F;            // PROVISIONAL
    static final double SPEED = 0.55;                    // PROVISIONAL
    static final int LIFETIME = 160;                     // PROVISIONAL

    private LivingEntity target;
    private Vec3 hold;
    private boolean launched;
    private int flight;
    private SoulLanternFerryman owner;

    public FerrymanSkull(EntityType<? extends FerrymanSkull> type, Level level) {
        super(type, level);
        setNoAi(true);
        setNoGravity(true);
        noPhysics = true;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, MAX_HEALTH);
    }

    static FerrymanSkull spawn(ServerLevel level, SoulLanternFerryman owner, Vec3 at) {
        FerrymanSkull s = new FerrymanSkull(dev.itzgamesgd.moreminecrafts.mob.bone.BoneMobs.FERRYMAN_SKULL, level);
        s.owner = owner;
        s.hold = at;
        s.setPos(at.x, at.y, at.z);
        level.addFreshEntity(s);
        VfxCues.emit(level, VfxCues.Cue.FERRYMAN_SKULL_SPAWN, ParticleTypes.SOUL, at.x, at.y + 0.2, at.z, 6, 0.15, 0.15, 0.15, 0.02);
        return s;
    }

    void holdAt(Vec3 at) {
        hold = at;
    }

    void launch(LivingEntity target) {
        this.target = target;
        launched = true;
    }

    public boolean launched() {
        return launched;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level) || isDeadOrDying()) return;
        if (!launched) {
            if (hold != null) setPos(hold.x, hold.y, hold.z);
            setDeltaMovement(Vec3.ZERO);
            if (owner == null || !owner.isAlive()) discard();
            return;
        }
        if (++flight > LIFETIME || target == null || !target.isAlive()) {
            burst(level);
            return;
        }
        Vec3 want = target.getBoundingBox().getCenter().subtract(position().add(0, getBbHeight() * 0.5, 0)).normalize().scale(SPEED);
        Vec3 v = getDeltaMovement().lerp(want, 0.25);
        setDeltaMovement(v);
        setPos(getX() + v.x, getY() + v.y, getZ() + v.z);
        setYRot((float) Math.toDegrees(Math.atan2(-v.x, v.z)));
        if (flight % 2 == 0) VfxCues.emit(level, VfxCues.Cue.FERRYMAN_SKULL_TRAIL, ParticleTypes.SOUL_FIRE_FLAME, getX(), getY() + 0.25, getZ(), 1, 0.05, 0.05, 0.05, 0.0);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.25),
                e -> e != this && e != owner && e.isAlive() && !(e instanceof FerrymanSkull))) {
            if (e instanceof ServerPlayer p && (p.isCreative() || p.isSpectator())) continue;
            e.hurtServer(level, owner != null ? damageSources().mobAttack(owner) : damageSources().magic(), CONTACT_DAMAGE);
            burst(level);
            return;
        }
        if (horizontalCollision || verticalCollision) burst(level);
    }

    private void burst(ServerLevel level) {
        VfxCues.emit(level, VfxCues.Cue.FERRYMAN_SKULL_BURST, ParticleTypes.SOUL, getX(), getY() + 0.25, getZ(), 12, 0.2, 0.2, 0.2, 0.05);
        playSound(SoundEvents.SKELETON_HURT, 1.0F, 1.6F);
        discard();
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }
}
