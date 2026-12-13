package dev.itzgamesgd.moreminecrafts.progression;

import dev.itzgamesgd.moreminecrafts.registry.ModBlocks;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;

/**
 * Gates for {@code xpq.boss.wither_trial}, {@code xpq.boss.twin_simultaneous}, {@code xpq.exp.parachute_landing},
 * {@code xpq.fsh.giant_catch}, {@code xpq.exp.sleeping_bag_biomes} and {@code xpq.frm.harvest_1000}/{@code _5000}
 * (a real mature-crop break credited to the breaking player). Thresholds are also covered by the generic test.
 */
public final class QuestBossExplorationGameTests {
    private static int counter(ServerPlayer player, String key) {
        return QuestRules.counter(KnowledgeRuntime.state(player), key);
    }

    private static LivingEntity spawn(GameTestHelper ctx, net.minecraft.world.entity.EntityType<? extends LivingEntity> type) {
        LivingEntity entity = type.create(ctx.getLevel(), EntitySpawnReason.COMMAND);
        BlockPos pos = ctx.absolutePos(new BlockPos(1, 2, 1));
        entity.setPos(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
        ctx.getLevel().addFreshEntity(entity);
        return entity;
    }

    @GameTest
    public void witherTrialCountsOnlyAFastWitherKill(GameTestHelper ctx) {
        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        LivingEntity old = spawn(ctx, EntityTypes.WITHER);
        old.tickCount = QuestCombatKills.WITHER_TRIAL_TICKS + 1;
        old.hurtServer(ctx.getLevel(), player.damageSources().playerAttack(player), 1_000_000F);
        ctx.assertTrue(counter(player, QuestCombatKills.WITHER_TRIAL) == 0, "a Wither older than five minutes does not count");

        LivingEntity fresh = spawn(ctx, EntityTypes.WITHER);
        fresh.hurtServer(ctx.getLevel(), player.damageSources().playerAttack(player), 1_000_000F);
        ctx.assertTrue(!fresh.isAlive(), "the fresh Wither dies");
        ctx.assertTrue(counter(player, QuestCombatKills.WITHER_TRIAL) == 1, "a Wither killed within five minutes counts");
        ctx.succeed();
    }

    @GameTest
    public void twinBossesNeedBothKilledWhileTheOtherLived(GameTestHelper ctx) {
        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        Identifier dragon = Identifier.parse("minecraft:ender_dragon");
        Identifier wither = Identifier.parse("minecraft:wither");
        LivingEntity stand = spawn(ctx, EntityTypes.ZOMBIE);

        ResearchProgressState s = QuestCombatKills.recordTwinKill(player, KnowledgeRuntime.state(player), stand, dragon);
        ctx.assertTrue(QuestRules.counter(s, QuestCombatKills.TWIN_SIMULTANEOUS) == 0,
                "a dragon kill with no Wither alive is not part of a pair");

        LivingEntity living = spawn(ctx, EntityTypes.WITHER);
        s = QuestCombatKills.recordTwinKill(player, s, stand, dragon);
        ctx.assertTrue(QuestRules.counter(s, QuestCombatKills.TWIN_SIMULTANEOUS) == 1, "the first boss counts while the other lives");
        living.discard();
        s = QuestCombatKills.recordTwinKill(player, s, stand, wither);
        ctx.assertTrue(QuestRules.counter(s, QuestCombatKills.TWIN_SIMULTANEOUS) == 2, "killing the other boss completes the pair");
        ctx.succeed();
    }

    @GameTest
    public void parachuteLandingNeedsSixtyUndamagedBlocks(GameTestHelper ctx) {
        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        player.setPos(player.getX(), 200.0D, player.getZ());
        QuestParachuteLanding.deployed(player);
        player.setPos(player.getX(), 145.0D, player.getZ());
        QuestParachuteLanding.landed(player);
        ctx.assertTrue(counter(player, QuestParachuteLanding.LANDINGS) == 0, "a 55-block descent is too short");

        player.setPos(player.getX(), 200.0D, player.getZ());
        QuestParachuteLanding.deployed(player);
        QuestParachuteLanding.damaged(player);
        player.setPos(player.getX(), 100.0D, player.getZ());
        QuestParachuteLanding.landed(player);
        ctx.assertTrue(counter(player, QuestParachuteLanding.LANDINGS) == 0, "taking damage on the way down voids the landing");

        player.setPos(player.getX(), 200.0D, player.getZ());
        QuestParachuteLanding.deployed(player);
        player.setPos(player.getX(), 140.0D, player.getZ());
        QuestParachuteLanding.landed(player);
        ctx.assertTrue(counter(player, QuestParachuteLanding.LANDINGS) == 1, "a 60-block undamaged landing counts");
        QuestParachuteLanding.landed(player);
        ctx.assertTrue(counter(player, QuestParachuteLanding.LANDINGS) == 1, "one deployment counts once");
        ctx.succeed();
    }

    @GameTest
    public void giantCatchNeedsNinetyPercentOfTheMaximumLength(GameTestHelper ctx) {
        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        XpQuestHooks.fishCaught(player, "test_species", 1, 899, 1000);
        ctx.assertTrue(counter(player, "fish_giant_catches") == 0, "89.9% of the maximum is not a giant");
        XpQuestHooks.fishCaught(player, "test_species", 1, 900, 1000);
        ctx.assertTrue(counter(player, "fish_giant_catches") == 1, "exactly 90% of the maximum counts");
        ctx.succeed();
    }

    @GameTest
    public void sleepingBagBiomesCountNightsSleptInASleepingBag(GameTestHelper ctx) {
        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        BlockPos bed = new BlockPos(3, 1, 3);
        ctx.setBlock(bed, Blocks.STONE);
        QuestSleepingBagBiomes.woke(player, ctx.absolutePos(bed), 0, 1);
        ctx.assertTrue(QuestRules.distinctCount(KnowledgeRuntime.state(player), QuestSleepingBagBiomes.BIOMES_SET) == 0,
                "an ordinary block is not a sleeping bag");

        ctx.setBlock(bed, ModBlocks.EXPLORATION_SLEEPING_BAG);
        QuestSleepingBagBiomes.woke(player, ctx.absolutePos(bed), 3, 3);
        ctx.assertTrue(QuestRules.distinctCount(KnowledgeRuntime.state(player), QuestSleepingBagBiomes.BIOMES_SET) == 0,
                "waking on the same day means the night was not slept through");
        QuestSleepingBagBiomes.woke(player, ctx.absolutePos(bed), 3, 4);
        QuestSleepingBagBiomes.woke(player, ctx.absolutePos(bed), 4, 5);
        ctx.assertTrue(QuestRules.distinctCount(KnowledgeRuntime.state(player), QuestSleepingBagBiomes.BIOMES_SET) == 1,
                "two nights in the same biome count as one biome");
        ctx.succeed();
    }

    @GameTest
    public void matureCropBreakCreditsTheHarvester(GameTestHelper ctx) {
        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        CropBlock wheat = (CropBlock) Blocks.WHEAT;
        BlockPos young = new BlockPos(1, 2, 1);
        BlockPos ripe = new BlockPos(3, 2, 3);
        ctx.setBlock(young.below(), Blocks.FARMLAND);
        ctx.setBlock(ripe.below(), Blocks.FARMLAND);
        ctx.setBlock(young, wheat.getStateForAge(0));
        ctx.setBlock(ripe, wheat.getStateForAge(wheat.getMaxAge()));
        int before = counter(player, "crops_harvested");
        player.gameMode.destroyBlock(ctx.absolutePos(young));
        ctx.assertTrue(counter(player, "crops_harvested") == before, "breaking an unripe crop is not a harvest");
        player.gameMode.destroyBlock(ctx.absolutePos(ripe));
        ctx.assertTrue(counter(player, "crops_harvested") == before + 1, "breaking a mature crop counts once for the breaker");
        ctx.succeed();
    }
    @GameTest
    public void monumentFastClearNeedsTenMinutesFromTheFirstFight(GameTestHelper ctx) {
        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        QuestMonumentParticipation.noteFirstCombat(player.getUUID(), 11L, 100L);
        QuestMonumentParticipation.noteFirstCombat(player.getUUID(), 11L, 5_000L);
        QuestMonumentParticipation.creditFastClear(player, 11L, 100L + QuestMonumentParticipation.FAST_CLEAR_TICKS);
        ctx.assertTrue(counter(player, QuestMonumentParticipation.FAST_CLEARS) == 1,
                "a clear exactly ten minutes after the first fight counts (later fights do not reset the clock)");
        QuestMonumentParticipation.noteFirstCombat(player.getUUID(), 12L, 0L);
        QuestMonumentParticipation.creditFastClear(player, 12L, QuestMonumentParticipation.FAST_CLEAR_TICKS + 1);
        ctx.assertTrue(counter(player, QuestMonumentParticipation.FAST_CLEARS) == 1, "a slower clear does not count");
        QuestMonumentParticipation.creditFastClear(player, 13L, 10L);
        ctx.assertTrue(counter(player, QuestMonumentParticipation.FAST_CLEARS) == 1, "a monument never fought in does not count");
        ctx.succeed();
    }
}
