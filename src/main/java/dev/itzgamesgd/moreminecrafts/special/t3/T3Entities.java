package dev.itzgamesgd.moreminecrafts.special.t3;

import dev.itzgamesgd.moreminecrafts.core.ModIds;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** Entity types belonging exclusively to T3 Special weapons (separate from boss entities). */
public final class T3Entities {
    private T3Entities() {}

    /** Never-saved thrown spear entity for Poseidon's Spear (right-click throw & in-domain 8-way volley). */
    public static final EntityType<PoseidonSpearProjectile> POSEIDON_SPEAR = register("t3_poseidon_spear",
            EntityType.Builder.<PoseidonSpearProjectile>of(PoseidonSpearProjectile::new, MobCategory.MISC)
                    .sized(0.5F, 0.5F).clientTrackingRange(8).updateInterval(1).noSave().noSummon().noLootTable());

    private static <T extends Entity> EntityType<T> register(String path, EntityType.Builder<T> builder) {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, ModIds.id(path));
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
    }

    static void initialize() {
        // Class loading registers the static EntityType constants above.
    }
}
