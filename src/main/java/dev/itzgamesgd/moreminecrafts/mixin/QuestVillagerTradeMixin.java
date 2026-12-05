package dev.itzgamesgd.moreminecrafts.mixin;

import dev.itzgamesgd.moreminecrafts.progression.QuestVillagerTrade;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.trading.MerchantOffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Records villager professions, master trades, cartographer levels, and map trades when a trade completes. */
@Mixin(AbstractVillager.class)
abstract class QuestVillagerTradeMixin {
    @Inject(method = "notifyTrade", at = @At("TAIL"))
    private void moreminecrafts$recordVillagerTrade(MerchantOffer offer, CallbackInfo ci) {
        AbstractVillager self = (AbstractVillager) (Object) this;
        if (!self.level().isClientSide()
                && self instanceof Villager villager
                && self.getTradingPlayer() instanceof ServerPlayer player) {
            QuestVillagerTrade.onTrade(player, villager, offer);
        }
    }
}
