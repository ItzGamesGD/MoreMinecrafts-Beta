package dev.itzgamesgd.moreminecrafts.mixin;

import dev.itzgamesgd.moreminecrafts.enhancement.EnhancementEffects;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Player overrides {@code actuallyHurt} without calling LivingEntity's, so the enhancement armour reduction in
 * {@link LivingEntityMixin} never reached players. This applies the same reduction to the damage handed to vanilla
 * armour absorption (ENHANCEMENT_2_REDESIGN.md §5.5: before vanilla armour/toughness, not for BYPASSES_ARMOR).
 */
@Mixin(Player.class)
public abstract class PlayerArmorEnhancementMixin {
    @ModifyArg(
            method = "actuallyHurt(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;F)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/player/Player;getDamageAfterArmorAbsorb(Lnet/minecraft/world/damagesource/DamageSource;F)F"
            ),
            index = 1
    )
    private float moreminecrafts$applyArmorEnhancementReduction(DamageSource source, float damage) {
        if (!((Object) this instanceof ServerPlayer player) || source.is(DamageTypeTags.BYPASSES_ARMOR)) return damage;
        double reduction = EnhancementEffects.damageReduction(player.getItemBySlot(EquipmentSlot.HEAD))
                + EnhancementEffects.damageReduction(player.getItemBySlot(EquipmentSlot.CHEST))
                + EnhancementEffects.damageReduction(player.getItemBySlot(EquipmentSlot.LEGS))
                + EnhancementEffects.damageReduction(player.getItemBySlot(EquipmentSlot.FEET));
        return reduction <= 0.0D ? damage : (float) (damage * (1.0D - reduction));
    }
}
