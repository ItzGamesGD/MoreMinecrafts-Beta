package dev.itzgamesgd.moreminecrafts.mob.elite;

import java.util.EnumSet;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

/** Chooses between skills and basic attack patterns (no cooldown) and closes the distance. Scripts run in EliteMob#tick. */
final class EliteCombatGoal extends Goal {
    private final EliteMob mob;
    private int nextPattern;

    EliteCombatGoal(EliteMob mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override public boolean canUse() { LivingEntity t = mob.getTarget(); return t != null && t.isAlive(); }
    @Override public boolean canContinueToUse() { return canUse(); }
    @Override public boolean requiresUpdateEveryTick() { return true; }

    @Override
    public void tick() {
        LivingEntity t = mob.getTarget();
        if (t == null) return;
        EliteDef def = mob.def();
        mob.getLookControl().setLookAt(t, 30.0F, 30.0F);
        if (mob.busy()) {
            mob.getNavigation().stop();
            return;
        }
        double dist = mob.distanceTo(t) - (mob.getBbWidth() + t.getBbWidth()) / 2.0;
        boolean sees = mob.getSensing().hasLineOfSight(t);

        for (EliteDef.Action a : def.actions()) {
            if (!a.isSkill() || !mob.ready(a.id()) || !sees) continue;
            if (dist < a.minRange() || dist > a.maxRange()) continue;
            if (mob.getRandom().nextFloat() < 0.35F && mob.start(a.id(), false)) {
                mob.getNavigation().stop();
                return;
            }
        }

        if (def.ranged()) {
            if (dist < 2.5) {
                // Close range: rotate through every melee motion (all basic actions except the ranged shot, id 1).
                int[] melee = java.util.Arrays.stream(def.actions()).filter(x -> !x.isSkill() && x.id() != 1).mapToInt(EliteDef.Action::id).toArray();
                if (melee.length > 0 && mob.start(melee[nextPattern++ % melee.length], false)) return;
            }
            if (dist < 6.0) {
                Vec3 away = mob.position().subtract(t.position()).normalize().scale(6.0).add(mob.position());
                mob.getNavigation().moveTo(away.x, away.y, away.z, 1.15);
            } else if (dist > 14.0 || !sees) {
                mob.getNavigation().moveTo(t, 1.0);
            } else {
                mob.getNavigation().stop();
            }
            if (sees && dist <= 18.0) mob.start(1, false);
            return;
        }

        if (dist <= def.meleeReach()) {
            mob.getNavigation().stop();
            int id = 1 + (nextPattern++ & 1);
            mob.start(id, false);
        } else {
            mob.getNavigation().moveTo(t, 1.0);
        }
    }
}
