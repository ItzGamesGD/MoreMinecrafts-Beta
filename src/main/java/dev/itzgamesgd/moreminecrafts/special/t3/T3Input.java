package dev.itzgamesgd.moreminecrafts.special.t3;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * F-key input of the T3 weapons (design §1.2, Paper's {@code PlayerSwapHandItemsEvent} prototype).
 *
 * <p>There is no extra key binding: the server intercepts vanilla's swap-hands action
 * ({@code ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND}), so whatever key the player bound to
 * "Swap Item With Offhand" is the T3 skill key. Only when the main hand holds a T3 weapon is the swap cancelled and
 * the weapon's F skill started instead; in every other case vanilla swaps as usual.</p>
 */
public final class T3Input {
    private T3Input() {}

    /** @return true when the swap was taken by a T3 weapon (vanilla must not swap). */
    public static boolean onSwapHands(ServerPlayer player) {
        if (player.isSpectator()) return false;
        ItemStack main = player.getMainHandItem();
        if (!(main.getItem() instanceof T3Weapon weapon)) return false;
        weapon.onFKey(player, main);
        return true;
    }

    /**
     * A jump-key press reported by the client ({@code MovementJumpPayload} / {@code T1AirJumpPayload}). A T3 weapon in the
     * main hand that has a jump input (Moonlit Afterglow: Shift+Jump, and re-jump while its descent runs) handles it
     * first. @return true when it was taken (research movement, accessories and enchantments then do not see it).
     */
    public static boolean onJump(ServerPlayer player) {
        if (player.isSpectator()) return false;
        return player.getMainHandItem().getItem() instanceof MoonlitAfterglowItem moonlit && moonlit.onJump(player, player.getMainHandItem());
    }
}
