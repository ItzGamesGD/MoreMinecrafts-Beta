package dev.itzgamesgd.moreminecrafts.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.itzgamesgd.moreminecrafts.client.t3.PoseidonFlightPoseClient;
import dev.itzgamesgd.moreminecrafts.client.t3.T3PoseidonFlightState;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Renders players flying toward their thrown Poseidon's Spear in a slightly prone forward-leaning pose (design §2.2),
 * completely avoiding vanilla Riptide's body spin animation.
 */
@Mixin(LivingEntityRenderer.class)
abstract class T3PoseidonFlightRendererMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V",
            at = @At("RETURN"))
    private void moreminecrafts$extractPoseidonFlight(LivingEntity entity, LivingEntityRenderState state,
                                                      float partialTick, CallbackInfo ci) {
        ((T3PoseidonFlightState) state).moreminecrafts$setPoseidonFlight(PoseidonFlightPoseClient.isFlying(entity.getId()));
    }

    @Inject(method = "setupRotations", at = @At("RETURN"))
    private void moreminecrafts$applyPoseidonFlightLean(LivingEntityRenderState state, PoseStack poseStack,
                                                        float bodyRot, float scale, CallbackInfo ci) {
        if (((T3PoseidonFlightState) state).moreminecrafts$isPoseidonFlight()) {
            poseStack.rotateDegrees(Axis.XP, -40.0F);
        }
    }
}
