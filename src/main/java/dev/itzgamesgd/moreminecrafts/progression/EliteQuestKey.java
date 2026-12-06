package dev.itzgamesgd.moreminecrafts.progression;

import dev.itzgamesgd.moreminecrafts.mob.NewMobEntities;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;

/**
 * Monster-type filter for distinct-species trackers. Key {@code elite} selects the six elites (elite bestiary, event
 * quests). Any other key selects a namespace for the ordinary bestiary, which never includes elites. A blank key means
 * every non-elite monster.
 */
public final class EliteQuestKey {
    public static final String ELITE = "elite";

    private EliteQuestKey() {}

    public static boolean matches(String key, EntityType<?> type) {
        if (ELITE.equals(key)) return NewMobEntities.isElite(type);
        if (NewMobEntities.isElite(type)) return false;
        if (key == null || key.isBlank()) return true;
        return BuiltInRegistries.ENTITY_TYPE.getKey(type).getNamespace().equals(key);
    }
}
