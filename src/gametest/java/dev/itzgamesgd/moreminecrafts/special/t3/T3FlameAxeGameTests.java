package dev.itzgamesgd.moreminecrafts.special.t3;

import dev.itzgamesgd.moreminecrafts.registry.ModItems;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** 화염 도끼 (design §2.3): 지각 분쇄, 화염 파도, 분출하는 불기둥. */
public final class T3FlameAxeGameTests {
    private static FlameAxeItem axe() { return (FlameAxeItem) ModItems.FLAME_AXE; }

    @GameTest
    public void flameAxe_groundSplit_jumpCritAfterTenSecondsIdleSplashesAndBurns(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        ServerPlayer p = T3TestSupport.player(ctx, ModItems.FLAME_AXE, 2.5, 1.5, 0.0F);
        Husk target = T3TestSupport.dummy(ctx, EntityTypes.HUSK, 2.5, 3.0);
        Husk bystander = T3TestSupport.dummy(ctx, EntityTypes.HUSK, 4.5, 3.5);
        float hp = bystander.getHealth();
        T3TestSupport.jumpCrit(p);
        T3TestSupport.lastMobHit(p, FlameAxeItem.Tuning.GROUND_SPLIT_IDLE_TICKS + 20);
        p.attack(target);
        ctx.assertTrue(T3TestSupport.lost(bystander, hp) >= FlameAxeItem.Tuning.GROUND_SPLIT_DAMAGE - 3.0F,
                "the ground split hurts an enemy next to the hit: " + T3TestSupport.lost(bystander, hp));
        ctx.assertTrue(bystander.isOnFire(), "the split sets enemies burning");
        ctx.assertTrue(axe().groundSplitAbility().remainingTicks(p) == FlameAxeItem.Tuning.GROUND_SPLIT_COOLDOWN,
                "the 20 s cooldown starts");
        ctx.succeed();
    }

    @GameTest
    public void flameAxe_groundSplit_noSplitWithinTenSecondsOfAHit(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        ServerPlayer p = T3TestSupport.player(ctx, ModItems.FLAME_AXE, 2.5, 1.5, 0.0F);
        Husk target = T3TestSupport.dummy(ctx, EntityTypes.HUSK, 2.5, 3.0);
        Husk bystander = T3TestSupport.dummy(ctx, EntityTypes.HUSK, 4.5, 3.5);
        float hp = bystander.getHealth();
        T3TestSupport.jumpCrit(p);
        T3TestSupport.lastMobHit(p, FlameAxeItem.Tuning.GROUND_SPLIT_IDLE_TICKS - 20);
        p.attack(target);
        ctx.assertTrue(bystander.getHealth() == hp, "no split: something was hit 9 s ago");
        ctx.assertTrue(axe().groundSplitAbility().remainingTicks(p) == 0, "no cooldown starts");
        ctx.succeed();
    }

    @GameTest
    public void flameAxe_groundSplit_armorStandHitDoesNotResetTheIdleTimer(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        ServerPlayer p = T3TestSupport.player(ctx, ModItems.FLAME_AXE, 2.5, 1.5, 0.0F);
        Husk target = T3TestSupport.dummy(ctx, EntityTypes.HUSK, 2.5, 3.0);
        Husk bystander = T3TestSupport.dummy(ctx, EntityTypes.HUSK, 4.5, 3.5);
        ArmorStand stand = ctx.spawn(EntityTypes.ARMOR_STAND, new Vec3(6.5, 1.0, 0.5));
        float hp = bystander.getHealth();
        T3TestSupport.lastMobHit(p, FlameAxeItem.Tuning.GROUND_SPLIT_IDLE_TICKS + 20);
        T3TestSupport.fullSwing(p); // grounded: no jump-critical, so no split from this swing
        p.attack(stand);
        T3TestSupport.jumpCrit(p);
        p.attack(target);
        ctx.assertTrue(T3TestSupport.lost(bystander, hp) > 0.0F, "hitting an armor stand is not hitting a mob: the split still fires");
        ctx.succeed();
    }

    @GameTest
    public void flameAxe_groundSplit_playerHitDoesNotResetTheIdleTimer(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        ServerPlayer p = T3TestSupport.player(ctx, ModItems.FLAME_AXE, 2.5, 1.5, 0.0F);
        ServerPlayer other = T3TestSupport.player(ctx, null, 6.5, 0.5, 0.0F);
        Husk target = T3TestSupport.dummy(ctx, EntityTypes.HUSK, 2.5, 3.0);
        Husk bystander = T3TestSupport.dummy(ctx, EntityTypes.HUSK, 4.5, 3.5);
        float hp = bystander.getHealth();
        T3TestSupport.lastMobHit(p, FlameAxeItem.Tuning.GROUND_SPLIT_IDLE_TICKS + 20);
        T3TestSupport.fullSwing(p); // grounded hit on a player
        p.attack(other);
        T3TestSupport.jumpCrit(p);
        p.attack(target);
        ctx.assertTrue(T3TestSupport.lost(bystander, hp) > 0.0F, "a player is not a mob (design §2.3): the split still fires");
        ctx.succeed();
    }

    @GameTest
    public void flameAxe_groundSplit_mobHitResetsTheIdleTimer(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        ServerPlayer p = T3TestSupport.player(ctx, ModItems.FLAME_AXE, 2.5, 1.5, 0.0F);
        Husk first = T3TestSupport.dummy(ctx, EntityTypes.HUSK, 0.5, 6.5);
        Husk target = T3TestSupport.dummy(ctx, EntityTypes.HUSK, 2.5, 3.0);
        Husk bystander = T3TestSupport.dummy(ctx, EntityTypes.HUSK, 4.5, 3.5);
        float hp = bystander.getHealth();
        T3TestSupport.lastMobHit(p, FlameAxeItem.Tuning.GROUND_SPLIT_IDLE_TICKS + 20);
        T3TestSupport.fullSwing(p); // grounded hit on a mob
        p.attack(first);
        T3TestSupport.jumpCrit(p);
        p.attack(target);
        ctx.assertTrue(bystander.getHealth() == hp, "a mob was hit just now: no split");
        ctx.assertTrue(axe().groundSplitAbility().remainingTicks(p) == 0, "no cooldown starts");
        ctx.succeed();
    }

    @GameTest
    public void flameAxe_groundSplit_noSplitWithoutJumpCritical(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        ServerPlayer p = T3TestSupport.player(ctx, ModItems.FLAME_AXE, 2.5, 1.5, 0.0F);
        Husk target = T3TestSupport.dummy(ctx, EntityTypes.HUSK, 2.5, 3.0);
        Husk bystander = T3TestSupport.dummy(ctx, EntityTypes.HUSK, 4.5, 3.5);
        float hp = bystander.getHealth();
        T3TestSupport.fullSwing(p); // full strength but standing on the ground
        T3TestSupport.lastMobHit(p, FlameAxeItem.Tuning.GROUND_SPLIT_IDLE_TICKS + 20);
        p.attack(target);
        ctx.assertTrue(bystander.getHealth() == hp, "a grounded hit does not split the ground");
        ctx.assertTrue(axe().groundSplitAbility().remainingTicks(p) == 0, "no cooldown starts");
        ctx.succeed();
    }

    @GameTest(maxTicks = 60, padding = 32)
    public void flameAxe_flameWave_fullChargeHitsBurnsAndKnocksBackAlongTheGround(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        ServerPlayer p = T3TestSupport.player(ctx, ModItems.FLAME_AXE, 0.5, 3.5, -90.0F); // facing +x
        Husk ahead = T3TestSupport.dummy(ctx, EntityTypes.HUSK, 5.5, 3.5);
        T3TestSupport.pinnedButMovable(ahead); // NoAI mobs ignore knockback; this one keeps physics but cannot walk
        Husk behind = T3TestSupport.dummy(ctx, EntityTypes.HUSK, 0.5, 6.5);
        float hp = ahead.getHealth(), hpBehind = behind.getHealth();
        double x0 = ahead.getX();
        ItemStack stack = p.getMainHandItem();
        ctx.assertFalse(stack.getItem().releaseUsing(stack, ctx.getLevel(), p,
                T3WeaponItem.USE_DURATION - (FlameAxeItem.Tuning.WAVE_FULL_CHARGE - 5)), "an under-charged release does nothing");
        ctx.assertTrue(axe().waveAbility().remainingTicks(p) == 0, "and starts no cooldown");
        ctx.assertTrue(stack.getItem().releaseUsing(stack, ctx.getLevel(), p,
                T3WeaponItem.USE_DURATION - FlameAxeItem.Tuning.WAVE_FULL_CHARGE), "a fully charged release sends the wave");
        ctx.assertFalse(axe().forceSkill(p, stack, T3Skill.CHARGE, null), "a second wave is refused while cooling down");
        ctx.runAfterDelay(10, () -> {
            ctx.assertTrue(T3TestSupport.lost(ahead, hp) > 5.0F, "the wave hits the enemy ahead: " + T3TestSupport.lost(ahead, hp));
            ctx.assertTrue(ahead.isOnFire(), "and sets it burning");
            ctx.assertTrue(ahead.getX() > x0 + 0.3, "and knocks it forward: moved " + (ahead.getX() - x0));
            ctx.assertTrue(behind.getHealth() == hpBehind, "nothing outside the wave's lane is hit");
            ctx.succeed();
        });
    }

    @GameTest(maxTicks = 60, padding = 32)
    public void flameAxe_flameWave_breaksARaisedShield(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        ServerPlayer p = T3TestSupport.player(ctx, ModItems.FLAME_AXE, 0.5, 3.5, -90.0F);
        Zombie guard = T3TestSupport.dummy(ctx, EntityTypes.ZOMBIE, 4.5, 3.5);
        guard.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        guard.startUsingItem(InteractionHand.OFF_HAND);
        float[] hp = new float[1];
        ctx.runAfterDelay(10, () -> {
            ctx.assertTrue(guard.isBlocking(), "the zombie has its shield up");
            hp[0] = guard.getHealth();
            ctx.assertTrue(axe().forceSkill(p, p.getMainHandItem(), T3Skill.CHARGE, null), "wave released");
        });
        ctx.runAfterDelay(20, () -> {
            ctx.assertFalse(guard.isBlocking(), "the wave knocked the shield down");
            ctx.assertTrue(guard.getHealth() < hp[0], "and the hit went through: " + guard.getHealth());
            ctx.succeed();
        });
    }

    @GameTest(maxTicks = 60, padding = 32)
    public void flameAxe_firePillars_atMostFiveRandomEnemiesWithinTen(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        ServerPlayer p = T3TestSupport.player(ctx, ModItems.FLAME_AXE, 4.0, 4.0, 0.0F);
        // iron golems are 1.4 wide: keep them off the area edge, or they take suffocation damage from the enclosure
        double[][] spots = {{1.5, 1.5}, {4, 1.5}, {6.5, 1.5}, {1.5, 4}, {6.5, 4}, {1.5, 6.5}, {4, 6.5}};
        List<IronGolem> golems = new java.util.ArrayList<>();
        for (double[] s : spots) golems.add(T3TestSupport.dummy(ctx, EntityTypes.IRON_GOLEM, s[0], s[1]));
        ctx.runAfterDelay(2, () -> {
            ctx.assertTrue(FlameAxeItem.pillarTargets(p).size() == FlameAxeItem.Tuning.PILLAR_MAX_TARGETS, "five of seven picked");
            ctx.assertTrue(axe().forceSkill(p, p.getMainHandItem(), T3Skill.F, null), "F erupts");
            ctx.assertFalse(axe().forceSkill(p, p.getMainHandItem(), T3Skill.F, null), "refused while cooling down");
        });
        ctx.runAfterDelay(2 + FlameAxeItem.Tuning.PILLAR_TELEGRAPH - 2, () -> ctx.assertTrue(
                golems.stream().allMatch(g -> g.getHealth() == g.getMaxHealth()), "nothing is hurt during the telegraph"));
        ctx.runAfterDelay(2 + FlameAxeItem.Tuning.PILLAR_TELEGRAPH + 3, () -> {
            long hit = golems.stream().filter(g -> g.getHealth() < g.getMaxHealth()).count();
            ctx.assertTrue(hit == FlameAxeItem.Tuning.PILLAR_MAX_TARGETS, "exactly five pillars hit: " + hit);
            for (Mob g : golems) if (g.getHealth() < g.getMaxHealth()) ctx.assertTrue(
                    g.getMaxHealth() - g.getHealth() >= FlameAxeItem.Tuning.PILLAR_DAMAGE - 0.01F, "full pillar damage");
            ctx.succeed();
        });
    }

    @GameTest(padding = 32)
    public void flameAxe_firePillars_noEnemyInRangeStartsNoCooldown(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        ServerPlayer p = T3TestSupport.player(ctx, ModItems.FLAME_AXE, 4.0, 4.0, 0.0F);
        ctx.assertFalse(axe().forceSkill(p, p.getMainHandItem(), T3Skill.F, null), "no target, no pillars");
        ctx.assertTrue(axe().pillarAbility().remainingTicks(p) == 0, "and no cooldown");
        ctx.succeed();
    }
}
