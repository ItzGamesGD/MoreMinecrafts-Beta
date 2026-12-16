package dev.itzgamesgd.moreminecrafts.boss;

import dev.itzgamesgd.moreminecrafts.registry.ModParticles;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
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
 * Poseidon stays registered but locked). Skeleton pass only: skills, the summon method and the natural spawn are deferred.
 * <p>Movement (owner 2026-12-09, option A): the head steers toward its goal with a limited turn rate along a gently
 * winding path, and the client lays the body along the path the head has swum (see the renderer), so the dragon
 * stretches out and wriggles while it travels and curls back into the model's S-coil, floating, when it stops. A goal
 * can be set directly ({@link #swimTo}, {@code /mmmob swimto}) to check forward, sideways and diagonal starts.
 * Boss stats are deferred: PROVISIONAL values are test values.
 */
public final class PrismarineSeaDragon extends BoneBoss {
    public static final List<String> SKILLS = List.of();

    public static final class Tuning {
        private Tuning() {}
        // --- PROVISIONAL (stats and skills deferred by the owner; test values only)
        public static final double MAX_HEALTH = INHERITED_HEALTH; // inherited from Deep Sea Poseidon (owner 2026-12-09)
        public static final double SWIM_SPEED = 0.2;      // blocks per tick
        public static final double TURN_RATE = Math.toRadians(5.0); // max heading change per tick
        public static final double WEAVE = 0.35;          // sideways share of the winding path
        public static final double WEAVE_FREQUENCY = 0.18; // radians per tick
        public static final double ARRIVE_DISTANCE = 1.5;
        public static final double ORBIT_RADIUS = 8.0;
        public static final double WANDER_RADIUS = 12.0;
    }

    private Vec3 heading;
    private Vec3 swimGoal;
    private Vec3 wanderGoal;
    private int wanderTicks;
    private boolean emerged;

    public PrismarineSeaDragon(EntityType<? extends PrismarineSeaDragon> type, Level level) {
        super(type, level, BossEvent.BossBarColor.BLUE);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, Tuning.MAX_HEALTH)
                .add(Attributes.ATTACK_DAMAGE, 0.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, INHERITED_KNOCKBACK_RESISTANCE)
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

    /** Debug/capture: swim to {@code goal} (also while scripted), then stop and curl up. */
    public void swimTo(Vec3 goal) {
        swimGoal = goal;
        heading = bodyHeading(); // start from where the body faces now (e.g. after a /tp with a rotation)
        if (level() instanceof ServerLevel level && submerged()) {
            BossVfxEntity.spawn(level, "sea_dragon_sonar_ring", "pulse", position().add(0, 1.8, 0),
                    getYRot(), 90.0F, 1.1F, 1.9F, 26, 1.0F).fade(5, 8);
        }
    }

    private Vec3 bodyHeading() {
        double yaw = Math.toRadians(getYRot());
        return new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
    }

    public Vec3 swimGoal() {
        return swimGoal;
    }

    public boolean submerged() {
        return level().getFluidState(BlockPos.containing(getX(), getY() + getBbHeight() * 0.5, getZ())).is(FluidTags.WATER);
    }

    private boolean water(Vec3 p) {
        return level().getFluidState(BlockPos.containing(p)).is(FluidTags.WATER);
    }

    @Override
    public void aiStep() {
        if (level() instanceof ServerLevel level) {
            boolean sub = submerged();
            setNoGravity(sub && !isDeadOrDying());
            if (sub && !isDeadOrDying()) {
                if (!emerged && tickCount >= 16) {
                    emerged = true;
                    Vec3 floor = new Vec3(getX(), Math.max(level.getMinY() + 1, getY() - 2.5), getZ());
                    BossVfxEntity.spawn(level, "sea_dragon_whirlpool_disc", "swirl", floor, 0.0F, 1.25F, 120).fade(12, 16);
                    for (int i = 0; i < 3; i++) {
                        double a = i * Math.PI * 2.0 / 3.0;
                        BossVfxEntity.spawn(level, "sea_dragon_hydrothermal_vent", "erupt",
                                floor.add(Math.cos(a) * 4.5, 0.0, Math.sin(a) * 4.5), (float) Math.toDegrees(a), 1.0F, 120)
                                .fade(12, 16);
                    }
                    BossVfxEntity.spawn(level, "sea_dragon_sonar_ring", "pulse", position().add(0, 1.8, 0),
                            getYRot(), 0.0F, 1.3F, 2.0F, 32, 1.0F).fade(6, 10);
                }
                double speedSq = getDeltaMovement().lengthSqr();
                if (speedSq > 0.002 && tickCount % 2 == 0) {
                    level.sendParticles(ModParticles.HYDRO_BUBBLE, getX(), getY() + 1.5, getZ(), 5, 1.2, 0.8, 1.2, 0.04);
                    level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, getX(), getY() + 1.2, getZ(), 3, 1.0, 0.6, 1.0, 0.02);
                } else if (tickCount % 8 == 0) {
                    level.sendParticles(ModParticles.HYDRO_BUBBLE, getX(), getY() + 1.2, getZ(), 2, 1.5, 0.8, 1.5, 0.02);
                }
            }
        }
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

    /** While scripted: follow a commanded goal, otherwise drift to a stop. */
    @Override
    protected void holdStill(ServerLevel level) {
        getNavigation().stop();
        if (swimGoal != null && submerged()) steer(swimGoal, true);
        else setDeltaMovement(getDeltaMovement().scale(0.85));
    }

    @Override
    protected void think(ServerLevel level) {
        if (!submerged()) {
            setDeltaMovement(getDeltaMovement().multiply(0.8, 1.0, 0.8));
            return;
        }
        if (swimGoal != null) {
            steer(swimGoal, true);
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
        steer(goal, false);
    }

    /**
     * Turns the heading toward {@code goal} by at most {@link Tuning#TURN_RATE} per tick (so a sideways or backward
     * goal makes the head sweep round in an arc), adds a gentle side-to-side weave and swims along it.
     */
    private void steer(Vec3 goal, boolean commanded) {
        Vec3 d = goal.subtract(position());
        if (d.length() < Tuning.ARRIVE_DISTANCE) {
            setDeltaMovement(getDeltaMovement().scale(0.85));
            if (commanded) swimGoal = null;
            return;
        }
        if (heading == null) heading = bodyHeading();
        Vec3 want = d.normalize();
        Vec3 side = new Vec3(-want.z, 0, want.x);
        if (side.lengthSqr() > 1.0E-4) want = want.add(side.normalize().scale(Math.sin(tickCount * Tuning.WEAVE_FREQUENCY) * Tuning.WEAVE)).normalize();
        heading = turnToward(heading, want, Tuning.TURN_RATE);
        Vec3 v = heading.scale(Tuning.SWIM_SPEED);
        Vec3 ahead = position().add(v.scale(8)).add(0, getBbHeight() * 0.5, 0);
        if (!water(ahead)) v = v.multiply(0.4, v.y > 0 ? -0.5 : 1.0, 0.4); // stay under the surface
        setDeltaMovement(getDeltaMovement().lerp(v, 0.25));
        float yaw = (float) Math.toDegrees(Math.atan2(-heading.x, heading.z));
        setYRot(yaw);
        yBodyRot = yaw;
        yHeadRot = yaw;
        facing = new Vec3(-Math.sin(Math.toRadians(yaw)), 0, Math.cos(Math.toRadians(yaw)));
    }

    /** Rotates unit vector {@code from} toward unit vector {@code to} by at most {@code maxAngle} radians. */
    static Vec3 turnToward(Vec3 from, Vec3 to, double maxAngle) {
        double cos = Math.max(-1.0, Math.min(1.0, from.dot(to)));
        double angle = Math.acos(cos);
        if (angle <= maxAngle) return to;
        Vec3 axis = from.cross(to);
        if (axis.lengthSqr() < 1.0E-8) axis = new Vec3(0, 1, 0); // opposite: turn in the horizontal plane
        axis = axis.normalize();
        // Rodrigues' rotation of `from` about `axis` by maxAngle.
        double c = Math.cos(maxAngle), s = Math.sin(maxAngle);
        return from.scale(c).add(axis.cross(from).scale(s)).add(axis.scale(axis.dot(from) * (1 - c))).normalize();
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
