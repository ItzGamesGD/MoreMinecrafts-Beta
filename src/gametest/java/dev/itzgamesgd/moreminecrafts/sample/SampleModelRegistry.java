package dev.itzgamesgd.moreminecrafts.sample;

import dev.itzgamesgd.moreminecrafts.core.ModIds;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;

/**
 * Registers one preview entity per {@link SampleModelCatalog} entry. Wired into the capture run only (workflow rewrites the
 * gametest fabric.mod.json), so it never exists in the shipped mod or in any other test run.
 */
public final class SampleModelRegistry implements ModInitializer {
    public static final List<EntityType<SampleModelMob>> TYPES = new ArrayList<>();
    public static final List<SampleModelCatalog.Entry> ENTRIES = SampleModelCatalog.load();

    @Override
    public void onInitialize() {
        for (SampleModelCatalog.Entry entry : ENTRIES) {
            ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, ModIds.id(entry.key()));
            EntityType<SampleModelMob> type = Registry.register(BuiltInRegistries.ENTITY_TYPE, key,
                    EntityType.Builder.<SampleModelMob>of(SampleModelMob::new, MobCategory.MISC)
                            .sized(entry.width(), entry.height()).noSave().clientTrackingRange(16).build(key));
            FabricDefaultAttributeRegistry.register(type, Mob.createMobAttributes());
            TYPES.add(type);
        }
    }
}
