package dev.itzgamesgd.moreminecrafts.progression;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerPlayer;

/**
 * xpq.exp.parachute_landing: after deploying a parachute in the air, land at least 60 blocks lower without taking
 * any damage in between. One deployment is tracked per player and dropped on landing, damage or disconnect.
 */
public final class QuestParachuteLanding {
    static final String LANDINGS = "parachute_safe_landings";
    static final double MIN_DROP = 60.0D;
    private static final Map<UUID, Deployment> ACTIVE = new HashMap<>();

    private record Deployment(double startY, boolean damaged) {}

    private QuestParachuteLanding() {}

    static void initialize() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (ACTIVE.isEmpty()) return;
            for (ServerPlayer player : server.getPlayerList().getPlayers())
                if (ACTIVE.containsKey(player.getUUID()) && player.onGround()) landed(player);
        });
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damageTaken, blocked) -> {
            if (damageTaken > 0.0F && entity instanceof ServerPlayer player) damaged(player);
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> ACTIVE.remove(handler.player.getUUID()));
    }

    /** Called when a parachute is deployed in mid-air. A new deployment replaces an older one. */
    public static void deployed(ServerPlayer player) {
        ACTIVE.put(player.getUUID(), new Deployment(player.getY(), false));
    }

    static void damaged(ServerPlayer player) {
        ACTIVE.computeIfPresent(player.getUUID(), (id, deployment) -> new Deployment(deployment.startY(), true));
    }

    /** Ends the deployment; a long enough, undamaged descent counts once. */
    static void landed(ServerPlayer player) {
        Deployment deployment = ACTIVE.remove(player.getUUID());
        if (deployment == null || deployment.damaged()) return;
        if (deployment.startY() - player.getY() >= MIN_DROP) XpQuestTracking.addCounter(player, LANDINGS, 1);
    }
}
