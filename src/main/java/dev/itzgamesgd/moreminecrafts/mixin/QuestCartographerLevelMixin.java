package dev.itzgamesgd.moreminecrafts.mixin;

import dev.itzgamesgd.moreminecrafts.progression.QuestVillagerTrade;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerData;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Observes cartographer level when a player interacts or while a villager levels up during trade. */
@Mixin(Villager.class)
abstract class QuestCartographerLevelMixin {
    @Inject(method = "mobInteract", at = @At("RETURN"))
    private void moreminecrafts$observeCartographerInteract(Player player, InteractionHand hand,
                                                            CallbackInfoReturnable<InteractionResult> cir) {
        Villager self = (Villager) (Object) this;
        if (!self.level().isClientSide() && player instanceof ServerPlayer serverPlayer) {
            QuestVillagerTrade.observeCartographer(serverPlayer, self);
        }
    }

    @Inject(method = "setVillagerData", at = @At("TAIL"))
    private void moreminecrafts$observeCartographerData(VillagerData data, CallbackInfo ci) {
        Villager self = (Villager) (Object) this;
        if (!self.level().isClientSide() && self.getTradingPlayer() instanceof ServerPlayer serverPlayer) {
            QuestVillagerTrade.observeCartographer(serverPlayer, self);
        }
    }
}
