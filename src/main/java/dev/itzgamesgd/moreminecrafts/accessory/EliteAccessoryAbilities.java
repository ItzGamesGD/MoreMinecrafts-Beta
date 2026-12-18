package dev.itzgamesgd.moreminecrafts.accessory;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

/** Server-side effects of the high-tier elite accessories. Numbers live in {@link EliteAccessoryRules}. */
public final class EliteAccessoryAbilities {
    private EliteAccessoryAbilities() {}

    /** Basalt Carapace Crest: halves an incoming hit on a successful roll. Runs after Heavy Buffer. */
    public static float carapace(ServerPlayer player, DamageSource source, float amount) {
        return carapace(player, source, amount, player.getRandom().nextFloat());
    }

    public static float carapace(ServerPlayer player, DamageSource source, float amount, float roll) {
        double chance = T1AccessoryRuntime.stat(player, AccessoryDefinition.T1_BASALT_CREST, EliteAccessoryRules.CREST_CHANCE_STAT);
        if (chance <= 0 || amount <= 0 || !player.isAlive() || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                || roll >= chance / 100) return amount;
        T1AccessoryRuntime.effect(player, ParticleTypes.LARGE_SMOKE, SoundEvents.SHIELD_BLOCK.value());
        return (float) (amount * (1 - EliteAccessoryRules.CREST_REDUCTION_PERCENT / 100));
    }

    public static boolean charged(ServerPlayer player) {
        return player.getAttackStrengthScale(0.5F) >= 0.9F;
    }

    /** A fully charged primary melee hit on a hostile target while the gauntlet or the horn is worn. */
    public static boolean eligible(ServerPlayer player, LivingEntity target, boolean charged) {
        return charged && (!AccessoryAbilities.equipped(player, AccessoryDefinition.T1_PISTON_GAUNTLET).isEmpty()
                || !AccessoryAbilities.equipped(player, AccessoryDefinition.T1_RIFT_HORN).isEmpty())
                && T1CombatTargets.eligible(player, target, false);
    }

    /** Rift Horn: extra damage added to the hit itself, so it is not lost to invulnerability frames. */
    public static float riftFireBonus(ServerPlayer player, LivingEntity target, float damage) {
        double percent = T1AccessoryRuntime.stat(player, AccessoryDefinition.T1_RIFT_HORN, EliteAccessoryRules.RIFT_FIRE_STAT);
        if (percent <= 0 || damage <= 0 || target.fireImmune()) return 0;
        return (float) (damage * percent / 100);
    }

    /** After a hit that took health: gauntlet knockback (whole bodies only) and horn burning. */
    public static void afterHit(ServerPlayer player, LivingEntity target, boolean wholeBody) {
        double knockback = T1AccessoryRuntime.stat(player, AccessoryDefinition.T1_PISTON_GAUNTLET, EliteAccessoryRules.PISTON_KNOCKBACK_STAT);
        if (knockback > 0 && wholeBody && target.isAlive()) {
            target.knockback(knockback, player.getX() - target.getX(), player.getZ() - target.getZ(),
                    player.damageSources().playerAttack(player), 0);
            T1AccessoryRuntime.synchronizeMotion(target);
            T1AccessoryRuntime.effect(player, ParticleTypes.CLOUD, SoundEvents.IRON_GOLEM_ATTACK);
        }
        if (T1AccessoryRuntime.stat(player, AccessoryDefinition.T1_RIFT_HORN, EliteAccessoryRules.RIFT_FIRE_STAT) > 0
                && target.isAlive() && !target.fireImmune()) {
            target.igniteForSeconds(EliteAccessoryRules.RIFT_IGNITE_SECONDS);
        }
    }
}
