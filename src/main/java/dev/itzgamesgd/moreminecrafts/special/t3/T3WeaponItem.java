package dev.itzgamesgd.moreminecrafts.special.t3;

import dev.itzgamesgd.moreminecrafts.ability.AbilityActivation;
import dev.itzgamesgd.moreminecrafts.vfx.VfxCues;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Shared input plumbing of a T3 melee weapon: right-click is either a plain active ({@link #rightClick}) or a
 * bow-style charge released with {@link #releaseUsing} ({@link #charge}); the F key arrives through {@link T3Input}.
 */
public abstract class T3WeaponItem extends Item implements T3Weapon {
    /** Long enough that a held charge never "finishes" on its own; the release decides. */
    public static final int USE_DURATION = 72000;

    protected T3WeaponItem(Properties properties) {
        super(properties);
    }

    /** The plain right-click skill, or null when right-click charges instead. */
    protected @Nullable T3Ability rightClick() { return null; }

    /** The charge-and-release skill, or null. */
    protected @Nullable T3Ability charge() { return null; }

    /** Ticks a charge must be held before release fires it. */
    protected int fullChargeTicks() { return 20; }

    /** Visual cue while charging (progress = charge fraction). */
    protected @Nullable VfxCues.Cue chargeCue() { return null; }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (charge() != null) {
            player.startUsingItem(hand);
            return InteractionResult.CONSUME;
        }
        if (rightClick() == null) return InteractionResult.PASS;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        return player instanceof ServerPlayer server
                && rightClick().tryActivate(server, player.getItemInHand(hand)) == AbilityActivation.Result.ACTIVATED
                ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return charge() != null ? USE_DURATION : 0;
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return charge() != null ? ItemUseAnimation.BOW : ItemUseAnimation.NONE;
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int ticksRemaining) {
        if (chargeCue() != null && level instanceof ServerLevel server && (USE_DURATION - ticksRemaining) % 4 == 0) {
            double progress = Math.min(1.0, (USE_DURATION - ticksRemaining) / (double) fullChargeTicks());
            VfxCues.play(server, chargeCue(), entity.position(), 1.0, progress);
        }
    }

    @Override
    public boolean releaseUsing(ItemStack stack, Level level, LivingEntity entity, int remainingTime) {
        if (charge() == null || !(entity instanceof ServerPlayer player)) return false;
        return releaseCharge(player, stack, USE_DURATION - remainingTime);
    }

    /** Release of a held charge: fires only when it was held long enough. */
    public boolean releaseCharge(ServerPlayer player, ItemStack stack, int heldTicks) {
        if (heldTicks < fullChargeTicks()) return false;
        return charge().tryActivate(player, stack) == AbilityActivation.Result.ACTIVATED;
    }

    /** Remembers the target point a test/command picked for the next skill (null: none). */
    protected @Nullable Vec3 forcedAt;

    @Override
    public boolean forceSkill(ServerPlayer player, ItemStack stack, T3Skill skill, @Nullable Vec3 at) {
        forcedAt = at;
        try {
            return switch (skill) {
                case RIGHT -> rightClick() != null && rightClick().tryActivate(player, stack) == AbilityActivation.Result.ACTIVATED;
                case CHARGE -> charge() != null && releaseCharge(player, stack, fullChargeTicks());
                case F -> onFKey(player, stack);
                case PASSIVE -> forcePassive(player, stack, at);
                case SPECIAL -> false;
            };
        } finally {
            forcedAt = null;
        }
    }

    /** Runs the melee passive's effect on the enemy nearest {@code at} as if its trigger condition had just been met. */
    protected abstract boolean forcePassive(ServerPlayer player, ItemStack stack, @Nullable Vec3 at);

    /** Point used to pick a target: the forced point when a command gave one, else the player. */
    protected Vec3 aimPoint(ServerPlayer player) {
        return forcedAt != null ? forcedAt : player.position();
    }
}
