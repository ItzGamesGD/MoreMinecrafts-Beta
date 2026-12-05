package dev.itzgamesgd.moreminecrafts.progression;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.monster.warden.Warden;

/**
 * Chapter 5 A1 ({@code xpq.dim.ancient_city_quiet}, OWNER_DECISIONS sections Z and Z12):
 * loot 3 distinct Ancient City chests without triggering a Sculk Shrieker or awakening a Warden.
 * Activating a shrieker or spawning a nearby Warden resets the player's current quiet streak.
 */
public final class QuestAncientCityQuiet {
    static final String QUIET_COUNTER = "ancient_city_quiet_chests";
    private static final double WARDEN_RADIUS = 48.0D;
    private static final Map<UUID, Set<String>> QUIET_CHESTS = new ConcurrentHashMap<>();

    private QuestAncientCityQuiet() {}

    public static void initialize() {
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof Warden warden && level instanceof ServerLevel serverLevel) {
                for (ServerPlayer player : serverLevel.players()) {
                    if (player.distanceToSqr(warden) <= WARDEN_RADIUS * WARDEN_RADIUS) {
                        onDisturbance(player);
                    }
                }
            }
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                QUIET_CHESTS.remove(handler.player.getUUID()));
    }

    /** Called when an ancient_city or ancient_city_ice_box chest generates loot for this player. */
    static ResearchProgressState chestLooted(ServerPlayer player, ResearchProgressState state, String containerKey) {
        if (player == null || containerKey == null) return state;
        Set<String> chests = QUIET_CHESTS.computeIfAbsent(player.getUUID(), ignored -> ConcurrentHashMap.newKeySet());
        if (!chests.add(containerKey)) return state;
        return QuestRules.seedCounter(state, QUIET_COUNTER, chests.size());
    }

    public static void chestLooted(ServerPlayer player, String containerKey) {
        if (player == null || containerKey == null) return;
        ResearchProgressState before = KnowledgeRuntime.state(player);
        ResearchProgressState next = chestLooted(player, before, containerKey);
        if (!next.equals(before)) {
            KnowledgeRuntime.updateState(player, next);
            XpQuestTracking.reconcile(player);
        }
    }

    /** Called when a Sculk Shrieker activates for this player or a nearby Warden awakens. */
    public static void onDisturbance(ServerPlayer player) {
        if (player == null) return;
        QUIET_CHESTS.remove(player.getUUID());
    }

    static int activeStreak(ServerPlayer player) {
        Set<String> chests = QUIET_CHESTS.get(player.getUUID());
        return chests == null ? 0 : chests.size();
    }
}
