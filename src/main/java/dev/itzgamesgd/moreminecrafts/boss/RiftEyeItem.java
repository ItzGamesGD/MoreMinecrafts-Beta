package dev.itzgamesgd.moreminecrafts.boss;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

/**
 * Rift eye (owner 2026-12-14, catalyst option A): placed on the bedrock rim at one of the four sides of the open End
 * return portal. The fourth eye starts the Rift-Weaver ritual ({@link RiftWeaverRitual}). A placed eye is used up.
 */
public final class RiftEyeItem extends Item {
    public RiftEyeItem(Properties properties) { super(properties); }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!(context.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        Player player = context.getPlayer();
        RiftWeaverRitual.Result result = RiftWeaverRitual.placeEye(level, context.getClickedPos());
        switch (result) {
            case PLACED -> {
                consume(context, player);
                tell(player, Component.translatable("moreminecrafts.rift_eye.placed",
                        RiftWeaverRitual.placedEyes(RiftWeaverRitual.data(level))));
                return InteractionResult.SUCCESS_SERVER;
            }
            case STARTED -> {
                consume(context, player);
                return InteractionResult.SUCCESS_SERVER;
            }
            case PORTAL_CLOSED -> {
                consume(context, player);
                tell(player, Component.translatable("moreminecrafts.rift_eye.portal_closed"));
                return InteractionResult.SUCCESS_SERVER;
            }
            case OCCUPIED -> tell(player, Component.translatable("moreminecrafts.rift_eye.occupied"));
            case BUSY -> tell(player, Component.translatable("moreminecrafts.rift_eye.busy"));
            case DRAGON_ALIVE -> tell(player, Component.translatable("moreminecrafts.rift_eye.dragon_alive"));
            default -> tell(player, Component.translatable("moreminecrafts.rift_eye.not_here"));
        }
        return InteractionResult.FAIL;
    }

    private static void consume(UseOnContext context, Player player) {
        if (player == null || !player.hasInfiniteMaterials()) context.getItemInHand().shrink(1);
    }

    private static void tell(Player player, Component message) {
        if (player != null) player.sendSystemMessage(message);
    }
}
