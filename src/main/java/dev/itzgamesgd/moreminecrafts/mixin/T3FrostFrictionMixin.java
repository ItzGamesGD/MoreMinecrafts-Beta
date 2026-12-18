package dev.itzgamesgd.moreminecrafts.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.itzgamesgd.moreminecrafts.special.t3.FrozenSwordItem;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Frozen Sword F (design §2.7 "얼음 마찰(미끄러짐) 완전 무시"): inside the caster's own Absolute Zero glacier domain,
 * ice-like slipperiness (friction > 0.6) is normalized to ordinary ground friction (0.6) for the caster only.
 * Runs on both server and client (synced via {@code FrostDomainClientPayload}).
 */
@Mixin(LivingEntity.class)
abstract class T3FrostFrictionMixin {
    @WrapOperation(method = "travelInAir", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/Block;getFriction()F"))
    private float moreminecrafts$frostDomainNoSlip(Block block, Operation<Float> original) {
        float friction = original.call(block);
        if (friction > 0.6F && (Object) this instanceof Player player && FrozenSwordItem.ignoresIceSlip(player)) {
            return 0.6F;
        }
        return friction;
    }
}
