package dev.itzgamesgd.moreminecrafts.boss;

import dev.itzgamesgd.moreminecrafts.registry.ModParticles;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Crying Obsidian Rift-Weaver (Phase 3 boss). Design authority: docs/design/MOB_EXPANSION_PHASE1_2_2026-12-08.md
 * (owner approvals 2026-12-09) and MOB_EXPANSION_HANDOFF_2026-12-08.md section 3.
 * <ul>
 *   <li>The floating arm's two pieces ({@link RiftWeaverArm}: gauntlet and upper arm) break off to attack and share one
 *       damage gauge with three stages; each stage cuts this boss's
 *       melee damage to 85% / 70% / 55%, and the gauge drops twice as fast while a laser attack runs.</li>
 *   <li>Skills: arm strike (basic), detached-arm lasers x2 with the body standing still, eye laser, 20-teleport barrage
 *       around the target for 5 s then a small blast 4 s after returning, enderman-style blink, dimensional gravity
 *       warp (lift, up to 5 targets within 10 blocks for 5 s, 1.5 damage per second, endermen excluded).</li>
 *   <li>Weak to water.</li>
 * </ul>
 * Boss stats inherit Deep Sea Poseidon's (owner 2026-12-09); values under PROVISIONAL have no counterpart and are test values.
 */
public final class CryingObsidianRiftWeaver extends BoneBoss {
    public static final List<String> SKILLS = List.of("attack_arm_strike", "skill_arm_lasers", "skill_eye_laser",
            "skill_teleport_barrage", "skill_blink", "skill_gravity_warp");
    private static final int STRIKE = 1, ARM_LASERS = 2, EYE_LASER = 3, BARRAGE = 4, BLINK = 5, GRAVITY = 6;

    public static final class Tuning {
        private Tuning() {}
        // --- AUTHORITY (owner approvals 2026-12-09)
        /** Melee damage multiplier per gauge stage (0 = untouched). */
        public static final float[] MELEE_MULTIPLIER = {1.0F, 0.85F, 0.70F, 0.55F};
        public static final float LASER_GAUGE_MULTIPLIER = 2.0F;
        public static final int BARRAGE_TELEPORTS = 20;
        public static final int BARRAGE_TICKS = 100;          // 5 s
        public static final int BARRAGE_BLAST_DELAY = 80;     // 4 s after returning
        public static final double GRAVITY_RANGE = 10.0;
        public static final int GRAVITY_MAX_TARGETS = 5;
        public static final int GRAVITY_TICKS = 100;          // 5 s
        public static final float GRAVITY_DAMAGE_PER_SECOND = 1.5F;
        /** Model scale; the owner approved 1.7-2.5x of the 4.3-block model. 2.0 is a PROVISIONAL pick inside that range. */
        public static final float SCALE = 2.0F;
        // --- INHERITED from Deep Sea Poseidon until the equipment system is settled (owner 2026-12-09)
        public static final double MAX_HEALTH = INHERITED_HEALTH;
        public static final float STRIKE_DAMAGE = INHERITED_BASIC_DAMAGE;
        public static final float ARM_LASER_DAMAGE = INHERITED_RANGED_SKILL;
        public static final float EYE_LASER_DAMAGE = INHERITED_HEAVY_SKILL;
        public static final float BARRAGE_BLAST_DAMAGE = INHERITED_HEAVY_SKILL;
        // --- PROVISIONAL (no Poseidon counterpart; test values only)
        public static final double BARRAGE_BLAST_RADIUS = 3.0;
        public static final float GAUGE_PER_STAGE = 20.0F;
        public static final float WATER_MULTIPLIER = 1.5F;
        public static final double GRAVITY_HOVER = 2.0;
        public static final int SLOW_FALL_AFTER = 40;
        public static final int COOLDOWN_MIN = 200, COOLDOWN_SPREAD = 80; // 10-14 s, same range as the elite skills
    }

    private static final ParticleOptions RIFT = new DustParticleOptions(0xB040FF, 1.4F);
    private static final ParticleOptions RIFT_SMALL = new DustParticleOptions(0xD080FF, 0.8F);
    private static final ParticleOptions EYE = new DustParticleOptions(0xFF60FF, 2.0F);

    /**
     * Bit {@code 1 << side} set while that arm piece is broken off (arm strike: gauntlet; arm lasers: both). Only then is
     * the piece drawn by its own entity; otherwise the body model draws it, so it stays on the body through blinks,
     * teleports and the death fall. The piece entities keep their hitboxes either way (hittable while attached).
     */
    private static final net.minecraft.network.syncher.EntityDataAccessor<Integer> DETACHED =
            net.minecraft.network.syncher.SynchedEntityData.defineId(CryingObsidianRiftWeaver.class,
                    net.minecraft.network.syncher.EntityDataSerializers.INT);

    private final RiftWeaverArm[] arms = new RiftWeaverArm[2];
    private final Vec3[] armFrom = new Vec3[2], armTo = new Vec3[2];
    private float gauge;
    private int stage;
    private final int[] cooldown = new int[SKILLS.size() + 1];
    private Vec3 aim = new Vec3(0, 0, 1);
    private Vec3 barrageCentre = Vec3.ZERO, barrageHome = Vec3.ZERO, blastCentre;
    private int blastIn = -1;
    private final List<int[]> eyeHits = new ArrayList<>();
    private final List<Warp> warps = new ArrayList<>();

    private record Warp(LivingEntity target, double baseY, int[] ticks) {}

    public CryingObsidianRiftWeaver(EntityType<? extends CryingObsidianRiftWeaver> type, Level level) {
        super(type, level, BossEvent.BossBarColor.PURPLE);
        for (int i = 1; i < cooldown.length; i++) cooldown[i] = 60 + i * 20;
    }

    @Override
    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DETACHED, 0);
    }

    /** Arm pieces currently broken off (bit per {@link RiftWeaverArm} side). */
    public int detachedMask() {
        return isDeadOrDying() ? 0 : entityData.get(DETACHED);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, Tuning.MAX_HEALTH)
                .add(Attributes.ATTACK_DAMAGE, Tuning.STRIKE_DAMAGE)
                .add(Attributes.KNOCKBACK_RESISTANCE, INHERITED_KNOCKBACK_RESISTANCE)
                .add(Attributes.MOVEMENT_SPEED, 0.2)
                .add(Attributes.FOLLOW_RANGE, 40.0)
                .add(Attributes.STEP_HEIGHT, 1.5);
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

    public int gaugeStage() {
        return stage;
    }

    public float meleeMultiplier() {
        return Tuning.MELEE_MULTIPLIER[stage];
    }

    /** Entities currently held by the gravity warp (tests and debug). */
    public List<LivingEntity> warpTargets() {
        return warps.stream().map(Warp::target).toList();
    }

    // ------------------------------------------------------------------ arms

    private Vec3 local(double right, double up, double forward) {
        float yaw = (float) Math.toRadians(getYRot());
        Vec3 fwd = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
        Vec3 rightV = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
        return position().add(rightV.scale(right)).add(0, up, 0).add(fwd.scale(forward));
    }

    /** Lowest point of an arm hanging at its shoulder (Blockbench pivots scaled by {@link Tuning#SCALE}). */
    private Vec3 armHome(int side) {
        float s = Tuning.SCALE / 16.0F;
        Vec3 shoulder = side == RiftWeaverArm.GAUNTLET ? local(19.2 * s, 36.7 * s, 5.6 * s) : local(15.0 * s, 49.2 * s, 3.5 * s);
        return shoulder.add(0, -RiftWeaverArm.HANG[side], 0); // matches the body bone, so breaking off does not pop
    }

    public Vec3 eyePosition() {
        return local(0, 56.6 * Tuning.SCALE / 16.0, 0.7);
    }

    private void ensureArms(ServerLevel level) {
        for (int side = 0; side < 2; side++) {
            if (arms[side] == null || arms[side].isRemoved()) arms[side] = RiftWeaverArm.create(level, this, side);
        }
    }

    private Vec3 fist(int side) {
        return arms[side].position().add(0, 0.6, 0);
    }

    void onArmHit(ServerLevel level, RiftWeaverArm arm, float amount) {
        boolean laser = skill == ARM_LASERS || skill == EYE_LASER;
        gauge += amount * (laser ? Tuning.LASER_GAUGE_MULTIPLIER : 1.0F);
        while (stage < 3 && gauge >= Tuning.GAUGE_PER_STAGE * (stage + 1)) {
            stage++;
            Vec3 p = arm.position().add(0, RiftWeaverArm.HANG[arm.side()] * 0.5, 0);
            level.sendParticles(ModParticles.RIFT_SPARK, p.x, p.y, p.z, 28, 0.6, 1.2, 0.6, 0.12);
            level.sendParticles(ModParticles.CRYING_OBSIDIAN_DROP, p.x, p.y, p.z, 18, 0.5, 1.0, 0.5, 0.05);
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, p.x, p.y, p.z, 24, 0.5, 1.2, 0.5, 0.1);
            playSound(SoundEvents.GLASS_BREAK, 2.0F, 0.6F);
        }
    }

    // ------------------------------------------------------------------ AI

    @Override
    protected void customServerAiStep(ServerLevel level) {
        if (isDeadOrDying()) {
            super.customServerAiStep(level);
            return;
        }
        ensureArms(level);
        for (int i = 1; i < cooldown.length; i++) if (cooldown[i] > 0) cooldown[i]--;
        super.customServerAiStep(level);
        if (skill != STRIKE && skill != ARM_LASERS) {
            for (int side = 0; side < 2; side++) arms[side].place(armHome(side), getYRot());
        }
        if (stage > 0 && tickCount % Math.max(3, 12 - stage * 3) == 0) {
            for (int side = 0; side < 2; side++) {
                Vec3 p = fist(side);
                level.sendParticles(ModParticles.CRYING_OBSIDIAN_DROP, p.x, p.y, p.z, stage, 0.35, 0.4, 0.35, 0.02);
                if (stage >= 2) level.sendParticles(ModParticles.RIFT_SPARK, p.x, p.y, p.z, stage - 1, 0.3, 0.3, 0.3, 0.04);
            }
        }
        tickWarps(level);
        tickBlast(level);
    }

    @Override
    protected void think(ServerLevel level) {
        LivingEntity target = getTarget();
        if (target == null || !target.isAlive()) {
            holdStill(level);
            return;
        }
        faceToward(target.position());
        double dist = distanceTo(target);
        if (dist > 5.0) getNavigation().moveTo(target, 1.0);
        else getNavigation().stop();
        boolean sees = hasLineOfSight(target);
        if (ready(GRAVITY) && dist <= Tuning.GRAVITY_RANGE && random.nextInt(6) == 0) begin(GRAVITY, target.position());
        else if (ready(BARRAGE) && dist <= 14 && random.nextInt(6) == 0) begin(BARRAGE, target.position());
        else if (ready(ARM_LASERS) && sees && dist >= 5 && dist <= 22 && random.nextInt(5) == 0) begin(ARM_LASERS, target.position());
        else if (ready(EYE_LASER) && sees && dist <= 24 && random.nextInt(5) == 0) begin(EYE_LASER, target.position());
        else if (ready(BLINK) && dist > 16 && random.nextInt(8) == 0) begin(BLINK, target.position());
        else if (dist <= 6.0) begin(STRIKE, target.position());
    }

    private boolean ready(int id) {
        return cooldown[id] <= 0;
    }

    @Override
    protected int skillLength(int id) {
        return switch (id) {
            case STRIKE -> 26;
            case ARM_LASERS -> 90;
            case EYE_LASER -> 50;
            case BARRAGE -> Tuning.BARRAGE_TICKS + 2;
            case BLINK -> 12;
            case GRAVITY -> 24;
            default -> 1;
        };
    }

    @Override
    protected boolean tracksTarget(int id, int tick) {
        return switch (id) {
            case STRIKE -> tick < 10;
            case EYE_LASER -> tick < 18;
            case GRAVITY -> true;
            default -> false;
        };
    }

    @Override
    protected void begin(int id, Vec3 toward) {
        super.begin(id, toward);
        eyeHits.clear();
        Vec3 d = toward.add(0, 1.0, 0).subtract(eyePosition());
        aim = d.lengthSqr() < 1.0E-4 ? facing : d.normalize();
        if (id == BARRAGE) {
            barrageCentre = toward;
            barrageHome = position();
        }
        if (id == STRIKE) entityData.set(DETACHED, 1 << RiftWeaverArm.GAUNTLET);
        if (id == ARM_LASERS) entityData.set(DETACHED, (1 << RiftWeaverArm.GAUNTLET) | (1 << RiftWeaverArm.UPPER));
        if (id == ARM_LASERS && level() instanceof ServerLevel level) {
            ensureArms(level);
            for (int side = 0; side < 2; side++) {
                armFrom[side] = arms[side].position();
                double ang = random.nextDouble() * Math.PI * 2;
                double r = 4.0 + random.nextDouble() * 3.0;
                armTo[side] = toward.add(Math.cos(ang) * r, 1.5 + random.nextDouble() * 2.0, Math.sin(ang) * r);
            }
        }
    }

    @Override
    protected void onSkillEnd(int id) {
        entityData.set(DETACHED, 0);
        cooldown[id] = id == STRIKE ? 0 : Tuning.COOLDOWN_MIN + random.nextInt(Tuning.COOLDOWN_SPREAD + 1);
        if (id == BARRAGE) {
            teleportTo(barrageHome.x, barrageHome.y, barrageHome.z);
            blastCentre = barrageCentre;
            blastIn = Tuning.BARRAGE_BLAST_DELAY;
            if (level() instanceof ServerLevel level && blastCentre != null) {
                BossVfxEntity.spawn(level, "rift_weaver_countdown_ring", "countdown", blastCentre.add(0, 0.05, 0),
                        0.0F, 0.0F, 1.0F, 0.12F, Tuning.BARRAGE_BLAST_DELAY, 1.0F);
                BossVfxEntity.spawn(level, "rift_weaver_gravity_sigil", "spin", blastCentre.add(0, 0.02, 0),
                        0.0F, 1.1F, Tuning.BARRAGE_BLAST_DELAY);
            }
        }
    }

    @Override
    protected void skillTick(ServerLevel level, int id, int tick) {
        getNavigation().stop();
        setDeltaMovement(getDeltaMovement().multiply(0.3, 1.0, 0.3));
        switch (id) {
            case STRIKE -> strikeTick(level, tick);
            case ARM_LASERS -> armLaserTick(level, tick);
            case EYE_LASER -> eyeLaserTick(level, tick);
            case BARRAGE -> barrageTick(level, tick);
            case BLINK -> {
                if (tick == 5) blink(level, 8.0, 16.0);
            }
            case GRAVITY -> gravityCastTick(level, tick);
            default -> { }
        }
    }

    // ------------------------------------------------------------------ skills

    private void strikeTick(ServerLevel level, int tick) {
        Vec3 home = armHome(RiftWeaverArm.GAUNTLET);
        Vec3 reach = home.add(facing.scale(3.2)).add(0, -0.8, 0);
        double t = tick < 14 ? Math.max(0, (tick - 4) / 10.0) : Math.max(0, 1.0 - (tick - 14) / 12.0);
        arms[RiftWeaverArm.GAUNTLET].place(home.lerp(reach, t), getYRot());
        arms[RiftWeaverArm.UPPER].place(armHome(RiftWeaverArm.UPPER), getYRot());
        if (tick >= 4 && tick <= 16 && tick % 2 == 0) {
            Vec3 f = fist(RiftWeaverArm.GAUNTLET);
            level.sendParticles(ModParticles.RIFT_SPARK, f.x, f.y, f.z, 3, 0.3, 0.3, 0.3, 0.05);
            level.sendParticles(ModParticles.CRYING_OBSIDIAN_DROP, f.x, f.y, f.z, 2, 0.25, 0.25, 0.25, 0.02);
        }
        if (tick == 14) {
            Vec3 f = fist(RiftWeaverArm.GAUNTLET);
            playSound(SoundEvents.IRON_GOLEM_ATTACK, 2.0F, 0.6F);
            level.sendParticles(ModParticles.RIFT_SPARK, f.x, f.y, f.z, 24, 0.7, 0.5, 0.7, 0.12);
            level.sendParticles(ModParticles.CRYING_OBSIDIAN_DROP, f.x, f.y, f.z, 12, 0.6, 0.4, 0.6, 0.04);
            ring(level, f, 2.0, ModParticles.GRAVITY_RUNE);
            float dmg = Tuning.STRIKE_DAMAGE * meleeMultiplier();
            for (LivingEntity e : within(level, f, 2.2)) {
                if (e instanceof RiftWeaverArm) continue;
                if (e.hurtServer(level, damageSources().mobAttack(this), dmg)) {
                    e.knockback(0.8, -facing.x, -facing.z, damageSources().mobAttack(this), dmg);
                }
            }
        }
    }

    private void armLaserTick(ServerLevel level, int tick) {
        LivingEntity target = getTarget();
        for (int side = 0; side < 2; side++) {
            Vec3 at;
            if (tick <= 20) at = armFrom[side].lerp(armTo[side], tick / 20.0);
            else if (tick >= 70) at = armTo[side].lerp(armHome(side), (tick - 70) / 20.0);
            else at = armTo[side];
            float yaw = getYRot();
            if (target != null && tick < 70) {
                Vec3 d = target.position().subtract(at);
                yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
            }
            arms[side].place(at, yaw);
        }
        // Two laser volleys from both detached arm pieces; each has a 10-tick aim line before it fires.
        for (int volley = 0; volley < 2; volley++) {
            int fire = 35 + volley * 25;
            if (tick < fire - 10 || tick > fire + 3 || target == null) continue;
            for (int side = 0; side < 2; side++) {
                final int sIdx = side;
                Vec3 from = fist(side);
                Vec3 to = target.getBoundingBox().getCenter();
                Vec3 dir = to.subtract(from).normalize();
                Vec3 end = beamEnd(level, from, dir, 28.0);
                if (tick == fire - 10) {
                    double horiz = Math.sqrt(dir.x * dir.x + dir.z * dir.z);
                    float yaw = (float) Math.toDegrees(Math.atan2(-dir.x, dir.z));
                    float pitch = (float) -Math.toDegrees(Math.atan2(dir.y, horiz));
                    BossVfxEntity.spawn(level, "rift_weaver_eye_focus_rings", "charge", from.add(dir.scale(0.6)),
                            yaw, pitch, 0.55F, 0.55F, 18, 1.2F).fade(3, 5)
                            .track(() -> arms[sIdx] != null && arms[sIdx].isAlive() ? fist(sIdx).add(dir.scale(0.6)) : null);
                }
                if (tick < fire) {
                    if (tick % 2 == 0) line(level, from, end, RIFT_SMALL, 1.2);
                } else if (tick == fire) {
                    BossVfxEntity.spawnBeam(level, BossVfxEntity.BEAM_PURPLE, from, end, 0.42F, 11);
                    level.sendParticles(ModParticles.RIFT_SPARK, end.x, end.y, end.z, 18, 0.4, 0.4, 0.4, 0.14);
                    playSound(SoundEvents.BEACON_DEACTIVATE, 2.0F, 1.8F);
                    for (LivingEntity e : along(level, from, end, 0.5)) {
                        if (!(e instanceof RiftWeaverArm)) e.hurtServer(level, damageSources().mobAttack(this), Tuning.ARM_LASER_DAMAGE);
                    }
                } else {
                    level.sendParticles(ModParticles.RIFT_SPARK, end.x, end.y, end.z, 5, 0.3, 0.3, 0.3, 0.08);
                }
            }
        }
    }

    private void eyeLaserTick(ServerLevel level, int tick) {
        Vec3 eye = eyePosition();
        if (tick < 20) {
            LivingEntity target = getTarget();
            if (target != null && tick < 18) aim = target.getBoundingBox().getCenter().subtract(eye).normalize();
            level.sendParticles(ModParticles.RIFT_SPARK, eye.x, eye.y, eye.z, 3, 0.3, 0.3, 0.3, 0.04);
            if (tick == 0) {
                playSound(SoundEvents.BEACON_ACTIVATE, 2.0F, 1.6F);
                double horiz = Math.sqrt(aim.x * aim.x + aim.z * aim.z);
                float yaw = (float) Math.toDegrees(Math.atan2(-aim.x, aim.z));
                float pitch = (float) -Math.toDegrees(Math.atan2(aim.y, horiz));
                BossVfxEntity.spawn(level, "rift_weaver_eye_focus_rings", "charge", eye.add(aim.scale(1.0)),
                        yaw, pitch, 1.0F, 1.0F, 36, 1.1F).fade(4, 6);
            }
            if (tick % 3 == 0) line(level, eye, beamEnd(level, eye, aim, 30.0), RIFT_SMALL, 1.5);
            return;
        }
        if (tick > 36) return;
        Vec3 end = beamEnd(level, eye, aim, 30.0);
        if (tick == 20) {
            BossVfxEntity.spawnBeam(level, BossVfxEntity.BEAM_PURPLE, eye, end, 0.68F, 20);
            playSound(SoundEvents.WARDEN_SONIC_BOOM, 1.5F, 1.4F);
        }
        if (tick % 2 == 0) {
            level.sendParticles(ModParticles.RIFT_SPARK, end.x, end.y, end.z, 8, 0.5, 0.5, 0.5, 0.12);
        }
        for (LivingEntity e : along(level, eye, end, 0.6)) {
            if (e instanceof RiftWeaverArm || eyeHits.stream().anyMatch(h -> h[0] == e.getId())) continue;
            eyeHits.add(new int[]{e.getId()});
            e.hurtServer(level, damageSources().mobAttack(this), Tuning.EYE_LASER_DAMAGE);
        }
    }

    private void barrageTick(ServerLevel level, int tick) {
        int every = Tuning.BARRAGE_TICKS / Tuning.BARRAGE_TELEPORTS;
        if (tick < Tuning.BARRAGE_TICKS && tick % every == 0) {
            Vec3 before = position();
            double ang = random.nextDouble() * Math.PI * 2;
            double r = 3.0 + random.nextDouble() * 4.0;
            Vec3 to = barrageCentre.add(Math.cos(ang) * r, 0, Math.sin(ang) * r);
            teleportTo(to.x, barrageHome.y, to.z);
            faceToward(barrageCentre);
            level.sendParticles(ModParticles.GRAVITY_RUNE, before.x, before.y + 3.0, before.z, 14, 0.9, 2.2, 0.9, 0.04);
            level.sendParticles(ModParticles.RIFT_SPARK, to.x, barrageHome.y + 3.0, to.z, 16, 0.9, 2.2, 0.9, 0.08);
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, to.x, barrageHome.y + 3.0, to.z, 18, 0.8, 2.5, 0.8, 0.1);
            playSound(SoundEvents.ENDERMAN_TELEPORT, 1.5F, 0.7F + random.nextFloat() * 0.3F);
        }
    }

    private void tickBlast(ServerLevel level) {
        if (blastIn < 0 || blastCentre == null) return;
        if (blastIn % 5 == 0) {
            level.sendParticles(ModParticles.RIFT_SPARK, blastCentre.x, blastCentre.y + 1.0, blastCentre.z, 6, 1.0, 0.5, 1.0, 0.06);
        }
        if (blastIn == 0) {
            for (int i = 0; i < 4; i++) {
                double a = i * Math.PI * 0.5 + 0.4;
                Vec3 p = blastCentre.add(Math.cos(a) * 2.1, 0.0, Math.sin(a) * 2.1);
                BossVfxEntity.spawn(level, "rift_weaver_crack_pillar", "emerge", p, (float) Math.toDegrees(a), 1.0F, 26)
                        .switchClipAt(18, "shatter");
            }
            level.sendParticles(ParticleTypes.EXPLOSION, blastCentre.x, blastCentre.y + 0.8, blastCentre.z, 3, 1.0, 0.5, 1.0, 0.0);
            level.sendParticles(ModParticles.RIFT_SPARK, blastCentre.x, blastCentre.y + 1.0, blastCentre.z, 45, 1.6, 1.2, 1.6, 0.18);
            level.sendParticles(ModParticles.CRYING_OBSIDIAN_DROP, blastCentre.x, blastCentre.y + 1.2, blastCentre.z, 24, 1.4, 0.9, 1.4, 0.06);
            level.playSound(null, blastCentre.x, blastCentre.y, blastCentre.z, SoundEvents.GENERIC_EXPLODE.value(),
                    getSoundSource(), 1.5F, 1.2F);
            for (LivingEntity e : within(level, blastCentre.add(0, 0.5, 0), Tuning.BARRAGE_BLAST_RADIUS)) {
                if (!(e instanceof RiftWeaverArm)) e.hurtServer(level, damageSources().mobAttack(this), Tuning.BARRAGE_BLAST_DAMAGE);
            }
            blastCentre = null;
        }
        blastIn--;
    }

    private void blink(ServerLevel level, double min, double max) {
        Vec3 before = position();
        for (int attempt = 0; attempt < 16; attempt++) {
            double ang = random.nextDouble() * Math.PI * 2, r = min + random.nextDouble() * (max - min);
            double x = getX() + Math.cos(ang) * r, z = getZ() + Math.sin(ang) * r;
            if (tryStand(level, x, getY() + random.nextInt(5) - 2, z)) {
                level.sendParticles(ModParticles.RIFT_SPARK, before.x, before.y + 3.0, before.z, 22, 0.9, 2.5, 0.9, 0.1);
                level.sendParticles(ModParticles.GRAVITY_RUNE, getX(), getY() + 3.0, getZ(), 16, 0.9, 2.2, 0.9, 0.05);
                level.sendParticles(ModParticles.CRYING_OBSIDIAN_DROP, getX(), getY() + 2.5, getZ(), 10, 0.7, 1.5, 0.7, 0.03);
                playSound(SoundEvents.ENDERMAN_TELEPORT, 2.0F, 0.6F);
                return;
            }
        }
    }

    /** Teleports onto solid ground at (x, ~y, z) when the body fits there; scans down up to 6 blocks. */
    private boolean tryStand(ServerLevel level, double x, double y, double z) {
        for (int dy = 0; dy < 6; dy++) {
            net.minecraft.world.phys.AABB box = getBoundingBox().move(x - getX(), (y - dy) - getY(), z - getZ());
            if (!level.noCollision(this, box)) continue;
            if (level.noCollision(this, box.move(0, -0.5, 0))) continue; // must stand on something
            teleportTo(x, y - dy, z);
            return true;
        }
        return false;
    }

    private void gravityCastTick(ServerLevel level, int tick) {
        if (tick < 10) {
            if (tick == 0) {
                playSound(SoundEvents.EVOKER_PREPARE_ATTACK, 2.0F, 0.5F);
                BossVfxEntity.spawn(level, "rift_weaver_gravity_sigil", "spin", position().add(0, 0.05, 0),
                        0.0F, 3.4F, Tuning.GRAVITY_TICKS + 12);
            }
            if (tick % 3 == 0) ring(level, position(), 2.0 + tick * 0.8, ModParticles.GRAVITY_RUNE);
            return;
        }
        if (tick != 10) return;
        List<LivingEntity> picked = new ArrayList<>();
        for (LivingEntity e : within(level, position().add(0, 1.0, 0), Tuning.GRAVITY_RANGE)) {
            if (e instanceof RiftWeaverArm || isEnderman(e)) continue;
            if (warps.stream().anyMatch(w -> w.target() == e)) continue;
            picked.add(e);
        }
        picked.sort((a, b) -> Double.compare(a.distanceToSqr(this), b.distanceToSqr(this)));
        for (LivingEntity e : picked.subList(0, Math.min(Tuning.GRAVITY_MAX_TARGETS, picked.size()))) {
            warps.add(new Warp(e, e.getY(), new int[]{0}));
            BossVfxEntity.spawn(level, "rift_weaver_warp_shackle", "bind", e.position(), 0.0F, 1.15F, Tuning.GRAVITY_TICKS)
                    .track(() -> e.isAlive() ? e.position() : null);
            level.sendParticles(ModParticles.GRAVITY_RUNE, e.getX(), e.getY() + 0.5, e.getZ(), 18, 0.5, 0.6, 0.5, 0.05);
        }
        playSound(SoundEvents.SHULKER_BULLET_HIT, 2.0F, 0.5F);
    }

    /** Lift held for 5 s; 1.5 damage once per second through armour and resistance (mob attack source). */
    private void tickWarps(ServerLevel level) {
        for (Iterator<Warp> it = warps.iterator(); it.hasNext(); ) {
            Warp w = it.next();
            LivingEntity e = w.target();
            int t = ++w.ticks()[0];
            if (!e.isAlive() || e.isRemoved() || t > Tuning.GRAVITY_TICKS) {
                if (e.isAlive()) e.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, Tuning.SLOW_FALL_AFTER, 0), this);
                it.remove();
                continue;
            }
            double want = w.baseY() + Tuning.GRAVITY_HOVER;
            double vy = Math.max(-0.3, Math.min(0.35, (want - e.getY()) * 0.25));
            e.setDeltaMovement(e.getDeltaMovement().x * 0.6, vy, e.getDeltaMovement().z * 0.6);
            e.fallDistance = 0;
            e.needsSync = true;
            if (t % 4 == 0) {
                level.sendParticles(ModParticles.CRYING_OBSIDIAN_DROP, e.getX(), e.getY() + 0.2, e.getZ(), 2, 0.35, 0.15, 0.35, 0.03);
                level.sendParticles(ModParticles.GRAVITY_RUNE, e.getX(), e.getY() + 0.5, e.getZ(), 2, 0.4, 0.2, 0.4, 0.02);
            }
            if (t % 20 == 0) e.hurtServer(level, damageSources().mobAttack(this), Tuning.GRAVITY_DAMAGE_PER_SECOND);
        }
    }

    private static void line(ServerLevel level, Vec3 from, Vec3 to, ParticleOptions p, double step) {
        Vec3 d = to.subtract(from);
        double len = d.length();
        for (double s = 0; s <= len; s += step) {
            Vec3 q = from.add(d.scale(s / Math.max(len, 1.0E-4)));
            level.sendParticles(p, q.x, q.y, q.z, 1, 0.0, 0.0, 0.0, 0.0);
        }
    }

    private static void ring(ServerLevel level, Vec3 at, double r, ParticleOptions p) {
        int n = Math.max(12, (int) (r * 8));
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n;
            level.sendParticles(p, at.x + Math.cos(a) * r, at.y + 0.15, at.z + Math.sin(a) * r, 1, 0, 0, 0, 0.0);
        }
    }

    // ------------------------------------------------------------------ damage

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.getEntity() == this || source.getDirectEntity() instanceof RiftWeaverArm) return false;
        boolean water = source.is(DamageTypes.DROWN)
                || source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.arrow.ThrownTrident
                || source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownSplashPotion
                || isInWater();
        if (water) {
            amount *= Tuning.WATER_MULTIPLIER;
            level.sendParticles(ModParticles.RIFT_STEAM, getX(), getY() + 4.0, getZ(), 18, 0.8, 1.5, 0.8, 0.08);
            level.sendParticles(ParticleTypes.SPLASH, getX(), getY() + 4.0, getZ(), 16, 0.8, 1.5, 0.8, 0.1);
        }
        boolean hurt = super.hurtServer(level, source, amount);
        if (hurt && skill == 0 && source.getDirectEntity() instanceof Projectile && random.nextInt(3) == 0) {
            begin(BLINK, position().add(facing)); // enderman-style dodge after a projectile hit
        }
        return hurt;
    }

    @Override
    public void remove(RemovalReason reason) {
        for (RiftWeaverArm arm : arms) if (arm != null && !arm.isRemoved()) arm.discard();
        super.remove(reason);
    }

    /** The arm pieces fall with the body: their hitboxes go at once and the body model draws them. */
    @Override
    public void die(DamageSource source) {
        if (level() instanceof ServerLevel level) {
            BossVfxEntity.spawn(level, "rift_weaver_crack_pillar", "emerge", position(), getYRot(), 1.4F, 40)
                    .switchClipAt(28, "shatter");
            level.sendParticles(ModParticles.RIFT_SPARK, getX(), getY() + 3.5, getZ(), 50, 1.4, 2.5, 1.4, 0.15);
            level.sendParticles(ModParticles.CRYING_OBSIDIAN_DROP, getX(), getY() + 3.5, getZ(), 30, 1.2, 2.0, 1.2, 0.08);
        }
        super.die(source);
        entityData.set(DETACHED, 0);
        for (RiftWeaverArm arm : arms) if (arm != null && !arm.isRemoved()) arm.discard();
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.ENDERMAN_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.ENDERMAN_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ENDERMAN_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 0.5F;
    }
}
