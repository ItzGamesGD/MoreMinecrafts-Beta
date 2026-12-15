package dev.itzgamesgd.moreminecrafts.mixin;

import dev.itzgamesgd.moreminecrafts.special.t3.SolarisItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Holy Sword Solaris passive (design §2.5): the wielder's fall damage is reduced. */
@Mixin(LivingEntity.class)
abstract class T3FallDamageMixin {
    @ModifyVariable(method = "causeFallDamage", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private float moreminecrafts$solarisFallGuard(float multiplier) {
        if ((Object) this instanceof ServerPlayer player) return multiplier * SolarisItem.fallDamageMultiplier(player);
        return multiplier;
    }
}
