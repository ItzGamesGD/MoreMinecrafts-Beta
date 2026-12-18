package dev.itzgamesgd.moreminecrafts.client.t3;

import dev.itzgamesgd.moreminecrafts.special.t3.FrozenSwordItem;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

/**
 * Client-side mirror of the local player's active Frozen Sword Absolute Zero glacier domain bounds, used by
 * {@code T3FrostFrictionMixin} so the caster experiences zero ice slipperiness on the client as well as the server.
 */
public final class FrostDomainClient {
    private static volatile boolean active;
    private static volatile int cx, cy, cz, radius;

    private FrostDomainClient() {}

    public static void update(boolean isActive, int x, int y, int z, int r) {
        active = isActive;
        cx = x;
        cy = y;
        cz = z;
        radius = r;
    }

    public static void clear() {
        active = false;
    }

    public static boolean ignoresIceSlip(Player player) {
        if (!active) return false;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != player) return false;
        double dx = player.getX() - (cx + 0.5);
        double dz = player.getZ() - (cz + 0.5);
        double dy = Math.abs(player.getY() - cy);
        return dx * dx + dz * dz <= (double) radius * radius && dy <= FrozenSwordItem.Tuning.DOMAIN_HALF_HEIGHT;
    }
}
