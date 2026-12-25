package dev.itzgamesgd.moreminecrafts.special.t3;

import dev.itzgamesgd.moreminecrafts.sfx.SfxCues;
import dev.itzgamesgd.moreminecrafts.vfx.VfxCues;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Dedicated T3 thrown spear entity for {@link PoseidonSpearItem} (never saved, no vanilla {@code ThrownTrident}
 * inheritance, so vanilla trident enchantments and {@code ThrownTridentMixin} enhancement damage never apply).
 *
 * <p>Supports two server-driven modes:</p>
 * <ul>
 *   <li><b>PRIMARY</b> (right-click throw): flies along ballistic trajectory, pierces each enemy once, auto-returns on
 *       block hit or timeout, and lets the caster fly toward it or vault + immediately recall it.</li>
 *   <li><b>VOLLEY</b> (Ocean Domain right-click): one of 8 radial tridents that home in on enemies for up to 2 hits
 *       (repeats on the same target allowed), then return to the caster and vanish.</li>
 * </ul>
 */
public final class PoseidonSpearProjectile extends Entity {
    public enum Mode { PRIMARY, VOLLEY }

    private static final EntityDataAccessor<Boolean> RETURNING =
            SynchedEntityData.defineId(PoseidonSpearProjectile.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> VOLLEY =
            SynchedEntityData.defineId(PoseidonSpearProjectile.class, EntityDataSerializers.BOOLEAN);

    private @Nullable UUID ownerId;
    private Mode mode = Mode.PRIMARY;
    private Vec3 velocity = Vec3.ZERO;
    private int age;
    /** Primary mode: enemies already pierced (each enemy is hit at most once per throw). */
    private final Set<UUID> pierced = new HashSet<>();
    /** Volley mode: index 0..7 for target rotation, total hits landed (max 2), brief pass-through cooldown. */
    private int volleyIndex;
    private int volleyHits;
    private int volleyPassTicks;
    private boolean volleyCounted;

    /** Client-side last non-zero travel vector for rendering alignment. */
    public Vec3 clientDirection = new Vec3(0.0, 0.0, 1.0);

    public PoseidonSpearProjectile(EntityType<? extends PoseidonSpearProjectile> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    static PoseidonSpearProjectile launchPrimary(ServerLevel level, ServerPlayer owner, Vec3 origin, Vec3 direction) {
        PoseidonSpearProjectile spear = new PoseidonSpearProjectile(T3Entities.POSEIDON_SPEAR, level);
        spear.ownerId = owner.getUUID();
        spear.mode = Mode.PRIMARY;
        spear.velocity = direction.normalize().scale(PoseidonSpearItem.Tuning.THROW_SPEED);
        spear.setPos(origin.x, origin.y, origin.z);
        spear.setDeltaMovement(spear.velocity);
        level.addFreshEntity(spear);
        return spear;
    }

    static PoseidonSpearProjectile launchVolley(ServerLevel level, ServerPlayer owner, Vec3 origin, Vec3 outward, int index) {
        PoseidonSpearProjectile spear = new PoseidonSpearProjectile(T3Entities.POSEIDON_SPEAR, level);
        spear.ownerId = owner.getUUID();
        spear.mode = Mode.VOLLEY;
        spear.volleyIndex = index;
        spear.volleyCounted = true;
        spear.entityData.set(VOLLEY, true);
        spear.velocity = outward.normalize().scale(PoseidonSpearItem.Tuning.VOLLEY_SPEED);
        spear.setPos(origin.x, origin.y, origin.z);
        spear.setDeltaMovement(spear.velocity);
        PoseidonSpearItem.onVolleyLaunched(owner.getUUID());
        level.addFreshEntity(spear);
        return spear;
    }

    public @Nullable UUID ownerId() {
        return ownerId;
    }

    public Mode mode() {
        return mode;
    }

    public boolean isReturning() {
        return entityData.get(RETURNING);
    }

    public boolean isVolley() {
        return entityData.get(VOLLEY);
    }

    public void beginReturn() {
        entityData.set(RETURNING, true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(RETURNING, false);
        builder.define(VOLLEY, false);
    }

    @Override
    public void onRemoval(RemovalReason reason) {
        if (!level().isClientSide() && volleyCounted && ownerId != null) {
            volleyCounted = false;
            PoseidonSpearItem.onVolleyEnded(ownerId);
        }
        super.onRemoval(reason);
    }

    @Override
    public void tick() {
        Vec3 before = position();
        super.tick();
        if (level().isClientSide()) {
            Vec3 moved = position().subtract(xo, yo, zo);
            if (moved.lengthSqr() > 1.0E-4) clientDirection = moved.normalize();
            return;
        }
        ServerLevel level = (ServerLevel) level();
        ServerPlayer owner = resolveOwner(level);
        if (owner == null || !owner.isAlive() || owner.isRemoved() || owner.level() != level) {
            discard();
            return;
        }
        age++;
        if (mode == Mode.PRIMARY) tickPrimary(level, owner, before);
        else tickVolley(level, owner, before);
    }

    private @Nullable ServerPlayer resolveOwner(ServerLevel level) {
        if (ownerId == null) return null;
        ServerPlayer listed = level.getServer().getPlayerList().getPlayer(ownerId);
        if (listed != null) return listed;
        return level.getEntity(ownerId) instanceof ServerPlayer mock ? mock : null;
    }

    private void tickPrimary(ServerLevel level, ServerPlayer owner, Vec3 before) {
        if (!PoseidonSpearItem.isOwnedPrimary(owner.getUUID(), getUUID())) {
            discard();
            return;
        }
        if (!isReturning()) {
            // Apply light ballistic gravity; the spear keeps flying naturally even while the player flies toward it.
            velocity = velocity.add(0.0, -PoseidonSpearItem.Tuning.THROW_GRAVITY, 0.0);
            Vec3 to = before.add(velocity);
            HitResult blockHit = level.clip(new ClipContext(before, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            boolean hitBlock = blockHit.getType() != HitResult.Type.MISS;
            if (hitBlock) to = blockHit.getLocation();

            // Pierce every enemy intersected by this segment (each target hit at most once per throw).
            AABB sweep = new AABB(before, to).inflate(PoseidonSpearItem.Tuning.THROW_HIT_RADIUS);
            for (LivingEntity target : T3Combat.enemiesIn(owner, sweep)) {
                if (pierced.contains(target.getUUID())) continue;
                if (target.getBoundingBox().inflate(PoseidonSpearItem.Tuning.THROW_HIT_RADIUS).clip(before, to).isPresent()
                        || target.getBoundingBox().inflate(PoseidonSpearItem.Tuning.THROW_HIT_RADIUS).contains(before)) {
                    pierced.add(target.getUUID());
                    float damage = PoseidonSpearItem.scaledSkillDamage(owner, PoseidonSpearItem.Tuning.THROW_DAMAGE);
                    float hpBefore = target.getHealth() + target.getAbsorptionAmount();
                    if (T3Combat.hit(owner, target, damage)) {
                        float dealt = Math.max(0.0F, hpBefore - target.getHealth() - target.getAbsorptionAmount());
                        PoseidonSpearItem.applyMightLifesteal(owner, dealt);
                        VfxCues.play(level, VfxCues.Cue.T3_POSEIDON_SPEAR_HIT,
                                target.position().add(0.0, target.getBbHeight() * 0.5, 0.0), target.getBbWidth(), 1.0);
                        SfxCues.play(level, SfxCues.Cue.T3_POSEIDON_SPEAR_HIT, target.position());
                        PoseidonSpearItem.tryTriggerArmedDomain(owner, target);
                    }
                }
            }

            setPos(to);
            setDeltaMovement(velocity);
            VfxCues.playLine(level, VfxCues.Cue.T3_POSEIDON_SPEAR_TRAIL, before, to, 0.4,
                    Math.min(1.0, age / (double) PoseidonSpearItem.Tuning.THROW_MAX_OUTWARD_TICKS));

            if (hitBlock) {
                SfxCues.play(level, SfxCues.Cue.T3_POSEIDON_SPEAR_HIT_GROUND, to);
                beginReturn();
                PoseidonSpearItem.onPrimaryStartedReturning(owner);
            } else if (age >= PoseidonSpearItem.Tuning.THROW_MAX_OUTWARD_TICKS) {
                beginReturn();
                PoseidonSpearItem.onPrimaryStartedReturning(owner);
            }
            return;
        }

        // Returning to caster's hand (non-damaging).
        Vec3 hand = owner.getEyePosition().add(0.0, -0.35, 0.0);
        Vec3 diff = hand.subtract(before);
        double dist = diff.length();
        if (dist <= PoseidonSpearItem.Tuning.RETURN_CATCH_RADIUS || age >= PoseidonSpearItem.Tuning.THROW_MAX_TOTAL_TICKS) {
            SfxCues.play(level, SfxCues.Cue.T3_POSEIDON_SPEAR_RETURN, hand);
            PoseidonSpearItem.onPrimaryReturned(owner, getUUID());
            discard();
            return;
        }
        velocity = diff.scale(PoseidonSpearItem.Tuning.RETURN_SPEED / dist);
        Vec3 next = before.add(velocity);
        setPos(next);
        setDeltaMovement(velocity);
        VfxCues.playLine(level, VfxCues.Cue.T3_POSEIDON_SPEAR_TRAIL, before, next, 0.35, 1.0);
    }

    private void tickVolley(ServerLevel level, ServerPlayer owner, Vec3 before) {
        Vec3 home = owner.getEyePosition().add(0.0, -0.3, 0.0);
        boolean shouldReturn = isReturning()
                || volleyHits >= PoseidonSpearItem.Tuning.VOLLEY_MAX_HITS
                || age >= PoseidonSpearItem.Tuning.VOLLEY_MAX_LIFE_TICKS;

        LivingEntity target = null;
        if (!shouldReturn && age >= PoseidonSpearItem.Tuning.VOLLEY_OUTWARD_TICKS) {
            List<LivingEntity> enemies = T3Combat.enemiesNear(owner, owner.position(), PoseidonSpearItem.Tuning.VOLLEY_RANGE);
            if (enemies.isEmpty()) {
                shouldReturn = true;
            } else {
                target = enemies.get((volleyIndex + volleyHits) % enemies.size());
            }
        }
        if (shouldReturn && !isReturning()) beginReturn();

        if (isReturning()) {
            Vec3 toHome = home.subtract(before);
            double dist = toHome.length();
            if (dist <= PoseidonSpearItem.Tuning.RETURN_CATCH_RADIUS
                    || age >= PoseidonSpearItem.Tuning.VOLLEY_MAX_LIFE_TICKS + 40) {
                discard();
                return;
            }
            velocity = toHome.scale(PoseidonSpearItem.Tuning.VOLLEY_RETURN_SPEED / dist);
        } else if (target != null && volleyPassTicks <= 0) {
            Vec3 aim = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0).subtract(before);
            if (aim.lengthSqr() > 1.0E-6) {
                Vec3 velDir = velocity.lengthSqr() > 1.0E-6 ? velocity.normalize() : aim.normalize();
                Vec3 wantDir = aim.normalize();
                Vec3 steered;
                if (velDir.dot(wantDir) < -0.5) {
                    // Break 180-degree antiparallel symmetry so linear blending never locks away from the target.
                    Vec3 side = new Vec3(-velDir.z, 0.0, velDir.x);
                    if (side.lengthSqr() < 1.0E-6) side = new Vec3(1.0, 0.0, 0.0);
                    side = side.normalize().scale((volleyIndex % 2 == 0) ? 1.0 : -1.0);
                    steered = velDir.scale(0.25).add(side.scale(0.65)).add(wantDir.scale(0.25));
                } else {
                    steered = velDir.scale(1.0 - PoseidonSpearItem.Tuning.VOLLEY_TURN)
                            .add(wantDir.scale(PoseidonSpearItem.Tuning.VOLLEY_TURN));
                }
                if (steered.lengthSqr() > 1.0E-6) {
                    velocity = steered.normalize().scale(PoseidonSpearItem.Tuning.VOLLEY_SPEED);
                }
            }
        }
        if (volleyPassTicks > 0) volleyPassTicks--;

        Vec3 next = before.add(velocity);
        setPos(next);
        setDeltaMovement(velocity);
        VfxCues.playLine(level, VfxCues.Cue.T3_POSEIDON_VOLLEY_TRAIL, before, next, 0.35,
                volleyHits / (double) PoseidonSpearItem.Tuning.VOLLEY_MAX_HITS);

        if (!isReturning() && target != null && volleyPassTicks <= 0
                && distanceToSegment(target.position().add(0.0, target.getBbHeight() * 0.5, 0.0), before, next)
                <= PoseidonSpearItem.Tuning.VOLLEY_HIT_RADIUS + target.getBbWidth() * 0.5) {
            float damage = PoseidonSpearItem.scaledSkillDamage(owner, PoseidonSpearItem.Tuning.VOLLEY_DAMAGE);
            float hpBefore = target.getHealth() + target.getAbsorptionAmount();
            if (T3Combat.hit(owner, target, damage)) {
                float dealt = Math.max(0.0F, hpBefore - target.getHealth() - target.getAbsorptionAmount());
                PoseidonSpearItem.applyMightLifesteal(owner, dealt);
                VfxCues.play(level, VfxCues.Cue.T3_POSEIDON_VOLLEY_HIT, next,
                        PoseidonSpearItem.Tuning.VOLLEY_HIT_RADIUS,
                        (volleyHits + 1) / (double) PoseidonSpearItem.Tuning.VOLLEY_MAX_HITS);
                SfxCues.play(level, SfxCues.Cue.T3_POSEIDON_SPEAR_HIT, next);
            }
            volleyHits++;
            volleyPassTicks = PoseidonSpearItem.Tuning.VOLLEY_PASS_TICKS;
            if (volleyHits >= PoseidonSpearItem.Tuning.VOLLEY_MAX_HITS) beginReturn();
        }
    }

    private static double distanceToSegment(Vec3 p, Vec3 a, Vec3 b) {
        Vec3 ab = b.subtract(a);
        double len2 = ab.lengthSqr();
        double t = len2 < 1.0E-9 ? 0.0 : Math.max(0.0, Math.min(1.0, p.subtract(a).dot(ab) / len2));
        return p.distanceTo(a.add(ab.scale(t)));
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput in) {
        // Never saved (noSave EntityType).
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput out) {
        // Never saved (noSave EntityType).
    }
}
