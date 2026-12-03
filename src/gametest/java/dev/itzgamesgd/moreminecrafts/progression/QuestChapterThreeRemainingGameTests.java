package dev.itzgamesgd.moreminecrafts.progression;

import dev.itzgamesgd.moreminecrafts.accessory.AccessoryCategory;
import dev.itzgamesgd.moreminecrafts.accessory.AccessoryDefinition;
import dev.itzgamesgd.moreminecrafts.accessory.AccessoryEquipmentContainer;
import dev.itzgamesgd.moreminecrafts.enhancement.EnhancementOperation;
import dev.itzgamesgd.moreminecrafts.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Shulker;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Per-quest automated gate for the remaining chapter 3 NOW quests: E4, T2, T3, E7, V2, Y3, Y4,
 * {@code xpq.cft.parachute}, and {@code xpq.grw.discipline_breadth}.
 */
public final class QuestChapterThreeRemainingGameTests {
    private static ChunkPos slot(int index) {
        return new ChunkPos(900 + index * 16, 900);
    }

    private static XpQuestCatalogData.Spec spec(String id) {
        return XpQuestCatalogData.catalog().quests().stream().filter(q -> q.id().equals(id)).findFirst().orElseThrow();
    }

    private static BlockPos centerOf(BoundingBox box) {
        return new BlockPos((box.minX() + box.maxX()) / 2, box.minY() + 1, (box.minZ() + box.maxZ()) / 2);
    }

    private static void stand(ServerPlayer player, BlockPos pos) {
        player.setPos(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
        QuestStructureEntry.observe(player);
    }

    private static void killShulkerAt(ServerLevel level, ServerPlayer player, BlockPos pos) {
        Shulker shulker = EntityTypes.SHULKER.create(level, EntitySpawnReason.COMMAND);
        shulker.setPos(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
        level.addFreshEntity(shulker);
        shulker.hurtServer(level, player.damageSources().playerAttack(player), 100_000.0F);
    }

    @GameTest
    public void enteringAnEndCityCompletesE4(GameTestHelper ctx) {
        String id = "xpq.exp.end_city_tower_top";
        XpQuestTracking.register(spec(id));
        ServerLevel level = ctx.getLevel();
        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(id), "E4 starts incomplete");

        var village = QuestStructureFixture.register(level, "minecraft:village_plains", slot(0));
        stand(player, village.inside());
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(id), "non-End-City structure leaves E4 incomplete");

        var endCity = QuestStructureFixture.register(level, "minecraft:end_city", slot(1));
        stand(player, endCity.inside());
        ctx.assertTrue(KnowledgeRuntime.state(player).questComplete(id), "entering an End City completes E4");
        ResearchProgressState settled = KnowledgeRuntime.state(player);
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(KnowledgeRuntime.state(player) == settled, "E4 reconciles idempotently");
        ctx.succeed();
    }

    @GameTest
    public void killingFiveShulkersWithinTwoChunksInOneVisitCompletesT2AndResetsOnLeaveOrDeath(GameTestHelper ctx) {
        String id = "xpq.cmb.shulkers_visit_5";
        XpQuestTracking.register(spec(id));
        ServerLevel level = ctx.getLevel();
        var cityA = QuestStructureFixture.register(level, "minecraft:end_city", slot(2));
        var cityB = QuestStructureFixture.register(level, "minecraft:end_city", slot(3));
        QuestStructureFixture.loadEntityTickingNeighbourhood(level, cityA, cityB);

        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(id), "T2 starts incomplete");

        // Outside the 2-chunk (32-block) radius around City A -> must not count.
        BoundingBox boxA = cityA.start().getBoundingBox();
        BlockPos outsideA = new BlockPos(boxA.maxX() + 45, boxA.minY() + 1, boxA.maxZ() + 45);
        level.getChunk(outsideA.getX() >> 4, outsideA.getZ() >> 4);
        stand(player, outsideA);
        killShulkerAt(level, player, outsideA);
        ctx.assertTrue(QuestRules.counter(KnowledgeRuntime.state(player), QuestEndCityVisit.SHULKER_COUNTER) == 0,
                "shulker outside 2-chunk radius does not count");

        // Inside City A + within 2 chunks (edge + 20 blocks <= 32) -> counts 3, then leaving resets to 0.
        BlockPos withinTwoChunks = new BlockPos(boxA.maxX() + 20, boxA.minY() + 1, boxA.minZ() + 1);
        stand(player, cityA.inside());
        killShulkerAt(level, player, cityA.inside());
        killShulkerAt(level, player, withinTwoChunks);
        killShulkerAt(level, player, withinTwoChunks);
        ctx.assertTrue(QuestRules.counter(KnowledgeRuntime.state(player), QuestEndCityVisit.SHULKER_COUNTER) == 3,
                "3 kills inside City A + 2-chunk radius recorded");
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(id), "stays incomplete at 3 kills");

        stand(player, outsideA);
        ctx.assertTrue(QuestRules.counter(KnowledgeRuntime.state(player), QuestEndCityVisit.SHULKER_COUNTER) == 0,
                "leaving the 2-chunk visit region resets visit counter");

        // Kill 2 in City B, then simulate death -> resets visit counter.
        stand(player, cityB.inside());
        killShulkerAt(level, player, cityB.inside());
        killShulkerAt(level, player, cityB.inside());
        ctx.assertTrue(QuestRules.counter(KnowledgeRuntime.state(player), QuestEndCityVisit.SHULKER_COUNTER) == 2,
                "City B visit starts counting from 0");
        ResearchProgressState beforeDeath = KnowledgeRuntime.state(player);
        KnowledgeRuntime.updateState(player, beforeDeath.with(QuestRules.counterKey(QuestEndCityVisit.SHULKER_COUNTER),
                beforeDeath.get(QuestRules.counterKey(QuestEndCityVisit.SHULKER_COUNTER))));
        player.setHealth(0.0F);
        QuestStructureEntry.observe(player);
        ctx.assertTrue(QuestRules.counter(KnowledgeRuntime.state(player), QuestEndCityVisit.SHULKER_COUNTER) == 0,
                "death resets active visit counter");

        // Fresh survivor kills 5 shulkers in one visit to City A -> completes T2.
        ServerPlayer finisher = ctx.makeMockServerPlayerInLevel();
        finisher.setGameMode(GameType.SURVIVAL);
        stand(finisher, cityA.inside());
        for (int i = 0; i < 4; i++) killShulkerAt(level, finisher, cityA.inside());
        ctx.assertTrue(!KnowledgeRuntime.state(finisher).questComplete(id), "4 kills in one visit stays incomplete");
        killShulkerAt(level, finisher, withinTwoChunks);
        ctx.assertTrue(KnowledgeRuntime.state(finisher).questComplete(id), "5 kills in one visit completes T2");
        ctx.succeed();
    }

    @GameTest
    public void enteringEndShipCompletesT3AndObtainingElytraInsideShipCompletesE7(GameTestHelper ctx) {
        String t3 = "xpq.dim.enter_end_ship";
        String e7 = "xpq.eqp.elytra";
        XpQuestTracking.register(spec(t3));
        XpQuestTracking.register(spec(e7));

        ServerLevel level = ctx.getLevel();
        var cityWithShip = QuestStructureFixture.registerWithEndShip(level, slot(4));
        BlockPos regularFloor = centerOf(cityWithShip.pieces().get(0));
        BlockPos shipInside = centerOf(cityWithShip.pieces().get(1));

        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        // Start outside with a pre-owned Elytra to verify entering with an existing Elytra does NOT trigger E7.
        player.getInventory().add(new ItemStack(Items.ELYTRA));
        stand(player, new BlockPos(regularFloor.getX() - 60, 70, regularFloor.getZ() - 60));
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(t3)
                && !KnowledgeRuntime.state(player).questComplete(e7), "both start incomplete");

        // Stand in regular End City base_floor (not ship) -> T3 stays incomplete, gaining an Elytra outside ship does not trigger E7.
        stand(player, regularFloor);
        player.getInventory().add(new ItemStack(Items.ELYTRA));
        QuestStructureEntry.observe(player);
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(t3), "base_floor does not complete T3");
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(e7), "obtaining Elytra outside ship does not complete E7");

        // Enter the End Ship carrying existing Elytras -> T3 completes, E7 does NOT complete yet.
        stand(player, shipInside);
        ctx.assertTrue(KnowledgeRuntime.state(player).questComplete(t3), "standing inside ship piece completes T3");
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(e7),
                "entering ship with pre-owned Elytras does not trigger E7");

        // Obtain a new Elytra while inside the End Ship -> E7 completes and persists even after removing Elytras.
        player.getInventory().add(new ItemStack(Items.ELYTRA));
        QuestStructureEntry.observe(player);
        ctx.assertTrue(KnowledgeRuntime.state(player).questComplete(e7),
                "obtaining Elytra inside End Ship completes E7");
        player.getInventory().clearContent();
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(KnowledgeRuntime.state(player).questComplete(e7),
                "E7 remains complete after dropping/losing Elytra (Z9 outcome model)");
        ctx.succeed();
    }

    @GameTest
    public void fireworkBoostWhileFallFlyingCompletesV2(GameTestHelper ctx) {
        String id = "xpq.exp.rocket_flight";
        XpQuestTracking.register(spec(id));
        ServerLevel level = ctx.getLevel();
        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(id), "V2 starts incomplete");

        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.ELYTRA));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.FIREWORK_ROCKET, 2));
        player.stopFallFlying();
        Items.FIREWORK_ROCKET.use(level, player, InteractionHand.MAIN_HAND);
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(id),
                "firework use while not fall-flying does not complete V2");

        BlockPos high = ctx.absolutePos(new BlockPos(2, 20, 2));
        player.setPos(high.getX() + 0.5D, high.getY(), high.getZ() + 0.5D);
        player.setOnGround(false);
        player.startFallFlying();
        ctx.assertTrue(player.isFallFlying(), "player enters fall-flying state");
        var result = Items.FIREWORK_ROCKET.use(level, player, InteractionHand.MAIN_HAND);
        ctx.assertTrue(result.consumesAction(), "firework use while fall-flying succeeds");
        ctx.assertTrue(KnowledgeRuntime.state(player).questComplete(id), "single rocket boost completes V2");
        ctx.succeed();
    }

    @GameTest
    public void enhancementFifteenAndFirstAccessoryRecordOnAchievementY3Y4(GameTestHelper ctx) {
        String y3 = "xpq.eqp.enhance_15";
        String y4 = "xpq.eqp.accessory_first";
        XpQuestTracking.register(spec(y3));
        XpQuestTracking.register(spec(y4));

        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        RawXp.setTotal(player, 10_000);
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(y3)
                && !KnowledgeRuntime.state(player).questComplete(y4), "Y3 and Y4 start incomplete");

        // Enhance to +14 -> incomplete.
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        ItemStack stones = new ItemStack(ModItems.ENHANCEMENT_STONE, 64);
        for (int i = 0; i < 14; i++) {
            ctx.assertTrue(EnhancementOperation.apply(player, sword, stones), "enhance step " + (i + 1));
        }
        ctx.assertTrue(EnhancementOperation.level(sword) == 14 && !KnowledgeRuntime.state(player).questComplete(y3),
                "+14 leaves Y3 incomplete");

        // Failed +15 attempt (insufficient XP) must NOT record Y3.
        RawXp.setTotal(player, 0);
        ctx.assertTrue(!EnhancementOperation.apply(player, sword, stones), "insufficient XP +15 refused");
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(y3), "refused +15 does not complete Y3");

        // Real +15 -> completes Y3 and stays complete even if sword is discarded.
        RawXp.setTotal(player, 1_000);
        ctx.assertTrue(EnhancementOperation.apply(player, sword, stones), "real +15 succeeds");
        ctx.assertTrue(KnowledgeRuntime.state(player).questComplete(y3), "reaching +15 completes Y3");

        // Y4: invalid slot rejected, valid accessory equips and completes Y4 permanently.
        var container = new AccessoryEquipmentContainer(player);
        ItemStack ring = new ItemStack(ModItems.ACCESSORIES.get(AccessoryDefinition.EMBER_RING));
        container.setItem(AccessoryCategory.COMBAT.ordinal(), ring);
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(y4), "rejected slot write does not complete Y4");
        container.setItem(AccessoryCategory.DEFENSE_SURVIVAL.ordinal(), ring);
        ctx.assertTrue(KnowledgeRuntime.state(player).questComplete(y4), "equipping valid accessory completes Y4");
        container.setItem(AccessoryCategory.DEFENSE_SURVIVAL.ordinal(), ItemStack.EMPTY);
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(KnowledgeRuntime.state(player).questComplete(y4), "unequipping never revokes Y4");
        ctx.succeed();
    }

    @GameTest
    public void craftingParachuteAndSevenDisciplineBreadthCompleteAddedNowQuests(GameTestHelper ctx) {
        String parachuteQuest = "xpq.cft.parachute";
        String breadthQuest = "xpq.grw.discipline_breadth";
        XpQuestTracking.register(spec(parachuteQuest));
        XpQuestTracking.register(spec(breadthQuest));

        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(parachuteQuest)
                && !KnowledgeRuntime.state(player).questComplete(breadthQuest), "both ADDED NOW quests start incomplete");

        // Craft parachute through real CraftingMenu.
        CraftingMenu menu = new CraftingMenu(1, player.getInventory(),
                ContainerLevelAccess.create(ctx.getLevel(), ctx.absolutePos(new BlockPos(1, 1, 1))));
        ItemStack[] grid = {
                new ItemStack(Items.WOOL.white()), new ItemStack(Items.WOOL.white()), new ItemStack(Items.WOOL.white()),
                new ItemStack(Items.WOOL.white()), new ItemStack(Items.STRING), new ItemStack(Items.STRING),
                new ItemStack(Items.LEATHER), ItemStack.EMPTY, ItemStack.EMPTY
        };
        for (int i = 0; i < 9; i++) menu.getSlot(1 + i).set(grid[i]);
        menu.slotsChanged(menu.getSlot(1).container);
        ctx.assertTrue(menu.getSlot(0).getItem().isEmpty(), "parachute recipe is gated by Knowledge #57");

        KnowledgeRuntime.updateState(player, KnowledgeRuntime.state(player).with("knowledge.57", 1));
        menu.slotsChanged(menu.getSlot(1).container);
        ctx.assertTrue(menu.getSlot(0).getItem().is(ModItems.PARACHUTE), "parachute recipe produces Parachute");
        menu.clicked(0, 0, ContainerInput.PICKUP, player);
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(KnowledgeRuntime.state(player).questComplete(parachuteQuest),
                "crafting Parachute completes xpq.cft.parachute");

        // Grant one non-root node in each of the 7 research disciplines: 6 stays incomplete, 7 completes.
        List<ResearchDefinition> onePerDiscipline = new ArrayList<>();
        Set<String> seenDisciplines = new java.util.HashSet<>();
        for (ResearchDefinition d : ResearchCatalog.allCatalogEntries()) {
            if (!XpQuestResearchValue.isRoot(d) && seenDisciplines.add(d.discipline())) {
                onePerDiscipline.add(d);
            }
        }
        ctx.assertTrue(onePerDiscipline.size() == 7, "catalog has 7 research disciplines");
        ResearchProgressState state = KnowledgeRuntime.state(player);
        for (int i = 0; i < 6; i++) state = state.with("research." + onePerDiscipline.get(i).id(), 1);
        KnowledgeRuntime.updateState(player, state);
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(breadthQuest),
                "6 disciplines stays incomplete for breadth quest");
        KnowledgeRuntime.updateState(player,
                KnowledgeRuntime.state(player).with("research." + onePerDiscipline.get(6).id(), 1));
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(KnowledgeRuntime.state(player).questComplete(breadthQuest),
                "7 disciplines completes xpq.grw.discipline_breadth");
        ctx.succeed();
    }
}
