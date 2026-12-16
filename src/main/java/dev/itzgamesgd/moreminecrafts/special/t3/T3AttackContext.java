package dev.itzgamesgd.moreminecrafts.special.t3;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.entity.player.Player;

/**
 * Facts about the melee swing being processed, captured at the start of {@code Player.attack} (by
 * {@code T3PlayerAttackMixin}) before vanilla resets the attack-strength timer. Item {@code hurtEnemy} code of T3 weapons
 * reads them on the same call stack.
 */
public final class T3AttackContext {
    private static final ThreadLocal<Swing> CURRENT = new ThreadLocal<>();
    /** Game time of each player's previous melee swing at an entity (any weapon). */
    private static final Map<UUID, Long> LAST_SWING = new ConcurrentHashMap<>();

    private T3AttackContext() {}

    /** @param fullStrength attack-strength scale above 0.9 (vanilla's full-strength rule) */
    public record Swing(boolean fullStrength, boolean jumpCritical, long ticksSincePreviousSwing) {}

    public static void begin(Player player, boolean fullStrength, boolean jumpCritical) {
        long now = player.level().getGameTime();
        Long last = LAST_SWING.get(player.getUUID());
        CURRENT.set(new Swing(fullStrength, jumpCritical, last == null ? Long.MAX_VALUE : now - last));
    }

    public static void end(Player player) {
        CURRENT.remove();
        LAST_SWING.put(player.getUUID(), player.level().getGameTime());
    }

    /** The swing in progress, or a non-critical, partial swing when called outside {@code Player.attack}. */
    public static Swing current() {
        Swing s = CURRENT.get();
        return s != null ? s : new Swing(false, false, 0L);
    }

    /** Test seam: pretend the player's last swing was at {@code gameTime}. */
    public static void setLastSwing(Player player, long gameTime) {
        LAST_SWING.put(player.getUUID(), gameTime);
    }
}
