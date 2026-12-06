package dev.itzgamesgd.moreminecrafts.mixin;

import dev.itzgamesgd.moreminecrafts.progression.XpQuestTracking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.consume_effects.TeleportRandomlyConsumeEffect;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Chapter 3 E3: counts only server-side chorus-fruit random teleports that succeed. */
@Mixin(TeleportRandomlyConsumeEffect.class)
abstract class QuestChorusTeleportMixin {
    @Inject(method = "apply(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/LivingEntity;)Z",
            at = @At("RETURN"))
    private void moreminecrafts$countSuccessfulTeleport(Level level, ItemStack stack, LivingEntity user,
            CallbackInfoReturnable<Boolean> cir) {
        if (!Boolean.TRUE.equals(cir.getReturnValue())) return;
        if (!level.isClientSide() && user instanceof ServerPlayer player) {
            XpQuestTracking.addCounter(player, "chorus_teleports", 1);
            XpQuestTracking.reconcile(player);
        }
    }
}
