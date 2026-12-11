package dev.itzgamesgd.moreminecrafts.progression;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * Per-quest automated gate for the chapter 1 and 2 quests of the 2026-11-29 redesign (OWNER_DECISIONS sections Q, Z8).
 * Each case drives one quest through its real tracker: below target it must stay incomplete, at target it must
 * complete, and a second reconciliation must change nothing. A quest may be registered in the catalog only if it
 * has a case here (checked by {@code registeredChapterOneTwoQuestsAllHaveACase}).
 */
public final class QuestChapterOneTwoTrackerGameTests {
    private record Case(String id, Consumer<ServerPlayer> below, Consumer<ServerPlayer> atTarget) {}

    private static void mined(ServerPlayer p, Block block, int n) { p.awardStat(Stats.BLOCK_MINED.get(block), n); }
    private static void crafted(ServerPlayer p, Item item, int n) { p.awardStat(Stats.ITEM_CRAFTED.get(item), n); }
    private static void pickedUp(ServerPlayer p, Item item, int n) { p.awardStat(Stats.ITEM_PICKED_UP.get(item), n); }
    private static void killed(ServerPlayer p, EntityType<?> type, int n) { p.awardStat(Stats.ENTITY_KILLED.get(type), n); }
    private static void nothing(ServerPlayer p) {}

    private static void grant(ServerPlayer player, String id) {
        var holder = player.level().getServer().getAdvancements().get(Identifier.parse(id));
        if (holder == null) throw new IllegalStateException("unknown advancement " + id);
        var progress = player.getAdvancements().getOrStartProgress(holder);
        for (String criterion : List.copyOf((java.util.Collection<String>) progress.getRemainingCriteria()))
            player.getAdvancements().award(holder, criterion);
    }

    private static void wear(ServerPlayer p, boolean full, Item helmet, Item chest, Item legs, Item boots) {
        p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(helmet));
        if (!full) return;
        p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(chest));
        p.setItemSlot(EquipmentSlot.LEGS, new ItemStack(legs));
        p.setItemSlot(EquipmentSlot.FEET, new ItemStack(boots));
    }

    private static void counter(ServerPlayer p, String key, int n) {
        KnowledgeRuntime.updateState(p, KnowledgeRuntime.state(p).with("quest.counter." + key, n));
    }
    private static void observeEach(ServerPlayer p, String condition, int n) {
        ResearchProgressState s = KnowledgeRuntime.state(p);
        for (int i = 0; i < n; i++) s = s.with(KnowledgeConditionSemantics.distinctObservationKey(condition, "test_" + i), 1);
        KnowledgeRuntime.updateState(p, s);
    }
    private static void observeEntries(ServerPlayer p, String condition, List<String> entries, int n) {
        ResearchProgressState s = KnowledgeRuntime.state(p);
        for (int i = 0; i < n; i++) s = s.with(KnowledgeConditionSemantics.distinctObservationKey(condition, entries.get(i)), 1);
        KnowledgeRuntime.updateState(p, s);
    }
    private static void knowledge(ServerPlayer p, int n) {
        ResearchProgressState s = KnowledgeRuntime.state(p);
        var entries = KnowledgeCatalog.entries();
        for (int i = 0; i < n; i++) s = s.with("knowledge." + entries.get(i).number(), 1);
        KnowledgeRuntime.updateState(p, s);
    }
    private static void research(ServerPlayer p, java.util.List<ResearchDefinition> nodes, int n) {
        ResearchProgressState s = KnowledgeRuntime.state(p);
        for (int i = 0; i < n; i++) s = s.with("research." + nodes.get(i).id(), 1);
        KnowledgeRuntime.updateState(p, s);
    }
    private static void distinct(ServerPlayer p, String set, java.util.List<String> entries, int n) {
        ResearchProgressState s = KnowledgeRuntime.state(p);
        for (int i = 0; i < n; i++) s = QuestRules.observeDistinct(s, set, entries.get(i));
        KnowledgeRuntime.updateState(p, s);
    }
    private static void distinctTest(ServerPlayer p, String set, int n) {
        ResearchProgressState s = KnowledgeRuntime.state(p);
        for (int i = 0; i < n; i++) s = QuestRules.observeDistinct(s, set, "test_" + i);
        KnowledgeRuntime.updateState(p, s);
    }
    private static Item itemById(String id) {
        return net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(Identifier.parse(id));
    }
    private static java.util.List<String> trackerEntries(String id) {
        return XpQuestCatalogData.catalog().quests().stream().filter(q -> q.id().equals(id)).findFirst().orElseThrow().tracker().entries();
    }

    static List<Case> cases() {
        List<Case> cases = new ArrayList<>();
        cases.add(new Case("xpq.min.first_logs", p -> mined(p, Blocks.OAK_LOG, 9), p -> mined(p, Blocks.BIRCH_LOG, 1)));
        cases.add(new Case("xpq.cft.first_pickaxe", p -> crafted(p, Items.CRAFTING_TABLE, 1), p -> crafted(p, Items.WOODEN_PICKAXE, 1)));
        cases.add(new Case("xpq.cft.stone_tools", p -> crafted(p, Items.STONE_PICKAXE, 1), p -> crafted(p, Items.STONE_SWORD, 1)));
        cases.add(new Case("xpq.cft.first_smelting", p -> crafted(p, Items.IRON_INGOT, 7), p -> crafted(p, Items.IRON_INGOT, 1)));
        cases.add(new Case("xpq.cft.iron_pickaxe", QuestChapterOneTwoTrackerGameTests::nothing, p -> crafted(p, Items.IRON_PICKAXE, 1)));
        cases.add(new Case("xpq.eqp.iron_armor",
                p -> wear(p, false, Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS),
                p -> wear(p, true, Items.IRON_HELMET, Items.DIAMOND_CHESTPLATE, Items.IRON_LEGGINGS, Items.NETHERITE_BOOTS)));
        cases.add(new Case("xpq.min.first_deepslate_ore", p -> mined(p, Blocks.DEEPSLATE, 5), p -> mined(p, Blocks.DEEPSLATE_IRON_ORE, 1)));
        cases.add(new Case("xpq.min.first_diamond", p -> mined(p, Blocks.IRON_ORE, 3), p -> mined(p, Blocks.DEEPSLATE_DIAMOND_ORE, 1)));
        cases.add(new Case("xpq.frm.first_harvest", p -> { mined(p, Blocks.WHEAT, 20); mined(p, Blocks.CARROTS, 5); mined(p, Blocks.POTATOES, 5); },
                p -> mined(p, Blocks.BEETROOTS, 1)));
        cases.add(new Case("xpq.min.all_wood",
                p -> { for (Block b : List.of(Blocks.OAK_LOG, Blocks.SPRUCE_LOG, Blocks.BIRCH_LOG, Blocks.JUNGLE_LOG, Blocks.ACACIA_LOG,
                        Blocks.DARK_OAK_LOG, Blocks.MANGROVE_LOG, Blocks.CHERRY_LOG, Blocks.PALE_OAK_LOG, Blocks.CRIMSON_STEM)) mined(p, b, 3); },
                p -> mined(p, Blocks.WARPED_STEM, 1)));
        cases.add(new Case("xpq.frm.composite_foods",
                p -> { crafted(p, Items.CAKE, 1); crafted(p, Items.PUMPKIN_PIE, 1); crafted(p, Items.COOKIE, 1); crafted(p, Items.BREAD, 1); },
                p -> crafted(p, Items.RABBIT_STEW, 1)));
        cases.add(new Case("xpq.cft.sleeping_bag", QuestChapterOneTwoTrackerGameTests::nothing, p -> crafted(p, itemById("moreminecrafts:exploration_sleeping_bag"), 1)));
        cases.add(new Case("xpq.frm.tame_two", p -> distinct(p, "set.tamed", trackerEntries("xpq.frm.tame_two"), 1),
                p -> distinct(p, "set.tamed", trackerEntries("xpq.frm.tame_two"), 2)));
        cases.add(new Case("xpq.exp.cave_biomes_2", p -> observeEntries(p, "cave_biomes_visited", trackerEntries("xpq.exp.cave_biomes_2"), 1),
                p -> observeEntries(p, "cave_biomes_visited", trackerEntries("xpq.exp.cave_biomes_2"), 2)));
        cases.add(new Case("xpq.alc.potion_types_5", p -> observeEach(p, "potion_types_brewed", 4), p -> observeEach(p, "potion_types_brewed", 5)));
        cases.add(new Case("xpq.alc.splash_potion", QuestChapterOneTwoTrackerGameTests::nothing, p -> counter(p, "splash_types_3", 1)));
        cases.add(new Case("xpq.alc.enhanced_pair", QuestChapterOneTwoTrackerGameTests::nothing, p -> distinctTest(p, "set.potion_enhanced_pairs", 1)));
        cases.add(new Case("xpq.frm.trades_30", p -> p.awardStat(Stats.TRADED_WITH_VILLAGER, 29), p -> p.awardStat(Stats.TRADED_WITH_VILLAGER, 1)));
        cases.add(new Case("xpq.exp.structures_5", p -> distinctTest(p, "set.structure_types_entered", 4), p -> distinctTest(p, "set.structure_types_entered", 5)));
        cases.add(new Case("xpq.grw.first_tree_node", QuestChapterOneTwoTrackerGameTests::nothing, p -> counter(p, "t2_enchant_tree_purchases", 1)));
        cases.add(new Case("xpq.min.ore_types_5", p -> observeEach(p, "ore_types_mined", 4), p -> observeEach(p, "ore_types_mined", 5)));
        cases.add(new Case("xpq.eqp.first_book_option", QuestChapterOneTwoTrackerGameTests::nothing, p -> counter(p, "book_options_applied", 1)));
        cases.add(new Case("xpq.frm.breed_20", p -> p.awardStat(Stats.ANIMALS_BRED, 19), p -> p.awardStat(Stats.ANIMALS_BRED, 1)));
        cases.add(new Case("xpq.grw.first_root", QuestChapterOneTwoTrackerGameTests::nothing, p -> {
            var root = ResearchCatalog.allCatalogEntries().stream().filter(XpQuestResearchValue::isRoot).findFirst().orElseThrow();
            KnowledgeRuntime.updateState(p, KnowledgeRuntime.state(p).with("research." + root.id(), 1));
        }));
        cases.add(new Case("xpq.cmb.hostile_25", p -> killed(p, EntityTypes.ZOMBIE, 24), p -> killed(p, EntityTypes.SKELETON, 1)));
        cases.add(new Case("xpq.cft.stone_tools", p -> crafted(p, Items.STONE_PICKAXE, 1), p -> crafted(p, Items.STONE_SWORD, 1)));
        cases.add(new Case("xpq.dim.enter_nether", QuestChapterOneTwoTrackerGameTests::nothing, p -> grant(p, "minecraft:nether/root")));
        cases.add(new Case("xpq.dim.blaze_rods_7", p -> pickedUp(p, Items.BLAZE_ROD, 6), p -> pickedUp(p, Items.BLAZE_ROD, 1)));
        cases.add(new Case("xpq.dim.eyes_12", p -> crafted(p, Items.ENDER_EYE, 11), p -> crafted(p, Items.ENDER_EYE, 1)));
        cases.add(new Case("xpq.dim.enter_stronghold", QuestChapterOneTwoTrackerGameTests::nothing, p -> grant(p, "minecraft:story/follow_ender_eye")));
        cases.add(new Case("xpq.dim.enter_end", QuestChapterOneTwoTrackerGameTests::nothing, p -> grant(p, "minecraft:story/enter_the_end")));
        cases.add(new Case("xpq.boss.ender_dragon", QuestChapterOneTwoTrackerGameTests::nothing, p -> killed(p, EntityTypes.ENDER_DRAGON, 1)));
        cases.add(new Case("xpq.alc.first_brew", QuestChapterOneTwoTrackerGameTests::nothing, p -> grant(p, "minecraft:nether/brew_potion")));
        cases.add(new Case("xpq.min.ancient_debris", p -> mined(p, Blocks.NETHERRACK, 9), p -> mined(p, Blocks.ANCIENT_DEBRIS, 1)));
        cases.add(new Case("xpq.cft.netherite_ingot", p -> crafted(p, Items.GOLD_INGOT, 4), p -> crafted(p, Items.NETHERITE_INGOT, 1)));
        cases.add(new Case("xpq.cmb.endermen_15", p -> killed(p, EntityTypes.ENDERMAN, 14), p -> killed(p, EntityTypes.ENDERMAN, 1)));
        cases.add(new Case("xpq.cmb.blazes_20", p -> killed(p, EntityTypes.BLAZE, 19), p -> killed(p, EntityTypes.BLAZE, 1)));
        cases.add(new Case("xpq.cmb.ghast", QuestChapterOneTwoTrackerGameTests::nothing, p -> killed(p, EntityTypes.GHAST, 1)));
        cases.add(new Case("xpq.eqp.diamond_armor",
                p -> wear(p, false, Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS),
                p -> wear(p, true, Items.DIAMOND_HELMET, Items.NETHERITE_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS)));
        cases.add(new Case("xpq.min.obsidian_64", p -> mined(p, Blocks.OBSIDIAN, 63), p -> mined(p, Blocks.OBSIDIAN, 1)));
        // 2026-12-07 v2 connected quests: each drives the persisted evidence its tracker reads, one below target and one at target.
        cases.add(new Case("xpq.eqp.custom_enchant", QuestChapterOneTwoTrackerGameTests::nothing, p -> counter(p, "custom_enchant_owned", 1)));
        cases.add(new Case("xpq.eqp.enhance_5", p -> counter(p, "highest_enhancement_level", 4), p -> counter(p, "highest_enhancement_level", 5)));
        cases.add(new Case("xpq.eqp.enhance_10", p -> counter(p, "highest_enhancement_level", 9), p -> counter(p, "highest_enhancement_level", 10)));
        cases.add(new Case("xpq.min.amethyst_spyglass", p -> counter(p, "amethyst_32_done", 1), p -> counter(p, "spyglass_crafted", 1)));
        cases.add(new Case("xpq.grw.first_research", QuestChapterOneTwoTrackerGameTests::nothing, p -> research(p,
                ResearchCatalog.allCatalogEntries().stream().filter(d -> !XpQuestResearchValue.isRoot(d)).toList(), 1)));
        cases.add(new Case("xpq.grw.knowledge_10", p -> knowledge(p, 9), p -> knowledge(p, 10)));
        cases.add(new Case("xpq.grw.knowledge_20", p -> knowledge(p, 19), p -> knowledge(p, 20)));
        cases.add(new Case("xpq.grw.seven_roots", p -> research(p, ResearchCatalog.allCatalogEntries().stream()
                .filter(XpQuestResearchValue::isRoot).toList(), 6), p -> research(p, ResearchCatalog.allCatalogEntries().stream()
                .filter(XpQuestResearchValue::isRoot).toList(), 7)));
        cases.add(new Case("xpq.grw.first_t2", QuestChapterOneTwoTrackerGameTests::nothing, p -> research(p,
                ResearchCatalog.allCatalogEntries().stream().filter(d -> "T2".equals(d.tier())).toList(), 1)));
        cases.add(new Case("xpq.alc.effects_8", p -> observeEach(p, "effect_types_experienced", 7), p -> observeEach(p, "effect_types_experienced", 8)));
        cases.add(new Case("xpq.alc.ingredients_5", p -> observeEntries(p, "brewing_ingredients_acquired", trackerEntries("xpq.alc.ingredients_5"), 4),
                p -> observeEntries(p, "brewing_ingredients_acquired", trackerEntries("xpq.alc.ingredients_5"), 5)));
        cases.add(new Case("xpq.alc.shock_potion", QuestChapterOneTwoTrackerGameTests::nothing, p -> counter(p, "shock_potions_brewed", 1)));
        cases.add(new Case("xpq.cft.enchant_table_15", QuestChapterOneTwoTrackerGameTests::nothing, p -> counter(p, "enchantments_with_bookshelves", 1)));
        cases.add(new Case("xpq.dim.blaze_rods_32", p -> counter(p, "blaze_rod_drops", 31), p -> counter(p, "blaze_rod_drops", 32)));
        cases.add(new Case("xpq.exp.height_extremes", p -> KnowledgeRuntime.updateState(p,
                QuestRules.observeDistinct(KnowledgeRuntime.state(p), "set.overworld_height_extremes", "high")),
                p -> KnowledgeRuntime.updateState(p, QuestRules.observeDistinct(KnowledgeRuntime.state(p), "set.overworld_height_extremes", "low"))));
        cases.add(new Case("xpq.frm.barter_20", p -> counter(p, "piglin_barters", 19), p -> counter(p, "piglin_barters", 20)));
        cases.add(new Case("xpq.frm.mending_book", QuestChapterOneTwoTrackerGameTests::nothing, p -> counter(p, "librarian_mending_trades", 1)));
        // Fishing quests approved for registration: each drives the evidence its tracker reads, below target and at target.
        cases.add(new Case("xpq.fsh.freshwater_4", p -> observeEntries(p, "fish_species_caught", trackerEntries("xpq.fsh.freshwater_4"), 3),
                p -> observeEntries(p, "fish_species_caught", trackerEntries("xpq.fsh.freshwater_4"), 4)));
        cases.add(new Case("xpq.fsh.first_module", QuestChapterOneTwoTrackerGameTests::nothing, p -> counter(p, "fishing_module_t2", 1)));
        cases.add(new Case("xpq.fsh.grade_four", QuestChapterOneTwoTrackerGameTests::nothing, p -> counter(p, "fish_grade_4_plus", 1)));
        cases.add(new Case("xpq.fsh.sale_64", p -> counter(p, "fish_sold", 63), p -> counter(p, "fish_sold", 64)));
        // de-duplicate repeated ids (keep the first)
        List<Case> unique = new ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (Case c : cases) if (seen.add(c.id())) unique.add(c);
        return unique;
    }

    @GameTest
    public void everyChapterOneTwoQuestReachesItsTargetThroughItsOwnTracker(GameTestHelper ctx) {
        for (Case c : cases()) {
            var spec = XpQuestCatalogData.catalog().quests().stream().filter(q -> q.id().equals(c.id())).findFirst().orElse(null);
            ctx.assertTrue(spec != null && spec.chapter().matches("ch[12]") && "NOW".equals(spec.status()), c.id() + " is a NOW chapter 1/2 quest");
            XpQuestTracking.register(spec);
            ServerPlayer player = ctx.makeMockServerPlayerInLevel();
            XpQuestTracking.reconcile(player);
            ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(c.id()), c.id() + " starts incomplete");
            c.below().accept(player);
            XpQuestTracking.reconcile(player);
            ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(c.id()), c.id() + " stays incomplete below target");
            c.atTarget().accept(player);
            XpQuestTracking.reconcile(player);
            ctx.assertTrue(KnowledgeRuntime.state(player).questComplete(c.id()), c.id() + " completes at target");
            ResearchProgressState settled = KnowledgeRuntime.state(player);
            XpQuestTracking.reconcile(player);
            ctx.assertTrue(KnowledgeRuntime.state(player) == settled, c.id() + " reconciles idempotently");
        }
        ctx.succeed();
    }

    @GameTest
    public void registeredChapterOneTwoQuestsAllHaveACase(GameTestHelper ctx) {
        java.util.Set<String> covered = new java.util.HashSet<>();
        for (Case c : cases()) covered.add(c.id());
        for (var q : XpQuestCatalogData.catalog().quests())
            if (q.registered() && q.chapter().matches("ch[12]") && !PRE_EXISTING_GATES.contains(q.id()))
                ctx.assertTrue(covered.contains(q.id()), q.id() + " is registered without a case in this test or an earlier gate");
        ctx.succeed();
    }

    /** Chapter 1/2 quests registered before the redesign, each with an earlier gate in the Q1 GameTests. */
    private static final java.util.Set<String> PRE_EXISTING_GATES = java.util.Set.of("xpq.fsh.first_sale",
            "xpq.fsh.first_catch", "xpq.exp.mineshaft_loot", "xpq.exp.dungeon_loot", "xpq.exp.first_structure_loot", "xpq.min.first_custom_ore",
            "xpq.cmb.bestiary_5", "xpq.cmb.hostile_100", "xpq.bld.place_1000", "xpq.bld.variety_50", "xpq.dim.fortress_loot",
            "xpq.dim.end_city_chest_1", "xpq.dim.end_city_chests_4", "xpq.dim.bastion_chest",
            "xpq.cmb.brutes_3", "xpq.min.debris_16", "xpq.min.diamond_ore_64");
}
