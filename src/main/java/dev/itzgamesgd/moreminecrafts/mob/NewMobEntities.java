package dev.itzgamesgd.moreminecrafts.mob;

import dev.itzgamesgd.moreminecrafts.core.ModIds;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** Entity types for the sea/nether custom-geometry mob roster. Currently preview stubs only (see each class). */
public final class NewMobEntities {
    public static final EntityType<BasaltColossusGolem> BASALT_COLOSSUS_GOLEM;
    public static final EntityType<PreviewMonster> ABYSSAL_CRAB_JUGGERNAUT;
    public static final EntityType<PreviewMonster> MAGMA_WYRM_GUARD;
    public static final EntityType<PreviewMonster> CRIMSON_PYRE_EXECUTIONER;
    public static final EntityType<PreviewMonster> ABYSSAL_TRIDENT_GUARD;
    public static final EntityType<PreviewMonster> MAGMA_CORE_SIEGE_GOLEM;
    public static final EntityType<PreviewMonster> CORAL_CRESTED_HARPOONER;
    public static final EntityType<PreviewMonster> EMBER_BLAZE_HOUND;

    static {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, ModIds.id("basalt_colossus_golem"));
        BASALT_COLOSSUS_GOLEM = Registry.register(BuiltInRegistries.ENTITY_TYPE, key,
                EntityType.Builder.<BasaltColossusGolem>of(BasaltColossusGolem::new, MobCategory.MONSTER)
                        .sized(1.8F, 2.8F).eyeHeight(2.45F).fireImmune().clientTrackingRange(10).noLootTable()
                        .build(key));
        ResourceKey<EntityType<?>> crabKey = ResourceKey.create(Registries.ENTITY_TYPE, ModIds.id("abyssal_crab_juggernaut"));
        ABYSSAL_CRAB_JUGGERNAUT = Registry.register(BuiltInRegistries.ENTITY_TYPE, crabKey,
                EntityType.Builder.<PreviewMonster>of(PreviewMonster::new, MobCategory.MONSTER)
                        .sized(3.0F, 3.5F).eyeHeight(3.2F).clientTrackingRange(10).noLootTable().build(crabKey));
        ResourceKey<EntityType<?>> wyrmKey = ResourceKey.create(Registries.ENTITY_TYPE, ModIds.id("magma_wyrm_guard"));
        MAGMA_WYRM_GUARD = Registry.register(BuiltInRegistries.ENTITY_TYPE, wyrmKey,
                EntityType.Builder.<PreviewMonster>of(PreviewMonster::new, MobCategory.MONSTER)
                        .sized(2.0F, 3.0F).eyeHeight(2.6F).fireImmune().clientTrackingRange(10).noLootTable().build(wyrmKey));
        ResourceKey<EntityType<?>> execKey = ResourceKey.create(Registries.ENTITY_TYPE, ModIds.id("crimson_pyre_executioner"));
        CRIMSON_PYRE_EXECUTIONER = Registry.register(BuiltInRegistries.ENTITY_TYPE, execKey,
                EntityType.Builder.<PreviewMonster>of(PreviewMonster::new, MobCategory.MONSTER)
                        .sized(1.2F, 2.6F).eyeHeight(2.3F).fireImmune().clientTrackingRange(10).noLootTable().build(execKey));
        ResourceKey<EntityType<?>> tridentKey = ResourceKey.create(Registries.ENTITY_TYPE, ModIds.id("abyssal_trident_guard"));
        ABYSSAL_TRIDENT_GUARD = Registry.register(BuiltInRegistries.ENTITY_TYPE, tridentKey,
                EntityType.Builder.<PreviewMonster>of(PreviewMonster::new, MobCategory.MONSTER)
                        .sized(1.0F, 2.6F).eyeHeight(2.3F).clientTrackingRange(10).noLootTable().build(tridentKey));
        ResourceKey<EntityType<?>> magma_core_siege_golemKey = ResourceKey.create(Registries.ENTITY_TYPE, ModIds.id("magma_core_siege_golem"));
        MAGMA_CORE_SIEGE_GOLEM = Registry.register(BuiltInRegistries.ENTITY_TYPE, magma_core_siege_golemKey,
                EntityType.Builder.<PreviewMonster>of(PreviewMonster::new, MobCategory.MONSTER)
                        .sized(2.2F, 3.0F).eyeHeight(2.6F).fireImmune().clientTrackingRange(10).noLootTable().build(magma_core_siege_golemKey));
        ResourceKey<EntityType<?>> coral_crested_harpoonerKey = ResourceKey.create(Registries.ENTITY_TYPE, ModIds.id("coral_crested_harpooner"));
        CORAL_CRESTED_HARPOONER = Registry.register(BuiltInRegistries.ENTITY_TYPE, coral_crested_harpoonerKey,
                EntityType.Builder.<PreviewMonster>of(PreviewMonster::new, MobCategory.MONSTER)
                        .sized(1.0F, 2.4F).eyeHeight(2.0F).clientTrackingRange(10).noLootTable().build(coral_crested_harpoonerKey));
        ResourceKey<EntityType<?>> ember_blaze_houndKey = ResourceKey.create(Registries.ENTITY_TYPE, ModIds.id("ember_blaze_hound"));
        EMBER_BLAZE_HOUND = Registry.register(BuiltInRegistries.ENTITY_TYPE, ember_blaze_houndKey,
                EntityType.Builder.<PreviewMonster>of(PreviewMonster::new, MobCategory.MONSTER)
                        .sized(1.3F, 1.6F).eyeHeight(1.3F).fireImmune().clientTrackingRange(10).noLootTable().build(ember_blaze_houndKey));
    }

    private NewMobEntities() {}

    public static void initialize() {
        FabricDefaultAttributeRegistry.register(BASALT_COLOSSUS_GOLEM, BasaltColossusGolem.createAttributes());
        // Placeholder preview attributes, not approved design values.
        FabricDefaultAttributeRegistry.register(ABYSSAL_CRAB_JUGGERNAUT, PreviewMonster.createAttributes(95.0, 9.0, 0.23, 0.8));
        FabricDefaultAttributeRegistry.register(MAGMA_WYRM_GUARD, PreviewMonster.createAttributes(110.0, 9.0, 0.29, 0.75));
        FabricDefaultAttributeRegistry.register(CRIMSON_PYRE_EXECUTIONER, PreviewMonster.createAttributes(100.0, 10.0, 0.28, 0.65));
        FabricDefaultAttributeRegistry.register(ABYSSAL_TRIDENT_GUARD, PreviewMonster.createAttributes(75.0, 7.0, 0.28, 0.5));
        FabricDefaultAttributeRegistry.register(MAGMA_CORE_SIEGE_GOLEM, PreviewMonster.createAttributes(130.0, 11.0, 0.21, 0.9));
        FabricDefaultAttributeRegistry.register(CORAL_CRESTED_HARPOONER, PreviewMonster.createAttributes(26.0, 4.0, 0.26, 0.0));
        FabricDefaultAttributeRegistry.register(EMBER_BLAZE_HOUND, PreviewMonster.createAttributes(28.0, 5.0, 0.31, 0.0));
    }
}
