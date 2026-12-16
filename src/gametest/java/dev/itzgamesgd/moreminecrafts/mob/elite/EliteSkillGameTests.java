package dev.itzgamesgd.moreminecrafts.mob.elite;

import dev.itzgamesgd.moreminecrafts.mob.NewMobEntities;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;

/** Owner-approved 2026-12-14 elite changes: automaton pressure valve release and the harpooner's attack motions. */
public final class EliteSkillGameTests {
    @GameTest(maxTicks = 80)
    public void automatonPressureValveHurtsAndPushesEveryoneAround(GameTestHelper ctx) {
        // The default test structure has no floor: lay one so the mobs stay put and can be pushed along it.
        for (int x = 0; x < 8; x++) for (int z = 0; z < 8; z++) ctx.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
        EliteMob automaton = ctx.spawn(NewMobEntities.ABYSSAL_DIVING_BELL_AUTOMATON, new BlockPos(2, 1, 3));
        automaton.setNoAi(true);
        // The cow keeps its AI: a no-AI mob is not moved by knockback. A push shows as one big step in a single tick.
        Mob cow = ctx.spawn(EntityTypes.COW, new BlockPos(4, 1, 3));
        EliteDef.Action valve = EliteDefs.get("abyssal_diving_bell_automaton").action(5);
        ctx.assertTrue(valve != null && valve.isSkill() && valve.cooldown() >= 200 && valve.cooldown() <= 280,
                "the valve is the third skill, with a 10-14 s cooldown");
        float hp0 = cow.getHealth();
        double[] x = new double[20];
        ctx.runAfterDelay(2, () -> ctx.assertTrue(automaton.start(5, false), "the valve skill can start"));
        for (int i = 0; i < x.length; i++) {
            final int k = i;
            ctx.runAfterDelay(18 + i, () -> x[k] = cow.getX());
        }
        ctx.runAfterDelay(45, () -> {
            double biggestStep = 0;
            for (int i = 1; i < x.length; i++) biggestStep = Math.max(biggestStep, Math.abs(x[i] - x[i - 1]));
            ctx.assertTrue(cow.getHealth() < hp0, "the release hurts a bystander: " + cow.getHealth());
            ctx.assertTrue(biggestStep > 0.5, "the release pushes a bystander away in one burst: biggest one-tick step " + biggestStep);
            ctx.assertTrue(!automaton.start(5, false), "the skill is on cooldown afterwards");
            ctx.succeed();
        });
    }

    @GameTest(maxTicks = 60)
    public void harpoonerHasMeleeMotionsButNoNewSkills(GameTestHelper ctx) {
        EliteDef def = EliteDefs.get("coral_crested_harpooner");
        ctx.assertTrue(def.action(2) != null && !def.action(2).isSkill(), "harpoon thrust is a basic motion");
        ctx.assertTrue(def.action(3) != null && !def.action(3).isSkill(), "harpoon sweep is a basic motion");
        for (EliteDef.Action a : def.actions()) ctx.assertTrue(!a.isSkill(), "no skills were added: " + a.name());
        EliteMob harpooner = ctx.spawn(NewMobEntities.CORAL_CRESTED_HARPOONER, new BlockPos(3, 1, 3));
        harpooner.setNoAi(true);
        Mob cow = ctx.spawn(EntityTypes.COW, new BlockPos(5, 1, 3));
        cow.setNoAi(true);
        float hp0 = cow.getHealth();
        ctx.runAfterDelay(2, () -> ctx.assertTrue(harpooner.start(2, false), "the thrust can start"));
        ctx.runAfterDelay(30, () -> {
            ctx.assertTrue(cow.getHealth() < hp0, "the thrust hits a target in front: " + cow.getHealth());
            ctx.succeed();
        });
    }
}
