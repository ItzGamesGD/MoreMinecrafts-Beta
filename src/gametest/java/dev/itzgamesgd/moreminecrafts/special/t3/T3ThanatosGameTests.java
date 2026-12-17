package dev.itzgamesgd.moreminecrafts.special.t3;

import dev.itzgamesgd.moreminecrafts.enhancement.EnhancementOperation;
import dev.itzgamesgd.moreminecrafts.registry.ModDataComponents;
import dev.itzgamesgd.moreminecrafts.registry.ModItems;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MaceItem;

/** 타나토스의 철퇴 (design §2.1): Mortal, Death's Oppression, right-click 2 modes, Death Sentence, vanilla smash kept. */
public final class T3ThanatosGameTests {
    private static ThanatosMaceItem mace() { return (ThanatosMaceItem) ModItems.THANATOS_MACE; }

    private static final int MORTAL_LANDS = ThanatosMaceItem.Tuning.MORTAL_DELAY + ThanatosMaceItem.Tuning.MORTAL_FALL;

    @GameTest(maxTicks = 140)
    public void thanatos_mortal_soulSwordFallsOnlyAfterFiveSeconds(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        ServerPlayer p = T3TestSupport.player(ctx, ModItems.THANATOS_MACE, 2.5, 1.5, 0.0F);
        IronGolem golem = T3TestSupport.dummy(ctx, EntityTypes.IRON_GOLEM, 2.5, 3.5);
        T3TestSupport.fullSwing(p);
        p.attack(golem);
        float afterMelee = golem.getHealth();
        ctx.assertTrue(afterMelee < golem.getMaxHealth(), "the melee hit lands");
        ctx.assertTrue(ThanatosMaceItem.isMarked(golem), "the hit target carries Mortal");
        ctx.runAfterDelay(ThanatosMaceItem.Tuning.MORTAL_DELAY - 5, () ->
                ctx.assertTrue(golem.getHealth() == afterMelee, "no Mortal damage before 5 s"));
        ctx.runAfterDelay(MORTAL_LANDS + 3, () -> {
            float lost = afterMelee - golem.getHealth();
            ctx.assertTrue(Math.abs(lost - ThanatosMaceItem.Tuning.MORTAL_DAMAGE) < 0.01F, "the soul sword deals Mortal damage: " + lost);
            ctx.assertFalse(ThanatosMaceItem.isMarked(golem), "the mark is used up");
            ctx.succeed();
        });
    }

    /** Paper: a second hit on a marked target neither refreshes nor stacks the running mark. */
    @GameTest(maxTicks = 200)
    public void thanatos_mortal_rehitKeepsTheRunningMarkNoRefreshNoStack(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        ServerPlayer p = T3TestSupport.player(ctx, ModItems.THANATOS_MACE, 2.5, 1.5, 0.0F);
        IronGolem golem = T3TestSupport.dummy(ctx, EntityTypes.IRON_GOLEM, 2.5, 3.5);
        T3TestSupport.fullSwing(p);
        p.attack(golem);
        float[] afterSecond = new float[1];
        ctx.runAfterDelay(40, () -> {
            golem.damageCooldownTime = 0;
            T3TestSupport.fullSwing(p);
            p.attack(golem);
            afterSecond[0] = golem.getHealth();
        });
        ctx.runAfterDelay(MORTAL_LANDS + 3, () -> ctx.assertTrue(
                Math.abs(afterSecond[0] - golem.getHealth() - ThanatosMaceItem.Tuning.MORTAL_DAMAGE) < 0.01F,
                "the first mark still falls on time, once"));
        ctx.runAfterDelay(MORTAL_LANDS + 50, () -> {
            ctx.assertTrue(Math.abs(afterSecond[0] - golem.getHealth() - ThanatosMaceItem.Tuning.MORTAL_DAMAGE) < 0.01F,
                    "no second (refreshed) sword falls after the re-hit");
            ctx.succeed();
        });
    }

    @GameTest
    public void thanatos_deathsOppression_smashMarksNearbyEnemiesWithoutPull(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        ServerPlayer p = T3TestSupport.player(ctx, ModItems.THANATOS_MACE, 2.5, 1.5, 0.0F);
        IronGolem target = T3TestSupport.dummy(ctx, EntityTypes.IRON_GOLEM, 2.5, 3.0); // survives the smash
        Husk near = T3TestSupport.dummy(ctx, EntityTypes.HUSK, 6.7, 3.0);
        double before = near.position().distanceTo(target.position());
        T3TestSupport.fullSwing(p);
        p.fallDistance = 4.0;
        p.setOnGround(false);
        ctx.assertTrue(MaceItem.canSmashAttack(p), "a natural falling smash");
        p.attack(target);
        ctx.assertTrue(ThanatosMaceItem.isMarked(target), "the struck target is marked");
        ctx.assertTrue(ThanatosMaceItem.isMarked(near), "an enemy within the oppression radius is marked too");
        ctx.assertTrue(near.getHealth() < near.getMaxHealth(), "and pressed (oppression damage)");
        ctx.assertTrue(near.hasEffect(MobEffects.SLOWNESS), "and slowed");
        ctx.assertTrue(near.position().distanceTo(target.position()) >= before - 1.0E-6, "nobody is pulled in");
        ctx.assertTrue(mace().oppressionAbility().remainingTicks(p) > 0, "Paper oppression cooldown started");
        ctx.succeed();
    }

    @GameTest
    public void thanatos_deathsOppression_ordinaryHitMarksOnlyTheTarget(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        ServerPlayer p = T3TestSupport.player(ctx, ModItems.THANATOS_MACE, 2.5, 1.5, 0.0F);
        Husk target = T3TestSupport.dummy(ctx, EntityTypes.HUSK, 2.5, 3.0);
        Husk near = T3TestSupport.dummy(ctx, EntityTypes.HUSK, 6.7, 3.0);
        T3TestSupport.fullSwing(p);
        p.attack(target);
        ctx.assertTrue(ThanatosMaceItem.isMarked(target), "the struck target is marked");
        ctx.assertFalse(ThanatosMaceItem.isMarked(near), "without a smash nobody else is marked");
        ctx.assertTrue(mace().oppressionAbility().remainingTicks(p) == 0, "no oppression");
        ctx.succeed();
    }

    @GameTest(maxTicks = 40)
    public void thanatos_empower_twoMarksGiveSpeedAndOneHitPlusTwentyPercent(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        ServerPlayer p = T3TestSupport.player(ctx, ModItems.THANATOS_MACE, 2.5, 1.5, 0.0F);
        Husk a = T3TestSupport.dummy(ctx, EntityTypes.HUSK, 5.5, 5.5);
        Husk b = T3TestSupport.dummy(ctx, EntityTypes.HUSK, 6.5, 5.5);
        IronGolem golem = T3TestSupport.dummy(ctx, EntityTypes.IRON_GOLEM, 2.5, 3.5);
        ThanatosMaceItem.applyMortal(p, a);
        ThanatosMaceItem.applyMortal(p, b);
        ctx.runAfterDelay(2, () -> { // one tick for the held mace's attack attributes to apply
            ctx.assertTrue(ThanatosMaceItem.marksNear(p, ThanatosMaceItem.Tuning.MARK_COUNT_RADIUS) == 2, "two marks");
            ctx.assertTrue(mace().forceSkill(p, p.getMainHandItem(), T3Skill.RIGHT, null), "mode 1 cast");
            ctx.assertTrue(mace().empowerAbility().remainingTicks(p) > 0 && mace().judgmentAbility().remainingTicks(p) == 0,
                    "mode 1 (not mode 2) went on cooldown");
            ctx.assertTrue(p.hasEffect(MobEffects.SPEED), "movement speed up");
            ctx.assertTrue(ThanatosMaceItem.isEmpowered(p), "next first hit is empowered");
            ctx.assertFalse(mace().forceSkill(p, p.getMainHandItem(), T3Skill.RIGHT, null), "mode 1 refused while cooling down");
            float hp = golem.getHealth();
            T3TestSupport.fullSwing(p);
            p.attack(golem);
            float first = hp - golem.getHealth();
            golem.damageCooldownTime = 0;
            hp = golem.getHealth();
            T3TestSupport.fullSwing(p);
            p.attack(golem);
            float second = hp - golem.getHealth();
            ctx.assertTrue(Math.abs(first - second * (1.0F + ThanatosMaceItem.Tuning.EMPOWER_BONUS)) < 0.01F,
                    "the first hit deals +20 %, only once: " + first + " vs " + second);
            ctx.assertFalse(ThanatosMaceItem.isEmpowered(p), "used up");
            ctx.succeed();
        });
    }

    @GameTest(maxTicks = 60)
    public void thanatos_empower_worksWithNoMarks(GameTestHelper ctx) {
        ServerPlayer p = T3TestSupport.player(ctx, ModItems.THANATOS_MACE, 2.5, 1.5, 0.0F);
        ctx.assertTrue(mace().forceSkill(p, p.getMainHandItem(), T3Skill.RIGHT, null), "0 marks (design 0–2) still casts mode 1");
        ctx.assertTrue(ThanatosMaceItem.isEmpowered(p), "empowered");
        ctx.succeed();
    }

    @GameTest(maxTicks = 80)
    public void thanatos_finalJudgment_threeMarksLeapAndJudgeWithDebuffsAndMarkDamage(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        ServerPlayer p = T3TestSupport.player(ctx, ModItems.THANATOS_MACE, 1.5, 1.5, 0.0F);
        IronGolem[] marked = {T3TestSupport.dummy(ctx, EntityTypes.IRON_GOLEM, 5.5, 2.5),
                T3TestSupport.dummy(ctx, EntityTypes.IRON_GOLEM, 2.5, 5.5), T3TestSupport.dummy(ctx, EntityTypes.IRON_GOLEM, 5.5, 5.5)};
        IronGolem unmarked = T3TestSupport.dummy(ctx, EntityTypes.IRON_GOLEM, 3.5, 3.5);
        for (IronGolem g : marked) ThanatosMaceItem.applyMortal(p, g);
        ctx.runAfterDelay(1, () -> {
            ctx.assertTrue(mace().forceSkill(p, p.getMainHandItem(), T3Skill.RIGHT, null), "mode 2 cast");
            ctx.assertTrue(mace().judgmentAbility().remainingTicks(p) > 0 && mace().empowerAbility().remainingTicks(p) == 0,
                    "mode 2 (not mode 1) went on cooldown");
            ctx.assertFalse(mace().forceSkill(p, p.getMainHandItem(), T3Skill.RIGHT, null), "mode 2 refused while cooling down");
        });
        int launch = 1 + ThanatosMaceItem.Tuning.JUDGMENT_CHARGE + 1;
        ctx.runAfterDelay(launch, () -> {
            ctx.assertTrue(Math.abs(p.getDeltaMovement().y - ThanatosMaceItem.Tuning.JUDGMENT_LAUNCH) < 1.0E-6, "the compressed leap");
            ctx.assertTrue(unmarked.getHealth() == unmarked.getMaxHealth(), "no damage before landing");
            p.setOnGround(false);
        });
        ctx.runAfterDelay(launch + 8, () -> p.setOnGround(true));
        ctx.runAfterDelay(launch + 10, () -> {
            float plain = unmarked.getMaxHealth() - unmarked.getHealth();
            ctx.assertTrue(Math.abs(plain - ThanatosMaceItem.Tuning.JUDGMENT_DAMAGE) < 0.01F, "landing judgment damage: " + plain);
            for (IronGolem g : marked) {
                float lost = g.getMaxHealth() - g.getHealth();
                ctx.assertTrue(Math.abs(lost - ThanatosMaceItem.Tuning.JUDGMENT_DAMAGE - ThanatosMaceItem.Tuning.JUDGMENT_MARK_BONUS) < 0.01F,
                        "a marked enemy takes the mark-linked damage too: " + lost);
                ctx.assertTrue(g.hasEffect(MobEffects.WITHER) && g.hasEffect(MobEffects.SLOWNESS) && g.hasEffect(MobEffects.WEAKNESS),
                        "wither, slowness and weakness");
            }
            ctx.assertTrue(ThanatosMaceItem.isMarked(unmarked), "the judgment marks what it hits (Paper)");
            T3Scheduler.cancelAll(p);
            ctx.succeed();
        });
    }

    /** Each mode has its own cooldown: mode 1 cooling down does not block mode 2 once 3 marks exist. */
    @GameTest(maxTicks = 40)
    public void thanatos_rightClick_modesHaveSeparateCooldowns(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        ServerPlayer p = T3TestSupport.player(ctx, ModItems.THANATOS_MACE, 1.5, 1.5, 0.0F);
        ctx.assertTrue(mace().forceSkill(p, p.getMainHandItem(), T3Skill.RIGHT, null), "mode 1");
        for (int i = 0; i < 3; i++) ThanatosMaceItem.applyMortal(p, T3TestSupport.dummy(ctx, EntityTypes.HUSK, 3.5 + i, 5.5));
        ctx.runAfterDelay(1, () -> {
            ctx.assertTrue(mace().forceSkill(p, p.getMainHandItem(), T3Skill.RIGHT, null), "mode 2 while mode 1 cools down");
            ctx.assertTrue(mace().judgmentAbility().remainingTicks(p) > 0, "mode 2 cooldown");
            T3Scheduler.cancelAll(p);
            ctx.succeed();
        });
    }

    @GameTest(maxTicks = 60, padding = 32)
    public void thanatos_deathSentence_rootsDebuffsThenGiantMaceFalls(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        ServerPlayer p = T3TestSupport.player(ctx, ModItems.THANATOS_MACE, 4.5, 0.5, 0.0F);
        IronGolem golem = T3TestSupport.dummy(ctx, EntityTypes.IRON_GOLEM, 4.5, 5.5);
        T3TestSupport.pinnedButMovable(golem);
        ctx.assertTrue(mace().forceSkill(p, p.getMainHandItem(), T3Skill.F, null), "Death Sentence cast on the enemy in front");
        ctx.assertTrue(mace().sentenceAbility().remainingTicks(p) > 0, "cooldown");
        ctx.runAfterDelay(3, () -> {
            golem.setDeltaMovement(0.5, 0.0, 0.5);
        });
        ctx.runAfterDelay(5, () -> {
            ctx.assertTrue(golem.getDeltaMovement().horizontalDistanceSqr() < 1.0E-6, "the enemy is held in place");
            ctx.assertTrue(golem.hasEffect(MobEffects.WEAKNESS) && golem.hasEffect(MobEffects.SLOWNESS) && golem.hasEffect(MobEffects.WITHER),
                    "weakness, slowness and wither");
            ctx.assertTrue(golem.getMaxHealth() - golem.getHealth() < 2.0F, "the mace has not landed yet (only wither ticks)");
        });
        ctx.runAfterDelay(ThanatosMaceItem.Tuning.SENTENCE_FALL + 3, () -> {
            float lost = golem.getMaxHealth() - golem.getHealth();
            ctx.assertTrue(lost >= ThanatosMaceItem.Tuning.SENTENCE_DAMAGE, "the giant mace deals heavy damage: " + lost);
            T3Scheduler.cancelAll(p);
            ctx.succeed();
        });
    }

    @GameTest(padding = 32)
    public void thanatos_deathSentence_noEnemyInFrontStartsNoCooldown(GameTestHelper ctx) {
        ServerPlayer p = T3TestSupport.player(ctx, ModItems.THANATOS_MACE, 4.5, 4.5, 0.0F);
        T3TestSupport.dummy(ctx, EntityTypes.HUSK, 4.5, 1.0); // behind the player
        ctx.assertFalse(mace().forceSkill(p, p.getMainHandItem(), T3Skill.F, null), "nothing in front");
        ctx.assertTrue(mace().sentenceAbility().remainingTicks(p) == 0, "no cooldown");
        ctx.succeed();
    }

    /** Vanilla smash damage is kept, and the enhancement smash bonus (MaceItemMixin) never applies to the T3 mace. */
    @GameTest
    public void thanatos_mace_vanillaSmashDamageKeptNoEnhancementBonus(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        ServerPlayer p = T3TestSupport.player(ctx, ModItems.THANATOS_MACE, 2.5, 1.5, 0.0F);
        Husk husk = T3TestSupport.dummy(ctx, EntityTypes.HUSK, 2.5, 3.0);
        p.fallDistance = 6.0;
        p.setOnGround(false);
        float thanatos = mace().getAttackDamageBonus(husk, 6.0F, p.damageSources().mace(p));
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.MACE));
        float vanilla = Items.MACE.getAttackDamageBonus(husk, 6.0F, p.damageSources().mace(p));
        ctx.assertTrue(thanatos == vanilla && Math.abs(vanilla - 18.0F) < 1.0E-4F, "same smash bonus as a vanilla mace: " + thanatos + " / " + vanilla);
        ItemStack enhanced = new ItemStack(Items.MACE);
        enhanced.set(ModDataComponents.ENHANCEMENT_LEVEL, 10);
        p.setItemInHand(InteractionHand.MAIN_HAND, enhanced);
        ctx.assertTrue(Items.MACE.getAttackDamageBonus(husk, 6.0F, p.damageSources().mace(p)) > vanilla,
                "(control) the mixin does raise an enhanced ordinary mace");
        ItemStack t3 = new ItemStack(ModItems.THANATOS_MACE);
        ctx.assertTrue(EnhancementOperation.level(t3) == 0, "the T3 mace carries no enhancement level");
        ctx.assertTrue(EnhancementOperation.preview(t3, new ItemStack(ModItems.ENHANCEMENT_STONE, 64)).isEmpty(),
                "and the anvil refuses to give it one");
        ctx.succeed();
    }
}
