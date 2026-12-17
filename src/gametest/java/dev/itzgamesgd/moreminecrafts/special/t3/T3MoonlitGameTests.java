package dev.itzgamesgd.moreminecrafts.special.t3;

import dev.itzgamesgd.moreminecrafts.registry.ModItems;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** 월야잔광 (design §2.6): 여광 & 잔광, Shift+Jump 월야 강하 (and jump routing), 만월의 부메랑 참격. */
public final class T3MoonlitGameTests {
    private static MoonlitAfterglowItem sword() { return (MoonlitAfterglowItem) ModItems.MOONLIT_AFTERGLOW; }

    @GameTest(maxTicks = 30)
    public void moonlit_afterglow_extraSlashLandsAfterTheDelay(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        ServerPlayer p = T3TestSupport.player(ctx, ModItems.MOONLIT_AFTERGLOW, 2.5, 1.5, 0.0F);
        IronGolem golem = T3TestSupport.dummy(ctx, EntityTypes.IRON_GOLEM, 2.5, 3.5);
        T3TestSupport.fullSwing(p);
        p.attack(golem);
        float afterMelee = golem.getHealth();
        ctx.assertTrue(afterMelee < golem.getMaxHealth(), "the melee hit lands");
        ctx.runAfterDelay(MoonlitAfterglowItem.Tuning.AFTERGLOW_DELAY - 2, () ->
                ctx.assertTrue(golem.getHealth() == afterMelee, "no afterimage slash yet"));
        ctx.runAfterDelay(MoonlitAfterglowItem.Tuning.AFTERGLOW_DELAY + 2, () -> {
            float extra = afterMelee - golem.getHealth();
            ctx.assertTrue(Math.abs(extra - MoonlitAfterglowItem.Tuning.AFTERGLOW_DAMAGE) < 0.01F, "the moonlight afterimage slash: " + extra);
            ctx.succeed();
        });
    }

    @GameTest(maxTicks = 30)
    public void moonlit_mitigation_reducesDamageBrieflyThenExpires(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        ServerPlayer p = T3TestSupport.player(ctx, ModItems.MOONLIT_AFTERGLOW, 2.5, 1.5, 0.0F);
        p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        p.connection.handleAcceptPlayerLoad(new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket()); // else invulnerable
        IronGolem golem = T3TestSupport.dummy(ctx, EntityTypes.IRON_GOLEM, 2.5, 3.5);
        T3TestSupport.fullSwing(p);
        p.attack(golem);
        float hp = p.getHealth();
        p.hurtServer(p.level(), p.damageSources().generic(), 10.0F);
        float reduced = hp - p.getHealth();
        ctx.assertTrue(Math.abs(reduced - 10.0F * (1.0F - MoonlitAfterglowItem.Tuning.MITIGATION)) < 0.01F,
                "damage right after a hit is reduced: " + reduced);
        ctx.runAfterDelay(MoonlitAfterglowItem.Tuning.MITIGATION_TICKS + 2, () -> {
            p.damageCooldownTime = 0;
            p.setHealth(p.getMaxHealth());
            p.hurtServer(p.level(), p.damageSources().generic(), 10.0F);
            float full = p.getMaxHealth() - p.getHealth();
            ctx.assertTrue(Math.abs(full - 10.0F) < 0.01F, "the reduction has expired: " + full);
            ctx.succeed();
        });
    }

    @GameTest(maxTicks = 20, padding = 32)
    public void moonlit_step_shortMoveInFacingDirectionWithCooldown(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        ServerPlayer p = T3TestSupport.player(ctx, ModItems.MOONLIT_AFTERGLOW, 1.5, 1.5, -90.0F); // facing +x
        Husk husk = T3TestSupport.dummy(ctx, EntityTypes.HUSK, 3.0, 1.5);
        Vec3 start = p.position();
        T3TestSupport.fullSwing(p);
        p.attack(husk);
        Vec3 moved = p.position().subtract(start);
        ctx.assertTrue(Math.abs(moved.x - MoonlitAfterglowItem.Tuning.STEP_DISTANCE) < 0.05 && Math.abs(moved.z) < 0.05,
                "a short step in the facing direction: " + moved);
        ctx.assertTrue(sword().stepAbility().remainingTicks(p) > 0, "Paper yugwang cooldown");
        Vec3 second = p.position();
        husk.damageCooldownTime = 0;
        T3TestSupport.fullSwing(p);
        p.attack(husk);
        ctx.assertTrue(p.position().distanceTo(second) < 1.0E-6, "no second step while it cools down");
        ctx.succeed();
    }

    /** Shift+Jump: rise → re-jump dives toward the look direction → slide → 1 s later piercing slashes. Server time unchanged. */
    @GameTest(maxTicks = 80, padding = 32)
    public void moonlit_descent_riseDiveSlideThenPiercingSlashesAfterOneSecond(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        ServerPlayer p = T3TestSupport.player(ctx, ModItems.MOONLIT_AFTERGLOW, 1.5, 3.5, -90.0F); // looking +x
        IronGolem a = T3TestSupport.dummy(ctx, EntityTypes.IRON_GOLEM, 4.5, 3.5);   // on the 0° slash line
        IronGolem b = T3TestSupport.dummy(ctx, EntityTypes.IRON_GOLEM, 6.5, 3.5);   // same line, behind a: piercing
        long clock0 = p.level().getOverworldClockTime(), game0 = p.level().getGameTime();
        p.setShiftKeyDown(true);
        ctx.assertTrue(T3Input.onJump(p), "Shift+Jump with Moonlit in the main hand is taken by the weapon");
        ctx.assertTrue(MoonlitAfterglowItem.descentPhase(p) == MoonlitAfterglowItem.DescentPhase.RISING, "rising");
        ctx.assertTrue(Math.abs(p.getDeltaMovement().y - MoonlitAfterglowItem.Tuning.RISE_VELOCITY) < 1.0E-6, "a big rise");
        ctx.assertTrue(sword().descentAbility().remainingTicks(p) > 0, "descent cooldown");
        p.setShiftKeyDown(false);
        p.setOnGround(false);
        ctx.runAfterDelay(5, () -> {
            p.setXRot(30.0F); // look ahead and down
            ctx.assertTrue(T3Input.onJump(p), "the re-jump is taken by the weapon (no shift needed)");
        });
        ctx.runAfterDelay(7, () -> {
            ctx.assertTrue(MoonlitAfterglowItem.descentPhase(p) == MoonlitAfterglowItem.DescentPhase.DIVING, "diving");
            Vec3 v = p.getDeltaMovement();
            ctx.assertTrue(v.y < 0 && v.x > 0, "dives toward where the player looks: " + v);
            p.setOnGround(true);
        });
        int[] landed = new int[1];
        ctx.runAfterDelay(9, () -> {
            ctx.assertTrue(MoonlitAfterglowItem.descentPhase(p) == MoonlitAfterglowItem.DescentPhase.LANDED, "landed");
            Vec3 v = p.getDeltaMovement();
            ctx.assertTrue(v.x > 1.0 && Math.abs(v.z) < 1.0E-6 && v.y == 0.0, "slides on in the dive direction: " + v);
            ctx.assertTrue(a.getHealth() == a.getMaxHealth(), "no slash at the landing itself");
        });
        ctx.runAfterDelay(9 + MoonlitAfterglowItem.Tuning.SLASH_DELAY - 3, () ->
                ctx.assertTrue(a.getHealth() == a.getMaxHealth() && b.getHealth() == b.getMaxHealth(), "nothing before 1 s"));
        ctx.runAfterDelay(9 + MoonlitAfterglowItem.Tuning.SLASH_DELAY + MoonlitAfterglowItem.Tuning.SLASH_TRAVEL + 2, () -> {
            ctx.assertTrue(a.getMaxHealth() - a.getHealth() >= MoonlitAfterglowItem.Tuning.SLASH_DAMAGE - 0.01F, "the slash hits the first");
            ctx.assertTrue(b.getMaxHealth() - b.getHealth() >= MoonlitAfterglowItem.Tuning.SLASH_DAMAGE - 0.01F, "and pierces to the one behind");
            ctx.assertTrue(MoonlitAfterglowItem.descentPhase(p) == null, "the descent is over");
            long clockDrift = (p.level().getOverworldClockTime() - clock0) - (p.level().getGameTime() - game0);
            ctx.assertTrue(p.level().getOverworldClockTime() == clock0 || clockDrift == 0,
                    "the server's day time was not changed (night sky is client-only)");
            ctx.succeed();
        });
    }

    @GameTest(maxTicks = 100)
    public void moonlit_descent_noRejumpEndsAfterTheWindow(GameTestHelper ctx) {
        ServerPlayer p = T3TestSupport.player(ctx, ModItems.MOONLIT_AFTERGLOW, 2.5, 2.5, 0.0F);
        ctx.assertTrue(sword().forceSkill(p, p.getMainHandItem(), T3Skill.SPECIAL, null), "rise");
        p.setOnGround(false);
        ctx.runAfterDelay(MoonlitAfterglowItem.Tuning.REJUMP_WINDOW + 4, () -> {
            ctx.assertTrue(MoonlitAfterglowItem.descentPhase(p) == null, "without a re-jump the descent ends");
            T3Scheduler.cancelAll(p);
            ctx.succeed();
        });
    }

    @GameTest
    public void moonlit_jump_otherJumpsKeepTheExistingRoute(GameTestHelper ctx) {
        ServerPlayer p = T3TestSupport.player(ctx, Items.DIAMOND_SWORD, 2.5, 2.5, 0.0F);
        p.setShiftKeyDown(true);
        ctx.assertFalse(T3Input.onJump(p), "Shift+Jump without Moonlit goes to research movement / enchantments as before");
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(ModItems.MOONLIT_AFTERGLOW));
        p.setShiftKeyDown(false);
        ctx.assertFalse(T3Input.onJump(p), "a plain jump with Moonlit (no descent running) goes the existing way");
        ctx.assertTrue(sword().descentAbility().remainingTicks(p) == 0, "and starts nothing");
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
        p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, new net.minecraft.world.item.ItemStack(ModItems.MOONLIT_AFTERGLOW));
        p.setShiftKeyDown(true);
        ctx.assertFalse(T3Input.onJump(p), "Moonlit only in the off hand: not taken");
        ctx.succeed();
    }

    @GameTest(maxTicks = 300, padding = 32)
    public void moonlit_boomerang_sixteenSlashesAtMostThreeHitsEachHealOnePercent(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        ServerPlayer p = T3TestSupport.player(ctx, ModItems.MOONLIT_AFTERGLOW, 1.5, 1.5, 0.0F);
        p.setHealth(10.0F);
        p.getFoodData().setFoodLevel(10); // no natural regeneration (needs 18) and no starvation, so only the boomerang heals
        IronGolem golem = T3TestSupport.dummy(ctx, EntityTypes.IRON_GOLEM, 5.5, 5.5);
        IronGolem far = T3TestSupport.dummy(ctx, EntityTypes.IRON_GOLEM, 1.5, 19.0); // more than 15 away
        ctx.assertTrue(sword().forceSkill(p, p.getMainHandItem(), T3Skill.F, null), "boomerang cast");
        int launched = MoonlitAfterglowItem.boomerangsInFlight(p);
        ctx.assertTrue(launched == MoonlitAfterglowItem.Tuning.BOOMERANG_DIRECTIONS * MoonlitAfterglowItem.Tuning.BOOMERANG_PER_DIRECTION
                && launched >= 16, "16 crescent slashes in 8 directions: " + launched);
        ctx.assertTrue(sword().boomerangAbility().remainingTicks(p) > 0, "cooldown");
        float hp0 = p.getHealth();
        ctx.runAfterDelay(MoonlitAfterglowItem.Tuning.BOOMERANG_MAX_LIFE + 60, () -> {
            ctx.assertTrue(MoonlitAfterglowItem.boomerangsInFlight(p) == 0, "every slash came back and was absorbed");
            float lost = golem.getMaxHealth() - golem.getHealth();
            float maxDamage = launched * MoonlitAfterglowItem.Tuning.BOOMERANG_MAX_HITS * MoonlitAfterglowItem.Tuning.BOOMERANG_DAMAGE;
            ctx.assertTrue(lost <= maxDamage + 0.01F, "at most 3 hits per slash: " + lost + " <= " + maxDamage);
            ctx.assertTrue(lost > launched * MoonlitAfterglowItem.Tuning.BOOMERANG_DAMAGE,
                    "slashes hit the same enemy more than once (repeats allowed): " + lost);
            ctx.assertTrue(far.getHealth() == far.getMaxHealth(), "an enemy beyond 15 is not hunted");
            float healed = p.getHealth() - hp0;
            ctx.assertTrue(Math.abs(healed - lost * MoonlitAfterglowItem.Tuning.BOOMERANG_HEAL) < 0.01F,
                    "heals 1 % of the damage dealt: " + healed + " for " + lost);
            ctx.succeed();
        });
    }

    @GameTest(padding = 32)
    public void moonlit_boomerang_noEnemyStartsNoCooldown(GameTestHelper ctx) {
        ServerPlayer p = T3TestSupport.player(ctx, ModItems.MOONLIT_AFTERGLOW, 4.5, 4.5, 0.0F);
        ctx.assertFalse(sword().forceSkill(p, p.getMainHandItem(), T3Skill.F, null), "no enemy within 15");
        ctx.assertTrue(sword().boomerangAbility().remainingTicks(p) == 0, "no cooldown");
        ctx.succeed();
    }
}
