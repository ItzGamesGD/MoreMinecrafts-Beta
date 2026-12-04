package dev.itzgamesgd.moreminecrafts.progression;

import dev.itzgamesgd.moreminecrafts.boss.TombGuardianEntities;
import dev.itzgamesgd.moreminecrafts.mob.sky.SkyNormalMobs;
import dev.itzgamesgd.moreminecrafts.registry.ModBlocks;
import dev.itzgamesgd.moreminecrafts.registry.ModItems;
import dev.itzgamesgd.moreminecrafts.skytower.SkyTowerData;
import dev.itzgamesgd.moreminecrafts.skytower.SkyTowerLayout;
import dev.itzgamesgd.moreminecrafts.skytower.SkyTowerVaultRewards;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.stats.Stats;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.TrialSpawnerBlock;
import net.minecraft.world.level.block.entity.trialspawner.TrialSpawnerState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * Automated gate for Chapter 5 Batch 2 quests (OWNER_DECISIONS sections Z and Z12):
 * C1 (etherium_ore), C2 (etherium_shard), S1 (sky_landing), S2 (floating_ruins),
 * S3 (sky_temple), S4 (sky_tower_enter), S5 (sky_tower_summit_vault), S7 (sky_mobs_3),
 * K1 (trial_chamber_clear), K2 (breeze_burst), A1 (ancient_city_quiet), A2 (tomb_guardian).
 */
public final class QuestChapterFiveBatch2GameTests {
    private static XpQuestCatalogData.Spec spec(String id) {
        return XpQuestCatalogData.catalog().quests().stream()
                .filter(q -> q.id().equals(id))
                .findFirst()
                .orElseThrow();
    }

    private static void registerAll(String... ids) {
        for (String id : ids) XpQuestTracking.register(spec(id));
    }

    private static ChunkPos slot(int index) {
        return new ChunkPos(2200 + index * 20, 2200);
    }

    private static BoundingBox registerSkyPiece(ServerLevel level, ChunkPos chunk, String templateId) {
        level.getChunkSource().addTicketWithRadius(TicketType.FORCED, chunk, 3);
        Structure structure = QuestStructureFixture.structure(level, "moreminecrafts:sky_island_meadow");
        if (structure == null) throw new IllegalStateException("unknown structure moreminecrafts:sky_island_meadow");
        BlockPos origin = new BlockPos(chunk.getMinBlockX() + 2, 160, chunk.getMinBlockZ() + 2);
        BoundingBox box = new BoundingBox(
                origin.getX(), origin.getY(), origin.getZ(),
                origin.getX() + 12, origin.getY() + 12, origin.getZ() + 12);
        StructurePoolElement element = StructurePoolElement.single(templateId)
                .apply(StructureTemplatePool.Projection.RIGID);
        PoolElementStructurePiece piece = new PoolElementStructurePiece(
                level.getStructureTemplateManager(), element, origin, 0, Rotation.NONE, box,
                LiquidSettings.IGNORE_WATERLOGGING);
        StructureStart start = new StructureStart(structure, chunk, 0, new PiecesContainer(List.of(piece)));
        level.getChunk(chunk.x(), chunk.z()).setStartForStructure(structure, start);
        long key = chunk.pack();
        for (int x = SectionPos.blockToSectionCoord(box.minX()); x <= SectionPos.blockToSectionCoord(box.maxX()); x++) {
            for (int z = SectionPos.blockToSectionCoord(box.minZ()); z <= SectionPos.blockToSectionCoord(box.maxZ()); z++) {
                ChunkAccess ref = level.getChunk(x, z);
                ref.addReferenceForStructure(structure, key);
            }
        }
        return box;
    }

    @GameTest
    public void batch2EtheriumOreAndShardQuestsComplete(GameTestHelper ctx) {
        String c1 = "xpq.min.etherium_ore";
        String c2 = "xpq.cft.etherium_shard";
        registerAll(c1, c2);

        ServerLevel level = ctx.getLevel();
        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(c1), "C1 starts incomplete");
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(c2), "C2 starts incomplete");

        // Player-placed etherium ore must NOT count for C1.
        BlockPos placedPos = ctx.absolutePos(new BlockPos(2, 2, 2));
        level.setBlock(placedPos, ModBlocks.ETHERIUM_ORE.defaultBlockState(), 3);
        QuestOreProvenance.invalidate(level, placedPos);
        player.gameMode.destroyBlock(placedPos);
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(c1),
                "player-placed etherium ore must not complete C1");

        // Naturally generated etherium ore MUST count for C1.
        BlockPos naturalPos = ctx.absolutePos(new BlockPos(4, 2, 2));
        level.setBlock(naturalPos, ModBlocks.DEEPSLATE_ETHERIUM_ORE.defaultBlockState(), 3);
        K5NaturalTreeProvenance.enterNaturalBiomeDecoration(level.registryAccess());
        try {
            QuestOreProvenance.recordGenerated(level, naturalPos, level.getBlockState(naturalPos));
        } finally {
            K5NaturalTreeProvenance.exitNaturalBiomeDecoration();
        }
        player.gameMode.destroyBlock(naturalPos);
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(KnowledgeRuntime.state(player).questComplete(c1),
                "naturally generated etherium ore must complete C1");

        // Smelting output stat (ITEM_CRAFTED) for etherium_shard completes C2.
        player.awardStat(Stats.ITEM_CRAFTED.get(ModItems.ETHERIUM_SHARD), 1);
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(KnowledgeRuntime.state(player).questComplete(c2),
                "etherium_shard smelting stat must complete C2");

        ctx.succeed();
    }

    @GameTest
    public void batch2SkyIslandLandingAndStructuresComplete(GameTestHelper ctx) {
        String s1 = "xpq.exp.sky_landing";
        String s2 = "xpq.exp.floating_ruins";
        String s3 = "xpq.exp.sky_temple";
        String s4 = "xpq.exp.sky_tower_enter";
        registerAll(s1, s2, s3, s4);

        ServerLevel level = ctx.getLevel();
        ServerPlayer player = ctx.makeMockServerPlayerInLevel();

        BoundingBox plainBox = registerSkyPiece(level, slot(0), "moreminecrafts:sky_islands/meadow/plain_small_a");
        BoundingBox ruinsBox = registerSkyPiece(level, slot(1), "moreminecrafts:sky_islands/meadow/ruins");
        BoundingBox templeBox = registerSkyPiece(level, slot(2), "moreminecrafts:sky_islands/meadow/temple");
        BoundingBox towerBox = registerSkyPiece(level, slot(3), "moreminecrafts:sky_islands/meadow/tower");

        // S1: airborne near sky island must NOT count.
        player.setPos(plainBox.minX() + 2.5D, plainBox.minY() + 2.0D, plainBox.minZ() + 2.5D);
        player.setOnGround(false);
        QuestStructureEntry.observe(player);
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(s1),
                "S1 must not complete while player is airborne");

        // S1: grounded more than 2 chunks away must NOT count.
        player.setPos(plainBox.maxX() + 64.5D, plainBox.minY() + 2.0D, plainBox.maxZ() + 64.5D);
        player.setOnGround(true);
        QuestStructureEntry.observe(player);
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(s1),
                "S1 must not complete more than 2 chunks from a sky island");

        // S1: grounded within 2 chunks (e.g. 20 blocks from piece) MUST complete.
        player.setPos(plainBox.maxX() + 20.5D, plainBox.minY() + 2.0D, plainBox.minZ() + 2.5D);
        player.setOnGround(true);
        QuestStructureEntry.observe(player);
        ctx.assertTrue(KnowledgeRuntime.state(player).questComplete(s1),
                "S1 must complete when grounded within 2 chunks of a sky island");

        // S2: floating ruins piece entry.
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(s2), "S2 starts incomplete");
        player.setPos(ruinsBox.minX() + 2.5D, ruinsBox.minY() + 2.0D, ruinsBox.minZ() + 2.5D);
        QuestStructureEntry.observe(player);
        ctx.assertTrue(KnowledgeRuntime.state(player).questComplete(s2), "S2 completes inside floating ruins piece");
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(s3), "S3 waits for temple piece");

        // S3: sky temple piece entry.
        player.setPos(templeBox.minX() + 2.5D, templeBox.minY() + 2.0D, templeBox.minZ() + 2.5D);
        QuestStructureEntry.observe(player);
        ctx.assertTrue(KnowledgeRuntime.state(player).questComplete(s3), "S3 completes inside sky temple piece");
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(s4), "S4 waits for sky tower piece");

        // S4: sky tower piece entry.
        player.setPos(towerBox.minX() + 2.5D, towerBox.minY() + 2.0D, towerBox.minZ() + 2.5D);
        QuestStructureEntry.observe(player);
        ctx.assertTrue(KnowledgeRuntime.state(player).questComplete(s4), "S4 completes inside sky tower piece");

        ctx.succeed();
    }

    @GameTest
    public void batch2SkyTowerSummitVaultAndSkyMobsComplete(GameTestHelper ctx) {
        String s5 = "xpq.dim.sky_tower_summit_vault";
        String s7 = "xpq.cmb.sky_mobs_3";
        registerAll(s5, s7);

        ServerLevel level = ctx.getLevel();
        ServerPlayer player = ctx.makeMockServerPlayerInLevel();

        // Register an isolated Sky Tower site for S5.
        int x = 650_000;
        int z = 650_000;
        var site = new SkyTowerLayout.Site(level.dimension().identifier().toString(), x, 80, z, 0);
        var data = level.getServer().overworld().getDataStorage().computeIfAbsent(SkyTowerData.TYPE);
        ctx.assertTrue(data.register(site), "test Sky Tower site registered for S5");

        SkyTowerLayout.Point normalPt = site.vault(0);
        BlockPos normalPos = new BlockPos(normalPt.x(), normalPt.y(), normalPt.z());
        SkyTowerLayout.Point summitPt = site.rooftopVault();
        BlockPos summitPos = new BlockPos(summitPt.x(), summitPt.y(), summitPt.z());

        // Normal floor vault must NOT complete S5.
        SkyTowerVaultRewards.onVaultRewarded(player, level, normalPos, null);
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(s5),
                "normal Sky Tower vault must not complete S5");

        // Rooftop (summit) vault MUST complete S5.
        SkyTowerVaultRewards.onVaultRewarded(player, level, summitPos, null);
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(KnowledgeRuntime.state(player).questComplete(s5),
                "Sky Tower rooftop vault must complete S5");

        // S7: 2 distinct SKY-MOB Group C kills do not complete; 3rd completes.
        player.awardStat(Stats.ENTITY_KILLED.get(SkyNormalMobs.CLOUD_WRAITH), 1);
        player.awardStat(Stats.ENTITY_KILLED.get(SkyNormalMobs.SKYGUARD_ARCHER), 1);
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(s7),
                "S7 requires 3 distinct Group C sky mobs, not 2");

        player.awardStat(Stats.ENTITY_KILLED.get(SkyNormalMobs.CRYSTAL_BUG), 1);
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(KnowledgeRuntime.state(player).questComplete(s7),
                "S7 completes on 3rd distinct Group C sky mob");

        ctx.succeed();
    }

    @GameTest
    public void batch2TrialChamberClearAndBreezeBurstComplete(GameTestHelper ctx) {
        String k1 = "xpq.dim.trial_chamber_clear";
        String k2 = "xpq.cmb.breeze_burst";
        registerAll(k1, k2);

        ServerLevel level = ctx.getLevel();
        ServerPlayer cleanPlayer = ctx.makeMockServerPlayerInLevel();
        ServerPlayer diedPlayer = ctx.makeMockServerPlayerInLevel();

        var chamber = QuestStructureFixture.register(level, "minecraft:trial_chambers", slot(4));
        BlockPos inside = chamber.inside();
        BlockPos sp1 = inside;
        BlockPos sp2 = inside.offset(2, 0, 0);

        level.setBlock(sp1, Blocks.TRIAL_SPAWNER.defaultBlockState()
                .setValue(TrialSpawnerBlock.STATE, TrialSpawnerState.COOLDOWN), 3);
        level.setBlock(sp2, Blocks.TRIAL_SPAWNER.defaultBlockState()
                .setValue(TrialSpawnerBlock.STATE, TrialSpawnerState.ACTIVE), 3);

        cleanPlayer.setPos(inside.getX() + 0.5D, inside.getY() + 1.0D, inside.getZ() + 0.5D);
        diedPlayer.setPos(inside.getX() + 0.5D, inside.getY() + 1.0D, inside.getZ() + 0.5D);
        QuestTrialChamberClear.markTainted(diedPlayer, QuestTrialChamberClear.chamberKey(level, chamber.start()));

        // Only 1 of 2 spawners cleared: neither player completes K1.
        QuestTrialChamberClear.onSpawnerCooldown(level, sp1);
        ctx.assertTrue(!KnowledgeRuntime.state(cleanPlayer).questComplete(k1),
                "K1 must not complete while another spawner in the chamber is still active");

        // All spawners cleared: clean player completes K1, died player does not.
        level.setBlock(sp2, Blocks.TRIAL_SPAWNER.defaultBlockState()
                .setValue(TrialSpawnerBlock.STATE, TrialSpawnerState.COOLDOWN), 3);
        QuestTrialChamberClear.onSpawnerCooldown(level, sp2);
        ctx.assertTrue(KnowledgeRuntime.state(cleanPlayer).questComplete(k1),
                "K1 completes for a player who cleared the whole chamber without dying");
        ctx.assertTrue(!KnowledgeRuntime.state(diedPlayer).questComplete(k1),
                "K1 must not complete for a player who died in that chamber");

        // K2: 2 Breeze kills then 1 kill after 60s window expires -> max 2, not complete.
        ResearchProgressState s = KnowledgeRuntime.state(cleanPlayer);
        s = QuestCombatKills.recordBreezeKill(cleanPlayer, s, 1_000L);
        s = QuestCombatKills.recordBreezeKill(cleanPlayer, s, 1_200L);
        s = QuestCombatKills.recordBreezeKill(cleanPlayer, s, 2_500L); // >1200 ticks after 1000 & 1200
        KnowledgeRuntime.updateState(cleanPlayer, s);
        XpQuestTracking.reconcile(cleanPlayer);
        ctx.assertTrue(!KnowledgeRuntime.state(cleanPlayer).questComplete(k2),
                "K2 must not complete when 3 Breeze kills span more than 60 seconds");

        // 2 more kills within 60s of tick 2500 -> 3 kills in window -> completes K2.
        s = KnowledgeRuntime.state(cleanPlayer);
        s = QuestCombatKills.recordBreezeKill(cleanPlayer, s, 2_800L);
        s = QuestCombatKills.recordBreezeKill(cleanPlayer, s, 3_100L);
        KnowledgeRuntime.updateState(cleanPlayer, s);
        XpQuestTracking.reconcile(cleanPlayer);
        ctx.assertTrue(KnowledgeRuntime.state(cleanPlayer).questComplete(k2),
                "K2 completes when 3 Breezes are killed within 60 seconds");

        ctx.succeed();
    }

    @GameTest
    public void batch2AncientCityQuietAndTombGuardianComplete(GameTestHelper ctx) {
        String a1 = "xpq.dim.ancient_city_quiet";
        String a2 = "xpq.boss.tomb_guardian";
        registerAll(a1, a2);

        ServerLevel level = ctx.getLevel();
        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        ResourceKey<LootTable> ancientCityLoot = ResourceKey.create(
                Registries.LOOT_TABLE, Identifier.withDefaultNamespace("chests/ancient_city"));
        ResourceKey<LootTable> iceBoxLoot = ResourceKey.create(
                Registries.LOOT_TABLE, Identifier.withDefaultNamespace("chests/ancient_city_ice_box"));

        // Loot 2 chests, then trigger a shrieker/warden disturbance -> streak resets to 0.
        QuestStructureLoot.blockGenerated(player, ancientCityLoot, level, new BlockPos(10, 10, 10));
        QuestStructureLoot.blockGenerated(player, iceBoxLoot, level, new BlockPos(11, 10, 10));
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(a1), "A1 needs 3 chests, not 2");
        QuestAncientCityQuiet.onDisturbance(player);
        ctx.assertTrue(QuestAncientCityQuiet.activeStreak(player) == 0,
                "shrieker/warden disturbance must reset active quiet streak");

        // Looting 1 chest after reset must not complete A1 (streak is 1, not 3).
        QuestStructureLoot.blockGenerated(player, ancientCityLoot, level, new BlockPos(12, 10, 10));
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(a1),
                "A1 must not complete from 1 chest after a disturbance reset");

        // Looting 2 more distinct chests without disturbance reaches 3 and completes A1.
        QuestStructureLoot.blockGenerated(player, ancientCityLoot, level, new BlockPos(13, 10, 10));
        QuestStructureLoot.blockGenerated(player, iceBoxLoot, level, new BlockPos(14, 10, 10));
        ctx.assertTrue(KnowledgeRuntime.state(player).questComplete(a1),
                "A1 completes after 3 distinct Ancient City chests with zero disturbances");

        // A2: Tomb Guardian kill via ENTITY_KILLED stat.
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(a2), "A2 starts incomplete");
        player.awardStat(Stats.ENTITY_KILLED.get(TombGuardianEntities.TOMB_GUARDIAN), 1);
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(KnowledgeRuntime.state(player).questComplete(a2),
                "A2 completes via stat_killed for moreminecrafts:tomb_guardian");

        ctx.succeed();
    }
}
