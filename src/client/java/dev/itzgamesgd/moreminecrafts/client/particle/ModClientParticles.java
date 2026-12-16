package dev.itzgamesgd.moreminecrafts.client.particle;

import dev.itzgamesgd.moreminecrafts.registry.ModParticles;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.minecraft.client.particle.EndRodParticle;

/** Client-side sprite providers for the 8 custom 32x32 4-frame boss VFX particles. */
public final class ModClientParticles {
    private ModClientParticles() {}

    public static void registerAll() {
        ParticleProviderRegistry reg = ParticleProviderRegistry.getInstance();
        reg.register(ModParticles.RIFT_SPARK, EndRodParticle.Provider::new);
        reg.register(ModParticles.CRYING_OBSIDIAN_DROP, EndRodParticle.Provider::new);
        reg.register(ModParticles.GRAVITY_RUNE, EndRodParticle.Provider::new);
        reg.register(ModParticles.RIFT_STEAM, EndRodParticle.Provider::new);
        reg.register(ModParticles.SOUL_EMBER, EndRodParticle.Provider::new);
        reg.register(ModParticles.SOUL_RING_GLYPH, EndRodParticle.Provider::new);
        reg.register(ModParticles.SOUL_PILLAR_WISP, EndRodParticle.Provider::new);
        reg.register(ModParticles.HYDRO_BUBBLE, EndRodParticle.Provider::new);
    }
}
