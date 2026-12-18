package dev.itzgamesgd.moreminecrafts.special.t3;

import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlocksAttacks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Target selection and skill damage shared by the T3 weapons.
 *
 * <p>[LOCKED] No multiplayer player-count scaling: nothing here (or in any T3 skill) reads how many players are in a
 * party or nearby to change damage, range, cooldown or healing. Other players only ever matter as individual allies
 * (Solaris sanctuary) or as individual PvP targets.</p>
 */
public final class T3Combat {
    private T3Combat() {}

    /** A living thing the caster's skill may hurt: not the caster, not allied, not a tamed pet of the caster. */
    public static boolean isEnemy(ServerPlayer owner, LivingEntity target) {
        return target.isAlive() && wasEnemy(owner, target);
    }

    /** Same enemy rules as {@link #isEnemy} without requiring {@code target.isAlive()} (for AFTER_DEATH kill triggers). */
    public static boolean wasEnemy(ServerPlayer owner, LivingEntity target) {
        if (target == owner || target.isSpectator() || target.isAlliedTo(owner)) return false;
        if (target instanceof ArmorStand) return false;
        if (target instanceof TamableAnimal pet && pet.isTame() && pet.isOwnedBy(owner)) return false;
        if (target instanceof Player other) return !other.isCreative() && owner.canHarmPlayer(other);
        return true;
    }

    /** Sets velocity on an entity and always sends {@code ClientboundSetEntityMotionPacket} when it is a ServerPlayer. */
    public static void pushEntity(LivingEntity entity, Vec3 velocity) {
        entity.setDeltaMovement(velocity);
        entity.needsSync = true;
        if (entity instanceof ServerPlayer sp) {
            sp.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(sp));
        }
    }

    /**
     * Allies of a support effect (owner-approved interpretation for Solaris' sanctuary): the caster, other players,
     * and animals the caster tamed. Each counts individually; their number changes nothing else.
     */
    public static boolean isAlly(ServerPlayer owner, LivingEntity entity) {
        if (!entity.isAlive() || entity.isSpectator()) return false;
        if (entity instanceof Player) return true;
        return entity instanceof TamableAnimal pet && pet.isTame() && pet.isOwnedBy(owner);
    }

    /** Enemies whose position is within {@code radius} of {@code centre} (sphere), nearest first. */
    public static List<LivingEntity> enemiesNear(ServerPlayer owner, Vec3 centre, double radius) {
        double r2 = radius * radius;
        return owner.level().getEntitiesOfClass(LivingEntity.class, AABB.ofSize(centre, radius * 2, radius * 2, radius * 2),
                        e -> isEnemy(owner, e) && e.position().distanceToSqr(centre) <= r2)
                .stream().sorted(Comparator.comparingDouble(e -> e.position().distanceToSqr(centre))).toList();
    }

    /** Enemies inside an axis box (e.g. a pillar or a wave front). */
    public static List<LivingEntity> enemiesIn(ServerPlayer owner, AABB box) {
        return owner.level().getEntitiesOfClass(LivingEntity.class, box, e -> isEnemy(owner, e));
    }

    /**
     * Skill damage from the caster. Each separate skill hit lands even inside the target's post-hit invulnerability
     * window (a meteor right after a melee hit is not swallowed).
     */
    public static boolean hit(ServerPlayer owner, LivingEntity target, float damage) {
        ServerLevel level = owner.level();
        target.setInvulnerableTime(0);
        // The post-hit window that swallows a second hit is LivingEntity.damageCooldownTime in this version; the line
        // above alone did not reset it, so a skill hit right after a melee hit only dealt the difference.
        target.damageCooldownTime = 0;
        return target.hurtServer(level, owner.damageSources().playerAttack(owner), damage);
    }

    /** Lowers and disables a raised shield (or any blocking item) like an axe hit does. */
    public static void breakGuard(ServerLevel level, LivingEntity target, float seconds) {
        ItemStack blocking = target.getItemBlockingWith();
        if (blocking == null) return;
        BlocksAttacks blocks = blocking.get(DataComponents.BLOCKS_ATTACKS);
        if (blocks != null) blocks.disable(level, target, seconds, blocking);
        target.stopUsingItem();
    }

    /** Top of the ground under {@code at}, searching {@code up} blocks above and {@code down} below; null if none. */
    public static Vec3 groundBelow(ServerLevel level, Vec3 at, int up, int down) {
        BlockPos start = BlockPos.containing(at.x, at.y + up, at.z);
        for (int dy = 0; dy <= up + down; dy++) {
            BlockPos pos = start.below(dy);
            if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
                    && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()) {
                return new Vec3(at.x, pos.getY() + level.getBlockState(pos).getCollisionShape(level, pos).max(net.minecraft.core.Direction.Axis.Y), at.z);
            }
        }
        return null;
    }

    /** Horizontal look direction (never zero). */
    public static Vec3 flatFacing(ServerPlayer player) {
        Vec3 look = player.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0.0, look.z);
        return flat.lengthSqr() < 1.0E-6 ? new Vec3(0, 0, 1) : flat.normalize();
    }

    /** The enemy nearest to {@code near} within {@code range} of the player, or null. */
    public static LivingEntity nearestEnemy(ServerPlayer owner, Vec3 near, double range) {
        return enemiesNear(owner, owner.position(), range).stream()
                .min(Comparator.comparingDouble(e -> e.position().distanceToSqr(near))).orElse(null);
    }
}
