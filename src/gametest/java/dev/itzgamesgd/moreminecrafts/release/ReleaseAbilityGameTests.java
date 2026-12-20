package dev.itzgamesgd.moreminecrafts.release;

import dev.itzgamesgd.moreminecrafts.ability.AbilityActivation;
import dev.itzgamesgd.moreminecrafts.ability.AbilityAttachments;
import dev.itzgamesgd.moreminecrafts.ability.AbilityCooldowns;
import dev.itzgamesgd.moreminecrafts.ability.FoundationProbeAbility;
import dev.itzgamesgd.moreminecrafts.k5probe.mixin.ReleaseEquipmentUpdateInvoker;
import dev.itzgamesgd.moreminecrafts.k5probe.mixin.T3TestAttackStrengthAccessor;
import dev.itzgamesgd.moreminecrafts.registry.ModItems;
import dev.itzgamesgd.moreminecrafts.special.flame.FlameCleaveAbility;
import dev.itzgamesgd.moreminecrafts.special.wind.WindBladeAbility;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Release validation 2026-12-20, matrix ids LV-4C-*, LV-5A-*, LV-5B-*: the shared player-owned cooldown, the
 * Flame Sword (right-click Flame Cleave, 600-tick cooldown, tenth-hit sweep) and the Wind Sword (right-click Wind
 * Blade, 60-tick cooldown) through the real item-use path. Current authority: STAGE_2_GAMEPLAY_RECONCILIATION.md
 * "T2 roster and ability contracts". Values that only the code carries (cleave range 7, blade range 12) are
 * exercised as implemented and flagged DECISION in the matrix where an older document disagrees.
 */
public final class ReleaseAbilityGameTests {
    private static ServerPlayer player(GameTestHelper ctx, net.minecraft.world.item.Item held, double x, double z) {
        ServerPlayer p = ctx.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        p.setAttached(AbilityAttachments.COOLDOWNS, AbilityCooldowns.EMPTY);
        p.snapTo(ctx.absoluteVec(new Vec3(x, 1.0, z)), 0.0F, 0.0F); // yaw 0 faces +z
        p.setYHeadRot(0.0F);
        p.setOnGround(true);
        if (held != null) p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(held));
        ((ReleaseEquipmentUpdateInvoker) p).moreminecrafts$detectEquipmentUpdates();
        return p;
    }

    private static Cow target(GameTestHelper ctx, double x, double z) {
        Cow cow = ctx.spawn(EntityTypes.COW, new Vec3(x, 1.0, z));
        cow.setNoAi(true);
        cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200.0D);
        cow.setHealth(200.0F);
        return cow;
    }

    private static float lost(Cow cow) {
        return 200.0F - cow.getHealth();
    }

    private static void floor(GameTestHelper ctx) {
        for (int x = 0; x < 8; x++) for (int z = 0; z < 8; z++) ctx.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
    }

    private static InteractionResult use(GameTestHelper ctx, ServerPlayer p) {
        return p.getMainHandItem().use(ctx.getLevel(), p, InteractionHand.MAIN_HAND);
    }

    private static long remaining(ServerPlayer p, net.minecraft.resources.Identifier id) {
        return p.getAttachedOrCreate(AbilityAttachments.COOLDOWNS).remainingTicks(id.toString(), p.level().getGameTime());
    }

    // ---------------------------------------------------------------- Stage 4C (foundation_probe)

    /**
     * Matrix ids: LV-4C-01, LV-4C-02, LV-4C-03, LV-4C-04, LV-4C-05, LV-4C-06, LV-4C-09, LV-4C-10, LV-4C-11, LV-4C-12, LV-4C-13, LV-5A-25, LV-5B-19.
     * activation, cooldown start, immediate repeat blocked, duplicate probe
     * swap blocked, expiry at exactly start + 40, independent ability IDs, inventory moves and drop/reacquire leave the
     * player-owned cooldown alone, another player is independent, and activation needs no custom packet (Item#use only).
     */
    @GameTest(maxTicks = 120)
    public void foundationProbeCooldownIsPlayerOwnedAndServerTimed(GameTestHelper ctx) {
        ServerPlayer p = player(ctx, ModItems.FOUNDATION_PROBE, 2.5, 2.5);
        ServerPlayer other = player(ctx, ModItems.FOUNDATION_PROBE, 4.5, 2.5);
        long start = p.level().getGameTime();
        ctx.assertTrue(AbilityActivation.tryActivate(p, p.getMainHandItem(), FoundationProbeAbility.INSTANCE) == AbilityActivation.Result.ACTIVATED,
                "a ready probe activates");
        ctx.assertTrue(remaining(p, FoundationProbeAbility.ID) == FoundationProbeAbility.COOLDOWN_TICKS, "activation starts the 40-tick cooldown");
        ctx.assertTrue(AbilityActivation.tryActivate(p, p.getMainHandItem(), FoundationProbeAbility.INSTANCE) == AbilityActivation.Result.ON_COOLDOWN,
                "an immediate repeat is blocked");
        ItemStack second = new ItemStack(ModItems.FOUNDATION_PROBE);
        p.setItemInHand(InteractionHand.MAIN_HAND, second);
        ctx.assertTrue(AbilityActivation.tryActivate(p, second, FoundationProbeAbility.INSTANCE) == AbilityActivation.Result.ON_COOLDOWN,
                "a duplicate probe shares the player-owned cooldown");
        ctx.assertTrue(remaining(p, FlameCleaveAbility.ID) == 0, "a different ability ID is not on cooldown");
        p.getInventory().setItem(8, p.getMainHandItem());
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        p.drop(p.getInventory().removeItemNoUpdate(8), false, net.minecraft.util.Prediction.SERVER_ONLY);
        ctx.getLevel().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(4)).forEach(e -> {
            p.getInventory().add(e.getItem().copy());
            e.discard();
        });
        ctx.assertTrue(remaining(p, FoundationProbeAbility.ID) == FoundationProbeAbility.COOLDOWN_TICKS - (p.level().getGameTime() - start),
                "moving, dropping and picking the probe back up does not reset or change the cooldown");
        ctx.assertTrue(AbilityActivation.tryActivate(other, other.getMainHandItem(), FoundationProbeAbility.INSTANCE) == AbilityActivation.Result.ACTIVATED,
                "another player has an independent cooldown");
        AbilityCooldowns c = p.getAttachedOrCreate(AbilityAttachments.COOLDOWNS);
        String id = FoundationProbeAbility.ID.toString();
        ctx.assertTrue(!c.isReady(id, start + FoundationProbeAbility.COOLDOWN_TICKS - 1) && c.isReady(id, start + FoundationProbeAbility.COOLDOWN_TICKS),
                "ready at exactly start + 40 server ticks, not one tick earlier");
        var encoded = AbilityCooldowns.CODEC.encodeStart(NbtOps.INSTANCE, c).getOrThrow();
        ctx.assertTrue(AbilityCooldowns.CODEC.parse(NbtOps.INSTANCE, encoded).getOrThrow().equals(c), "the cooldown attachment round-trips through its save codec");
        ctx.runAfterDelay(FoundationProbeAbility.COOLDOWN_TICKS + 1, () -> {
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.FOUNDATION_PROBE));
            ctx.assertTrue(AbilityActivation.tryActivate(p, p.getMainHandItem(), FoundationProbeAbility.INSTANCE) == AbilityActivation.Result.ACTIVATED,
                    "after expiry the probe activates again");
            ctx.succeed();
        });
    }

    // ---------------------------------------------------------------- Stage 5A (Flame Sword)

    /** Matrix ids: LV-5A-01, LV-5A-02, LV-5A-03, LV-5B-08. the Flame Sword is registered, a swing deals 1 + its attack-damage modifier, and its attack speed applies. */
    @GameTest
    public void flameSwordMeleeUsesItsNativeAttributes(GameTestHelper ctx) {
        floor(ctx);
        ServerPlayer p = player(ctx, ModItems.FLAME_SWORD, 2.5, 1.5);
        double attack = p.getAttributeValue(Attributes.ATTACK_DAMAGE);
        double speed = p.getAttributeValue(Attributes.ATTACK_SPEED);
        ctx.assertTrue(attack > 1.0 && speed < 4.0, "flame sword attack " + attack + " and attack speed " + speed + " come from the item");
        Cow cow = target(ctx, 2.5, 3.0);
        ((T3TestAttackStrengthAccessor) p).moreminecrafts$setAttackStrengthTicker(1000);
        p.attack(cow);
        ctx.assertTrue(Math.abs(lost(cow) - attack) < 1.0E-3, "one swing deals the attack attribute " + attack + ", lost " + lost(cow));
        ctx.succeed();
    }

    /** Matrix ids: LV-5B-10. Wind Sword: registered, a swing deals its attack attribute, and its own attack speed applies. */
    @GameTest
    public void windSwordMeleeUsesItsNativeAttributes(GameTestHelper ctx) {
        floor(ctx);
        ServerPlayer p = player(ctx, ModItems.WIND_SWORD, 2.5, 1.5);
        double attack = p.getAttributeValue(Attributes.ATTACK_DAMAGE);
        double speed = p.getAttributeValue(Attributes.ATTACK_SPEED);
        ctx.assertTrue(attack > 1.0 && speed < 4.0, "wind sword attack " + attack + " and attack speed " + speed + " come from the item");
        Cow cow = target(ctx, 2.5, 3.0);
        ((T3TestAttackStrengthAccessor) p).moreminecrafts$setAttackStrengthTicker(1000);
        p.attack(cow);
        ctx.assertTrue(Math.abs(lost(cow) - attack) < 1.0E-3, "one swing deals the attack attribute " + attack + ", lost " + lost(cow));
        System.out.println("RELEASE_WIND_SWORD attack=" + attack + " speed=" + speed);
        ctx.succeed();
    }

    /**
     * Matrix ids: LV-5A-09, LV-5A-10, LV-5A-11, LV-5A-12, LV-5A-13, LV-5A-14, LV-5A-15, LV-5A-16, LV-5A-18, LV-5A-19, LV-5B-04, LV-5B-06, LV-5B-07, LV-6-28, LV-7-25.
     * REWRITE: right-click Flame Cleave: front target hit once, behind / outside the 90-degree cone
     * beyond range unhurt, targets ignite about 3 s, terrain unchanged, an empty cast still starts the 600-tick cooldown.
     */
    @GameTest
    public void flameCleaveHitsTheFrontConeOnceAndAlwaysStartsCooldown(GameTestHelper ctx) {
        floor(ctx);
        ServerPlayer p = player(ctx, ModItems.FLAME_SWORD, 3.5, 1.5);
        Cow front = target(ctx, 3.5, 4.5);
        Cow behind = target(ctx, 3.5, 0.2);
        Cow wide = target(ctx, 7.5, 2.5);
        Cow far = target(ctx, 3.5, 1.5 + FlameCleaveAbility.RANGE + 1.5);
        BlockState[] floorBefore = new BlockState[64];
        for (int i = 0; i < 64; i++) floorBefore[i] = ctx.getBlockState(new BlockPos(i / 8, 0, i % 8));
        ctx.assertTrue(use(ctx, p).consumesAction(), "right-click activates Flame Cleave");
        ctx.assertTrue(Math.abs(lost(front) - FlameCleaveAbility.DAMAGE) < 1.0E-3, "the frontal target is hit exactly once: " + lost(front));
        ctx.assertTrue(front.getRemainingFireTicks() > 40 && front.getRemainingFireTicks() <= 60, "it burns for about three seconds: " + front.getRemainingFireTicks());
        ctx.assertTrue(lost(behind) == 0 && lost(wide) == 0 && lost(far) == 0, "behind, outside the cone and beyond range are unhurt");
        for (int i = 0; i < 64; i++) ctx.assertTrue(ctx.getBlockState(new BlockPos(i / 8, 0, i % 8)) == floorBefore[i], "terrain is unchanged");
        ctx.assertTrue(remaining(p, FlameCleaveAbility.ID) == FlameCleaveAbility.COOLDOWN_TICKS, "the 600-tick cooldown starts");
        ctx.assertTrue(!use(ctx, p).consumesAction() && Math.abs(lost(front) - FlameCleaveAbility.DAMAGE) < 1.0E-3, "immediate reuse is blocked");
        ServerPlayer empty = player(ctx, ModItems.FLAME_SWORD, 0.5, 7.5);
        empty.snapTo(empty.position(), 180.0F, 0.0F);
        ctx.assertTrue(use(ctx, empty).consumesAction() && remaining(empty, FlameCleaveAbility.ID) == FlameCleaveAbility.COOLDOWN_TICKS,
                "an empty cast still starts the cooldown");
        ctx.succeed();
    }

    /** Matrix ids: LV-5A-20, LV-5A-21, LV-5A-24, LV-5B-09, LV-5B-18. REWRITE: 600 ticks: reuse after expiry, duplicate-sword swap blocked, separate players independent. */
    @GameTest
    public void flameCleaveCooldownIsSharedByDuplicatesAndPerPlayer(GameTestHelper ctx) {
        floor(ctx);
        ServerPlayer p = player(ctx, ModItems.FLAME_SWORD, 1.5, 1.5);
        ServerPlayer q = player(ctx, ModItems.FLAME_SWORD, 6.5, 1.5);
        ctx.assertTrue(use(ctx, p).consumesAction(), "first cast");
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.FLAME_SWORD));
        ctx.assertTrue(!use(ctx, p).consumesAction(), "a second Flame Sword cannot bypass the cooldown");
        ctx.assertTrue(use(ctx, q).consumesAction(), "another player casts independently");
        long now = p.level().getGameTime();
        AbilityCooldowns c = p.getAttachedOrCreate(AbilityAttachments.COOLDOWNS);
        String id = FlameCleaveAbility.ID.toString();
        ctx.assertTrue(!c.isReady(id, now + FlameCleaveAbility.COOLDOWN_TICKS - 1) && c.isReady(id, now + FlameCleaveAbility.COOLDOWN_TICKS),
                "ready exactly 600 ticks after the cast");
        p.setAttached(AbilityAttachments.COOLDOWNS, c.start(id, now - FlameCleaveAbility.COOLDOWN_TICKS, FlameCleaveAbility.COOLDOWN_TICKS));
        ctx.assertTrue(use(ctx, p).consumesAction(), "reuse after expiry works");
        ctx.succeed();
    }

    /** Matrix ids: LV-5A-27, LV-5A-28, LV-5B-02, LV-5B-21. vanilla swords and unrelated items keep vanilla right-click and start no cooldown. */
    @GameTest
    public void vanillaItemsKeepVanillaRightClick(GameTestHelper ctx) {
        ServerPlayer p = player(ctx, Items.DIAMOND_SWORD, 2.5, 2.5);
        InteractionResult sword = use(ctx, p);
        ctx.assertTrue(!(sword instanceof InteractionResult.Fail) || sword == InteractionResult.PASS, "vanilla sword right-click is not a mod ability: " + sword);
        ctx.assertTrue(p.getAttachedOrCreate(AbilityAttachments.COOLDOWNS).readyAtTicks().isEmpty(), "no ability cooldown is started");
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
        p.getInventory().setItem(9, new ItemStack(Items.ARROW));
        ctx.assertTrue(use(ctx, p).consumesAction() && p.isUsingItem(), "a bow still starts drawing on right-click");
        p.stopUsingItem();
        ctx.assertTrue(p.getAttachedOrCreate(AbilityAttachments.COOLDOWNS).readyAtTicks().isEmpty(), "still no ability cooldown");
        ctx.succeed();
    }

    /** Matrix ids: LV-5B-08, LV-5B-22. REWRITE: the Stage 5A splash is now the tenth-hit sweep, STAGE_2 line 50: hits 1-9 never sweep, hit 10 does. */
    @GameTest(maxTicks = 100)
    public void flameSwordSweepsOnTheTenthSuccessfulHitOnly(GameTestHelper ctx) {
        floor(ctx);
        ServerPlayer p = player(ctx, ModItems.FLAME_SWORD, 2.5, 1.5);
        Cow primary = target(ctx, 2.5, 3.0);
        Cow bystander = target(ctx, 5.0, 3.0);
        for (int hit = 1; hit <= 10; hit++) {
            primary.damageCooldownTime = 0;
            bystander.damageCooldownTime = 0;
            ((T3TestAttackStrengthAccessor) p).moreminecrafts$setAttackStrengthTicker(1000);
            float before = primary.getHealth();
            p.attack(primary);
            ctx.assertTrue(primary.getHealth() < before, "hit " + hit + " lands on the primary target");
            if (hit < 10) ctx.assertTrue(lost(bystander) == 0, "hit " + hit + " does not sweep");
        }
        ctx.assertTrue(lost(bystander) > 0, "the tenth successful hit sweeps the bystander 2.5 blocks to the side");
        ctx.succeed();
    }

    // ---------------------------------------------------------------- Stage 5B (Wind Sword)

    /** Matrix ids: LV-5B-04, LV-5B-06, LV-5B-07, LV-5B-11, LV-5B-12, LV-5B-13, LV-6-28. REWRITE: right-click Wind Blade: melee works, the blade hits ahead once, spares off-path, the caster and targets behind walls. */
    @GameTest
    public void windBladeHitsThePathOnceAndStopsAtWalls(GameTestHelper ctx) {
        floor(ctx);
        ServerPlayer p = player(ctx, ModItems.WIND_SWORD, 2.5, 0.5);
        double attack = p.getAttributeValue(Attributes.ATTACK_DAMAGE);
        Cow melee = target(ctx, 2.5, 2.0);
        ((T3TestAttackStrengthAccessor) p).moreminecrafts$setAttackStrengthTicker(1000);
        p.attack(melee);
        ctx.assertTrue(Math.abs(lost(melee) - attack) < 1.0E-3 && attack > 1.0, "the Wind Sword performs normal melee with its attribute " + attack);
        melee.discard();
        Cow ahead = target(ctx, 2.5, 5.0);
        Cow offPath = target(ctx, 6.0, 5.0);
        Cow beyond = target(ctx, 2.5, 0.5 + WindBladeAbility.RANGE + 2.0);
        ServerPlayer walled = player(ctx, ModItems.WIND_SWORD, 6.5, 0.5);
        for (int y = 1; y <= 3; y++) ctx.setBlock(new BlockPos(6, y, 3), Blocks.STONE);
        Cow behindWall = target(ctx, 6.5, 5.5);
        float casterHealth = p.getHealth();
        ctx.assertTrue(use(ctx, p).consumesAction(), "right-click casts Wind Blade");
        ctx.assertTrue(Math.abs(lost(ahead) - WindBladeAbility.DAMAGE) < 1.0E-3, "the forward target is hit exactly once: " + lost(ahead));
        ctx.assertTrue(lost(offPath) == 0 && lost(beyond) == 0, "off-path and beyond-range targets are unaffected");
        ctx.assertTrue(p.getHealth() == casterHealth, "the caster is unaffected");
        ctx.assertTrue(ctx.getBlockState(new BlockPos(6, 2, 3)).is(Blocks.STONE), "terrain is not changed");
        ctx.assertTrue(use(ctx, walled).consumesAction() && lost(behindWall) == 0, "solid terrain stops the blade");
        ctx.succeed();
    }

    /** Matrix ids: LV-5B-14, LV-5B-16, LV-5B-18. Wind Blade's 60-tick cooldown, duplicate swap blocked, inventory/drop moves keep it, players independent. */
    @GameTest
    public void windBladeCooldownIsSixtyTicksAndPlayerOwned(GameTestHelper ctx) {
        ServerPlayer p = player(ctx, ModItems.WIND_SWORD, 1.5, 1.5);
        ServerPlayer q = player(ctx, ModItems.WIND_SWORD, 6.5, 1.5);
        ctx.assertTrue(use(ctx, p).consumesAction() && remaining(p, WindBladeAbility.ID) == 60, "Wind Blade starts a 60-tick cooldown");
        ItemStack old = p.getMainHandItem();
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.WIND_SWORD));
        ctx.assertTrue(!use(ctx, p).consumesAction(), "a duplicate Wind Sword cannot bypass it");
        p.drop(old, false, net.minecraft.util.Prediction.SERVER_ONLY);
        ctx.assertTrue(remaining(p, WindBladeAbility.ID) > 0, "dropping the sword keeps the cooldown");
        ctx.assertTrue(remaining(p, FlameCleaveAbility.ID) == 0, "Flame Cleave is independent of Wind Blade");
        ctx.assertTrue(use(ctx, q).consumesAction(), "another player is independent");
        ctx.succeed();
    }

    /** Matrix ids: LV-5A-13. Keeps the Flame/Wind cooldowns (600 and 60 ticks) and the owner-adopted Flame Cleave range/damage (7/10, 2026-12-20) explicit for the matrix. */
    @GameTest
    public void currentCooldownConstants(GameTestHelper ctx) {
        ctx.assertTrue(List.of(FlameCleaveAbility.COOLDOWN_TICKS, WindBladeAbility.COOLDOWN_TICKS, FoundationProbeAbility.COOLDOWN_TICKS).equals(List.of(600, 60, 40)),
                "Flame Cleave 600, Wind Blade 60, foundation probe 40 ticks");
        // Owner 2026-12-20: the code values are correct (matrix LV-5A-13; the backlog said 4 blocks / 6 damage).
        ctx.assertTrue(FlameCleaveAbility.RANGE == 7.0D && FlameCleaveAbility.DAMAGE == 10.0F,
                "Flame Cleave range 7 blocks and damage 10: " + FlameCleaveAbility.RANGE + "/" + FlameCleaveAbility.DAMAGE);
        ctx.succeed();
    }
}
