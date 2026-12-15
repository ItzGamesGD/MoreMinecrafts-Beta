package dev.itzgamesgd.moreminecrafts.progression;

import dev.itzgamesgd.moreminecrafts.colosseum.ArenaAttempt;
import dev.itzgamesgd.moreminecrafts.colosseum.QuestArena;
import dev.itzgamesgd.moreminecrafts.fishing.FishSpecies;
import dev.itzgamesgd.moreminecrafts.registry.ModDataComponents;
import dev.itzgamesgd.moreminecrafts.registry.ModItems;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.gametest.v1.CustomTestMethodInvoker;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Real-action gates for the registered quests that were only checked by writing their counters directly. Each test
 * performs the player action (or the game event the feature itself raises) and then reads the quest's own progress,
 * so a quest wired to the wrong key, a key nothing writes, or a missing hook fails here.
 */
public final class QuestRealActionGameTests implements CustomTestMethodInvoker {
    private static final ChunkPos ORE_CHUNK = new ChunkPos(240, 240);
    private static final ChunkPos CAVE_CHUNK = new ChunkPos(244, 244);
    private static final ChunkPos RARE_CHUNK = new ChunkPos(248, 248);

    private static ServerPlayer survival(GameTestHelper ctx) {
        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        return player;
    }

    /** Reconciles like the server's periodic refresh, then reads the quest's stored progress. */
    private static int progress(ServerPlayer player, String quest) {
        XpQuestTracking.reconcile(player);
        return KnowledgeRuntime.state(player).questProgress("xpq." + quest);
    }

    private static void check(GameTestHelper ctx, ServerPlayer player, String quest, int expected) {
        int actual = progress(player, quest);
        ctx.assertTrue(actual == expected, "xpq." + quest + " progress " + actual + ", expected " + expected);
    }

    private static void checkAtLeast(GameTestHelper ctx, ServerPlayer player, String quest, int minimum) {
        int actual = progress(player, quest);
        ctx.assertTrue(actual >= minimum, "xpq." + quest + " progress " + actual + ", expected at least " + minimum);
    }

    // ---------------------------------------------------------------- fish sale (fsh.first_sale, sale_64, emerald_500)

    @GameTest
    public void sellingAFishToAFishermanAdvancesTheSaleQuests(GameTestHelper ctx) {
        var level = ctx.getLevel();
        BlockPos base = ctx.absolutePos(new BlockPos(1, 1, 1));
        var profession = level.registryAccess().lookupOrThrow(Registries.VILLAGER_PROFESSION).getOrThrow(VillagerProfession.FISHERMAN);
        Villager fisherman = EntityTypes.VILLAGER.create(level, EntitySpawnReason.COMMAND);
        fisherman.setVillagerData(fisherman.getVillagerData().withProfession(profession));
        fisherman.setNoAi(true);
        fisherman.setPos(base.getX() + 0.5D, base.getY(), base.getZ() + 0.5D);
        level.addFreshEntity(fisherman);
        ServerPlayer seller = survival(ctx);
        seller.setShiftKeyDown(true);
        ItemStack fish = new ItemStack(ModItems.fishItem(FishSpecies.BLUE_MARLIN));
        fish.set(ModDataComponents.FISH_GRADE, 5);
        fish.set(ModDataComponents.FISH_LENGTH_TENTHS_CM, FishSpecies.BLUE_MARLIN.lengthDistribution().maximum());
        fish.set(ModDataComponents.FISH_WEIGHT_TENTHS_KG, FishSpecies.BLUE_MARLIN.weightDistribution().maximum());
        seller.setItemInHand(InteractionHand.MAIN_HAND, fish);
        var hit = new EntityHitResult(fisherman, new Vec3(fisherman.getX(), fisherman.getEyeY(), fisherman.getZ()));
        var result = UseEntityCallback.EVENT.invoker().interact(seller, level, InteractionHand.MAIN_HAND, fisherman, hit);
        int emeralds = seller.getInventory().countItem(Items.EMERALD);
        ctx.assertTrue(result.consumesAction() && emeralds > 0, "the fisherman bought the fish");

        check(ctx, seller, "fsh.first_sale", 1);
        check(ctx, seller, "fsh.sale_64", 1);
        check(ctx, seller, "fsh.emerald_500", Math.min(500, emeralds));
        ctx.succeed();
    }

    // ---------------------------------------------------------------- Nether travel (dim.nether_travel_50k)

    @GameTest
    public void movingThroughTheNetherAdvancesTheNetherTravelQuest(GameTestHelper ctx) {
        ServerPlayer player = survival(ctx);
        player.awardStat(Stats.WALK_ONE_CM, 5_000);
        check(ctx, player, "dim.nether_travel_50k", 0);
        ServerLevel nether = ctx.getLevel().getServer().getLevel(Level.NETHER);
        ctx.assertTrue(nether != null, "the Nether is loaded");
        player.teleportTo(nether, 0.5D, 100.0D, 0.5D, Set.of(), 0.0F, 0.0F, false);
        player.awardStat(Stats.SPRINT_ONE_CM, 10_000);
        check(ctx, player, "dim.nether_travel_50k", 100); // 10,000 cm = 100 blocks
        ctx.succeed();
    }

    // ---------------------------------------------------------------- arena rounds (boss.arena_round_1/3/5)

    @GameTest
    public void clearedArenaRoundsAdvanceTheirRoundQuests(GameTestHelper ctx) {
        ServerPlayer player = survival(ctx);
        QuestArena.credit(player, new ArenaAttempt.DropKey(1, false, "r1"), null);
        QuestArena.credit(player, new ArenaAttempt.DropKey(3, false, "r3"), null);
        check(ctx, player, "boss.arena_round_1", 1);
        check(ctx, player, "boss.arena_round_3", 1);
        check(ctx, player, "boss.arena_round_5", 0);
        QuestArena.credit(player, new ArenaAttempt.DropKey(5, true, "r5"), null);
        check(ctx, player, "boss.arena_round_5", 0); // an ominous key is not a wave clear
        QuestArena.credit(player, new ArenaAttempt.DropKey(5, false, "r5"), null);
        check(ctx, player, "boss.arena_round_5", 1);
        ctx.succeed();
    }

    // ---------------------------------------------------------------- book option (eqp.first_book_option)

    @GameTest
    public void applyingABookOptionAdvancesTheFirstBookOptionQuest(GameTestHelper ctx) {
        ServerPlayer player = survival(ctx);
        player.giveExperiencePoints(10_000);
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        ctx.assertTrue(T1Operations.purchase(player, sword, "minecraft:sharpness"), "Sharpness I bought for the sword");
        check(ctx, player, "eqp.first_book_option", 0);
        ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
        EnchantmentHelper.updateEnchantments(book,
                e -> e.set(T1Operations.enchantment(player, "minecraft:sharpness").orElseThrow(), 1));
        ctx.assertTrue(T1Operations.apply(player, sword, book, () -> 0), "the book option applied");
        check(ctx, player, "eqp.first_book_option", 1);
        ctx.succeed();
    }

    // ---------------------------------------------------------------- mining (min.debris_16, adamantium_10,
    // adamantium_debris, diamond_ore_64, ore_types_5) and the knowledge it grants (grw.knowledge_10/20/complete)

    @GameTest(maxTicks = 40)
    public void miningNaturalOresAdvancesTheMiningAndKnowledgeQuests(GameTestHelper ctx) {
        ServerLevel level = ctx.getLevel();
        level.getChunkSource().addTicketWithRadius(TicketType.FORCED, ORE_CHUNK, 0);
        level.getChunk(ORE_CHUNK.x(), ORE_CHUNK.z());
        int x = ORE_CHUNK.getMinBlockX() + 4, z = ORE_CHUNK.getMinBlockZ() + 4;
        List<Block> natural = List.of(Blocks.ANCIENT_DEBRIS, block("moreminecrafts:adamantium_debris"),
                Blocks.DIAMOND_ORE, Blocks.DEEPSLATE_DIAMOND_ORE);
        List<Block> placed = List.of(Blocks.IRON_ORE, Blocks.COAL_ORE, Blocks.GOLD_ORE);
        List<BlockPos> naturalPositions = new java.util.ArrayList<>();
        for (int i = 0; i < natural.size(); i++) {
            BlockPos pos = new BlockPos(x + i * 2, 20, z);
            level.setBlock(pos, natural.get(i).defaultBlockState(), 3);
            naturalPositions.add(pos);
        }
        // Mark the four positions the way the ore-feature hook does while world generation writes them.
        K5NaturalTreeProvenance.enterNaturalBiomeDecoration(level.registryAccess());
        try {
            for (BlockPos pos : naturalPositions) QuestOreProvenance.recordGenerated(level, pos, level.getBlockState(pos));
        } finally {
            K5NaturalTreeProvenance.exitNaturalBiomeDecoration();
        }
        for (BlockPos pos : naturalPositions)
            ctx.assertTrue(QuestOreProvenance.verdict(level, pos) == QuestOreProvenance.Verdict.NATURAL,
                    "generated ore is natural at " + pos);

        ServerPlayer miner = survival(ctx);
        miner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_PICKAXE));
        for (BlockPos pos : naturalPositions)
            ctx.assertTrue(miner.gameMode.destroyBlock(pos), "mined " + level.getBlockState(pos) + " at " + pos);
        for (int i = 0; i < placed.size(); i++) {
            BlockPos pos = new BlockPos(x + i * 2, 24, z);
            level.setBlock(pos, placed.get(i).defaultBlockState(), 3);
            ctx.assertTrue(miner.gameMode.destroyBlock(pos), "mined " + placed.get(i));
        }

        check(ctx, miner, "min.debris_16", 1);
        check(ctx, miner, "min.adamantium_debris", 1);
        check(ctx, miner, "min.adamantium_10", 1);
        check(ctx, miner, "min.diamond_ore_64", 2); // ordinary and deepslate diamond ore both count
        // Ore types: ancient debris, diamond (deepslate folds in), iron, coal, gold.
        check(ctx, miner, "min.ore_types_5", 5);
        ctx.assertTrue(KnowledgeRuntime.state(miner).hasKnowledge(1), "five ore types grant the ore knowledge");
        checkAtLeast(ctx, miner, "grw.knowledge_10", 1);
        checkAtLeast(ctx, miner, "grw.knowledge_20", 1);
        checkAtLeast(ctx, miner, "grw.knowledge_complete", 1);
        ctx.succeed();
    }

    private static Block block(String id) {
        return BuiltInRegistries.BLOCK.getValue(Identifier.parse(id));
    }

    // ---------------------------------------------------------------- exploring (exp.cave_biomes_2, rare_biomes,
    // biomes_25, biomes_40, biomes_all_overworld)

    @GameTest(maxTicks = 60)
    public void standingInNewBiomesAdvancesTheExplorationQuests(GameTestHelper ctx) {
        ServerLevel level = ctx.getLevel();
        BlockPos cave = biomeChunk(level, CAVE_CHUNK, "lush_caves");
        BlockPos rare = biomeChunk(level, RARE_CHUNK, "mushroom_fields");
        ServerPlayer explorer = survival(ctx);
        explorer.teleportTo(level, cave.getX() + 0.5D, cave.getY(), cave.getZ() + 0.5D, Set.of(), 0.0F, 0.0F, false);
        ctx.runAfterDelay(10, () -> explorer.teleportTo(level, rare.getX() + 0.5D, rare.getY(), rare.getZ() + 0.5D,
                Set.of(), 0.0F, 0.0F, false));
        ctx.runAfterDelay(20, () -> {
            check(ctx, explorer, "exp.cave_biomes_2", 1);
            check(ctx, explorer, "exp.rare_biomes", 1);
            checkAtLeast(ctx, explorer, "exp.biomes_25", 2);
            checkAtLeast(ctx, explorer, "exp.biomes_40", 2);
            checkAtLeast(ctx, explorer, "exp.biomes_all_overworld", 2);
            ctx.succeed();
        });
    }

    /** Loads a far chunk, sets its whole biome, and returns a standing point at its centre. */
    private static BlockPos biomeChunk(ServerLevel level, ChunkPos pos, String biomeId) {
        level.getChunkSource().addTicketWithRadius(TicketType.FORCED, pos, 0);
        LevelChunk chunk = level.getChunk(pos.x(), pos.z());
        var biome = level.registryAccess().lookupOrThrow(Registries.BIOME)
                .get(Identifier.fromNamespaceAndPath("minecraft", biomeId)).orElseThrow();
        chunk.fillBiomesFromNoise((qx, qy, qz) -> biome);
        BlockPos stand = new BlockPos(pos.getMinBlockX() + 8, 60, pos.getMinBlockZ() + 8);
        level.setBlock(stand.below(), Blocks.STONE.defaultBlockState(), 3);
        return stand;
    }

    // ---------------------------------------------------------------- alchemy (alc.ingredients_5, effects_8,
    // potion_types_5, types_12, splash_potion)

    @GameTest(maxTicks = 440)
    public void brewingPickingUpIngredientsAndFeelingEffectsAdvanceTheAlchemyQuests(GameTestHelper ctx) {
        ServerLevel level = ctx.getLevel();
        BlockPos standPos = ctx.absolutePos(new BlockPos(2, 2, 2));
        ctx.setBlock(new BlockPos(2, 2, 2), Blocks.BREWING_STAND);
        BrewingStandBlockEntity stand = (BrewingStandBlockEntity) level.getBlockEntity(standPos);
        ServerPlayer brewer = survival(ctx);

        for (Item ingredient : List.of(Items.NETHER_WART, Items.BLAZE_POWDER)) {
            ItemEntity drop = new ItemEntity(level, brewer.getX(), brewer.getY(), brewer.getZ(), new ItemStack(ingredient));
            drop.setNoPickUpDelay();
            level.addFreshEntity(drop);
            drop.playerTouch(brewer);
            ctx.assertTrue(brewer.getInventory().countItem(ingredient) == 1, "picked up " + ingredient);
        }
        brewer.addEffect(new MobEffectInstance(MobEffects.SPEED, 600));

        ItemStack swiftness = PotionContents.createItemStack(Items.POTION, Potions.SWIFTNESS);
        stand.setItem(0, swiftness.copy());
        stand.setItem(3, new ItemStack(Items.GUNPOWDER));
        stand.setItem(4, new ItemStack(Items.BLAZE_POWDER));

        ctx.runAfterDelay(425, () -> {
            ItemStack output = stand.getItem(0).copy();
            ctx.assertTrue(output.is(Items.SPLASH_POTION), "gunpowder turned the potion into a splash potion: " + output);
            ItemStack taken = stand.removeItem(0, 1);
            new Slot(stand, 0, 0, 0).onTake(brewer, taken.copy());

            check(ctx, brewer, "alc.splash_potion", 1);
            check(ctx, brewer, "alc.potion_types_5", 1);
            check(ctx, brewer, "alc.types_12", 1);
            check(ctx, brewer, "alc.ingredients_5", 2);
            checkAtLeast(ctx, brewer, "alc.effects_8", 1);
            ctx.succeed();
        });
    }

    // ---------------------------------------------------------------- research purchases (grw.first_root,
    // first_research, first_t2, t3_5, research_50, spent_50k, discipline_complete)

    @GameTest(maxTicks = 40)
    public void buyingResearchAdvancesTheResearchQuests(GameTestHelper ctx) {
        ServerPlayer player = survival(ctx);
        buy(player, "resources_root", 1);
        check(ctx, player, "grw.first_root", 1);
        check(ctx, player, "grw.first_research", 0);

        buy(player, "throwable_pickaxe", 1);
        check(ctx, player, "grw.first_research", 1);

        // Finish every node of one discipline, each to its last level.
        for (ResearchDefinition definition : ResearchCatalog.allCatalogEntries())
            if (definition.discipline().equals("resources")) buy(player, definition.id(), definition.maximumLevel());
        check(ctx, player, "grw.discipline_complete", 1);

        ResearchDefinition t2 = ResearchCatalog.allCatalogEntries().stream()
                .filter(d -> d.tier().equals("T2")).findFirst().orElseThrow();
        buy(player, t2.id(), 1);
        check(ctx, player, "grw.first_t2", 1);

        ResearchProgressState state = KnowledgeRuntime.state(player);
        int owned = 0, t3 = 0;
        long spent = 0;
        for (ResearchDefinition definition : ResearchCatalog.allCatalogEntries()) {
            int level = Math.min(state.researchLevel(definition.id()), definition.maximumLevel());
            if (level <= 0) continue;
            owned++;
            if (definition.tier().equals("T3")) t3++;
            for (int l = 1; l <= level; l++) spent += definition.cost(l).rawXp();
        }
        ctx.assertTrue(t3 >= 1 && owned >= 5, "the purchases own T3 research and several nodes");
        check(ctx, player, "grw.t3_5", Math.min(5, t3));
        check(ctx, player, "grw.research_50", Math.min(50, owned));
        check(ctx, player, "grw.spent_50k", (int) Math.min(50_000L, spent));
        ctx.succeed();
    }

    // A research cost written as an item tag (#minecraft:logs) is paid with any mix of items in that tag.
    @GameTest(maxTicks = 20)
    public void aTagCostIsPaidWithAnyItemsInTheTag(GameTestHelper ctx) {
        ServerPlayer player = survival(ctx);
        String id = "v3.research.02";
        ResearchDefinition definition = ResearchCatalog.byId(id);
        ResearchDefinition.MaterialCost logs = definition.cost(1).materials().stream()
                .filter(material -> material.itemId().equals("#minecraft:logs")).findFirst().orElseThrow();
        for (String prerequisite : definition.researchPrerequisites()) buy(player, prerequisite, 1);
        for (int knowledge : definition.knowledgePrerequisites())
            if (!KnowledgeRuntime.state(player).hasKnowledge(knowledge)) KnowledgeRuntime.grantKnowledge(player, knowledge);
        player.getInventory().clearContent();
        for (ResearchDefinition.MaterialCost material : definition.cost(1).materials())
            if (material != logs) give(player, material.itemId(), material.count());
        int half = logs.count() / 2;
        for (int left = half; left > 0; left -= 64)
            player.getInventory().add(new ItemStack(Items.OAK_LOG, Math.min(64, left)));
        for (int left = logs.count() - half; left > 0; left -= 64)
            player.getInventory().add(new ItemStack(Items.SPRUCE_LOG, Math.min(64, left)));
        player.getInventory().add(new ItemStack(Items.STONE, 5));
        RawXp.setTotal(player, definition.cost(1).rawXp());
        ResearchPurchaseService.Result result = ResearchPurchaseService.purchase(player, id, 1);
        ctx.assertTrue(result == ResearchPurchaseService.Result.PURCHASED, "a mixed-log payment buys the research, got " + result);
        ctx.assertTrue(KnowledgeRuntime.state(player).researchLevel(id) == 1, "the research is owned");
        int logsLeft = 0;
        int stoneLeft = 0;
        for (int slot = 0; slot < 36; slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.is(net.minecraft.tags.ItemTags.LOGS)) logsLeft += stack.getCount();
            if (stack.is(Items.STONE)) stoneLeft += stack.getCount();
        }
        ctx.assertTrue(logsLeft == 0, "every log was paid, " + logsLeft + " left");
        ctx.assertTrue(stoneLeft == 5, "items outside the tag are untouched");
        ctx.succeed();
    }

    /** Buys {@code id} up to {@code level} through the purchase service, prerequisites first, paying its real price. */
    private static void buy(ServerPlayer player, String id, int level) {
        ResearchDefinition definition = ResearchCatalog.byId(id);
        if (definition == null) throw new IllegalArgumentException("Unknown research " + id);
        for (String prerequisite : definition.researchPrerequisites())
            if (KnowledgeRuntime.state(player).researchLevel(prerequisite) == 0) buy(player, prerequisite, 1);
        for (int knowledge : definition.knowledgePrerequisites())
            if (!KnowledgeRuntime.state(player).hasKnowledge(knowledge)) KnowledgeRuntime.grantKnowledge(player, knowledge);
        for (int next = KnowledgeRuntime.state(player).researchLevel(id) + 1; next <= level; next++) {
            ResearchDefinition.LevelCost cost = definition.cost(next);
            player.getInventory().clearContent();
            for (ResearchDefinition.MaterialCost material : cost.materials()) give(player, material.itemId(), material.count());
            RawXp.setTotal(player, cost.rawXp());
            ResearchPurchaseService.Result result = ResearchPurchaseService.purchase(player, id, next);
            if (result != ResearchPurchaseService.Result.PURCHASED)
                throw new IllegalStateException("Buying " + id + " level " + next + " returned " + result);
        }
        player.getInventory().clearContent();
    }

    private static void give(ServerPlayer player, String itemId, int count) {
        Item item = ResearchMaterials.icon(itemId).getItem();
        if (item == Items.AIR) throw new IllegalStateException("No item for research material " + itemId);
        int stackSize = new ItemStack(item).getMaxStackSize();
        for (int left = count; left > 0; left -= stackSize) {
            if (!player.getInventory().add(new ItemStack(item, Math.min(stackSize, left))))
                throw new IllegalStateException("No room for " + count + " " + itemId);
        }
    }

    @Override
    public void invokeTestMethod(GameTestHelper ctx, Method method) throws ReflectiveOperationException {
        method.invoke(this, ctx);
    }
}
