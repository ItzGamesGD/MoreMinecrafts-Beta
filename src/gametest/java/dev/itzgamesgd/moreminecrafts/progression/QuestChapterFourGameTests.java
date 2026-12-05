package dev.itzgamesgd.moreminecrafts.progression;

import dev.itzgamesgd.moreminecrafts.accessory.AccessoryCategory;
import dev.itzgamesgd.moreminecrafts.accessory.AccessoryDefinition;
import dev.itzgamesgd.moreminecrafts.accessory.AccessoryEquipmentContainer;
import dev.itzgamesgd.moreminecrafts.boss.TombGuardianEncounters;
import dev.itzgamesgd.moreminecrafts.boss.TombGuardianEntities;
import dev.itzgamesgd.moreminecrafts.bounty.ContractData;
import dev.itzgamesgd.moreminecrafts.bounty.ContractService;
import dev.itzgamesgd.moreminecrafts.bounty.ContractStacks;
import dev.itzgamesgd.moreminecrafts.enhancement.EnhancementOperation;
import dev.itzgamesgd.moreminecrafts.pyramid.RoyalChestRuntime;
import dev.itzgamesgd.moreminecrafts.registry.ModItems;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.raid.Raid;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.MapDecorations;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.saveddata.maps.MapDecorationTypes;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * Per-quest automated gate for Chapter 4 NOW quests (OWNER_DECISIONS section Z10).
 */
public final class QuestChapterFourGameTests {
    private static XpQuestCatalogData.Spec spec(String id) {
        return XpQuestCatalogData.catalog().quests().stream().filter(q -> q.id().equals(id)).findFirst().orElseThrow();
    }

    private static void registerAll(String... ids) {
        for (String id : ids) XpQuestTracking.register(spec(id));
    }

    private static void grantAdvancement(ServerPlayer player, String id) {
        var holder = player.level().getServer().getAdvancements().get(Identifier.parse(id));
        if (holder == null) throw new IllegalStateException("unknown advancement " + id);
        var progress = player.getAdvancements().getOrStartProgress(holder);
        for (String criterion : List.copyOf((java.util.Collection<String>) progress.getRemainingCriteria())) {
            player.getAdvancements().award(holder, criterion);
        }
    }

    private static ChunkPos slot(int index) {
        return new ChunkPos(1400 + index * 16, 1400);
    }

    private static void stand(ServerPlayer player, BlockPos pos) {
        player.setPos(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
        QuestStructureEntry.observe(player);
    }

    private static Villager spawnVillager(ServerLevel level, BlockPos pos, ResourceKey<VillagerProfession> profession, int tier) {
        Villager v = EntityTypes.VILLAGER.create(level, EntitySpawnReason.COMMAND);
        v.setPos(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
        var holder = level.registryAccess().lookupOrThrow(Registries.VILLAGER_PROFESSION).getOrThrow(profession);
        v.setVillagerData(v.getVillagerData().withProfession(holder).withLevel(tier));
        level.addFreshEntity(v);
        return v;
    }

    private static void trade(ServerPlayer player, Villager villager, ItemStack result) {
        villager.setTradingPlayer(player);
        MerchantOffer offer = new MerchantOffer(new ItemCost(Items.EMERALD, 16), Optional.empty(), result, 12, 15, 0.2F);
        villager.notifyTrade(offer);
        villager.setTradingPlayer(null);
    }

    @GameTest
    public void stage1VanillaTradeRaidRavagerHeroQuestsComplete(GameTestHelper ctx) throws ReflectiveOperationException {
        String m1 = "xpq.frm.first_trade";
        String v4 = "xpq.cmb.raid_first";
        String v6 = "xpq.cmb.ravagers_3";
        String v7 = "xpq.boss.hero_of_village";
        registerAll(m1, v4, v6, v7);

        ServerLevel level = ctx.getLevel();
        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        ServerPlayer other = ctx.makeMockServerPlayerInLevel();
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(m1)
                && !KnowledgeRuntime.state(player).questComplete(v4)
                && !KnowledgeRuntime.state(player).questComplete(v6)
                && !KnowledgeRuntime.state(player).questComplete(v7), "stage 1 quests start incomplete");

        // M1 & V7 advancements
        grantAdvancement(player, "minecraft:adventure/trade");
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(KnowledgeRuntime.state(player).questComplete(m1), "M1 completes from adventure/trade");
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(v7), "V7 waits for hero_of_the_village");

        grantAdvancement(player, "minecraft:adventure/hero_of_the_village");
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(KnowledgeRuntime.state(player).questComplete(v7), "V7 completes from hero_of_the_village");

        // V4 raid victory
        BlockPos center = ctx.absolutePos(new BlockPos(2, 2, 2));
        if (level.getPoiManager().sectionsToVillage(net.minecraft.core.SectionPos.of(center)) > 1) {
            level.getPoiManager().add(center, BuiltInRegistries.POINT_OF_INTEREST_TYPE.getOrThrow(PoiTypes.HOME));
        }
        Raid raid = new Raid(center, level.getDifficulty());
        raid.setRaidOmenLevel(1);
        Field started = Raid.class.getDeclaredField("started");
        started.setAccessible(true);
        started.set(raid, true);
        Field post = Raid.class.getDeclaredField("postRaidTicks");
        post.setAccessible(true);
        post.set(raid, 40);
        Field groups = Raid.class.getDeclaredField("groupsSpawned");
        groups.setAccessible(true);
        groups.set(raid, raid.getNumGroups(level.getDifficulty()));
        raid.addHeroOfTheVillage(player);
        raid.tick(level);
        ctx.assertTrue(raid.isVictory(), "raid turned to victory");
        ctx.assertTrue(KnowledgeRuntime.state(player).questComplete(v4), "V4 completes after 1 raid victory");

        // V6 ravagers 3
        player.awardStat(Stats.ENTITY_KILLED.get(EntityTypes.RAVAGER), 2);
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(v6), "2 ravagers keep V6 incomplete");
        player.awardStat(Stats.ENTITY_KILLED.get(EntityTypes.RAVAGER), 1);
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(KnowledgeRuntime.state(player).questComplete(v6), "3 ravagers complete V6");

        XpQuestTracking.reconcile(other);
        ctx.assertTrue(!KnowledgeRuntime.state(other).questComplete(m1)
                && !KnowledgeRuntime.state(other).questComplete(v4)
                && !KnowledgeRuntime.state(other).questComplete(v6)
                && !KnowledgeRuntime.state(other).questComplete(v7), "unrelated player gets no stage 1 progress");
        ctx.succeed();
    }

    @GameTest
    public void stage2VillagerAndMapTradeQuestsCompleteAndEnforceBounds(GameTestHelper ctx) {
        String m2 = "xpq.frm.cartographer_lv4";
        String m3 = "xpq.exp.explorer_map";
        String w1 = "xpq.exp.mansion_map";
        String v2 = "xpq.frm.professions_5";
        String v3 = "xpq.frm.master_trade";
        registerAll(m2, m3, w1, v2, v3);

        ServerLevel level = ctx.getLevel();
        BlockPos at = ctx.absolutePos(new BlockPos(2, 2, 2));
        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        ServerPlayer mapOnlyPlayer = ctx.makeMockServerPlayerInLevel();

        // Non-cartographer level 4 does NOT trigger M2; level 3 cartographer leaves M2 incomplete.
        Villager armorer4 = spawnVillager(level, at, VillagerProfession.ARMORER, 4);
        Villager carto3 = spawnVillager(level, at, VillagerProfession.CARTOGRAPHER, 3);
        trade(player, armorer4, new ItemStack(Items.IRON_HELMET));
        trade(player, carto3, new ItemStack(Items.PAPER));
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(m2)
                && KnowledgeRuntime.state(player).questProgress(m2) == 3, "lv3 cartographer stays at progress 3");

        // Nitwit & duplicate profession must not overcount V2; blank filled map must not count as explorer map.
        Villager nitwit = spawnVillager(level, at, VillagerProfession.NITWIT, 1);
        Villager carto4 = spawnVillager(level, at, VillagerProfession.CARTOGRAPHER, 4);
        ItemStack blankMap = new ItemStack(Items.FILLED_MAP);
        trade(player, nitwit, blankMap);
        trade(player, carto4, blankMap);
        ctx.assertTrue(KnowledgeRuntime.state(player).questComplete(m2), "lv4 cartographer completes M2");
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(m3)
                && !KnowledgeRuntime.state(player).questComplete(w1), "blank map does not complete M3/W1");
        ctx.assertTrue(KnowledgeRuntime.state(player).questProgress(v2) == 2, "ARMORER + CARTOGRAPHER = 2 professions");

        // Non-mansion explorer map (e.g. ST-01 pyramid / monument) completes M3 but NOT W1.
        ItemStack pyramidMap = new ItemStack(Items.FILLED_MAP);
        pyramidMap.set(DataComponents.MAP_DECORATIONS, new MapDecorations(Map.of("st01",
                new MapDecorations.Entry(MapDecorationTypes.TARGET_X, 0, 0, 0))));
        trade(player, carto4, pyramidMap);
        ctx.assertTrue(KnowledgeRuntime.state(player).questComplete(m3), "explorer map completes M3");
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(w1), "non-mansion map does not complete W1");

        // Woodland mansion map completes W1 (and M3 for fresh player); remains completed even with empty inventory.
        ItemStack mansionMap = new ItemStack(Items.FILLED_MAP);
        mansionMap.set(DataComponents.MAP_DECORATIONS, new MapDecorations(Map.of("mansion",
                new MapDecorations.Entry(MapDecorationTypes.WOODLAND_MANSION, 0, 0, 0))));
        trade(mapOnlyPlayer, carto4, mansionMap);
        mapOnlyPlayer.getInventory().clearContent();
        XpQuestTracking.reconcile(mapOnlyPlayer);
        ctx.assertTrue(KnowledgeRuntime.state(mapOnlyPlayer).questComplete(w1)
                && KnowledgeRuntime.state(mapOnlyPlayer).questComplete(m3), "mansion map completes W1 and M3 permanently");

        // V2 (5 distinct professions) and V3 (level 5 master trade).
        Villager librarian = spawnVillager(level, at, VillagerProfession.LIBRARIAN, 4);
        Villager farmer = spawnVillager(level, at, VillagerProfession.FARMER, 4);
        trade(player, librarian, new ItemStack(Items.BOOK));
        trade(player, farmer, new ItemStack(Items.BREAD));
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(v2)
                && !KnowledgeRuntime.state(player).questComplete(v3), "4 professions and lv4 leave V2/V3 incomplete");

        Villager masterCleric = spawnVillager(level, at, VillagerProfession.CLERIC, 5);
        trade(player, masterCleric, new ItemStack(Items.ENDER_PEARL));
        ctx.assertTrue(KnowledgeRuntime.state(player).questComplete(v2), "5th profession completes V2");
        ctx.assertTrue(KnowledgeRuntime.state(player).questComplete(v3), "level 5 trade completes V3");
        ctx.succeed();
    }

    @GameTest
    public void stage3GrandStructureEntryAndGuardiansAndEvokerConquest(GameTestHelper ctx) {
        String m4 = "xpq.exp.enter_grand_structure";
        String w2 = "xpq.exp.enter_mansion";
        String m5 = "xpq.cmb.structure_guardians";
        String conquest = "xpq.boss.grand_structure_conquest";
        registerAll(m4, w2, m5, conquest);

        ServerLevel level = ctx.getLevel();
        var village = QuestStructureFixture.register(level, "minecraft:village_plains", slot(0));
        var pyramid = QuestStructureFixture.register(level, "moreminecrafts:st01_pyramid", slot(1));
        var hq = QuestStructureFixture.register(level, "moreminecrafts:st03_pillager_headquarters", slot(2));
        var mansion = QuestStructureFixture.register(level, "minecraft:mansion", slot(3));
        var monument = QuestStructureFixture.register(level, "minecraft:monument", slot(4));
        var trial = QuestStructureFixture.register(level, "minecraft:trial_chambers", slot(5));

        ServerPlayer p1 = ctx.makeMockServerPlayerInLevel();
        ServerPlayer p2 = ctx.makeMockServerPlayerInLevel();
        ServerPlayer p3 = ctx.makeMockServerPlayerInLevel();
        ServerPlayer p4 = ctx.makeMockServerPlayerInLevel();
        ServerPlayer p5 = ctx.makeMockServerPlayerInLevel();

        // Plain village is NOT a grand structure.
        stand(p1, village.inside());
        ctx.assertTrue(!KnowledgeRuntime.state(p1).questComplete(m4), "village is not a grand structure");

        // All 5 approved grand structures satisfy M4; only mansion satisfies W2.
        stand(p1, pyramid.inside());
        stand(p2, hq.inside());
        stand(p3, mansion.inside());
        stand(p4, monument.inside());
        stand(p5, trial.inside());
        ctx.assertTrue(KnowledgeRuntime.state(p1).questComplete(m4)
                && KnowledgeRuntime.state(p2).questComplete(m4)
                && KnowledgeRuntime.state(p3).questComplete(m4)
                && KnowledgeRuntime.state(p4).questComplete(m4)
                && KnowledgeRuntime.state(p5).questComplete(m4), "all 5 grand structures complete M4");
        ctx.assertTrue(!KnowledgeRuntime.state(p1).questComplete(w2)
                && KnowledgeRuntime.state(p3).questComplete(w2), "only mansion completes W2");

        // Kills outside structures do not advance M5; evoker outside mansion does not complete conquest.
        BlockPos outside = new BlockPos(village.inside().getX() + 100, 70, village.inside().getZ() + 100);
        stand(p1, outside);
        var outsideEvoker = EntityTypes.EVOKER.create(level, EntitySpawnReason.COMMAND);
        outsideEvoker.setPos(outside.getX() + 0.5, outside.getY(), outside.getZ() + 0.5);
        level.addFreshEntity(outsideEvoker);
        outsideEvoker.hurtServer(level, p1.damageSources().playerAttack(p1), 100_000F);
        ctx.assertTrue(!KnowledgeRuntime.state(p1).questComplete(m5)
                && !KnowledgeRuntime.state(p1).questComplete(conquest), "outside kill counts for neither M5 nor conquest");

        // Inside ST-01 pyramid: 2 distinct mob species + duplicate stay at progress 2.
        stand(p1, pyramid.inside());
        for (int i = 0; i < 2; i++) {
            var z = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
            z.setPos(pyramid.inside().getX() + 0.5, pyramid.inside().getY(), pyramid.inside().getZ() + 0.5);
            level.addFreshEntity(z);
            z.hurtServer(level, p1.damageSources().playerAttack(p1), 100_000F);
        }
        var sk = EntityTypes.SKELETON.create(level, EntitySpawnReason.COMMAND);
        sk.setPos(pyramid.inside().getX() + 0.5, pyramid.inside().getY(), pyramid.inside().getZ() + 0.5);
        level.addFreshEntity(sk);
        sk.hurtServer(level, p1.damageSources().playerAttack(p1), 100_000F);
        ctx.assertTrue(!KnowledgeRuntime.state(p1).questComplete(m5)
                && KnowledgeRuntime.state(p1).questProgress(m5) == 2, "2 distinct species inside structure stay at 2");

        // Non-evoker in mansion finishes 3rd distinct guardian species for p1? Let's test 3rd species on p1 + evoker on p3.
        var sp = EntityTypes.SPIDER.create(level, EntitySpawnReason.COMMAND);
        sp.setPos(pyramid.inside().getX() + 0.5, pyramid.inside().getY(), pyramid.inside().getZ() + 0.5);
        level.addFreshEntity(sp);
        sp.hurtServer(level, p1.damageSources().playerAttack(p1), 100_000F);
        ctx.assertTrue(KnowledgeRuntime.state(p1).questComplete(m5)
                && !KnowledgeRuntime.state(p1).questComplete(conquest), "3rd species completes M5 without triggering conquest");

        // Evoker inside mansion completes grand_structure_conquest.
        var mansionEvoker = EntityTypes.EVOKER.create(level, EntitySpawnReason.COMMAND);
        mansionEvoker.setPos(mansion.inside().getX() + 0.5, mansion.inside().getY(), mansion.inside().getZ() + 0.5);
        level.addFreshEntity(mansionEvoker);
        mansionEvoker.hurtServer(level, p3.damageSources().playerAttack(p3), 100_000F);
        ctx.assertTrue(KnowledgeRuntime.state(p3).questComplete(conquest), "evoker in mansion completes conquest");
        ctx.succeed();
    }

    @GameTest
    public void stage3RoyalChestsAndOutpostLootAndConquestChestBranch(GameTestHelper ctx) {
        String p1Quest = "xpq.exp.pyramid_chests_3";
        String o1Quest = "xpq.exp.outpost_loot";
        String conquest = "xpq.boss.grand_structure_conquest";
        registerAll(p1Quest, o1Quest, conquest);

        ServerLevel level = ctx.getLevel();
        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        ServerPlayer vanillaOutpostPlayer = ctx.makeMockServerPlayerInLevel();

        // Register 3 royal chests; chest 0 starts SEALED until Tomb Guardian is marked defeated.
        BlockPos[] anchors = new BlockPos[3];
        for (int i = 0; i < 3; i++) {
            BlockPos left = ctx.absolutePos(new BlockPos(2 + i * 4, 2, 2));
            BlockPos right = left.east();
            level.setBlock(left, Blocks.CHEST.defaultBlockState()
                    .setValue(ChestBlock.FACING, Direction.NORTH).setValue(ChestBlock.TYPE, ChestType.LEFT), 3);
            level.setBlock(right, Blocks.CHEST.defaultBlockState()
                    .setValue(ChestBlock.FACING, Direction.NORTH).setValue(ChestBlock.TYPE, ChestType.RIGHT), 3);
            var registered = RoyalChestRuntime.register(level, left, left.south(2), left, right);
            ctx.assertTrue(registered.isPresent(), "royal chest " + i + " registered");
            anchors[i] = left;
        }

        // Sealed chest attempt must NOT count for P1 or conquest.
        var sealedRes = RoyalChestRuntime.tryOpen(level, player, anchors[0]);
        ctx.assertTrue(sealedRes == RoyalChestRuntime.OpenResult.SEALED_ENCOUNTER_STARTED, "first sealed click starts encounter");
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(conquest)
                && KnowledgeRuntime.state(player).questProgress(p1Quest) == 0, "sealed royal chest counts nothing");

        // Unseal chest 0 by defeating its spawned Tomb Guardian; unseal chests 1 and 2 via encounter records.
        for (var guardian : level.getEntities(TombGuardianEntities.TOMB_GUARDIAN, g -> anchors[0].equals(g.tombAnchor()))) {
            guardian.skipAwakening();
            guardian.hurtServer(level, player.damageSources().playerAttack(player), 100_000F);
        }
        ctx.assertTrue(!TombGuardianEncounters.isRoyalChestSealed(level, anchors[0]), "chest 0 unsealed after guardian death");
        for (int i = 1; i < 3; i++) {
            long key = TombGuardianEncounters.tombKey(anchors[i]);
            UUID gid = UUID.randomUUID();
            TombGuardianEncounters.data(level).bind(key, gid, ChunkPos.containing(anchors[i]).pack(), level.getGameTime());
            TombGuardianEncounters.data(level).markDefeated(key, gid);
        }

        // Opening chest 0 completes conquest and counts 1 toward P1; re-opening chest 0 still stays at 1.
        ctx.assertTrue(RoyalChestRuntime.tryOpen(level, player, anchors[0]) == RoyalChestRuntime.OpenResult.OPENED_AND_GENERATED,
                "unsealed royal chest 0 opens");
        ctx.assertTrue(RoyalChestRuntime.tryOpen(level, player, anchors[0]) == RoyalChestRuntime.OpenResult.OPENED,
                "reopening royal chest 0 opens");
        ctx.assertTrue(KnowledgeRuntime.state(player).questComplete(conquest), "royal chest open completes conquest");
        ctx.assertTrue(KnowledgeRuntime.state(player).questProgress(p1Quest) == 1, "same chest re-open does not double count");

        // Chests 1 and 2 complete P1.
        RoyalChestRuntime.tryOpen(level, player, anchors[1]);
        ctx.assertTrue(KnowledgeRuntime.state(player).questProgress(p1Quest) == 2 && !KnowledgeRuntime.state(player).questComplete(p1Quest),
                "2 chests leave P1 incomplete");
        RoyalChestRuntime.tryOpen(level, player, anchors[2]);
        ctx.assertTrue(KnowledgeRuntime.state(player).questComplete(p1Quest), "3 distinct royal chests complete P1");

        // O1 outpost loot: ST-03 container open & vanilla pillager_outpost loot table.
        var hq = QuestStructureFixture.register(level, "moreminecrafts:st03_pillager_headquarters", slot(6));
        BlockPos hqChest = hq.inside();
        level.setBlock(hqChest, Blocks.CHEST.defaultBlockState(), 3);
        ctx.assertTrue(level.getBlockEntity(hqChest) instanceof ChestBlockEntity, "ST-03 chest placed");
        QuestStructureLoot.st03ContainerOpened(player, level, hqChest);
        ctx.assertTrue(KnowledgeRuntime.state(player).questComplete(o1Quest), "ST-03 HQ container completes O1");

        ResourceKey<LootTable> outpostTable = ResourceKey.create(Registries.LOOT_TABLE,
                Identifier.withDefaultNamespace("chests/pillager_outpost"));
        QuestStructureLoot.blockGenerated(vanillaOutpostPlayer, outpostTable, level, ctx.absolutePos(new BlockPos(1, 2, 10)));
        ctx.assertTrue(KnowledgeRuntime.state(vanillaOutpostPlayer).questComplete(o1Quest), "vanilla pillager_outpost loot completes O1");
        ctx.succeed();
    }

    @GameTest
    public void stage4BountyQuestsTrackAcceptAndCompleteOnly(GameTestHelper ctx) {
        String b1 = "xpq.cmb.bounty_first";
        String b2 = "xpq.cmb.bounty_3";
        registerAll(b1, b2);

        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(b1) && !KnowledgeRuntime.state(player).questComplete(b2),
                "B1/B2 start incomplete");

        String id1 = UUID.randomUUID().toString();
        String id2 = UUID.randomUUID().toString();
        ContractData offered1 = new ContractData(id1, ContractData.Tier.BEGINNER, ContractData.Status.OFFERED,
                List.of(new ContractData.Objective(ContractData.Category.DELIVERY, "minecraft:wheat", 4, 0)),
                new ContractData.Reward(3, "minecraft:iron_ingot", 1));
        ContractData offered2 = new ContractData(id2, ContractData.Tier.BEGINNER, ContractData.Status.OFFERED,
                List.of(new ContractData.Objective(ContractData.Category.DELIVERY, "minecraft:wheat", 4, 0)),
                new ContractData.Reward(3, "minecraft:iron_ingot", 1));

        player.getInventory().setItem(0, ContractStacks.create(offered1));
        player.getInventory().setItem(1, ContractStacks.create(offered2));
        // Failed complete before accept and abandon must not count.
        ctx.assertTrue(!ContractService.act(player, 0, id1, ContractService.Action.COMPLETE), "cannot complete offered");
        ctx.assertTrue(KnowledgeRuntime.state(player).questProgress(b1) == 0, "failed action counts 0");

        // Action 1: accept offered1 -> completes B1 (target 1).
        ctx.assertTrue(ContractService.act(player, 0, id1, ContractService.Action.ACCEPT), "accept 1");
        ctx.assertTrue(KnowledgeRuntime.state(player).questComplete(b1) && !KnowledgeRuntime.state(player).questComplete(b2),
                "accept 1 completes B1 and leaves B2 at 1");

        // Abandon contract 2? Wait: test abandon on throwaway contract does not advance B2.
        String idDiscard = UUID.randomUUID().toString();
        player.getInventory().setItem(3, ContractStacks.create(new ContractData(idDiscard, ContractData.Tier.BEGINNER,
                ContractData.Status.OFFERED, offered1.objectives(), offered1.reward())));
        ctx.assertTrue(ContractService.act(player, 3, idDiscard, ContractService.Action.ABANDON), "abandon");
        ctx.assertTrue(KnowledgeRuntime.state(player).questProgress(b2) == 1, "abandon counts nothing");

        // Action 2: complete contract 1 -> B2 progress 2.
        player.getInventory().setItem(2, new ItemStack(Items.WHEAT, 4));
        ctx.assertTrue(ContractService.act(player, 0, id1, ContractService.Action.COMPLETE), "complete 1");
        ctx.assertTrue(KnowledgeRuntime.state(player).questProgress(b2) == 2 && !KnowledgeRuntime.state(player).questComplete(b2),
                "complete 1 advances B2 to 2");

        // Action 3: accept contract 2 -> B2 completes at 3.
        ctx.assertTrue(ContractService.act(player, 1, id2, ContractService.Action.ACCEPT), "accept 2");
        ctx.assertTrue(KnowledgeRuntime.state(player).questComplete(b2), "3rd accept/complete milestone completes B2");
        ctx.succeed();
    }

    @GameTest
    public void stage5GrowthQuestsCompleteAtApprovedTargets(GameTestHelper ctx) {
        String g1 = "xpq.eqp.enhance_20";
        String g2 = "xpq.grw.research_25";
        String g3 = "xpq.grw.knowledge_50";
        String g4 = "xpq.eqp.accessories_3";
        registerAll(g1, g2, g3, g4);

        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(spec(g2).target() == 20 && spec(g3).target() == 50, "G2 target=20 and G3 target=50");

        // G1: enhance +19 incomplete, +20 completes.
        RawXp.setTotal(player, 50_000);
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        ItemStack stones = new ItemStack(ModItems.ENHANCEMENT_STONE, 64);
        for (int i = 0; i < 19; i++) {
            ctx.assertTrue(EnhancementOperation.apply(player, sword, stones), "enhance " + (i + 1));
        }
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(g1), "+19 keeps G1 incomplete");
        ctx.assertTrue(EnhancementOperation.apply(player, sword, stones), "enhance +20");
        ctx.assertTrue(KnowledgeRuntime.state(player).questComplete(g1), "+20 completes G1");

        // G2: 19 research nodes incomplete, 20th completes.
        var research = ResearchCatalog.allCatalogEntries().stream().toList();
        for (int i = 0; i < 19; i++) {
            KnowledgeRuntime.updateState(player, KnowledgeRuntime.state(player).with("research." + research.get(i).id(), 1));
        }
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(g2), "19 research nodes keep G2 incomplete");
        KnowledgeRuntime.updateState(player, KnowledgeRuntime.state(player).with("research." + research.get(19).id(), 1));
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(KnowledgeRuntime.state(player).questComplete(g2), "20 research nodes complete G2");

        // G3: 49 knowledge entries incomplete, 50th completes.
        var knowledge = KnowledgeCatalog.entries();
        for (int i = 0; i < 49; i++) {
            KnowledgeRuntime.updateState(player, KnowledgeRuntime.state(player).with("knowledge." + knowledge.get(i).number(), 1));
        }
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(g3), "49 knowledge entries keep G3 incomplete");
        KnowledgeRuntime.updateState(player, KnowledgeRuntime.state(player).with("knowledge." + knowledge.get(49).number(), 1));
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(KnowledgeRuntime.state(player).questComplete(g3), "50 knowledge entries complete G3");

        // G4: equipping 1, swapping to another slot keeps peak=1; equipping 3 simultaneously completes permanently.
        var acc = new AccessoryEquipmentContainer(player);
        ItemStack charm = new ItemStack(ModItems.ACCESSORIES.get(AccessoryDefinition.SNOW_CHARM));
        ItemStack ring = new ItemStack(ModItems.ACCESSORIES.get(AccessoryDefinition.EMBER_RING));
        ItemStack star = new ItemStack(ModItems.ACCESSORIES.get(AccessoryDefinition.STAR_COVENANT));
        acc.setItem(AccessoryCategory.EXPLORATION_MOBILITY.ordinal(), charm);
        acc.setItem(AccessoryCategory.EXPLORATION_MOBILITY.ordinal(), ItemStack.EMPTY);
        acc.setItem(AccessoryCategory.DEFENSE_SURVIVAL.ordinal(), ring);
        ctx.assertTrue(KnowledgeRuntime.state(player).questProgress(g4) == 1 && !KnowledgeRuntime.state(player).questComplete(g4),
                "swapping 1 accessory does not count as 2 simultaneous");

        acc.setItem(AccessoryCategory.EXPLORATION_MOBILITY.ordinal(), charm);
        ctx.assertTrue(KnowledgeRuntime.state(player).questProgress(g4) == 2 && !KnowledgeRuntime.state(player).questComplete(g4),
                "2 simultaneous accessories leave G4 incomplete");

        acc.setItem(AccessoryCategory.COMBAT.ordinal(), star);
        ctx.assertTrue(KnowledgeRuntime.state(player).questComplete(g4), "3 simultaneous accessories complete G4");

        // Unequipping all accessories never revokes G4.
        acc.setItem(AccessoryCategory.EXPLORATION_MOBILITY.ordinal(), ItemStack.EMPTY);
        acc.setItem(AccessoryCategory.DEFENSE_SURVIVAL.ordinal(), ItemStack.EMPTY);
        acc.setItem(AccessoryCategory.COMBAT.ordinal(), ItemStack.EMPTY);
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(KnowledgeRuntime.state(player).questComplete(g4), "G4 never revokes after unequipping");
        ctx.succeed();
    }
}
