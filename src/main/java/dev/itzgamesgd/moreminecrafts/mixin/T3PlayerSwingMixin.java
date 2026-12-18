package dev.itzgamesgd.moreminecrafts.mixin;

import dev.itzgamesgd.moreminecrafts.special.t3.T3Input;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Intercepts client-initiated main-hand arm swings ({@code swing(MAIN_HAND, false)}, called by vanilla's
 * {@code handleAnimate}) for Poseidon's Spear in-domain dash. Server-initiated item-use swings pass
 * {@code updateSelf = true} and are ignored.
 */
@Mixin(LivingEntity.class)
abstract class T3PlayerSwingMixin {
    @Inject(method = "swing(Lnet/minecraft/world/InteractionHand;Z)V", at = @At("HEAD"))
    private void moreminecrafts$t3MainHandSwing(InteractionHand hand, boolean updateSelf, CallbackInfo ci) {
        if (!updateSelf && hand == InteractionHand.MAIN_HAND
                && (Object) this instanceof ServerPlayer player
                && !player.level().isClientSide()) {
            T3Input.onMainHandSwing(player);
        }
    }
}
