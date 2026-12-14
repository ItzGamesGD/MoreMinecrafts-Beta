package dev.itzgamesgd.moreminecrafts.boss;

import dev.itzgamesgd.moreminecrafts.vfx.VfxCues;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Splitting current orb of the sea dragon (skill 3, owner 2026-12-14: slow homing, then bursts into water spikes in
 * every direction; it can be struck away with a sword). It takes no damage: a melee hit knocks it away along the
 * attacker's look, it stops homing and bursts where it ends up. Placeholder cube render. Not saved.
 */
public final class SeaDragonOrb extends Mob {
    private enum Phase { HOMING, DEFLECTED, BURSTING }

    private PrismarineSeaDragon owner;
    private LivingEntity target;
    private Phase phase = Phase.HOMING;
    private int phaseTick;
    private Vec3 burstAt;
    private final Set<UUID> spikeHits = new HashSet<>();

    public SeaDragonOrb(EntityType<? extends SeaDragonOrb> type, Level level) {
        super(type, level);
        setNoAi(true);
        setNoGravity(true);
        noPhysics = true;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20.0);
    }

    static SeaDragonOrb spawn(ServerLevel level, PrismarineSeaDragon owner, LivingEntity target, Vec3 at) {
        SeaDragonOrb o = new SeaDragonOrb(dev.itzgamesgd.moreminecrafts.mob.bone.BoneMobs.SEA_DRAGON_ORB, level);
        o.owner = owner;
        o.target = target;
        o.setPos(at.x, at.y - 0.3, at.z);
        level.addFreshEntity(o);
        return o;
    }

    public boolean deflected() {
        return phase == Phase.DEFLECTED;
    }

    public boolean bursting() {
        return phase == Phase.BURSTING;
    }

    private Vec3 centre() {
        return position().add(0, getBbHeight() * 0.5, 0);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level) || isDeadOrDying()) return;
        if (owner == null || !owner.isAlive()) {
            discard();
            return;
        }
        phaseTick++;
        switch (phase) {
            case HOMING -> {
                if (phaseTick > PrismarineSeaDragon.Tuning.ORB_HOMING_TICKS || target == null || !target.isAlive()) {
                    startBurst();
                    return;
                }
                Vec3 want = target.getBoundingBox().getCenter().subtract(centre());
                if (want.length() < PrismarineSeaDragon.Tuning.ORB_RADIUS + target.getBbWidth() * 0.5) {
                    startBurst();
                    return;
                }
                fly(getDeltaMovement().lerp(want.normalize().scale(PrismarineSeaDragon.Tuning.ORB_SPEED), 0.2));
                if (phaseTick % 2 == 0) VfxCues.play(level, VfxCues.Cue.DRAGON_ORB_TRAIL, centre(), PrismarineSeaDragon.Tuning.ORB_RADIUS, 1.0);
            }
            case DEFLECTED -> {
                fly(getDeltaMovement().scale(0.92));
                if (phaseTick % 2 == 0) VfxCues.play(level, VfxCues.Cue.DRAGON_ORB_TRAIL, centre(), PrismarineSeaDragon.Tuning.ORB_RADIUS, 1.0);
                if (phaseTick >= PrismarineSeaDragon.Tuning.ORB_DEFLECT_TICKS) startBurst();
            }
            case BURSTING -> burstTick(level);
        }
    }

    private void fly(Vec3 v) {
        setDeltaMovement(v);
        Vec3 next = position().add(v);
        if (!level().getBlockState(net.minecraft.core.BlockPos.containing(next.add(0, getBbHeight() * 0.5, 0)))
                .getCollisionShape(level(), net.minecraft.core.BlockPos.containing(next.add(0, getBbHeight() * 0.5, 0))).isEmpty()) {
            startBurst();
            return;
        }
        setPos(next.x, next.y, next.z);
    }

    private void startBurst() {
        phase = Phase.BURSTING;
        phaseTick = 0;
        burstAt = centre();
        setDeltaMovement(Vec3.ZERO);
        setInvisible(true);
        playSound(SoundEvents.PUFFER_FISH_STING, 1.5F, 0.6F);
    }

    /** The spikes grow out over a few ticks along {@link PrismarineSeaDragon#SPIKE_DIRECTIONS}; each target is hit once. */
    private void burstTick(ServerLevel level) {
        int grow = PrismarineSeaDragon.Tuning.SPIKE_GROW_TICKS;
        double length = PrismarineSeaDragon.Tuning.SPIKE_LENGTH * Math.min(1.0, (double) phaseTick / grow);
        for (Vec3 dir : PrismarineSeaDragon.SPIKE_DIRECTIONS) {
            Vec3 tip = burstAt.add(dir.scale(length));
            VfxCues.playLine(level, VfxCues.Cue.DRAGON_ORB_SPIKE, burstAt, tip, PrismarineSeaDragon.Tuning.SPIKE_RADIUS, (double) phaseTick / grow);
            for (LivingEntity e : owner.along(level, burstAt, tip, PrismarineSeaDragon.Tuning.SPIKE_RADIUS)) {
                if (e instanceof SeaDragonOrb || !spikeHits.add(e.getUUID())) continue;
                e.hurtServer(level, damageSources().mobAttack(owner), PrismarineSeaDragon.Tuning.SPIKE_DAMAGE);
            }
        }
        if (phaseTick >= grow + 2) discard();
    }

    /** No damage; a direct melee hit knocks the orb away along the attacker's look and stops its homing. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        Entity attacker = source.getEntity();
        if (phase == Phase.HOMING && attacker instanceof LivingEntity living && source.getDirectEntity() == attacker) {
            phase = Phase.DEFLECTED;
            phaseTick = 0;
            Vec3 look = living.getLookAngle();
            setDeltaMovement(look.scale(PrismarineSeaDragon.Tuning.ORB_DEFLECT_SPEED));
            VfxCues.play(level, VfxCues.Cue.DRAGON_ORB_DEFLECT, centre(), PrismarineSeaDragon.Tuning.ORB_RADIUS, 1.0);
            playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.2F, 1.4F);
        }
        return false;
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
    public boolean canBreatheUnderwater() {
        return true;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }
}
