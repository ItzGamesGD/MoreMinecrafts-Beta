package dev.itzgamesgd.moreminecrafts.mixin;

import dev.itzgamesgd.moreminecrafts.progression.XpQuestTracking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.FireworkRocketItem;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Chapter 3 V2: counts firework rocket boosts triggered while fall-flying with an Elytra. */
@Mixin(FireworkRocketItem.class)
abstract class QuestFireworkFlightMixin {
    @Inject(method = "use(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/InteractionResult;",
            at = @At("RETURN"))
    private void moreminecrafts$countElytraRocketBoost(Level level, Player player, InteractionHand hand,
            CallbackInfoReturnable<InteractionResult> cir) {
        if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer
                && serverPlayer.isFallFlying() && cir.getReturnValue().consumesAction()) {
            XpQuestTracking.addCounter(serverPlayer, "elytra_rocket_boosts", 1);
            XpQuestTracking.reconcile(serverPlayer);
        }
    }
}
