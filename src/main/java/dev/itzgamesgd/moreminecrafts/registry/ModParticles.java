package dev.itzgamesgd.moreminecrafts.registry;

import dev.itzgamesgd.moreminecrafts.core.ModIds;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;

/** Custom 32x32 4-frame VFX particle types for Phase 3/4 bosses. */
public final class ModParticles {
    public static final SimpleParticleType RIFT_SPARK = register("rift_spark");
    public static final SimpleParticleType CRYING_OBSIDIAN_DROP = register("crying_obsidian_drop");
    public static final SimpleParticleType GRAVITY_RUNE = register("gravity_rune");
    public static final SimpleParticleType RIFT_STEAM = register("rift_steam");
    public static final SimpleParticleType SOUL_EMBER = register("soul_ember");
    public static final SimpleParticleType SOUL_RING_GLYPH = register("soul_ring_glyph");
    public static final SimpleParticleType SOUL_PILLAR_WISP = register("soul_pillar_wisp");
    public static final SimpleParticleType HYDRO_BUBBLE = register("hydro_bubble");

    private ModParticles() {}

    private static SimpleParticleType register(String id) {
        return Registry.register(BuiltInRegistries.PARTICLE_TYPE, ModIds.id(id), FabricParticleTypes.simple(true));
    }

    public static void initialize() {
        // Class load triggers static registration.
    }
}
