package dev.itzgamesgd.moreminecrafts.boss;

import dev.itzgamesgd.moreminecrafts.vfx.VfxCues;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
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
 * Poseidon stays registered but locked). Owner 2026-12-14: five skills (vent bubble pillars, high-pressure breath,
 * splitting current orb, predator lunge bite, abyssal pressure roar), summoned with {@code poseidon_summon_conch}; the
 * natural spawn is discarded. Skills are used only while the dragon is under water.
 * <p>Movement (owner 2026-12-09, option A): the head steers toward its goal with a limited turn rate along a gently
 * winding path, and the client lays the body along the path the head has swum (see the renderer), so the dragon
 * stretches out and wriggles while it travels and curls back into the model's S-coil, floating, when it stops. A goal
 * can be set directly ({@link #swimTo}, {@code /mmmob swimto}) to check forward, sideways and diagonal starts.
 * Boss stats are deferred: PROVISIONAL values are test values.
 */
public final class PrismarineSeaDragon extends BoneBoss {
    public static final List<String> SKILLS = List.of("skill_vent_bubble_pillar", "skill_pressure_breath",
            "skill_splitting_current_orb", "skill_predator_lunge_bite", "skill_abyssal_pressure_roar");
    static final int PILLAR = 1, BREATH = 2, ORB = 3, LUNGE = 4, ROAR = 5;

    /** Burst directions of the current orb: the 6 axes and the 8 diagonals. */
    public static final List<Vec3> SPIKE_DIRECTIONS;
    static {
        List<Vec3> dirs = new ArrayList<>();
        for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) for (int z = -1; z <= 1; z++) {
            int n = Math.abs(x) + Math.abs(y) + Math.abs(z);
            if (n == 1 || n == 3) dirs.add(new Vec3(x, y, z).normalize());
        }
        SPIKE_DIRECTIONS = List.copyOf(dirs);
    }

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
        // --- Skills (owner 2026-12-14). Damage is inherited from Deep Sea Poseidon where it has a counterpart
        // (heavy single hit 11, ranged single hit 8); everything else is a PROVISIONAL test value.
        public static final int COOLDOWN_MIN = 70;
        public static final int COOLDOWN_SPREAD = 50;
        public static final double SKILL_RANGE = 24.0;
        // 1 vent bubble pillars: bubbles on the seabed under the target, then vertical water columns.
        public static final int PILLAR_COUNT = 3;
        public static final double PILLAR_SPREAD = 4.0;
        public static final double PILLAR_RADIUS = 1.6;
        public static final double PILLAR_HEIGHT = 10.0;
        public static final int PILLAR_TELEGRAPH = 24;
        public static final int PILLAR_ACTIVE = 10;
        public static final float PILLAR_DAMAGE = INHERITED_RANGED_SKILL;
        public static final double PILLAR_LIFT = 1.0;
        // 2 high-pressure breath: aim (slowly follows the target), then a straight jet.
        public static final int BREATH_AIM = 20;
        public static final double BREATH_AIM_TURN = Math.toRadians(4.0);
        public static final int BREATH_FIRE = 24;
        public static final double BREATH_RANGE = 18.0;
        public static final double BREATH_RADIUS = 1.0;
        public static final int BREATH_HIT_INTERVAL = 6;
        public static final float BREATH_DAMAGE = 3.0F;
        public static final double BREATH_PUSH = 0.5;
        // 3 splitting current orb (see SeaDragonOrb).
        public static final int ORB_FORM = 16;
        public static final double ORB_RADIUS = 0.6;
        public static final double ORB_SPEED = 0.14;
        public static final int ORB_HOMING_TICKS = 70;
        public static final double ORB_DEFLECT_SPEED = 0.7;
        public static final int ORB_DEFLECT_TICKS = 12;
        public static final double SPIKE_LENGTH = 6.0;
        public static final double SPIKE_RADIUS = 0.5;
        public static final int SPIKE_GROW_TICKS = 4;
        public static final float SPIKE_DAMAGE = 5.0F;
        // 4 predator lunge bite: aim line, then a straight high-speed rush that bites what the head reaches.
        public static final double LUNGE_MIN_DISTANCE = 6.0;
        public static final double LUNGE_RANGE = 20.0;
        public static final int LUNGE_AIM = 18;
        public static final int LUNGE_DASH = 18;
        public static final double LUNGE_SPEED = 1.0;
        public static final double BITE_RADIUS = 1.6;
        public static final float BITE_DAMAGE = INHERITED_HEAVY_SKILL;
        public static final int LUNGE_RECOVER = 8;
        // 5 abyssal pressure roar: answers a target that stays close, pushing it back out.
        public static final double ROAR_TRIGGER_DISTANCE = 5.0;
        public static final int ROAR_TRIGGER_TICKS = 40;
        public static final int ROAR_WINDUP = 14;
        public static final double ROAR_RADIUS = 7.0;
        public static final float ROAR_DAMAGE = 6.0F;
        public static final double ROAR_PUSH = 2.0;
        public static final double ROAR_LIFT = 0.4;
        public static final int ROAR_COOLDOWN = 160;
    }

    private Vec3 heading;
    private Vec3 swimGoal;
    private Vec3 wanderGoal;
    private int wanderTicks;
    private final int[] cooldown = new int[SKILLS.size() + 1];
    private int closeTicks;
    private Vec3 aim = new Vec3(0, 0, 1);
    private final List<Vec3> pillars = new ArrayList<>();
    private final Set<UUID> hitOnce = new HashSet<>();
    /** Server-side body hitboxes (owner 2026-12-15: per-segment hitboxes, equal damage on every segment). */
    private final SeaDragonBody body = new SeaDragonBody(this);
    private SeaDragonOrb orb;

    public PrismarineSeaDragon(EntityType<? extends PrismarineSeaDragon> type, Level level) {
        super(type, level, BossEvent.BossBarColor.BLUE);
        this.xpReward = BossExperience.SEA_DRAGON;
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
        return switch (id) {
            case PILLAR -> Tuning.PILLAR_TELEGRAPH + Tuning.PILLAR_ACTIVE + 6;
            case BREATH -> Tuning.BREATH_AIM + Tuning.BREATH_FIRE + 4;
            case ORB -> Tuning.ORB_FORM + 8;
            case LUNGE -> Tuning.LUNGE_AIM + Tuning.LUNGE_DASH + Tuning.LUNGE_RECOVER;
            case ROAR -> Tuning.ROAR_WINDUP + 10;
            default -> 1;
        };
    }

    @Override
    protected boolean tracksTarget(int id, int tick) {
        return switch (id) {
            case BREATH -> tick < Tuning.BREATH_AIM;
            case LUNGE -> tick < Tuning.LUNGE_AIM;
            case ROAR -> false;
            default -> true;
        };
    }

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel level) {
            if (isAlive()) body.tick(level);
            else body.removeAll();
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        body.removeAll();
        super.remove(reason);
    }

    /** The body hitboxes, head to tail (server side). */
    public List<SeaDragonSegment> bodySegments() {
        return List.copyOf(body.segments());
    }

    /** How far the body is stretched along the swum path (0 coiled, 1 fully stretched); mirrors the renderer. */
    public float bodyStretch() {
        return body.swim();
    }

    /** Head centre (the entity position is the head; the body trails behind it on the client). */
    public Vec3 head() {
        return position().add(0, getBbHeight() * 0.5, 0);
    }

    public Vec3 mouth() {
        return head().add(aim.scale(1.2));
    }

    public Vec3 aim() {
        return aim;
    }

    private Vec3 toward(Vec3 p) {
        Vec3 d = p.subtract(head());
        return d.lengthSqr() < 1.0E-4 ? facing : d.normalize();
    }

    @Override
    protected void begin(int id, Vec3 toward) {
        super.begin(id, toward);
        hitOnce.clear();
        aim = toward(toward);
        if (id == PILLAR && level() instanceof ServerLevel level) {
            pillars.clear();
            double a0 = random.nextDouble() * Math.PI * 2;
            for (int i = 0; i < Tuning.PILLAR_COUNT; i++) {
                Vec3 p = i == 0 ? toward : toward.add(Math.cos(a0 + i * Math.PI) * Tuning.PILLAR_SPREAD, 0,
                        Math.sin(a0 + i * Math.PI) * Tuning.PILLAR_SPREAD);
                pillars.add(seabed(level, p));
            }
        }
    }

    @Override
    protected void onSkillEnd(int id) {
        cooldown[id] = id == ROAR ? Tuning.ROAR_COOLDOWN : Tuning.COOLDOWN_MIN + random.nextInt(Tuning.COOLDOWN_SPREAD + 1);
        if (id == ROAR) closeTicks = 0;
        if (id == LUNGE) heading = new Vec3(aim.x, 0, aim.z).lengthSqr() > 1.0E-4 ? new Vec3(aim.x, 0, aim.z).normalize() : heading;
    }

    /** The first solid block top below {@code p} (at most 24 blocks down), or {@code p} itself. */
    private static Vec3 seabed(ServerLevel level, Vec3 p) {
        BlockPos.MutableBlockPos b = BlockPos.containing(p).mutable();
        for (int i = 0; i < 24; i++, b.move(0, -1, 0)) {
            if (!level.getBlockState(b).getCollisionShape(level, b).isEmpty()) return new Vec3(p.x, b.getY() + 1.0, p.z);
        }
        return p;
    }

    @Override
    protected void skillTick(ServerLevel level, int id, int tick) {
        if (!(id == LUNGE && tick >= Tuning.LUNGE_AIM && tick < Tuning.LUNGE_AIM + Tuning.LUNGE_DASH)) {
            setDeltaMovement(getDeltaMovement().scale(0.6)); // hold position: the body curls into its S-coil
        }
        switch (id) {
            case PILLAR -> pillarTick(level, tick);
            case BREATH -> breathTick(level, tick);
            case ORB -> orbTick(level, tick);
            case LUNGE -> lungeTick(level, tick);
            case ROAR -> roarTick(level, tick);
            default -> { }
        }
    }

    // ------------------------------------------------------------------ skills

    private void pillarTick(ServerLevel level, int tick) {
        if (tick == 0) playSound(SoundEvents.EVOKER_PREPARE_ATTACK, 2.0F, 0.6F);
        if (tick < Tuning.PILLAR_TELEGRAPH) {
            if (tick % 2 == 0) for (Vec3 p : pillars)
                VfxCues.play(level, VfxCues.Cue.DRAGON_PILLAR_TELEGRAPH, p, Tuning.PILLAR_RADIUS, (tick + 1.0) / Tuning.PILLAR_TELEGRAPH);
            return;
        }
        int t = tick - Tuning.PILLAR_TELEGRAPH;
        if (t >= Tuning.PILLAR_ACTIVE) return;
        if (t == 0) playSound(SoundEvents.BREEZE_SHOOT, 2.5F, 0.5F);
        for (Vec3 base : pillars) {
            Vec3 top = base.add(0, Tuning.PILLAR_HEIGHT, 0);
            if (t % 2 == 0) VfxCues.playLine(level, VfxCues.Cue.DRAGON_PILLAR, base, top, Tuning.PILLAR_RADIUS, (t + 1.0) / Tuning.PILLAR_ACTIVE);
            for (LivingEntity e : along(level, base, top, Tuning.PILLAR_RADIUS)) {
                if (e instanceof SeaDragonOrb || !hitOnce.add(e.getUUID())) continue;
                if (e.hurtServer(level, damageSources().mobAttack(this), Tuning.PILLAR_DAMAGE)) {
                    e.setDeltaMovement(e.getDeltaMovement().x, Tuning.PILLAR_LIFT, e.getDeltaMovement().z);
                    e.needsSync = true;
                }
            }
        }
    }

    private void breathTick(ServerLevel level, int tick) {
        LivingEntity target = getTarget();
        if (tick < Tuning.BREATH_AIM) {
            if (target != null && target.isAlive()) aim = turnToward(aim, toward(target.getBoundingBox().getCenter()), Tuning.BREATH_AIM_TURN);
            if (tick == 0) playSound(SoundEvents.WARDEN_SONIC_CHARGE, 1.5F, 1.4F);
            if (tick % 2 == 0) VfxCues.playLine(level, VfxCues.Cue.DRAGON_BREATH_AIM, mouth(),
                    beamEnd(level, mouth(), aim, Tuning.BREATH_RANGE), 0.15, (tick + 1.0) / Tuning.BREATH_AIM);
            return;
        }
        int t = tick - Tuning.BREATH_AIM;
        if (t >= Tuning.BREATH_FIRE) return;
        if (t == 0) playSound(SoundEvents.BREEZE_SHOOT, 2.5F, 0.7F);
        Vec3 from = mouth(), to = beamEnd(level, from, aim, Tuning.BREATH_RANGE);
        VfxCues.playLine(level, VfxCues.Cue.DRAGON_BREATH, from, to, Tuning.BREATH_RADIUS, (t + 1.0) / Tuning.BREATH_FIRE);
        if (t % Tuning.BREATH_HIT_INTERVAL != 0) return;
        for (LivingEntity e : along(level, from, to, Tuning.BREATH_RADIUS)) {
            if (e instanceof SeaDragonOrb) continue;
            if (e.hurtServer(level, damageSources().mobAttack(this), Tuning.BREATH_DAMAGE)) {
                e.setDeltaMovement(e.getDeltaMovement().add(aim.scale(Tuning.BREATH_PUSH)));
                e.needsSync = true;
            }
        }
    }

    private void orbTick(ServerLevel level, int tick) {
        if (tick == 0) playSound(SoundEvents.CONDUIT_ACTIVATE, 1.5F, 1.2F);
        if (tick < Tuning.ORB_FORM) {
            if (tick % 2 == 0) VfxCues.play(level, VfxCues.Cue.DRAGON_ORB_FORM, mouth(), Tuning.ORB_RADIUS, (tick + 1.0) / Tuning.ORB_FORM);
            return;
        }
        if (tick == Tuning.ORB_FORM) {
            LivingEntity target = getTarget();
            if (target != null && target.isAlive()) orb = SeaDragonOrb.spawn(level, this, target, mouth());
        }
    }

    private void lungeTick(ServerLevel level, int tick) {
        LivingEntity target = getTarget();
        if (tick < Tuning.LUNGE_AIM) {
            if (target != null && target.isAlive()) aim = toward(target.getBoundingBox().getCenter());
            if (tick == 0) playSound(SoundEvents.ELDER_GUARDIAN_AMBIENT, 2.0F, 0.6F);
            if (tick % 2 == 0) VfxCues.playLine(level, VfxCues.Cue.DRAGON_LUNGE_AIM, head(),
                    beamEnd(level, head(), aim, Tuning.LUNGE_RANGE), Tuning.BITE_RADIUS, (tick + 1.0) / Tuning.LUNGE_AIM);
            return;
        }
        int t = tick - Tuning.LUNGE_AIM;
        if (t >= Tuning.LUNGE_DASH) return;
        if (t == 0) playSound(SoundEvents.ELDER_GUARDIAN_HURT, 2.0F, 0.5F);
        Vec3 next = head().add(aim.scale(Tuning.LUNGE_SPEED * 2));
        BlockPos ahead = BlockPos.containing(next);
        if (!level.getBlockState(ahead).getCollisionShape(level, ahead).isEmpty() || horizontalCollision) {
            skillTick = Tuning.LUNGE_AIM + Tuning.LUNGE_DASH - 1; // hit a wall: stop and recover
            setDeltaMovement(Vec3.ZERO);
            return;
        }
        setDeltaMovement(aim.scale(Tuning.LUNGE_SPEED));
        if (t % 2 == 0) VfxCues.play(level, VfxCues.Cue.DRAGON_LUNGE_TRAIL, head(), Tuning.BITE_RADIUS, (t + 1.0) / Tuning.LUNGE_DASH);
        for (LivingEntity e : within(level, mouth(), Tuning.BITE_RADIUS)) {
            if (e instanceof SeaDragonOrb || !hitOnce.add(e.getUUID())) continue;
            VfxCues.play(level, VfxCues.Cue.DRAGON_BITE, mouth(), Tuning.BITE_RADIUS, 1.0);
            playSound(SoundEvents.IRON_GOLEM_ATTACK, 2.0F, 0.6F);
            e.hurtServer(level, damageSources().mobAttack(this), Tuning.BITE_DAMAGE);
        }
    }

    private void roarTick(ServerLevel level, int tick) {
        Vec3 c = head();
        if (tick < Tuning.ROAR_WINDUP) {
            if (tick == 0) playSound(SoundEvents.RAVAGER_ROAR, 2.5F, 0.5F);
            if (tick % 2 == 0) VfxCues.play(level, VfxCues.Cue.DRAGON_ROAR_TELEGRAPH, c, Tuning.ROAR_RADIUS, (tick + 1.0) / Tuning.ROAR_WINDUP);
            return;
        }
        if (tick != Tuning.ROAR_WINDUP) return;
        playSound(SoundEvents.WARDEN_SONIC_BOOM, 2.0F, 0.6F);
        VfxCues.play(level, VfxCues.Cue.DRAGON_ROAR, c, Tuning.ROAR_RADIUS, 1.0);
        for (LivingEntity e : within(level, c, Tuning.ROAR_RADIUS)) {
            if (e instanceof SeaDragonOrb) continue;
            e.hurtServer(level, damageSources().mobAttack(this), Tuning.ROAR_DAMAGE);
            Vec3 away = e.getBoundingBox().getCenter().subtract(c).multiply(1, 0, 1);
            if (away.lengthSqr() < 1.0E-4) away = facing;
            away = away.normalize();
            double resist = 1.0 - e.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
            e.setDeltaMovement(away.x * Tuning.ROAR_PUSH * resist, Tuning.ROAR_LIFT, away.z * Tuning.ROAR_PUSH * resist);
            e.needsSync = true;
        }
    }

    /** Debug/capture: swim to {@code goal} (also while scripted), then stop and curl up. */
    public void swimTo(Vec3 goal) {
        swimGoal = goal;
        heading = bodyHeading(); // start from where the body faces now (e.g. after a /tp with a rotation)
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
            if (chooseSkill(level, target)) return;
            // Circle the player at a distance between skills.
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

    @Override
    protected void customServerAiStep(ServerLevel level) {
        for (int i = 1; i < cooldown.length; i++) if (cooldown[i] > 0) cooldown[i]--;
        if (orb != null && orb.isRemoved()) orb = null;
        LivingEntity target = getTarget();
        if (target != null && target.isAlive() && target.getBoundingBox().getCenter().distanceTo(head()) <= Tuning.ROAR_TRIGGER_DISTANCE) closeTicks++;
        else closeTicks = Math.max(0, closeTicks - 2);
        super.customServerAiStep(level);
    }

    private boolean ready(int id) {
        return cooldown[id] <= 0;
    }

    /** Picks a skill against {@code target} (only under water); returns whether one started. */
    private boolean chooseSkill(ServerLevel level, LivingEntity target) {
        double dist = target.getBoundingBox().getCenter().distanceTo(head());
        if (dist > Tuning.SKILL_RANGE) return false;
        Vec3 at = target.position();
        if (closeTicks >= Tuning.ROAR_TRIGGER_TICKS && ready(ROAR)) begin(ROAR, at);
        else if (ready(LUNGE) && dist >= Tuning.LUNGE_MIN_DISTANCE && dist <= Tuning.LUNGE_RANGE && hasLineOfSight(target) && random.nextInt(6) == 0) begin(LUNGE, at);
        else if (ready(BREATH) && dist <= Tuning.BREATH_RANGE && hasLineOfSight(target) && random.nextInt(6) == 0) begin(BREATH, at);
        else if (ready(PILLAR) && random.nextInt(6) == 0) begin(PILLAR, at);
        else if (ready(ORB) && orb == null && random.nextInt(8) == 0) begin(ORB, at);
        else return false;
        return true;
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
