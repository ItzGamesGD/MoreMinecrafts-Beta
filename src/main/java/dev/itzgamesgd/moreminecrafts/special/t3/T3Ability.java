package dev.itzgamesgd.moreminecrafts.special.t3;

import dev.itzgamesgd.moreminecrafts.ability.AbilityActivation;
import dev.itzgamesgd.moreminecrafts.ability.AbilityAttachments;
import dev.itzgamesgd.moreminecrafts.ability.AbilityCooldowns;
import dev.itzgamesgd.moreminecrafts.ability.ActiveEquipmentAbility;
import dev.itzgamesgd.moreminecrafts.core.ModIds;
import java.util.HashMap;
import java.util.function.BiPredicate;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * One cooldown-bearing T3 skill, run through the shared {@link AbilityActivation} / {@code AbilityCooldowns} (one id per
 * skill: {@code moreminecrafts:t3/<weapon>/<skill>}). {@code action} returns false when it found nothing to do (e.g. no
 * target), in which case no cooldown starts.
 */
public record T3Ability(Identifier id, int cooldownTicks, BiPredicate<ServerPlayer, ItemStack> action)
        implements ActiveEquipmentAbility {
    public static final String ID_PREFIX = "t3/";

    public static T3Ability of(String weapon, String skill, int cooldownTicks, BiPredicate<ServerPlayer, ItemStack> action) {
        return new T3Ability(ModIds.id(ID_PREFIX + weapon + "/" + skill), cooldownTicks, action);
    }

    @Override
    public boolean activate(ServerPlayer player, ItemStack source) {
        return action.test(player, source);
    }

    /** Activates through the shared cooldown store; tells the player the remaining time when it is still cooling down. */
    public AbilityActivation.Result tryActivate(ServerPlayer player, ItemStack source) {
        AbilityActivation.Result result = AbilityActivation.tryActivate(player, source, this);
        if (result == AbilityActivation.Result.ON_COOLDOWN) {
            long remaining = remainingTicks(player);
            player.sendOverlayMessage(Component.translatable("moreminecrafts.t3.cooldown",
                    String.format(java.util.Locale.ROOT, "%.1f", remaining / 20.0)));
        }
        return result;
    }

    public boolean ready(ServerPlayer player) {
        return remainingTicks(player) == 0;
    }

    public long remainingTicks(ServerPlayer player) {
        return player.getAttachedOrCreate(AbilityAttachments.COOLDOWNS).remainingTicks(id.toString(), player.level().getGameTime());
    }

    /** {@code /mmt3 cooldown reset}: clears every T3 cooldown of the player, leaves other abilities alone. */
    public static int resetAll(ServerPlayer player) {
        AbilityCooldowns cooldowns = player.getAttachedOrCreate(AbilityAttachments.COOLDOWNS);
        var kept = new HashMap<>(cooldowns.readyAtTicks());
        String prefix = ModIds.id(ID_PREFIX).toString();
        int before = kept.size();
        kept.keySet().removeIf(key -> key.startsWith(prefix));
        player.setAttached(AbilityAttachments.COOLDOWNS, new AbilityCooldowns(kept));
        return before - kept.size();
    }
}
