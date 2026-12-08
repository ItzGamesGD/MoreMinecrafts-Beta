package dev.itzgamesgd.moreminecrafts.mob.elite;

import net.minecraft.world.entity.LivingEntity;

/**
 * Data-only description of one elite mob. Numbers are the owner-approved skill structure's reference values and are
 * provisional tuning (defense is intentionally 0 until the owner decides it). Action ids: 1-2 basic attack patterns
 * (no cooldown), 3-5 skills (cooldown in ticks).
 */
record EliteDef(String id, double health, double speed, double knockbackResistance, double followRange,
                double meleeReach, boolean ranged, Action[] actions) {

    /** One scripted action. {@code script} runs once per tick for {@code duration} ticks. */
    record Action(int id, String name, int cooldown, double minRange, double maxRange, int duration, Script script) {
        boolean isSkill() { return cooldown > 0; }
    }

    @FunctionalInterface
    interface Script {
        void tick(EliteMob mob, LivingEntity target, int tick);
    }

    Action action(int id) {
        for (Action a : actions) if (a.id() == id) return a;
        return null;
    }
}
