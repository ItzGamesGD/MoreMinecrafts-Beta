package dev.itzgamesgd.moreminecrafts.mob.elite;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Scripted elite/regular mob for the sea and nether roster. Stats, actions and skill scripts come from {@link EliteDefs}
 * (provisional tuning, no defense). The current action id and tick are synced so the client can animate it.
 * Summon-only: no natural spawns.
 */
public final class EliteMob extends Monster {
    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(EliteMob.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ACTION_TICKS = SynchedEntityData.defineId(EliteMob.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> PINNED = SynchedEntityData.defineId(EliteMob.class, EntityDataSerializers.INT);

    private final EliteDef def;
    private final int[] cooldowns = new int[8];
    private int reductionTicks;
    private float reduction;
    /** Script scratch state (reset when an action starts). */
    Vec3 anchor = Vec3.ZERO;
    LivingEntity mark;
    int scratch;
    final Set<UUID> hitSet = new HashSet<>();

    public EliteMob(EntityType<? extends EliteMob> type, Level level) {
        super(type, level);
        this.def = EliteDefs.get(BuiltInRegistries.ENTITY_TYPE.getKey(type).getPath());
        this.xpReward = EliteRewards.tier(def != null ? def.id() : "").experience;
    }

    static AttributeSupplier.Builder attributes(EliteDef def) {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, def.health())
                .add(Attributes.MOVEMENT_SPEED, def.speed())
                .add(Attributes.KNOCKBACK_RESISTANCE, def.knockbackResistance())
                .add(Attributes.FOLLOW_RANGE, def.followRange());
    }

    EliteDef def() { return def; }

    /** Experience dropped per player kill (owner 2026-12-16 tiers: low 5, mid 15, high 30). */
    public int killExperience() { return xpReward; }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ACTION, 0);
        builder.define(ACTION_TICKS, 0);
        builder.define(PINNED, -1);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new EliteCombatGoal(this));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12.0F));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    // ------------------------------------------------------------------ action state
    public int actionId() { return entityData.get(ACTION); }
    public int actionTicks() { return entityData.get(ACTION_TICKS); }

    public int actionDuration() {
        EliteDef.Action a = def.action(actionId());
        return a == null ? 1 : a.duration();
    }

    /** Animation progress 0..1; a pinned pose (test command) overrides the live value. */
    public float actionProgress(float partialTick) {
        int pinned = entityData.get(PINNED);
        if (pinned >= 0) return pinned / 100.0F;
        return Math.min(1.0F, (actionTicks() + partialTick) / actionDuration());
    }

    boolean busy() { return actionId() != 0; }

    boolean ready(int id) { return cooldowns[id] <= 0; }

    /** Starts an action (skills also start their cooldown). Returns false when already busy or unknown. */
    boolean start(int id, boolean ignoreCooldown) {
        EliteDef.Action a = def.action(id);
        if (a == null || busy() || (!ignoreCooldown && a.isSkill() && !ready(id))) return false;
        entityData.set(ACTION, id);
        entityData.set(ACTION_TICKS, 0);
        entityData.set(PINNED, -1);
        if (a.isSkill()) {
            cooldowns[id] = a.cooldown();
            int gap = EliteDefs.skillGap(def.id());
            if (gap > 0) {
                for (EliteDef.Action other : def.actions())
                    if (other.isSkill() && other.id() != id) cooldowns[other.id()] = Math.max(cooldowns[other.id()], a.duration() + gap);
            }
        }
        hitSet.clear();
        mark = null;
        scratch = 0;
        anchor = Vec3.ZERO;
        return true;
    }

    /** Test hook: start an action through the normal cooldown rules. */
    public boolean forceAction(int id) { return start(id, false); }

    /** Test hook: whether the skill with this id is off cooldown. */
    public boolean skillReady(int id) { return ready(id); }

    /** Test hook: whether this mob defines the action and it is a skill (has a cooldown) rather than a basic attack. */
    public boolean isSkillAction(int id) { EliteDef.Action a = def.action(id); return a != null && a.isSkill(); }

    /** Test hook: whether this mob defines an action with this id. */
    public boolean hasAction(int id) { return def.action(id) != null; }

    /** Test hook: show an action's pose frozen at the given progress percent (-1 releases). */
    public void pin(int id, int percent) {
        if (id == 0) {
            entityData.set(ACTION, 0);
            entityData.set(PINNED, -1);
        } else {
            entityData.set(ACTION, id);
            entityData.set(PINNED, percent);
        }
    }

    void shield(float fraction, int ticks) {
        reduction = fraction;
        reductionTicks = ticks;
    }

    boolean shielded() { return reductionTicks > 0; }

    LivingEntity resolveTarget() {
        LivingEntity t = getTarget();
        if (t != null && t.isAlive()) return t;
        List<LivingEntity> near = EliteKit.victimsIn(this, getBoundingBox().inflate(16.0));
        return near.stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(this))).orElse(null);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) return;
        if ("ember_blaze_hound".equals(def.id()) && tickCount % 4 == 0 && getDeltaMovement().horizontalDistanceSqr() > 0.004) {
            EliteKit.burst(this, net.minecraft.core.particles.ParticleTypes.FLAME, position().add(0, 0.25, 0), 2, 0.25);
        }
        for (int i = 0; i < cooldowns.length; i++) if (cooldowns[i] > 0) cooldowns[i]--;
        if (reductionTicks > 0 && --reductionTicks == 0) reduction = 0;
        int id = actionId();
        if (id == 0 || entityData.get(PINNED) >= 0) return;
        EliteDef.Action a = def.action(id);
        int t = actionTicks();
        LivingEntity target = resolveTarget();
        if (a != null && target != null) a.script().tick(this, target, t);
        if (a == null || t + 1 >= a.duration()) {
            entityData.set(ACTION, 0);
            entityData.set(ACTION_TICKS, 0);
        } else {
            entityData.set(ACTION_TICKS, t + 1);
        }
    }

    @Override
    public boolean checkSpawnObstruction(net.minecraft.world.level.LevelReader level) {
        // The default also rejects any liquid in the spawn box, which would reject every position for a water species
        // (the natural spawner placed none). Water mobs such as the drowned override it the same way.
        return dev.itzgamesgd.moreminecrafts.mob.NewMobEntities.isSea(getType())
                ? level.isUnobstructed(this)
                : super.checkSpawnObstruction(level);
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        super.dropCustomDeathLoot(level, source, recentlyHit);
        EliteRewards.drop(this, level);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        String id = def.id();
        if ("ember_blaze_hound".equals(id)) {
            if (source.is(net.minecraft.world.damagesource.DamageTypes.FREEZE)
                    || source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball) {
                amount = Math.max(amount * 1.5F, 3.0F);
                EliteKit.burst(this, net.minecraft.core.particles.ParticleTypes.SNOWFLAKE, position().add(0, 0.8, 0), 8, 0.4);
            }
        } else if ("crimson_nether_golem".equals(id)) {
            boolean waterHit = source.is(net.minecraft.world.damagesource.DamageTypes.DROWN)
                    || source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.arrow.ThrownTrident
                    || source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownSplashPotion
                    || isInWater();
            if (waterHit) {
                amount *= 1.5F;
                if (reductionTicks > 0) {
                    reductionTicks = 0;
                    reduction = 0;
                }
                EliteKit.burst(this, net.minecraft.core.particles.ParticleTypes.SPLASH, position().add(0, 1.2, 0), 10, 0.5);
            }
        } else if ("abyssal_diving_bell_automaton".equals(id)) {
            boolean lightningHit = source.is(net.minecraft.world.damagesource.DamageTypes.LIGHTNING_BOLT)
                    || source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.arrow.ThrownTrident;
            if (lightningHit) {
                amount *= 1.5F;
                EliteKit.burst(this, net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK, position().add(0, 1.3, 0), 12, 0.5);
            }
        }
        if (reductionTicks > 0) amount *= (1.0F - reduction);
        return super.hurtServer(level, source, amount);
    }
}
