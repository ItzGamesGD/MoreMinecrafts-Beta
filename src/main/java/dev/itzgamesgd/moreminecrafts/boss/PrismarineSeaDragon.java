package dev.itzgamesgd.moreminecrafts.boss;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Hydrothermal Prismarine Sea Dragon (Phase 4 deep-sea boss, replaces Deep Sea Poseidon per owner 2026-12-09; the
 * Poseidon stays registered but locked). This pass is the skeleton only: the owner deferred every skill, the summon
 * method and the natural spawn, and asked to check whether the model can move like a dragon. So the boss swims along a
 * winding (sinusoidal) path, circles a nearby player without attacking, and the client bends its 44-link spine chain
 * into a travelling wave (see the renderer). Boss stats are deferred: PROVISIONAL values are test values.
 */
public final class PrismarineSeaDragon extends BoneBoss {
    public static final List<String> SKILLS = List.of();

    public static final class Tuning {
        private Tuning() {}
        // --- PROVISIONAL (stats and skills deferred by the owner; test values only)
        public static final double MAX_HEALTH = 140.0;
        public static final double SWIM_SPEED = 0.2;
        public static final double WEAVE = 0.55;          // sideways share of the winding path
        public static final double ORBIT_RADIUS = 8.0;
        public static final double WANDER_RADIUS = 12.0;
    }

    private Vec3 wanderGoal;
    private int wanderTicks;

    public PrismarineSeaDragon(EntityType<? extends PrismarineSeaDragon> type, Level level) {
        super(type, level, BossEvent.BossBarColor.BLUE);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, Tuning.MAX_HEALTH)
                .add(Attributes.ATTACK_DAMAGE, 0.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.9)
                .add(Attributes.MOVEMENT_SPEED, 0.2)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    @Override
    public List<String> skillNames() {
        return SKILLS;
    }

    @Override
    protected void registerGoals() {
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    @Override
    protected int skillLength(int id) {
        return 1;
    }

    @Override
    protected void skillTick(ServerLevel level, int id, int tick) {}

    public boolean submerged() {
        return level().getFluidState(BlockPos.containing(getX(), getY() + getBbHeight() * 0.5, getZ())).is(FluidTags.WATER);
    }

    private boolean water(Vec3 p) {
        return level().getFluidState(BlockPos.containing(p)).is(FluidTags.WATER);
    }

    @Override
    public void aiStep() {
        if (!level().isClientSide()) setNoGravity(submerged() && !isDeadOrDying());
        super.aiStep();
    }

    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    protected void holdStill(ServerLevel level) {
        getNavigation().stop();
        setDeltaMovement(getDeltaMovement().scale(0.8));
        faceMotion();
    }

    @Override
    protected void think(ServerLevel level) {
        if (!submerged()) {
            setDeltaMovement(getDeltaMovement().multiply(0.8, 1.0, 0.8));
            return;
        }
        LivingEntity target = getTarget();
        Vec3 goal;
        if (target != null && target.isAlive() && distanceTo(target) < 40) {
            // Circle the player at a distance (no attack: skills are deferred).
            double a = tickCount * 0.02;
            goal = target.position().add(Math.cos(a) * Tuning.ORBIT_RADIUS, 1.5, Math.sin(a) * Tuning.ORBIT_RADIUS);
        } else {
            if (wanderGoal == null || --wanderTicks <= 0 || position().distanceTo(wanderGoal) < 2.0) {
                wanderGoal = null;
                for (int i = 0; i < 10 && wanderGoal == null; i++) {
                    Vec3 p = position().add((random.nextDouble() - 0.5) * 2 * Tuning.WANDER_RADIUS,
                            (random.nextDouble() - 0.5) * 6, (random.nextDouble() - 0.5) * 2 * Tuning.WANDER_RADIUS);
                    if (water(p) && water(p.add(0, getBbHeight(), 0))) wanderGoal = p;
                }
                wanderTicks = 160;
            }
            goal = wanderGoal != null ? wanderGoal : position();
        }
        Vec3 d = goal.subtract(position());
        if (d.lengthSqr() < 0.25) {
            setDeltaMovement(getDeltaMovement().scale(0.9));
        } else {
            Vec3 dir = d.normalize();
            Vec3 side = new Vec3(-dir.z, 0, dir.x);
            if (side.lengthSqr() > 1.0E-4) side = side.normalize();
            double weave = Math.sin(tickCount * 0.12) * Tuning.WEAVE; // winding path
            Vec3 want = dir.add(side.scale(weave)).normalize().scale(Tuning.SWIM_SPEED);
            Vec3 ahead = position().add(want.scale(10)).add(0, getBbHeight() * 0.5, 0);
            if (!water(ahead)) want = want.multiply(0.3, want.y > 0 ? -0.5 : 1.0, 0.3); // stay under the surface
            setDeltaMovement(getDeltaMovement().lerp(want, 0.08));
        }
        faceMotion();
    }

    private void faceMotion() {
        Vec3 v = getDeltaMovement();
        if (v.horizontalDistanceSqr() > 1.0E-4) {
            float yaw = (float) Math.toDegrees(Math.atan2(-v.x, v.z));
            float turned = net.minecraft.util.Mth.approachDegrees(getYRot(), yaw, 4.0F);
            setYRot(turned);
            yBodyRot = turned;
            yHeadRot = turned;
            facing = new Vec3(-Math.sin(Math.toRadians(turned)), 0, Math.cos(Math.toRadians(turned)));
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.ELDER_GUARDIAN_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.ELDER_GUARDIAN_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ELDER_GUARDIAN_DEATH;
    }
}
