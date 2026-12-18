package dev.itzgamesgd.moreminecrafts.mixin;

import dev.itzgamesgd.moreminecrafts.special.t3.T3Input;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** T3 F key: the server takes vanilla's swap-hands action while a T3 weapon is in the main hand. */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class T3SwapHandsMixin {
    @Shadow public ServerPlayer player;

    @Shadow public abstract boolean hasClientLoaded();

    @Inject(method = "handlePlayerAction", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/server/level/ServerLevel;)V"),
            cancellable = true)
    private void moreminecrafts$t3FKey(ServerboundPlayerActionPacket packet, CallbackInfo ci) {
        if (this.hasClientLoaded()) {
            T3Input.onBlockAction(this.player, packet.getAction());
            if (packet.getAction() == ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND
                    && T3Input.onSwapHands(this.player)) {
                ci.cancel();
            }
        }
    }

    @Inject(method = "handleAnimate", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/server/level/ServerLevel;)V"))
    private void moreminecrafts$t3MainHandSwing(net.minecraft.network.protocol.game.ServerboundSwingPacket packet, CallbackInfo ci) {
        if (this.hasClientLoaded() && packet.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND) {
            T3Input.onMainHandSwing(this.player);
        }
    }
}
