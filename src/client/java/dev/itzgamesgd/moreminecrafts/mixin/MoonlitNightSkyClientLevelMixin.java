package dev.itzgamesgd.moreminecrafts.mixin;

import dev.itzgamesgd.moreminecrafts.client.t3.MoonlitNightSkyClient;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.attribute.EnvironmentAttributeSystem;
import net.minecraft.world.attribute.EnvironmentAttributes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Adds the caster-only Moonlit night-sky blend as the last sky layers of the client level (visual only). */
@Mixin(ClientLevel.class)
abstract class MoonlitNightSkyClientLevelMixin {
    @Inject(method = "addEnvironmentAttributeLayers", at = @At("RETURN"))
    private void moreminecrafts$moonlitNightSky(EnvironmentAttributeSystem.Builder builder,
                                                CallbackInfoReturnable<EnvironmentAttributeSystem.Builder> cir) {
        builder.addTimeBasedLayer(EnvironmentAttributes.SUN_ANGLE, (value, tick) -> MoonlitNightSkyClient.sunAngle(value));
        builder.addTimeBasedLayer(EnvironmentAttributes.MOON_ANGLE, (value, tick) -> MoonlitNightSkyClient.moonAngle(value));
        builder.addTimeBasedLayer(EnvironmentAttributes.STAR_ANGLE, (value, tick) -> MoonlitNightSkyClient.starAngle(value));
        builder.addTimeBasedLayer(EnvironmentAttributes.STAR_BRIGHTNESS, (value, tick) -> MoonlitNightSkyClient.starBrightness(value));
        builder.addTimeBasedLayer(EnvironmentAttributes.SKY_COLOR, (value, tick) -> MoonlitNightSkyClient.skyColor(value));
    }
}
