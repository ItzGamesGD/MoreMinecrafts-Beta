package dev.itzgamesgd.moreminecrafts.special.elemental;

import dev.itzgamesgd.moreminecrafts.progression.XpQuestHooks;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;

public final class ElementalCombat {
    private ElementalCombat() {}

    public static boolean validTarget(ServerPlayer attacker, LivingEntity target) {
        return target != attacker && target.isAlive() && !target.isAlliedTo(attacker)
                && (!(target instanceof ServerPlayer player) || attacker.canHarmPlayer(player));
    }

    /** Deals damage from a T2 weapon right-click active skill and credits Chapter 5 T3 on hostile kill. */
    public static boolean hurtByActiveSkill(ServerLevel level, ServerPlayer attacker, LivingEntity target, float damage) {
        boolean wasAlive = target.isAlive();
        boolean hurt = target.hurtServer(level, attacker.damageSources().playerAttack(attacker), damage);
        if (wasAlive && !target.isAlive() && target.getType().getCategory() == MobCategory.MONSTER) {
            XpQuestHooks.elementalSkillKill(attacker);
        }
        return hurt;
    }
}
