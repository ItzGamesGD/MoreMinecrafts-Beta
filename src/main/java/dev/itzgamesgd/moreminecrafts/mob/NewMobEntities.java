package dev.itzgamesgd.moreminecrafts.mob;

import dev.itzgamesgd.moreminecrafts.core.ModIds;
import dev.itzgamesgd.moreminecrafts.mob.elite.EliteCommand;
import dev.itzgamesgd.moreminecrafts.mob.elite.EliteDefs;
import dev.itzgamesgd.moreminecrafts.mob.elite.EliteMob;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/**
 * Entity types for the sea/nether custom-geometry mob roster. Summon-only (no natural spawns).
 * Stats, actions and skill scripts: {@link EliteDefs}. Drops: data/moreminecrafts/loot_table/entities/.
 */
public final class NewMobEntities {
    public static final EntityType<EliteMob> BASALT_COLOSSUS_GOLEM = type("basalt_colossus_golem", 1.8F, 2.8F, 2.45F, true);
    public static final EntityType<EliteMob> ABYSSAL_CRAB_JUGGERNAUT = type("abyssal_crab_juggernaut", 3.0F, 3.5F, 3.2F, false);
    public static final EntityType<EliteMob> MAGMA_WYRM_GUARD = type("magma_wyrm_guard", 2.0F, 3.0F, 2.6F, true);
    public static final EntityType<EliteMob> CRIMSON_PYRE_EXECUTIONER = type("crimson_pyre_executioner", 1.2F, 2.6F, 2.3F, true);
    public static final EntityType<EliteMob> ABYSSAL_TRIDENT_GUARD = type("abyssal_trident_guard", 1.0F, 2.6F, 2.3F, false);
    public static final EntityType<EliteMob> MAGMA_CORE_SIEGE_GOLEM = type("magma_core_siege_golem", 2.2F, 3.0F, 2.6F, true);
    public static final EntityType<EliteMob> CORAL_CRESTED_HARPOONER = type("coral_crested_harpooner", 1.0F, 2.4F, 2.0F, false);
    public static final EntityType<EliteMob> EMBER_BLAZE_HOUND = type("ember_blaze_hound", 1.3F, 1.6F, 1.3F, true);
    public static final EntityType<EliteMob> PIGLIN_BASTION_EXECUTIONER = type("piglin_bastion_executioner", 1.1F, 2.0F, 1.75F, true);
    public static final EntityType<EliteMob> CRIMSON_NETHER_GOLEM = type("crimson_nether_golem", 1.8F, 2.5F, 2.1F, true);
    public static final EntityType<EliteMob> ABYSSAL_DIVING_BELL_AUTOMATON = type("abyssal_diving_bell_automaton", 1.4F, 2.55F, 2.15F, false);
    public static final EntityType<EliteMob> BASALT_RIFT_MARAUDER = type("basalt_rift_marauder", 1.5F, 2.7F, 2.3F, true);

    /**
     * Elites excluded from the ordinary bestiary (they get their own elite bestiary) and included in contracts as
     * strong targets. Regular roster mobs (harpooner, blaze hound, piglin bastion executioner) count as ordinary.
     */
    public static final java.util.Set<String> ELITE_IDS = java.util.Set.of(
            "moreminecrafts:basalt_colossus_golem", "moreminecrafts:abyssal_crab_juggernaut", "moreminecrafts:magma_wyrm_guard",
            "moreminecrafts:crimson_pyre_executioner", "moreminecrafts:abyssal_trident_guard", "moreminecrafts:magma_core_siege_golem",
            "moreminecrafts:crimson_nether_golem", "moreminecrafts:abyssal_diving_bell_automaton", "moreminecrafts:basalt_rift_marauder");

    /**
     * Boss classification (owner 2026-12-09): a third bestiary category next to ordinary mobs and elites. Bosses leave the
     * ordinary bestiary and are tracked under quest key {@code boss}. Sky Wyvern stays ordinary (owner decision); the Warden
     * is not listed. Vanilla bosses are included so a boss tracker can count them; they were never in the mod-namespace
     * ordinary bestiary.
     */
    public static final java.util.Set<String> BOSS_IDS = java.util.Set.of(
            "moreminecrafts:deep_sea_poseidon", "moreminecrafts:piglin_forgemaster", "moreminecrafts:tomb_guardian",
            "moreminecrafts:immortal_gladiator", "moreminecrafts:crying_obsidian_rift_weaver",
            "moreminecrafts:soul_lantern_ferryman", "moreminecrafts:hydrothermal_prismarine_sea_dragon",
            "minecraft:wither", "minecraft:ender_dragon", "minecraft:elder_guardian");

    private NewMobEntities() {}

    /** The sea species: placed in water by the natural spawner, so they must accept liquid in their spawn box. */
    public static final java.util.Set<String> SEA_IDS = java.util.Set.of(
            "moreminecrafts:abyssal_crab_juggernaut", "moreminecrafts:abyssal_trident_guard",
            "moreminecrafts:coral_crested_harpooner", "moreminecrafts:abyssal_diving_bell_automaton");

    public static boolean isSea(EntityType<?> type) {
        return SEA_IDS.contains(BuiltInRegistries.ENTITY_TYPE.getKey(type).toString());
    }

    public static boolean isElite(EntityType<?> type) {
        return ELITE_IDS.contains(BuiltInRegistries.ENTITY_TYPE.getKey(type).toString());
    }

    public static boolean isBoss(EntityType<?> type) {
        return BOSS_IDS.contains(BuiltInRegistries.ENTITY_TYPE.getKey(type).toString());
    }

    private static EntityType<EliteMob> type(String id, float width, float height, float eye, boolean fireImmune) {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, ModIds.id(id));
        EntityType.Builder<EliteMob> builder = EntityType.Builder.<EliteMob>of(EliteMob::new, MobCategory.MONSTER)
                .sized(width, height).eyeHeight(eye).clientTrackingRange(10);
        if (fireImmune) builder.fireImmune();
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
    }

    public static void initialize() {
        for (EntityType<EliteMob> t : java.util.List.of(BASALT_COLOSSUS_GOLEM, ABYSSAL_CRAB_JUGGERNAUT, MAGMA_WYRM_GUARD,
                CRIMSON_PYRE_EXECUTIONER, ABYSSAL_TRIDENT_GUARD, MAGMA_CORE_SIEGE_GOLEM, CORAL_CRESTED_HARPOONER, EMBER_BLAZE_HOUND,
                PIGLIN_BASTION_EXECUTIONER, CRIMSON_NETHER_GOLEM, ABYSSAL_DIVING_BELL_AUTOMATON, BASALT_RIFT_MARAUDER)) {
            FabricDefaultAttributeRegistry.register(t, EliteDefs.attributes(BuiltInRegistries.ENTITY_TYPE.getKey(t).getPath()));
        }
        EliteCommand.register();
    }
}
