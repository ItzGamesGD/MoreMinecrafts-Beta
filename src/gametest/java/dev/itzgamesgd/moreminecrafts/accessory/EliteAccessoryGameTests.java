package dev.itzgamesgd.moreminecrafts.accessory;

import java.lang.reflect.Method;
import net.fabricmc.fabric.api.gametest.v1.CustomTestMethodInvoker;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** Owner 2026-12-18 high-tier elite accessories, through the real loadout, damage and melee paths. */
public final class EliteAccessoryGameTests implements CustomTestMethodInvoker {
    @GameTest public void basaltCrestHalvesAHitOnlyOnASuccessfulRoll(GameTestHelper ctx) {
        ServerPlayer player = T1AccessoryGameTests.player(ctx);
        var generic = player.damageSources().generic();
        ctx.assertTrue(EliteAccessoryAbilities.carapace(player, generic, 8, 0F) == 8, "no effect while not worn");
        T1AccessoryGameTests.equip(player, AccessoryDefinition.T1_BASALT_CREST, 0);
        ctx.assertTrue(EliteAccessoryAbilities.carapace(player, generic, 8, 0F) == 4, "+0 halves the hit on a low roll");
        ctx.assertTrue(EliteAccessoryAbilities.carapace(player, generic, 8, 0.149F) == 4, "+0 chance is 15%");
        ctx.assertTrue(EliteAccessoryAbilities.carapace(player, generic, 8, 0.15F) == 8, "+0 misses at 15%");
        T1AccessoryGameTests.equip(player, AccessoryDefinition.T1_BASALT_CREST, 5);
        ctx.assertTrue(EliteAccessoryAbilities.carapace(player, generic, 8, 0.249F) == 4, "+5 chance is 25%");
        ctx.assertTrue(EliteAccessoryAbilities.carapace(player, generic, 8, 0.25F) == 8, "+5 misses at 25%");
        ctx.assertTrue(EliteAccessoryAbilities.carapace(player, player.damageSources().fellOutOfWorld(), 8, 0F) == 8,
                "damage that bypasses invulnerability is never reduced");
        ctx.succeed();
    }

    @GameTest public void riftHornAddsFireDamageAndBurnsOnlyBurnableTargets(GameTestHelper ctx) {
        ServerPlayer player = charged(ctx);
        T1AccessoryGameTests.equip(player, AccessoryDefinition.T1_RIFT_HORN, 5);
        Mob husk = target(ctx, EntityTypes.HUSK);
        charge(player);
        float hp = husk.getHealth();
        player.attack(husk);
        float dealt = hp - husk.getHealth();
        ctx.assertTrue(Math.abs(dealt - 4.44F) < 0.01F, "+5 adds 11% of a 4 damage hit, got " + dealt);
        ctx.assertTrue(husk.getRemainingFireTicks() > 0, "the target burns");

        Mob blaze = target(ctx, EntityTypes.BLAZE);
        charge(player);
        hp = blaze.getHealth();
        player.attack(blaze);
        dealt = hp - blaze.getHealth();
        ctx.assertTrue(Math.abs(dealt - 4F) < 0.01F, "fire-immune targets take no fire bonus, got " + dealt);
        ctx.succeed();
    }

    @GameTest public void pistonGauntletAddsKnockbackToChargedHits(GameTestHelper ctx) {
        ServerPlayer player = charged(ctx);
        double plain = knockback(ctx, player);
        T1AccessoryGameTests.equip(player, AccessoryDefinition.T1_PISTON_GAUNTLET, 5);
        double boosted = knockback(ctx, player);
        ctx.assertTrue(boosted > plain * 1.5 + 0.1, "gauntlet knockback " + boosted + " vs plain " + plain);
        ctx.succeed();
    }

    private static ServerPlayer charged(GameTestHelper ctx) {
        ServerPlayer player = T1AccessoryGameTests.player(ctx);
        player.setOnGround(true);
        player.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(4);
        return player;
    }

    private static void charge(ServerPlayer player) {
        for (int j = 0; j < 25; j++) player.doTick();
    }

    private static Mob target(GameTestHelper ctx, net.minecraft.world.entity.EntityType<? extends Mob> type) {
        Mob mob = ctx.spawn(type, new BlockPos(1, 2, 1));
        if (mob.getAttribute(Attributes.ARMOR) != null) mob.getAttribute(Attributes.ARMOR).setBaseValue(0);
        mob.setNoAi(true);
        mob.clearFire();
        return mob;
    }

    private static double knockback(GameTestHelper ctx, ServerPlayer player) {
        Mob husk = target(ctx, EntityTypes.HUSK);
        if (husk.getAttribute(Attributes.KNOCKBACK_RESISTANCE) != null)
            husk.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0);
        husk.setDeltaMovement(0, 0, 0);
        charge(player);
        player.attack(husk);
        double speed = husk.getDeltaMovement().horizontalDistance();
        husk.discard();
        return speed;
    }

    @Override public void invokeTestMethod(GameTestHelper ctx, Method method) throws ReflectiveOperationException {
        method.invoke(this, ctx);
    }
}
