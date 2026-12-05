package dev.itzgamesgd.moreminecrafts.mixin;

import dev.itzgamesgd.moreminecrafts.progression.QuestAncientCityQuiet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.SculkShriekerBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Resets a player's quiet Ancient City streak (Chapter 5 A1) when they trigger a Sculk Shrieker. */
@Mixin(SculkShriekerBlockEntity.class)
abstract class QuestSculkShriekerMixin {
    @Inject(method = "shriek", at = @At("HEAD"))
    private void moreminecrafts$onShriek(ServerLevel level, Entity sourceEntity, CallbackInfo ci) {
        if (sourceEntity instanceof ServerPlayer player) {
            QuestAncientCityQuiet.onDisturbance(player);
        }
    }
}
