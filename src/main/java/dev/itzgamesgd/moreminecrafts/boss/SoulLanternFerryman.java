package dev.itzgamesgd.moreminecrafts.boss;

import dev.itzgamesgd.moreminecrafts.vfx.VfxCues;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Soul-Lantern Ferryman (Phase 3 magic boss). Design authority: docs/design/MOB_EXPANSION_PHASE1_2_2026-12-08.md
 * (owner approvals 2026-12-09) and MOB_EXPANSION_HANDOFF_2026-12-08.md section 5. All five listed skills are approved:
 * <ol>
 *   <li>vertical spinning circle behind the body spawns a ring of soul skulls that home in fast (7 health each,
 *       can be shot down);</li>
 *   <li>floor circle summons small stone-sword skeleton minions;</li>
 *   <li>staff held in both hands, nested circles spread from a small cyan centre circle every 0.4-0.5 s with growing
 *       radius and speed and alternating spin, then vanish; after a 0.1-0.2 s floor warning, vertical lasers rain;</li>
 *   <li>omen circle under the target: if still inside when it completes, the target's position is locked and a heavy
 *       compressed soul core falls from the sky;</li>
 *   <li>soul scythe: close staff slash with a short weakening;</li>
 *   <li>contracting soul wave ring (owner 2026-12-14): a low soul ring spreads from the centre to the edge, then
 *       contracts back inward; dodge it by jumping over it or dashing through it.</li>
 * </ol>
 * Weak to fire. Visual effects are test-only placeholder particle shapes (owner 2026-12-09). Boss stats inherit Deep
 * Sea Poseidon's (owner 2026-12-09); PROVISIONAL values have no counterpart and are test values.
 */
public final class SoulLanternFerryman extends BoneBoss {
    public static final List<String> SKILLS = List.of("attack_soul_scythe", "skill_skull_volley", "skill_minion_summon",
            "skill_spiral_lasers", "skill_soul_core", "skill_soul_wave_ring");
    private static final int SCYTHE = 1, SKULLS = 2, MINIONS = 3, SPIRAL = 4, CORE = 5, WAVE = 6;

    public static final class Tuning {
        private Tuning() {}
        // --- AUTHORITY (owner approvals 2026-12-09)
        public static final int RING_INTERVAL = 9;            // 0.45 s, inside the approved 0.4-0.5 s
        public static final int LASER_WARNING = 3;            // 0.15 s, inside the approved 0.1-0.2 s
        // --- INHERITED from Deep Sea Poseidon until the equipment system is settled (owner 2026-12-09)
        public static final double MAX_HEALTH = INHERITED_HEALTH;
        public static final float SCYTHE_DAMAGE = INHERITED_BASIC_DAMAGE;
        public static final float CORE_DAMAGE = INHERITED_HEAVY_SKILL;
        // --- PROVISIONAL (no Poseidon counterpart; test values only)
        public static final int SCYTHE_WEAKNESS_TICKS = 60;
        public static final int SKULL_COUNT = 6;
        public static final int MINIONS_PER_CAST = 3, MAX_MINIONS = 6;
        public static final int RINGS = 4;
        public static final float LASER_DAMAGE = 5.0F;
        public static final int LASER_COUNT = 12;
        public static final double CORE_RADIUS = 2.5;
        public static final int CORE_OMEN_TICKS = 40;
        public static final int CORE_LOCK_TICKS = 20;
        public static final float FIRE_MULTIPLIER = 1.5F;
        public static final double KEEP_DISTANCE = 7.0;
        public static final double HOVER = 0.6;
        public static final int COOLDOWN_MIN = 200, COOLDOWN_SPREAD = 80;
        // Contracting soul wave ring (owner 2026-12-14 approved the skill; every number below is a test value).
        public static final double WAVE_MAX_RADIUS = 9.0;
        public static final int WAVE_OMEN_TICKS = 12, WAVE_SPREAD_TICKS = 30, WAVE_HOLD_TICKS = 6, WAVE_CONTRACT_TICKS = 30;
        public static final double WAVE_BAND = 0.7;         // half width of the ring band
        public static final double WAVE_HEIGHT = 0.9;       // feet higher than this above the floor clear the ring (jump)
        public static final float WAVE_DAMAGE = 6.0F;
    }

    private static final ParticleOptions CYAN = new DustParticleOptions(0x30E8D8, 1.3F);
    private static final ParticleOptions CYAN_SMALL = new DustParticleOptions(0x80FFF0, 0.8F);
    private static final ParticleOptions WARN = new DustParticleOptions(0xFF4040, 1.0F);

    private final int[] cooldown = new int[SKILLS.size() + 1];
    private final List<FerrymanSkull> skulls = new ArrayList<>();
    private final List<UUID> minions = new ArrayList<>();
    private final List<double[]> lasers = new ArrayList<>(); // x, y, z, fireTick
    private LivingEntity coreTarget;
    private Vec3 coreCentre, lockPos;
    private float spin;
    private Vec3 waveCentre;
    private final java.util.Set<UUID> waveHit = new java.util.HashSet<>();

    public SoulLanternFerryman(EntityType<? extends SoulLanternFerryman> type, Level level) {
        super(type, level, BossEvent.BossBarColor.BLUE);
        this.xpReward = BossExperience.FERRYMAN;
        for (int i = 1; i < cooldown.length; i++) cooldown[i] = 40 + i * 20;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, Tuning.MAX_HEALTH)
                .add(Attributes.ATTACK_DAMAGE, Tuning.SCYTHE_DAMAGE)
                .add(Attributes.KNOCKBACK_RESISTANCE, INHERITED_KNOCKBACK_RESISTANCE)
                .add(Attributes.MOVEMENT_SPEED, 0.2)
                .add(Attributes.FOLLOW_RANGE, 40.0);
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
    public void aiStep() {
        if (!level().isClientSide()) setNoGravity(!isDeadOrDying());
        super.aiStep();
    }

    @Override
    protected void holdStill(ServerLevel level) {
        getNavigation().stop();
        setDeltaMovement(getDeltaMovement().scale(0.6));
    }

    /** Hover target height: {@link Tuning#HOVER} above the first solid block below. */
    private double groundY(ServerLevel level, Vec3 at) {
        net.minecraft.core.BlockPos.MutableBlockPos p = net.minecraft.core.BlockPos.containing(at).mutable();
        for (int i = 0; i < 12; i++) {
            if (!level.getBlockState(p.below()).getCollisionShape(level, p.below()).isEmpty()) return p.getY();
            p.move(0, -1, 0);
        }
        return at.y;
    }

    private void drift(ServerLevel level, Vec3 goal, double speed) {
        Vec3 g = new Vec3(goal.x, groundY(level, goal) + Tuning.HOVER, goal.z);
        Vec3 d = g.subtract(position());
        Vec3 want = d.length() > 0.4 ? d.normalize().scale(Math.min(speed, d.length() * 0.3)) : Vec3.ZERO;
        setDeltaMovement(getDeltaMovement().lerp(want, 0.2));
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        for (int i = 1; i < cooldown.length; i++) if (cooldown[i] > 0) cooldown[i]--;
        skulls.removeIf(s -> s.isRemoved() || !s.isAlive());
        minions.removeIf(id -> {
            Entity e = level.getEntity(id);
            return e == null || !e.isAlive();
        });
        super.customServerAiStep(level);
        tickLasers(level);
        if (skill == 0) drift(level, new Vec3(getX(), getY(), getZ()), 0.0); // keep hovering between skills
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
        Vec3 away = position().subtract(target.position()).multiply(1, 0, 1);
        Vec3 goal = dist < 3.0 ? position() : target.position().add(away.lengthSqr() < 1.0E-4 ? facing.scale(-Tuning.KEEP_DISTANCE)
                : away.normalize().scale(Tuning.KEEP_DISTANCE));
        drift(level, goal, 0.18);
        boolean sees = hasLineOfSight(target);
        if (dist <= 3.5) begin(SCYTHE, target.position());
        else if (ready(CORE) && sees && dist <= 18 && random.nextInt(6) == 0) begin(CORE, target.position());
        else if (ready(SPIRAL) && dist <= 9 && random.nextInt(5) == 0) begin(SPIRAL, target.position());
        else if (ready(WAVE) && dist <= Tuning.WAVE_MAX_RADIUS && random.nextInt(5) == 0) begin(WAVE, target.position());
        else if (ready(SKULLS) && sees && random.nextInt(5) == 0) begin(SKULLS, target.position());
        else if (ready(MINIONS) && minions.size() < Tuning.MAX_MINIONS && random.nextInt(8) == 0) begin(MINIONS, target.position());
    }

    private boolean ready(int id) {
        return cooldown[id] <= 0;
    }

    @Override
    protected int skillLength(int id) {
        return switch (id) {
            case SCYTHE -> 24;
            case SKULLS -> 50;
            case MINIONS -> 40;
            case SPIRAL -> Tuning.RINGS * Tuning.RING_INTERVAL + 8 + Tuning.LASER_COUNT * 4 + 10;
            case CORE -> Tuning.CORE_OMEN_TICKS + Tuning.CORE_LOCK_TICKS + 6;
            case WAVE -> Tuning.WAVE_OMEN_TICKS + Tuning.WAVE_SPREAD_TICKS + Tuning.WAVE_HOLD_TICKS + Tuning.WAVE_CONTRACT_TICKS + 4;
            default -> 1;
        };
    }

    @Override
    protected boolean tracksTarget(int id, int tick) {
        return id == SCYTHE ? tick < 10 : id != SPIRAL && id != WAVE;
    }

    @Override
    protected void begin(int id, Vec3 toward) {
        super.begin(id, toward);
        if (id == CORE) {
            coreTarget = getTarget();
            coreCentre = coreTarget != null ? coreTarget.position() : toward;
            lockPos = null;
        }
        if (id == WAVE) {
            waveCentre = null;
            waveHit.clear();
        }
    }

    @Override
    protected void onSkillEnd(int id) {
        cooldown[id] = id == SCYTHE ? 0 : Tuning.COOLDOWN_MIN + random.nextInt(Tuning.COOLDOWN_SPREAD + 1);
        if (id == CORE) {
            coreTarget = null;
            lockPos = null;
        }
    }

    @Override
    protected void skillTick(ServerLevel level, int id, int tick) {
        setDeltaMovement(getDeltaMovement().scale(0.6));
        switch (id) {
            case SCYTHE -> scytheTick(level, tick);
            case SKULLS -> skullTick(level, tick);
            case MINIONS -> minionTick(level, tick);
            case SPIRAL -> spiralTick(level, tick);
            case CORE -> coreTick(level, tick);
            case WAVE -> waveTick(level, tick);
            default -> { }
        }
    }

    // ------------------------------------------------------------------ skills

    private void scytheTick(ServerLevel level, int tick) {
        if (tick != 12) return;
        Vec3 chest = position().add(0, 1.4, 0);
        playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.5F, 0.6F);
        for (int i = -4; i <= 4; i++) {
            double a = Math.atan2(facing.z, facing.x) + i * Math.PI / 12;
            Vec3 p = chest.add(Math.cos(a) * 2.5, 0, Math.sin(a) * 2.5);
            VfxCues.emit(level, VfxCues.Cue.FERRYMAN_SCYTHE, ParticleTypes.SOUL_FIRE_FLAME, p.x, p.y, p.z, 1, 0, 0, 0, 0.0);
        }
        for (LivingEntity e : victims(level, chest, facing, 3.8, 120.0, 2.0)) {
            if (!hittable(e) || e instanceof FerrymanSkull) continue;
            if (e.hurtServer(level, damageSources().mobAttack(this), Tuning.SCYTHE_DAMAGE)) {
                e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, Tuning.SCYTHE_WEAKNESS_TICKS, 0), this);
            }
        }
    }

    /** Centre of the vertical circle behind the body, and a point at {@code angle} on it. */
    private Vec3 circlePoint(double angle, double r) {
        Vec3 side = new Vec3(-facing.z, 0, facing.x);
        Vec3 c = position().add(0, 2.6, 0).subtract(facing.scale(1.0));
        return c.add(side.scale(Math.cos(angle) * r)).add(0, Math.sin(angle) * r, 0);
    }

    private void skullTick(ServerLevel level, int tick) {
        spin += 0.12F;
        if (tick < 34 && tick % 2 == 0) {
            for (int i = 0; i < 16; i++) {
                Vec3 p = circlePoint(spin + i * Math.PI / 8, 1.6);
                VfxCues.emit(level, VfxCues.Cue.FERRYMAN_SKULL_CIRCLE, CYAN_SMALL, p.x, p.y, p.z, 1, 0, 0, 0, 0.0);
            }
        }
        if (tick == 2) playSound(SoundEvents.EVOKER_PREPARE_SUMMON, 1.5F, 1.2F);
        int spawnEvery = 3;
        if (tick >= 6 && tick < 6 + Tuning.SKULL_COUNT * spawnEvery && (tick - 6) % spawnEvery == 0) {
            int n = (tick - 6) / spawnEvery;
            skulls.add(FerrymanSkull.spawn(level, this, circlePoint(spin + n * 2 * Math.PI / Tuning.SKULL_COUNT, 1.6)));
        }
        int n = 0;
        for (FerrymanSkull s : skulls) {
            if (!s.launched()) s.holdAt(circlePoint(spin + (n++) * 2 * Math.PI / Tuning.SKULL_COUNT, 1.6));
        }
        if (tick == 34) {
            LivingEntity target = getTarget();
            for (FerrymanSkull s : skulls) if (!s.launched() && target != null) s.launch(target);
            playSound(SoundEvents.WITHER_SHOOT, 1.2F, 1.4F);
        }
    }

    private void minionTick(ServerLevel level, int tick) {
        Vec3 c = position();
        if (tick < 30 && tick % 2 == 0) ring(level, VfxCues.Cue.FERRYMAN_MINION_CIRCLE, c, 1.0 + tick * 0.06, CYAN);
        if (tick == 0) playSound(SoundEvents.EVOKER_PREPARE_SUMMON, 1.5F, 0.8F);
        if (tick != 30) return;
        int room = Math.min(Tuning.MINIONS_PER_CAST, Tuning.MAX_MINIONS - minions.size());
        for (int i = 0; i < room; i++) {
            Skeleton sk = EntityTypes.SKELETON.create(level, EntitySpawnReason.MOB_SUMMONED);
            if (sk == null) continue;
            double a = i * Math.PI * 2 / Math.max(1, room) + random.nextDouble() * 0.4;
            sk.setPos(c.x + Math.cos(a) * 2.2, groundY(level, c), c.z + Math.sin(a) * 2.2);
            sk.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.STONE_SWORD));
            sk.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
            if (getTarget() != null) sk.setTarget(getTarget());
            level.addFreshEntity(sk);
            minions.add(sk.getUUID());
            VfxCues.emit(level, VfxCues.Cue.FERRYMAN_MINION_SUMMONED, ParticleTypes.SOUL, sk.getX(), sk.getY() + 1.0, sk.getZ(), 10, 0.3, 0.6, 0.3, 0.03);
        }
    }

    private void spiralTick(ServerLevel level, int tick) {
        int ringsEnd = Tuning.RINGS * Tuning.RING_INTERVAL + 8;
        Vec3 c = new Vec3(getX(), groundY(level, position()), getZ());
        if (tick < ringsEnd) {
            int shown = Math.min(Tuning.RINGS, tick / Tuning.RING_INTERVAL + 1);
            if (tick % Tuning.RING_INTERVAL == 0 && tick / Tuning.RING_INTERVAL < Tuning.RINGS) playSound(SoundEvents.BEACON_POWER_SELECT, 1.0F, 1.6F);
            if (tick % 2 == 0) {
                for (int k = 0; k < shown; k++) {
                    double r = 1.2 + k * 1.6;
                    double speed = 0.06 + k * 0.05;
                    double dir = (k % 2 == 0) ? 1 : -1; // clockwise, then reversing each ring
                    double base = dir * speed * (tick - k * Tuning.RING_INTERVAL);
                    int marks = 8 + k * 6;
                    for (int m = 0; m < marks; m++) {
                        double a = base + m * Math.PI * 2 / marks;
                        VfxCues.emit(level, VfxCues.Cue.FERRYMAN_SPIRAL_CIRCLES, k == 0 ? CYAN : CYAN_SMALL, c.x + Math.cos(a) * r, c.y + 0.15, c.z + Math.sin(a) * r, 1, 0, 0, 0, 0.0);
                    }
                }
            }
            return;
        }
        int laserTick = tick - ringsEnd;
        if (laserTick < Tuning.LASER_COUNT * 4 && laserTick % 4 == 0) {
            Vec3 p;
            List<LivingEntity> near = within(level, c, 1.2 + (Tuning.RINGS - 1) * 1.6 + 2.0);
            near.removeIf(e -> e instanceof FerrymanSkull || minions.contains(e.getUUID()));
            if (!near.isEmpty() && random.nextBoolean()) {
                LivingEntity e = near.get(random.nextInt(near.size()));
                p = e.position().add(random.nextGaussian() * 0.8, 0, random.nextGaussian() * 0.8);
            } else {
                double a = random.nextDouble() * Math.PI * 2, r = random.nextDouble() * (1.2 + (Tuning.RINGS - 1) * 1.6);
                p = c.add(Math.cos(a) * r, 0, Math.sin(a) * r);
            }
            lasers.add(new double[]{p.x, groundY(level, p.add(0, 1.0, 0)), p.z, tickCount + Tuning.LASER_WARNING});
        }
    }

    /** Current radius of the soul wave ring at {@code tick}, or -1 while it is not out (omen and after). */
    public static double waveRadius(int tick) {
        int t = tick - Tuning.WAVE_OMEN_TICKS;
        if (t < 0) return -1;
        if (t < Tuning.WAVE_SPREAD_TICKS) return Tuning.WAVE_MAX_RADIUS * (t + 1) / Tuning.WAVE_SPREAD_TICKS;
        t -= Tuning.WAVE_SPREAD_TICKS;
        if (t < Tuning.WAVE_HOLD_TICKS) return Tuning.WAVE_MAX_RADIUS;
        t -= Tuning.WAVE_HOLD_TICKS;
        if (t < Tuning.WAVE_CONTRACT_TICKS) return Tuning.WAVE_MAX_RADIUS * (Tuning.WAVE_CONTRACT_TICKS - t - 1) / Tuning.WAVE_CONTRACT_TICKS;
        return -1;
    }

    private void waveTick(ServerLevel level, int tick) {
        if (tick == 0 || waveCentre == null) waveCentre = new Vec3(getX(), groundY(level, position()), getZ());
        Vec3 c = waveCentre;
        if (tick < Tuning.WAVE_OMEN_TICKS) {
            if (tick % 3 == 0) ring(level, VfxCues.Cue.FERRYMAN_WAVE_RING_TELEGRAPH, c, 1.0, CYAN);
            if (tick == 0) playSound(SoundEvents.BEACON_DEACTIVATE, 1.5F, 0.6F);
            return;
        }
        // One hit per entity while spreading, and again while contracting.
        if (tick == Tuning.WAVE_OMEN_TICKS + Tuning.WAVE_SPREAD_TICKS) waveHit.clear();
        if (tick == Tuning.WAVE_OMEN_TICKS || tick == Tuning.WAVE_OMEN_TICKS + Tuning.WAVE_SPREAD_TICKS + Tuning.WAVE_HOLD_TICKS)
            playSound(SoundEvents.WARDEN_SONIC_CHARGE, 1.2F, 1.6F);
        double r = waveRadius(tick);
        if (r <= 0) return;
        ring(level, VfxCues.Cue.FERRYMAN_WAVE_RING, c, r, CYAN);
        if (tick % 2 == 0) ring(level, VfxCues.Cue.FERRYMAN_WAVE_RING, c.add(0, 0.35, 0), r, CYAN_SMALL);
        for (LivingEntity e : within(level, c, r + Tuning.WAVE_BAND + 1.0)) {
            if (!hittable(e) || e instanceof FerrymanSkull || minions.contains(e.getUUID())) continue;
            double d = e.position().subtract(c).multiply(1, 0, 1).length();
            if (Math.abs(d - r) > Tuning.WAVE_BAND || e.getY() - c.y > Tuning.WAVE_HEIGHT) continue;
            // Recorded only when the hit lands, so a target still in hurt-invulnerability is tried again while in the band.
            if (!waveHit.contains(e.getUUID()) && e.hurtServer(level, damageSources().mobAttack(this), Tuning.WAVE_DAMAGE)) waveHit.add(e.getUUID());
        }
    }

    private void tickLasers(ServerLevel level) {
        for (Iterator<double[]> it = lasers.iterator(); it.hasNext(); ) {
            double[] l = it.next();
            Vec3 base = new Vec3(l[0], l[1], l[2]);
            int fire = (int) l[3];
            if (tickCount < fire) {
                ring(level, VfxCues.Cue.FERRYMAN_LASER_WARNING, base, 0.9, WARN);
            } else if (tickCount < fire + 4) {
                for (double y = 0; y <= 8; y += 0.5) VfxCues.emit(level, VfxCues.Cue.FERRYMAN_LASER_BEAM, CYAN, base.x, base.y + y, base.z, 1, 0.05, 0, 0.05, 0.0);
                if (tickCount == fire) {
                    playSound(SoundEvents.BEACON_DEACTIVATE, 0.8F, 2.0F);
                    for (LivingEntity e : along(level, base, base.add(0, 8, 0), 0.6)) {
                        if (e instanceof FerrymanSkull || minions.contains(e.getUUID())) continue;
                        e.hurtServer(level, damageSources().mobAttack(this), Tuning.LASER_DAMAGE);
                    }
                }
            } else {
                it.remove();
            }
        }
    }

    private void coreTick(ServerLevel level, int tick) {
        if (coreCentre == null) return;
        int omen = Tuning.CORE_OMEN_TICKS;
        if (tick < omen) {
            if (tick % 2 == 0) {
                double done = tick / (double) omen;
                ring(level, VfxCues.Cue.FERRYMAN_CORE_OMEN, coreCentre, Tuning.CORE_RADIUS, WARN);
                int marks = (int) (24 * done);
                for (int m = 0; m < marks; m++) {
                    double a = m * Math.PI * 2 / 24;
                    VfxCues.emit(level, VfxCues.Cue.FERRYMAN_CORE_OMEN_FILL, CYAN, coreCentre.x + Math.cos(a) * Tuning.CORE_RADIUS * 0.6, coreCentre.y + 0.15,
                            coreCentre.z + Math.sin(a) * Tuning.CORE_RADIUS * 0.6, 1, 0, 0, 0, 0.0);
                }
            }
            if (tick == 0) playSound(SoundEvents.EVOKER_PREPARE_WOLOLO, 1.5F, 0.6F);
            return;
        }
        if (tick == omen && coreTarget != null && coreTarget.isAlive()
                && coreTarget.position().subtract(coreCentre).multiply(1, 0, 1).length() <= Tuning.CORE_RADIUS) {
            lockPos = coreTarget.position();
            playSound(SoundEvents.ANVIL_LAND, 2.0F, 0.5F);
        }
        int fall = tick - omen;
        if (lockPos != null && coreTarget != null && coreTarget.isAlive() && fall < Tuning.CORE_LOCK_TICKS) {
            if (coreTarget.position().distanceToSqr(lockPos) > 0.01) coreTarget.teleportTo(lockPos.x, lockPos.y, lockPos.z);
            coreTarget.setDeltaMovement(Vec3.ZERO);
            coreTarget.needsSync = true;
        }
        if (fall < Tuning.CORE_LOCK_TICKS) {
            double y = coreCentre.y + 12.0 * (1.0 - fall / (double) Tuning.CORE_LOCK_TICKS);
            VfxCues.emit(level, VfxCues.Cue.FERRYMAN_CORE_FALL, ParticleTypes.SCULK_SOUL, coreCentre.x, y, coreCentre.z, 6, 0.4, 0.4, 0.4, 0.0);
            VfxCues.emit(level, VfxCues.Cue.FERRYMAN_CORE_FALL, CYAN, coreCentre.x, y, coreCentre.z, 10, 0.5, 0.5, 0.5, 0.0);
        } else if (fall == Tuning.CORE_LOCK_TICKS) {
            VfxCues.emit(level, VfxCues.Cue.FERRYMAN_CORE_IMPACT, ParticleTypes.SOUL, coreCentre.x, coreCentre.y + 0.5, coreCentre.z, 60, 1.5, 0.5, 1.5, 0.08);
            VfxCues.emit(level, VfxCues.Cue.FERRYMAN_CORE_IMPACT, ParticleTypes.EXPLOSION, coreCentre.x, coreCentre.y + 0.5, coreCentre.z, 2, 0.6, 0.3, 0.6, 0.0);
            level.playSound(null, coreCentre.x, coreCentre.y, coreCentre.z, SoundEvents.GENERIC_EXPLODE.value(), getSoundSource(), 1.5F, 0.6F);
            for (LivingEntity e : within(level, coreCentre.add(0, 0.5, 0), Tuning.CORE_RADIUS)) {
                if (e instanceof FerrymanSkull || minions.contains(e.getUUID())) continue;
                e.hurtServer(level, damageSources().mobAttack(this), Tuning.CORE_DAMAGE);
            }
        }
    }

    private static void ring(ServerLevel level, VfxCues.Cue cue, Vec3 at, double r, ParticleOptions p) {
        int n = Math.max(12, (int) (r * 8));
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n;
            VfxCues.emit(level, cue, p, at.x + Math.cos(a) * r, at.y + 0.15, at.z + Math.sin(a) * r, 1, 0, 0, 0, 0.0);
        }
    }

    // ------------------------------------------------------------------ damage

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.getEntity() == this || source.getDirectEntity() instanceof FerrymanSkull) return false;
        Entity direct = source.getDirectEntity();
        if (source.is(DamageTypeTags.IS_FIRE) || (direct != null && direct != source.getEntity() && direct.isOnFire())) {
            amount *= Tuning.FIRE_MULTIPLIER; // "the soul burns"
            VfxCues.emit(level, VfxCues.Cue.FERRYMAN_FIRE_WEAKNESS, ParticleTypes.FLAME, getX(), getY() + 1.5, getZ(), 12, 0.4, 0.8, 0.4, 0.02);
        }
        return super.hurtServer(level, source, amount);
    }

    @Override
    public void remove(RemovalReason reason) {
        for (FerrymanSkull s : skulls) if (!s.isRemoved()) s.discard();
        super.remove(reason);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.SKELETON_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.SKELETON_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.WITHER_SKELETON_DEATH;
    }
}
