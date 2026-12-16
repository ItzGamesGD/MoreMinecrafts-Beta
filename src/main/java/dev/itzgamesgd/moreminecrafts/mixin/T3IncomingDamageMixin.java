package dev.itzgamesgd.moreminecrafts.mixin;

import dev.itzgamesgd.moreminecrafts.special.t3.MoonlitAfterglowItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Moonlit Afterglow passive (design §2.6 "짧은 피해 경감"): a short damage reduction right after each hit. */
@Mixin(Player.class)
abstract class T3IncomingDamageMixin {
    @ModifyVariable(method = "actuallyHurt", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private float moreminecrafts$moonlitMitigation(float damage) {
        if ((Object) this instanceof ServerPlayer player) return damage * MoonlitAfterglowItem.incomingDamageMultiplier(player);
        return damage;
    }
}
