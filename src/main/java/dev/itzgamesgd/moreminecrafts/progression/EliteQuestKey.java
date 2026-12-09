package dev.itzgamesgd.moreminecrafts.progression;

import dev.itzgamesgd.moreminecrafts.mob.NewMobEntities;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;

/**
 * Monster-type filter for distinct-species trackers. Key {@code elite} selects the elites (elite bestiary, event
 * quests); key {@code boss} selects the bosses (boss bestiary, owner 2026-12-09). Any other non-blank key selects a
 * namespace for the ordinary bestiary, which never includes elites or bosses. A blank key means every non-elite monster
 * and is used for raw kill totals (hostile_*), so bosses still count there.
 */
public final class EliteQuestKey {
    public static final String ELITE = "elite";
    public static final String BOSS = "boss";

    private EliteQuestKey() {}

    public static boolean matches(String key, EntityType<?> type) {
        if (ELITE.equals(key)) return NewMobEntities.isElite(type);
        if (BOSS.equals(key)) return NewMobEntities.isBoss(type);
        if (NewMobEntities.isElite(type)) return false;
        if (key == null || key.isBlank()) return true;
        if (NewMobEntities.isBoss(type)) return false;
        return BuiltInRegistries.ENTITY_TYPE.getKey(type).getNamespace().equals(key);
    }
}
