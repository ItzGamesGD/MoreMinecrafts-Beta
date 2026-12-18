package dev.itzgamesgd.moreminecrafts.client.t3;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Client-side tracker of players currently flying toward their thrown Poseidon's Spear (T3 design §2.2: slightly
 * forward-leaning pose without vanilla Riptide's spin animation). Visible to both the caster and nearby players.
 */
public final class PoseidonFlightPoseClient {
    private static final Set<Integer> FLYING_ENTITIES = ConcurrentHashMap.newKeySet();

    private PoseidonFlightPoseClient() {}

    public static void setFlying(int entityId, boolean flying) {
        if (flying) FLYING_ENTITIES.add(entityId);
        else FLYING_ENTITIES.remove(entityId);
    }

    public static boolean isFlying(int entityId) {
        return FLYING_ENTITIES.contains(entityId);
    }

    public static void clear() {
        FLYING_ENTITIES.clear();
    }
}
