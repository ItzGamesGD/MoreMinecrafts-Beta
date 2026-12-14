package dev.itzgamesgd.moreminecrafts.boss;

import dev.itzgamesgd.moreminecrafts.mob.bone.BoneMobs;
import dev.itzgamesgd.moreminecrafts.registry.ModItems;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Owner 2026-12-14: the sea dragon's five skills and the conch that now summons it. */
public final class SeaDragonSkillGameTests {
    /** A glass tank (stone floor, glass walls) filled with water over x/z 1..6, y 1..5. */
    private static void tank(GameTestHelper ctx) {
        for (int x = 0; x < 8; x++) for (int z = 0; z < 8; z++) {
            ctx.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
            for (int y = 1; y <= 5; y++) {
                boolean wall = x == 0 || x == 7 || z == 0 || z == 7;
                ctx.setBlock(new BlockPos(x, y, z), wall ? Blocks.GLASS : Blocks.WATER);
            }
        }
    }

    private static PrismarineSeaDragon dragon(GameTestHelper ctx, BlockPos at) {
        PrismarineSeaDragon d = ctx.spawn(BoneMobs.HYDROTHERMAL_PRISMARINE_SEA_DRAGON, at);
        d.setScripted(true);
        return d;
    }

    private static Mob golem(GameTestHelper ctx, BlockPos at) {
        Mob g = ctx.spawn(EntityTypes.IRON_GOLEM, at);
        g.setNoAi(true);
        return g;
    }

    @GameTest
    public void dragonHasFiveSkillsAndTheConchSummonsIt(GameTestHelper ctx) {
        ctx.assertTrue(PrismarineSeaDragon.SKILLS.size() == 5, "five skills: " + PrismarineSeaDragon.SKILLS);
        ctx.assertTrue(((BossSummonItem) ModItems.POSEIDON_SUMMON_CONCH).bossType() == BoneMobs.HYDROTHERMAL_PRISMARINE_SEA_DRAGON,
                "poseidon_summon_conch summons the sea dragon");
        ctx.assertTrue(PrismarineSeaDragon.SPIKE_DIRECTIONS.size() == 14, "the orb bursts in 14 directions");
        ctx.succeed();
    }

    @GameTest(maxTicks = 80)
    public void ventPillarHitsTheTargetOnTheSeabed(GameTestHelper ctx) {
        tank(ctx);
        PrismarineSeaDragon d = dragon(ctx, new BlockPos(2, 2, 2));
        Mob g = golem(ctx, new BlockPos(5, 1, 5));
        float hp0 = g.getHealth();
        ctx.runAfterDelay(3, () -> ctx.assertTrue(d.forceSkill("skill_vent_bubble_pillar", g.position()), "the pillar skill starts"));
        ctx.runAfterDelay(3 + PrismarineSeaDragon.Tuning.PILLAR_TELEGRAPH - 2, () ->
                ctx.assertTrue(g.getHealth() == hp0, "nothing is hurt during the bubble telegraph"));
        ctx.runAfterDelay(3 + PrismarineSeaDragon.Tuning.PILLAR_TELEGRAPH + PrismarineSeaDragon.Tuning.PILLAR_ACTIVE + 2, () -> {
            ctx.assertTrue(hp0 - g.getHealth() >= PrismarineSeaDragon.Tuning.PILLAR_DAMAGE - 0.01F,
                    "the column hits once for the inherited ranged damage: " + (hp0 - g.getHealth()));
            ctx.succeed();
        });
    }

    @GameTest(maxTicks = 80)
    public void pressureBreathHitsAlongItsLine(GameTestHelper ctx) {
        tank(ctx);
        PrismarineSeaDragon d = dragon(ctx, new BlockPos(2, 2, 3));
        Mob g = golem(ctx, new BlockPos(5, 1, 3));
        float hp0 = g.getHealth();
        ctx.runAfterDelay(3, () -> ctx.assertTrue(d.forceSkill("skill_pressure_breath", g.position().add(0, 1.3, 0)), "the breath starts"));
        ctx.runAfterDelay(3 + PrismarineSeaDragon.Tuning.BREATH_AIM - 2, () ->
                ctx.assertTrue(g.getHealth() == hp0, "aiming does no damage"));
        ctx.runAfterDelay(3 + PrismarineSeaDragon.Tuning.BREATH_AIM + PrismarineSeaDragon.Tuning.BREATH_FIRE, () -> {
            ctx.assertTrue(g.getHealth() < hp0, "the jet hits a target on its line: " + g.getHealth());
            ctx.succeed();
        });
    }

    @GameTest(maxTicks = 80)
    public void currentOrbIsStruckAwayWithoutTakingDamage(GameTestHelper ctx) {
        tank(ctx);
        PrismarineSeaDragon d = dragon(ctx, new BlockPos(2, 1, 2));
        Mob g = golem(ctx, new BlockPos(5, 1, 5));
        Mob hitter = ctx.spawn(EntityTypes.ZOMBIE, new BlockPos(3, 1, 3));
        hitter.setNoAi(true);
        SeaDragonOrb[] orb = new SeaDragonOrb[1];
        Vec3[] start = new Vec3[1];
        ctx.runAfterDelay(2, () -> {
            orb[0] = SeaDragonOrb.spawn(ctx.getLevel(), d, g, ctx.absoluteVec(new Vec3(3.5, 2.5, 3.5)));
            start[0] = orb[0].position();
            hitter.setYRot(-90.0F); // look toward +x
            hitter.setXRot(0.0F);
            hitter.setYHeadRot(-90.0F);
        });
        ctx.runAfterDelay(4, () -> {
            float hp = orb[0].getHealth();
            orb[0].hurtServer(ctx.getLevel(), ctx.getLevel().damageSources().mobAttack(hitter), 6.0F);
            ctx.assertTrue(orb[0].getHealth() == hp, "the orb takes no damage");
            ctx.assertTrue(orb[0].deflected(), "a melee hit knocks the orb away");
        });
        ctx.runAfterDelay(10, () -> {
            Vec3 moved = orb[0].position().subtract(start[0]);
            ctx.assertTrue(moved.x > 1.0, "the orb flies off along the hitter's look (+x): moved " + moved);
            ctx.succeed();
        });
    }

    @GameTest(maxTicks = 120)
    public void currentOrbBurstsIntoSpikesAtItsTarget(GameTestHelper ctx) {
        tank(ctx);
        PrismarineSeaDragon d = dragon(ctx, new BlockPos(2, 1, 2));
        Mob g = golem(ctx, new BlockPos(5, 1, 5));
        float hp0 = g.getHealth();
        SeaDragonOrb[] orb = new SeaDragonOrb[1];
        ctx.runAfterDelay(2, () -> orb[0] = SeaDragonOrb.spawn(ctx.getLevel(), d, g, ctx.absoluteVec(new Vec3(2.5, 3.0, 5.5))));
        ctx.runAfterDelay(100, () -> {
            ctx.assertTrue(orb[0].isRemoved(), "the orb burst and is gone");
            ctx.assertTrue(g.getHealth() < hp0, "the water spikes hurt the target: " + g.getHealth());
            ctx.succeed();
        });
    }

    @GameTest(maxTicks = 80)
    public void predatorLungeBitesWhatItRushesInto(GameTestHelper ctx) {
        tank(ctx);
        PrismarineSeaDragon d = dragon(ctx, new BlockPos(2, 1, 3));
        Mob g = golem(ctx, new BlockPos(5, 1, 3));
        float hp0 = g.getHealth();
        ctx.runAfterDelay(3, () -> ctx.assertTrue(d.forceSkill("skill_predator_lunge_bite", g.position().add(0, 1.3, 0)), "the lunge starts"));
        ctx.runAfterDelay(3 + PrismarineSeaDragon.Tuning.LUNGE_AIM - 2, () ->
                ctx.assertTrue(g.getHealth() == hp0, "the aim line does no damage"));
        ctx.runAfterDelay(3 + PrismarineSeaDragon.Tuning.LUNGE_AIM + 12, () -> {
            ctx.assertTrue(hp0 - g.getHealth() >= PrismarineSeaDragon.Tuning.BITE_DAMAGE - 0.01F,
                    "the bite deals the inherited heavy damage: " + (hp0 - g.getHealth()));
            ctx.succeed();
        });
    }

    @GameTest(maxTicks = 80)
    public void pressureRoarHurtsAndPushesCloseTargetsAway(GameTestHelper ctx) {
        tank(ctx);
        PrismarineSeaDragon d = dragon(ctx, new BlockPos(2, 1, 3));
        // A mob with AI: a no-AI mob is not moved by a push. The push shows as one big step in a single tick.
        Mob zombie = ctx.spawn(EntityTypes.ZOMBIE, new BlockPos(5, 1, 3));
        float hp0 = zombie.getHealth();
        double[] x = new double[12];
        ctx.runAfterDelay(3, () -> ctx.assertTrue(d.forceSkill("skill_abyssal_pressure_roar", zombie.position()), "the roar starts"));
        for (int i = 0; i < x.length; i++) {
            final int k = i;
            ctx.runAfterDelay(3 + PrismarineSeaDragon.Tuning.ROAR_WINDUP - 2 + i, () -> x[k] = zombie.getX());
        }
        ctx.runAfterDelay(3 + PrismarineSeaDragon.Tuning.ROAR_WINDUP + 14, () -> {
            double biggest = 0;
            for (int i = 1; i < x.length; i++) biggest = Math.max(biggest, Math.abs(x[i] - x[i - 1]));
            ctx.assertTrue(zombie.getHealth() < hp0, "the roar hurts a close target: " + zombie.getHealth());
            ctx.assertTrue(biggest > 0.4, "the roar pushes the target away: biggest one-tick step " + biggest);
            ctx.succeed();
        });
    }
}
