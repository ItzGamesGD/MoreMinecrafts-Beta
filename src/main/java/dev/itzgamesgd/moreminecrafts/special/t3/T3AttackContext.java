package dev.itzgamesgd.moreminecrafts.special.t3;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/**
 * Facts about the melee swing being processed, captured at the start of {@code Player.attack} (by
 * {@code T3PlayerAttackMixin}) before vanilla resets the attack-strength timer. Item {@code hurtEnemy} code of T3 weapons
 * reads them on the same call stack.
 */
public final class T3AttackContext {
    private static final ThreadLocal<Swing> CURRENT = new ThreadLocal<>();
    /** Game time of each player's last melee hit that landed on a mob (any weapon). Swings that hit nothing do not count. */
    private static final Map<UUID, Long> LAST_MOB_HIT = new ConcurrentHashMap<>();
    /** Game time of each player's last {@code Player.attack} call (for distinguishing air swings from melee clicks). */
    private static final Map<UUID, Long> LAST_ATTACK_TICK = new ConcurrentHashMap<>();
    /** Players currently mining a block (between START_DESTROY_BLOCK and ABORT/STOP_DESTROY_BLOCK). */
    private static final java.util.Set<UUID> DIGGING = ConcurrentHashMap.newKeySet();
    /** Game time of each player's last block-dig action packet (also catches instant-break ticks). */
    private static final Map<UUID, Long> LAST_DIG_TICK = new ConcurrentHashMap<>();

    private T3AttackContext() {}

    /**
     * @param fullStrength attack-strength scale above 0.9 (vanilla's full-strength rule)
     * @param ticksSinceLastMobHit ticks since this player's previous melee hit on a mob (design §2.3 "10초 이내 타격한 몹")
     */
    public record Swing(boolean fullStrength, boolean jumpCritical, long ticksSinceLastMobHit, @Nullable Entity target) {
        /**
         * True when {@code hit} is the entity this swing was aimed at (or the parent of the dragon part it hit), false
         * for the extra targets of a sweep, which vanilla also passes through the item's {@code hurtEnemy}.
         */
        public boolean isMainTarget(Entity hit) {
            if (target == null) return false;
            if (target == hit) return true;
            return target instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragonPart part && part.parentMob == hit;
        }
    }

    public static void begin(Player player, boolean fullStrength, boolean jumpCritical, Entity target) {
        long now = player.level().getGameTime();
        LAST_ATTACK_TICK.put(player.getUUID(), now);
        Long last = LAST_MOB_HIT.get(player.getUUID());
        CURRENT.set(new Swing(fullStrength, jumpCritical, last == null ? Long.MAX_VALUE : now - last, target));
    }

    /**
     * Ends the swing. Only a hit that landed on a mob refreshes the idle timer: players, armor stands, other non-mob targets and
     * swings that dealt no hit (blocked by invulnerability, cancelled) leave it as it was.
     */
    public static void end(Player player, Entity target) {
        CURRENT.remove();
        if (landedOnMob(player, target)) LAST_MOB_HIT.put(player.getUUID(), player.level().getGameTime());
    }

    /** True when {@code player} ran {@code Player.attack} on the current game tick. */
    public static boolean attackedThisTick(Player player) {
        Long tick = LAST_ATTACK_TICK.get(player.getUUID());
        return tick != null && tick == player.level().getGameTime();
    }

    /** Records vanilla block-digging actions so mining swings do not trigger Poseidon's domain air-swing dash. */
    public static void recordBlockDig(Player player, boolean starting) {
        UUID id = player.getUUID();
        LAST_DIG_TICK.put(id, player.level().getGameTime());
        if (starting) DIGGING.add(id);
        else DIGGING.remove(id);
    }

    /** True while the player is mining a block or received a dig action on this tick. */
    public static boolean isBlockDigSwing(Player player) {
        UUID id = player.getUUID();
        if (DIGGING.contains(id)) return true;
        Long tick = LAST_DIG_TICK.get(id);
        return tick != null && tick == player.level().getGameTime();
    }

    /** Drops per-player transient swing/dig tracking on disconnect, death or dimension change. */
    public static void clearPlayer(UUID playerId) {
        LAST_ATTACK_TICK.remove(playerId);
        DIGGING.remove(playerId);
        LAST_DIG_TICK.remove(playerId);
    }

    /** Drops all transient swing/dig tracking on server stop. */
    public static void clearAllTransient() {
        LAST_ATTACK_TICK.clear();
        DIGGING.clear();
        LAST_DIG_TICK.clear();
    }

    /** True when {@code target} is a mob (not a player or an armor stand) that this player just hurt (this tick). */
    static boolean landedOnMob(Player player, Entity target) {
        return target instanceof Mob living
                && living.getLastHurtByMob() == player
                && living.getLastHurtByMobTimestamp() == living.tickCount;
    }

    /** The swing in progress, or a non-critical, partial swing when called outside {@code Player.attack}. */
    public static Swing current() {
        Swing s = CURRENT.get();
        return s != null ? s : new Swing(false, false, 0L, null);
    }

    /** Test seam: pretend the player's last mob hit was at {@code gameTime}. */
    public static void setLastMobHit(Player player, long gameTime) {
        LAST_MOB_HIT.put(player.getUUID(), gameTime);
    }
}
