package dev.itzgamesgd.moreminecrafts.special.t3;

import dev.itzgamesgd.moreminecrafts.registry.ModItems;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.item.ItemStack;

/** 뇌신의 도끼 (design §2.4, Paper prototype): 체인 라이트닝, 뇌신격, 천뢰폭발. */
public final class T3ThunderGodsAxeGameTests {
    private static ThunderGodsAxeItem axe() { return (ThunderGodsAxeItem) ModItems.THUNDER_GODS_AXE; }

    @GameTest(maxTicks = 40)
    public void thunderAxe_chainLightning_jumpsToAtMostTwoEnemies(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        ServerPlayer p = T3TestSupport.player(ctx, ModItems.THUNDER_GODS_AXE, 1.5, 0.3, 0.0F); // facing +z
        Husk a = T3TestSupport.dummy(ctx, EntityTypes.HUSK, 1.5, 1.5);
        Husk b = T3TestSupport.dummy(ctx, EntityTypes.HUSK, 1.5, 3.5);
        Husk c = T3TestSupport.dummy(ctx, EntityTypes.HUSK, 1.5, 5.5);
        Husk d = T3TestSupport.dummy(ctx, EntityTypes.HUSK, 3.5, 5.5);
        float hb = b.getHealth(), hc = c.getHealth(), hd = d.getHealth();
        ctx.assertTrue(ThunderGodsAxeItem.chainRoute(p, a).size() == ThunderGodsAxeItem.Tuning.CHAIN_MAX_JUMPS,
                "three enemies in reach, the route stops at two");
        T3TestSupport.fullSwing(p);
        p.attack(a);
        ctx.runAfterDelay(8, () -> {
            ctx.assertTrue(b.getHealth() < hb, "first chain hits the nearest enemy");
            ctx.assertTrue(c.getHealth() < hc, "second chain hits the next one");
            ctx.assertTrue(d.getHealth() == hd, "no third chain");
            ctx.assertTrue(dev.itzgamesgd.moreminecrafts.special.T2CounterProbe.lightningProgress(p.getUUID()) == 0,
                    "the T2 Lightning Sword 5-hit counter is untouched");
            ctx.succeed();
        });
    }

    @GameTest(maxTicks = 40)
    public void thunderAxe_chainLightning_chainsOnAnUnchargedSwingToo(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        ServerPlayer p = T3TestSupport.player(ctx, ModItems.THUNDER_GODS_AXE, 1.5, 0.3, 0.0F);
        Husk a = T3TestSupport.dummy(ctx, EntityTypes.HUSK, 1.5, 1.5);
        Husk b = T3TestSupport.dummy(ctx, EntityTypes.HUSK, 1.5, 3.5);
        float hb = b.getHealth();
        p.attack(a); // the mock player's attack timer is empty: a spam click
        ctx.runAfterDelay(8, () -> {
            ctx.assertTrue(b.getHealth() < hb, "design §2.4 chains on every hit, also a partial-strength one");
            ctx.succeed();
        });
    }

    @GameTest(maxTicks = 60, padding = 32)
    public void thunderAxe_thunderGodStrike_fullChargeFanHitsAheadOncePerTarget(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        ServerPlayer p = T3TestSupport.player(ctx, ModItems.THUNDER_GODS_AXE, 0.5, 3.5, -90.0F); // facing +x
        IronGolem ahead = T3TestSupport.dummy(ctx, EntityTypes.IRON_GOLEM, 6.5, 3.5); // wave 2 centre lane (distance 6)
        IronGolem beside = T3TestSupport.dummy(ctx, EntityTypes.IRON_GOLEM, 1.0, 6.7); // level with the caster, 3.2 to the side (inside the area edge)
        ItemStack stack = p.getMainHandItem();
        ctx.assertFalse(axe().releaseCharge(p, stack, ThunderGodsAxeItem.Tuning.STRIKE_FULL_CHARGE - 1), "under-charged release refused");
        ctx.assertTrue(axe().strikeAbility().remainingTicks(p) == 0, "no cooldown from a short charge");
        ctx.assertTrue(stack.getItem().releaseUsing(stack, ctx.getLevel(), p,
                T3WeaponItem.USE_DURATION - ThunderGodsAxeItem.Tuning.STRIKE_FULL_CHARGE), "full charge releases the strike");
        ctx.assertFalse(axe().forceSkill(p, stack, T3Skill.CHARGE, null), "refused while cooling down");
        ctx.runAfterDelay(ThunderGodsAxeItem.Tuning.STRIKE_WAVES * ThunderGodsAxeItem.Tuning.STRIKE_WAVE_INTERVAL + 4, () -> {
            float lost = ahead.getMaxHealth() - ahead.getHealth();
            ctx.assertTrue(Math.abs(lost - ThunderGodsAxeItem.Tuning.STRIKE_DAMAGE) < 0.01F,
                    "the target ahead is struck exactly once across all waves: " + lost);
            ctx.assertTrue(beside.getHealth() == beside.getMaxHealth(), "the fan does not reach beside the caster");
            ctx.succeed();
        });
    }

    @GameTest(maxTicks = 60, padding = 32)
    public void thunderAxe_heavenlyBurst_strikesNearestFirstInWavesOfFour(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        ServerPlayer p = T3TestSupport.player(ctx, ModItems.THUNDER_GODS_AXE, 0.5, 0.5, 0.0F);
        Husk[] near = {
                T3TestSupport.dummy(ctx, EntityTypes.HUSK, 2.5, 0.5),
                T3TestSupport.dummy(ctx, EntityTypes.HUSK, 0.5, 3.0),
                T3TestSupport.dummy(ctx, EntityTypes.HUSK, 3.5, 3.5),
                T3TestSupport.dummy(ctx, EntityTypes.HUSK, 5.5, 0.5)};
        Husk far = T3TestSupport.dummy(ctx, EntityTypes.HUSK, 7.0, 7.0);
        ctx.assertTrue(axe().forceSkill(p, p.getMainHandItem(), T3Skill.F, null), "F bursts");
        ctx.assertFalse(axe().forceSkill(p, p.getMainHandItem(), T3Skill.F, null), "refused while cooling down");
        ctx.runAfterDelay(2, () -> {
            for (Husk h : near) ctx.assertTrue(h.getHealth() < h.getMaxHealth(), "the four nearest are struck in the first wave");
            ctx.assertTrue(far.getHealth() == far.getMaxHealth(), "the fifth waits for the next wave");
        });
        ctx.runAfterDelay(2 + ThunderGodsAxeItem.Tuning.BURST_WAVE_INTERVAL + 2, () -> {
            ctx.assertTrue(far.getHealth() < far.getMaxHealth(), "the second wave reaches the farthest");
            ctx.succeed();
        });
    }
}
