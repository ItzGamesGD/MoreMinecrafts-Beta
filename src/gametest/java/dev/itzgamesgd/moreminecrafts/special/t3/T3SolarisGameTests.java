package dev.itzgamesgd.moreminecrafts.special.t3;

import dev.itzgamesgd.moreminecrafts.registry.ModItems;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** 성검 · 솔라리스 (design §2.5): 빛의 강타 & 낙하 가호, 일점, 성역 & 심판; plus the no-player-count-scaling rule. */
public final class T3SolarisGameTests {
    private static SolarisItem sword() { return (SolarisItem) ModItems.HOLY_SWORD_SOLARIS; }

    @GameTest
    public void solaris_lightPillar_jumpCriticalHurtsEnemiesAroundTheHit(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        ServerPlayer p = T3TestSupport.player(ctx, ModItems.HOLY_SWORD_SOLARIS, 2.5, 1.5, 0.0F);
        Husk target = T3TestSupport.dummy(ctx, EntityTypes.HUSK, 2.5, 3.0);
        Husk bystander = T3TestSupport.dummy(ctx, EntityTypes.HUSK, 4.3, 3.0);
        float hp = bystander.getHealth();
        T3TestSupport.jumpCrit(p);
        p.attack(target);
        ctx.assertTrue(bystander.getHealth() < hp, "the light pillar hurts an enemy beside the hit");
        ctx.succeed();
    }

    @GameTest
    public void solaris_lightPillar_noPillarOnAGroundedHit(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        ServerPlayer p = T3TestSupport.player(ctx, ModItems.HOLY_SWORD_SOLARIS, 2.5, 1.5, 0.0F);
        Husk target = T3TestSupport.dummy(ctx, EntityTypes.HUSK, 2.5, 3.0);
        Husk bystander = T3TestSupport.dummy(ctx, EntityTypes.HUSK, 4.3, 3.0);
        float hp = bystander.getHealth();
        T3TestSupport.fullSwing(p);
        p.attack(target);
        ctx.assertTrue(bystander.getHealth() == hp, "no pillar without a falling critical (sweep cannot reach 2 blocks away)");
        ctx.succeed();
    }

    @GameTest
    public void solaris_fallGuard_reducesFallDamageOnlyWhileHeld(GameTestHelper ctx) {
        ServerPlayer p = T3TestSupport.player(ctx, ModItems.HOLY_SWORD_SOLARIS, 2.5, 2.5, 0.0F);
        ctx.assertTrue(SolarisItem.fallDamageMultiplier(p) == SolarisItem.Tuning.FALL_DAMAGE_MULTIPLIER, "held: reduced");
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD));
        ctx.assertTrue(SolarisItem.fallDamageMultiplier(p) == 1.0F, "not held: unchanged");
        p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.HOLY_SWORD_SOLARIS));
        ctx.assertTrue(SolarisItem.fallDamageMultiplier(p) == 1.0F, "only the main hand counts");
        ctx.succeed();
    }

    @GameTest(maxTicks = 60, padding = 32)
    public void solaris_onePoint_swordFallsOnTheNearestEnemyAfterTelegraph(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        ServerPlayer p = T3TestSupport.player(ctx, ModItems.HOLY_SWORD_SOLARIS, 0.5, 0.5, 0.0F);
        IronGolem near = T3TestSupport.dummy(ctx, EntityTypes.IRON_GOLEM, 3.5, 3.5);
        IronGolem far = T3TestSupport.dummy(ctx, EntityTypes.IRON_GOLEM, 6.5, 6.5);
        ctx.assertTrue(sword().forceSkill(p, p.getMainHandItem(), T3Skill.RIGHT, null), "one-point cast");
        ctx.assertFalse(sword().forceSkill(p, p.getMainHandItem(), T3Skill.RIGHT, null), "refused while cooling down");
        int land = SolarisItem.Tuning.ONE_POINT_TELEGRAPH + SolarisItem.Tuning.ONE_POINT_FALL;
        ctx.runAfterDelay(land - 3, () -> ctx.assertTrue(near.getHealth() == near.getMaxHealth(), "no damage before the sword lands"));
        ctx.runAfterDelay(land + 2, () -> {
            ctx.assertTrue(Math.abs(near.getMaxHealth() - near.getHealth() - SolarisItem.Tuning.ONE_POINT_DAMAGE) < 0.01F,
                    "the nearest enemy takes the holy sword: " + (near.getMaxHealth() - near.getHealth()));
            ctx.assertTrue(far.getHealth() == far.getMaxHealth(), "only the nearest is struck");
            ctx.succeed();
        });
    }

    @GameTest(padding = 32)
    public void solaris_onePoint_noEnemyStartsNoCooldown(GameTestHelper ctx) {
        ServerPlayer p = T3TestSupport.player(ctx, ModItems.HOLY_SWORD_SOLARIS, 4.5, 4.5, 0.0F);
        ctx.assertFalse(sword().forceSkill(p, p.getMainHandItem(), T3Skill.RIGHT, null), "nobody to strike");
        ctx.assertTrue(sword().onePointAbility().remainingTicks(p) == 0, "no cooldown");
        ctx.succeed();
    }

    @GameTest(maxTicks = 100, padding = 32)
    public void solaris_sanctuary_blessesAlliesAndMarksEnemiesButNotEnemiesBlessed(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        ServerPlayer p = T3TestSupport.player(ctx, ModItems.HOLY_SWORD_SOLARIS, 2.5, 2.5, 0.0F);
        ServerPlayer friend = T3TestSupport.player(ctx, null, 5.5, 2.5, 0.0F);
        Wolf pet = T3TestSupport.dummy(ctx, EntityTypes.WOLF, 2.5, 6.0);
        pet.tame(p);
        Husk enemy = T3TestSupport.dummy(ctx, EntityTypes.HUSK, 6.5, 6.5);
        ctx.assertTrue(sword().forceSkill(p, p.getMainHandItem(), T3Skill.F, null), "the sanctuary rises");
        ctx.assertFalse(sword().forceSkill(p, p.getMainHandItem(), T3Skill.F, null), "refused while cooling down");
        ctx.runAfterDelay(2, () -> {
            for (var ally : new net.minecraft.world.entity.LivingEntity[]{p, friend, pet}) {
                ctx.assertTrue(ally.hasEffect(MobEffects.REGENERATION) && ally.hasEffect(MobEffects.RESISTANCE),
                        ally.getName().getString() + " is protected and regenerating");
            }
            ctx.assertFalse(enemy.hasEffect(MobEffects.REGENERATION), "enemies get no blessing");
        });
        ctx.runAfterDelay(SolarisItem.Tuning.SUN_RISE_TICKS + 3, () -> {
            ctx.assertTrue(enemy.hasEffect(MobEffects.GLOWING), "once the sun is up the enemies are lit for judgment");
            ctx.assertTrue(T3Scheduler.activeFor(p) > 0, "meteors are falling");
            T3Scheduler.cancelAll(p);
            ctx.succeed();
        });
    }

    @GameTest(maxTicks = 40)
    public void solaris_meteor_directHitAndSplashBurnEnemiesNotAllies(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        ServerPlayer p = T3TestSupport.player(ctx, ModItems.HOLY_SWORD_SOLARIS, 0.5, 0.5, 0.0F);
        IronGolem direct = T3TestSupport.dummy(ctx, EntityTypes.IRON_GOLEM, 4.0, 4.0);
        IronGolem splash = T3TestSupport.dummy(ctx, EntityTypes.IRON_GOLEM, 5.8, 4.0);
        ServerPlayer friend = T3TestSupport.player(ctx, null, 4.0, 2.5, 0.0F);
        float friendHp = friend.getHealth();
        // the test area has a barrier roof; open it over the impact so the meteor falls to the floor as in the open world
        for (int x = 2; x <= 7; x++) for (int z = 2; z <= 6; z++) for (int y = 2; y <= 1 + (int) SolarisItem.Tuning.METEOR_SPAWN_HEIGHT; y++) {
            BlockPos pos = new BlockPos(x, y, z);
            if (ctx.getBlockState(pos).is(Blocks.BARRIER)) ctx.setBlock(pos, Blocks.AIR);
        }
        SolarisItem.meteorAt(p, direct.position());
        ctx.runAfterDelay(SolarisItem.Tuning.METEOR_FALL_TICKS + 2, () -> {
            ctx.assertTrue(Math.abs(direct.getMaxHealth() - direct.getHealth() - SolarisItem.Tuning.METEOR_DIRECT_DAMAGE) < 0.01F,
                    "direct hit damage: " + (direct.getMaxHealth() - direct.getHealth()));
            ctx.assertTrue(Math.abs(splash.getMaxHealth() - splash.getHealth() - SolarisItem.Tuning.METEOR_EXPLOSION_DAMAGE) < 0.01F,
                    "explosion damage: " + (splash.getMaxHealth() - splash.getHealth()));
            ctx.assertTrue(direct.isOnFire() && splash.isOnFire(), "the impact burns");
            ctx.assertTrue(friend.getHealth() == friendHp, "another player inside the blast is an ally and unhurt");
            ctx.succeed();
        });
    }

    /** [LOCKED] no multiplayer player-count scaling: more players nearby change neither damage nor support strength. */
    @GameTest(maxTicks = 80, padding = 32)
    public void t3_noPlayerCountScaling_sameDamageAndBlessingWithMorePlayers(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        ServerPlayer p = T3TestSupport.player(ctx, ModItems.HOLY_SWORD_SOLARIS, 0.5, 0.5, 0.0F);
        IronGolem first = T3TestSupport.dummy(ctx, EntityTypes.IRON_GOLEM, 3.5, 1.5);
        int land = SolarisItem.Tuning.ONE_POINT_TELEGRAPH + SolarisItem.Tuning.ONE_POINT_FALL;
        float[] alone = new float[1];
        IronGolem[] second = new IronGolem[1];
        int[] regenAlone = new int[1];
        ctx.assertTrue(sword().forceSkill(p, p.getMainHandItem(), T3Skill.RIGHT, null), "solo one-point");
        ctx.assertTrue(sword().forceSkill(p, p.getMainHandItem(), T3Skill.F, null), "solo sanctuary");
        ctx.runAfterDelay(land + 2, () -> {
            alone[0] = first.getMaxHealth() - first.getHealth();
            regenAlone[0] = p.getEffect(MobEffects.REGENERATION).getAmplifier();
            first.discard();
            for (int i = 0; i < 4; i++) T3TestSupport.player(ctx, null, 1.5 + i, 3.0, 0.0F); // a crowd joins
            T3Ability.resetAll(p);
            p.removeEffect(MobEffects.REGENERATION);
            second[0] = T3TestSupport.dummy(ctx, EntityTypes.IRON_GOLEM, 3.5, 1.5);
        });
        ctx.runAfterDelay(land + 4, () -> {
            ctx.assertTrue(sword().forceSkill(p, p.getMainHandItem(), T3Skill.RIGHT, null), "crowd one-point");
            ctx.assertTrue(sword().forceSkill(p, p.getMainHandItem(), T3Skill.F, null), "crowd sanctuary");
        });
        ctx.runAfterDelay(2 * land + 8, () -> {
            float crowd = second[0].getMaxHealth() - second[0].getHealth();
            ctx.assertTrue(crowd == alone[0], "same one-point damage with four more players: " + alone[0] + " vs " + crowd);
            ctx.assertTrue(p.getEffect(MobEffects.REGENERATION).getAmplifier() == regenAlone[0], "same blessing strength");
            T3Scheduler.cancelAll(p);
            ctx.succeed();
        });
    }
}
