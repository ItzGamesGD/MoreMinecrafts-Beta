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

    static {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, ModIds.id("basalt_colossus_golem"));
        BASALT_COLOSSUS_GOLEM = Registry.register(BuiltInRegistries.ENTITY_TYPE, key,
                EntityType.Builder.<BasaltColossusGolem>of(BasaltColossusGolem::new, MobCategory.MONSTER)
                        .sized(1.8F, 2.8F).eyeHeight(2.45F).fireImmune().clientTrackingRange(10).noLootTable()
                        .build(key));
    }

    private NewMobEntities() {}

    public static void initialize() {
        FabricDefaultAttributeRegistry.register(BASALT_COLOSSUS_GOLEM, BasaltColossusGolem.createAttributes());
    }
}
