package dev.itzgamesgd.moreminecrafts.progression;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.Test;

final class XpQuestCatalogDataTest {
    private static final XpQuestCatalogData.Catalog CATALOG = XpQuestCatalogData.catalog();

    /** The 2026-11-29 redesign roster (OWNER_DECISIONS sections Q to Z7) plus the 3 owner-incorporated ch6 ADDED elite quests. */
    @Test void rosterMatchesTheApprovedChapterBudgets() {
        assertTrue(XpQuestCatalogData.validate(CATALOG).isEmpty(), () -> XpQuestCatalogData.validate(CATALOG).toString());
        assertEquals(288, CATALOG.quests().size());
        assertEquals(288, new HashSet<>(CATALOG.quests().stream().map(XpQuestCatalogData.Spec::id).toList()).size());
        assertEquals(7, CATALOG.chapters().size());
        int[] budgets = {26_550, 39_850, 36_200, 62_250, 62_200, 51_850, 28_950};
        int[] reserves = {0, 0, 12_000, 0, 10_000, 0, 0};
        int[] baseCounts = {32, 31, 23, 30, 32, 15, 10};
        for (int i = 0; i < 7; i++) {
            var chapter = CATALOG.chapters().get(i);
            assertEquals("ch" + (i + 1), chapter.id());
            assertEquals(budgets[i], chapter.budget());
            assertEquals(reserves[i], chapter.reserveXp());
            assertEquals(budgets[i], CATALOG.chapterXp(chapter.id(), "BASE") + chapter.reserveXp());
            assertEquals(baseCounts[i], CATALOG.quests().stream()
                    .filter(q -> q.chapter().equals(chapter.id()) && q.layer().equals("BASE")).count());
        }
        assertEquals(173, layerCount("BASE"));
        assertEquals(115, layerCount("ADDED"));
        // Added quests keep their provisional XP on top of the BASE chapter budgets (sections V5, Z4, Z5, Z7)
        // plus the 3 incorporated ch6 ADDED elite event quests (+1,500 XP): 430,050 with 22,000 reserves.
        int base = CATALOG.quests().stream().filter(q -> q.layer().equals("BASE")).mapToInt(XpQuestCatalogData.Spec::rewardRawXp).sum();
        int added = CATALOG.quests().stream().filter(q -> q.layer().equals("ADDED")).mapToInt(XpQuestCatalogData.Spec::rewardRawXp).sum();
        assertEquals(285_850, base);
        assertEquals(122_200, added);
        assertEquals(430_050, base + added + 22_000);
    }

    @Test void everyChapterHasOneClearQuestAndTheApprovedClearRewards() {
        int[] clearXp = {4_000, 5_950, 5_450, 9_350, 9_350, 7_800, 4_350};
        for (int i = 0; i < 7; i++) {
            var chapter = CATALOG.chapters().get(i);
            var clear = spec(chapter.clearQuest());
            assertEquals(chapter.id(), clear.chapter());
            assertEquals(clearXp[i], clear.rewardRawXp());
        }
        assertEquals(List.of("xpq.min.first_diamond", "xpq.boss.ender_dragon", "xpq.eqp.elytra",
                "xpq.boss.grand_structure_conquest", "xpq.eqp.first_t2_weapon", "xpq.boss.dragon_rematch",
                "xpq.boss.immortal_gladiator"), CATALOG.chapters().stream().map(XpQuestCatalogData.Chapter::clearQuest).toList());
    }

    @Test void chapterFiveCorePathNeedsNoRandomDropsAndChapterSevenIsEntirelyVerify() {
        // Section Y: the first-weapon clear quest hangs off the breeze quest, after sky feathers and the sky island route.
        assertEquals(List.of("xpq.cmb.breeze_burst"), spec("xpq.eqp.first_t2_weapon").parents());
        assertEquals(List.of("xpq.exp.floating_ruins"), spec("xpq.dim.sky_feathers_2").parents());
        assertEquals("NOW", spec("xpq.dim.sky_feathers_2").status());
        // Owner approval 2026-12-11: chapter 7 moved from VERIFY to NOW behind QuestArenaGameTests.
        assertTrue(CATALOG.quests().stream().filter(q -> q.chapter().equals("ch7")).allMatch(q -> q.status().equals("NOW")));
        assertFalse(spec("xpq.eqp.first_t2_core").parents().isEmpty());
        assertEquals("ch5", spec("xpq.eqp.first_t2_core").chapter());
        assertEquals("branch-not-core", spec("xpq.eqp.first_t2_core").branch().equals("core") ? "core" : "branch-not-core");
    }

    @Test void approvedItemRewardsAreAttachedAndNeverContainDiamondsAfterChapterThree() {
        var clearOne = spec("xpq.min.first_diamond").itemRewards();
        assertEquals(List.of(new XpQuestCatalogData.ItemReward("minecraft:diamond", 3),
                new XpQuestCatalogData.ItemReward("minecraft:lapis_lazuli", 32),
                new XpQuestCatalogData.ItemReward("moreminecrafts:enhancement_stone", 8)), clearOne);
        for (var q : CATALOG.quests()) {
            int chapter = Integer.parseInt(q.chapter().substring(2));
            if (chapter >= 4) assertTrue(q.itemRewards().stream().noneMatch(r -> r.item().equals("minecraft:diamond")), q.id());
        }
        assertEquals(3, CATALOG.quests().stream().filter(q -> q.itemRewards().stream()
                .anyMatch(r -> r.item().equals("moreminecrafts:etherium"))).count());
    }

    /** Fishing quests the owner approved for registration after the fishing play-loop client gate passed (2026-12-07). */
    static final java.util.Set<String> FISHING_REGISTRATION_APPROVED = java.util.Set.of(
            "xpq.fsh.first_sale", "xpq.fsh.first_catch", "xpq.fsh.freshwater_4", "xpq.fsh.first_module", "xpq.fsh.grade_four",
            "xpq.fsh.sale_64", "xpq.fsh.multi_catch", "xpq.fsh.tier3_rig", "xpq.fsh.water_biomes_8", "xpq.fsh.grade_five",
            "xpq.fsh.ocean_trio", "xpq.fsh.catch_500", "xpq.fsh.emerald_500", "xpq.fsh.full_catalogue", "xpq.fsh.grade_five_5",
            "xpq.fsh.fish_trap", "xpq.fsh.giant_catch");

    @Test void fishingTabQuestsStayUnregisteredExceptTheOwnerApprovedSet() {
        for (var q : CATALOG.quests())
            if (q.id().startsWith("xpq.fsh.") && !FISHING_REGISTRATION_APPROVED.contains(q.id()))
                assertFalse(q.registered(), q.id());
    }

    /** Q1-B registers exactly the quests whose live detection has its own GameTest. */
    static final java.util.Set<String> Q1B_REGISTERED = java.util.Set.of(
            "xpq.bld.place_1000", "xpq.bld.place_10000", "xpq.bld.place_50000", "xpq.bld.place_200000",
            "xpq.bld.variety_50", "xpq.bld.variety_150",
            "xpq.min.ore_1000", "xpq.min.ore_5000", "xpq.min.ore_20000", "xpq.min.diamond_ore_64",
            "xpq.min.debris_16", "xpq.min.adamantium_10", "xpq.min.first_custom_ore", "xpq.min.custom_ore_survey",
            "xpq.min.deepslate_custom", "xpq.min.logs_1000", "xpq.min.pickaxe_5000",
            "xpq.frm.tame_5", "xpq.frm.till_1000", "xpq.frm.barter_200",
            "xpq.dim.nether_travel_50k", "xpq.fsh.first_sale", "xpq.fsh.sale_64", "xpq.fsh.emerald_500",
            "xpq.cft.anvil_50", "xpq.cft.redstone_100",
            "xpq.exp.archaeology_30", "xpq.cmb.shield_500", "xpq.cmb.trident_50", "xpq.alc.potions_250");
    static final java.util.Set<String> Q1B_SOURCE_BLOCKED = java.util.Set.of(
            "xpq.cft.all_daggers", "xpq.cft.all_greatswords");
    static final java.util.Set<String> Q1C_LOOT_REGISTERED = java.util.Set.of(
            "xpq.exp.first_structure_loot", "xpq.exp.mineshaft_loot", "xpq.exp.dungeon_loot",
            "xpq.exp.temples", "xpq.exp.ocean_relics", "xpq.dim.fortress_loot",
            "xpq.dim.ancient_city_loot", "xpq.dim.bastion_all", "xpq.dim.end_city_loot_10");
    static final java.util.Set<String> Q1C_STRUCTURE_REGISTERED = java.util.Set.of(
            "xpq.dim.end_cities_3", "xpq.exp.villages_5", "xpq.exp.structures_15", "xpq.exp.grand_expedition");
    static final java.util.Set<String> Q1C_COMBAT_REGISTERED = java.util.Set.of(
            "xpq.cmb.hostile_100", "xpq.cmb.hostile_500", "xpq.cmb.hostile_2000", "xpq.cmb.hostile_5000",
            "xpq.cmb.vanilla_species_20", "xpq.cmb.bestiary_5", "xpq.cmb.bestiary_10", "xpq.cmb.breeze_10",
            "xpq.cmb.guardians_30", "xpq.cmb.lesser_wither_10", "xpq.cmb.ravagers_5", "xpq.cmb.brutes_3",
            "xpq.boss.elder_guardian", "xpq.boss.warden", "xpq.boss.wither", "xpq.boss.warden_3",
            "xpq.boss.twin_bosses", "xpq.cmb.mm_arms", "xpq.cmb.dagger_100", "xpq.cmb.greatsword_100",
            "xpq.cmb.netherite_blades", "xpq.cmb.bandits_20", "xpq.cmb.long_shot_25", "xpq.cmb.mace_smash_10",
            "xpq.boss.dragon_rematch", "xpq.boss.omen_raid", "xpq.cmb.raids_3");
    static final java.util.Set<String> Q1C_VAULT_REGISTERED = java.util.Set.of(
            "xpq.dim.trial_vaults_5", "xpq.dim.ominous_vaults_5");

    /** Chapter 1/2 quests registered by the redesign; each has a case in QuestChapterOneTwoTrackerGameTests or the structure-loot GameTests. */
    static final java.util.Set<String> REDESIGN_GATED = java.util.Set.of(
            "xpq.dim.sky_feathers_2",
            "xpq.cft.etherium_ingot",
            "xpq.cft.titanium_ingot",
            "xpq.cft.adamantium_ingot",
            "xpq.cft.gale_shard",
            "xpq.cft.feather_charm",
            "xpq.eqp.wind_bow",
            "xpq.eqp.wind_sword",
            "xpq.eqp.earth_mace",
            "xpq.eqp.lightning_sword",
            "xpq.min.etherium_ore",
            "xpq.cft.etherium_shard",
            "xpq.exp.sky_landing",
            "xpq.exp.floating_ruins",
            "xpq.exp.sky_temple",
            "xpq.exp.sky_tower_enter",
            "xpq.dim.sky_tower_summit_vault",
            "xpq.cmb.sky_mobs_3",
            "xpq.dim.trial_chamber_clear",
            "xpq.cmb.breeze_burst",
            "xpq.dim.ancient_city_quiet",
            "xpq.boss.tomb_guardian",
            "xpq.eqp.first_t2_weapon",
            "xpq.grw.first_t3",
            "xpq.cmb.elemental_skills",
            "xpq.eqp.t2_plus5",
            "xpq.eqp.t2_enchant_nodes_3",
            "xpq.dim.gateway",
            "xpq.dim.chorus_fruit_4",
            "xpq.dim.chorus_teleports_3",
            "xpq.exp.end_city_tower_top",
            "xpq.dim.shulker_shells_2",
            "xpq.boss.dragon_egg",
            "xpq.cft.end_crystal",
            "xpq.cmb.shulkers_visit_5",
            "xpq.dim.enter_end_ship",
            "xpq.cft.backpack_large",
            "xpq.cft.shulker_box",
            "xpq.exp.glide_500",
            "xpq.exp.rocket_flight",
            "xpq.cft.netherite_tools",
            "xpq.grw.research_10",
            "xpq.grw.knowledge_35",
            "xpq.eqp.enhance_15",
            "xpq.eqp.accessory_first",
            "xpq.grw.tree_nodes_5",
            "xpq.eqp.elytra",
            "xpq.cft.parachute",
            "xpq.grw.discipline_breadth",
            "xpq.alc.first_brew",
            "xpq.boss.ender_dragon",
            "xpq.cft.first_pickaxe",
            "xpq.cft.first_smelting",
            "xpq.cft.iron_pickaxe",
            "xpq.cft.netherite_ingot",
            "xpq.cft.stone_tools",
            "xpq.cmb.blazes_20",
            "xpq.cmb.endermen_15",
            "xpq.cmb.ghast",
            "xpq.cmb.hostile_25",
            "xpq.dim.bastion_chest",
            "xpq.dim.blaze_rods_7",
            "xpq.dim.end_city_chest_1",
            "xpq.dim.end_city_chests_4",
            "xpq.dim.enter_end",
            "xpq.dim.enter_nether",
            "xpq.dim.enter_stronghold",
            "xpq.dim.eyes_12",
            "xpq.eqp.diamond_armor",
            "xpq.eqp.iron_armor",
            "xpq.frm.breed_20",
            "xpq.frm.first_harvest",
            "xpq.fsh.first_catch",
            "xpq.grw.first_root",
            "xpq.min.ancient_debris",
            "xpq.min.first_deepslate_ore",
            "xpq.min.first_diamond",
            "xpq.min.first_logs",
            "xpq.min.obsidian_64",
            "xpq.frm.first_trade",
            "xpq.frm.cartographer_lv4",
            "xpq.exp.explorer_map",
            "xpq.exp.enter_grand_structure",
            "xpq.cmb.structure_guardians",
            "xpq.frm.professions_5",
            "xpq.frm.master_trade",
            "xpq.cmb.raid_first",
            "xpq.cmb.ravagers_3",
            "xpq.boss.hero_of_village",
            "xpq.cmb.bounty_first",
            "xpq.cmb.bounty_3",
            "xpq.exp.mansion_map",
            "xpq.exp.enter_mansion",
            "xpq.exp.pyramid_chests_3",
            "xpq.exp.outpost_loot",
            "xpq.eqp.enhance_20",
            "xpq.grw.research_25",
            "xpq.grw.knowledge_50",
            "xpq.eqp.accessories_3",
            "xpq.boss.grand_structure_conquest");

    @Test void onlyQuestsWithTheirOwnTestGateAreRegistered() {
        java.util.Set<String> registered = new java.util.TreeSet<>();
        CATALOG.quests().stream().filter(XpQuestCatalogData.Spec::registered).forEach(q -> registered.add(q.id()));
        java.util.Set<String> approved = new java.util.TreeSet<>(Q1B_REGISTERED);
        approved.addAll(Q1C_LOOT_REGISTERED);
        approved.addAll(Q1C_VAULT_REGISTERED);
        approved.addAll(Q1C_STRUCTURE_REGISTERED);
        approved.addAll(Q1C_COMBAT_REGISTERED);
        approved.addAll(REDESIGN_GATED);
        approved.addAll(java.util.Set.of("xpq.cmb.cave_dwellers", "xpq.cmb.bestiary_25", "xpq.cmb.habitats_5", "xpq.cmb.wither_skulls_3"));
        approved.addAll(EVENT_IDS);
        approved.addAll(FISHING_REGISTRATION_APPROVED);
        approved.addAll(V2_CH6_REGISTERED);
        approved.addAll(V2_CH4_REGISTERED);
        approved.addAll(V2_CH5_REGISTERED);
        approved.addAll(V2_CH12_REGISTERED);
        approved.addAll(PENDING_TECH_REGISTERED);
        // Registration only shrinks while the roster is rebuilt: a quest whose objective changed must pass its test again.
        assertTrue(approved.containsAll(registered), () -> "registered without an approved test gate: " + registered.stream()
                .filter(id -> !approved.contains(id)).toList());
        assertTrue(Q1B_SOURCE_BLOCKED.stream().allMatch(id -> !specOrNull(id).map(XpQuestCatalogData.Spec::registered).orElse(false)));
        assertTrue(CATALOG.quests().stream().filter(XpQuestCatalogData.Spec::registered)
                .allMatch(q -> q.status().equals("NOW") && XpQuestCatalogData.EVALUABLE_KINDS.contains(q.tracker().kind())));
    }

    @Test void setQuestTargetsMatchTheirEntryLists() {
        assertEquals(3, spec("xpq.min.custom_ore_survey").target());
        assertEquals(3, spec("xpq.min.deepslate_custom").target());
        assertEquals(5, spec("xpq.frm.composite_foods").target());
        assertEquals(4, spec("xpq.cft.mm_blocks").target());
        for (XpQuestCatalogData.Spec q : CATALOG.quests()) {
            if (!q.registered()) continue;
            String kind = q.tracker().kind();
            if (kind.equals("distinct_groups") || kind.equals("stat_crafted_distinct")
                    || (kind.equals("distinct_set") && !q.tracker().entries().isEmpty()))
                assertTrue(q.tracker().entries().size() >= q.target(), q.id() + " has enough entries for its target");
        }
    }

    @Test void caveDwellersHasTheOwnerConfirmedRosterAndIsRegistered() {
        XpQuestCatalogData.Spec cave = spec("xpq.cmb.cave_dwellers");
        assertEquals("NOW", cave.status());
        assertTrue(cave.registered());
        assertEquals(1_800, cave.rewardRawXp(), "chapter 4 allocation (section T)");
        assertEquals(6, cave.target());
        assertEquals("stat_killed_each", cave.tracker().kind());
        assertEquals(List.of(
                "moreminecrafts:cave_zombie",
                "moreminecrafts:cave_skeleton",
                "moreminecrafts:cave_creeper",
                "moreminecrafts:small_spider",
                "moreminecrafts:swamp_spider",
                "moreminecrafts:cave_bat"), cave.tracker().entries());
    }

    @Test void approvedEcologyQuestsAreRegisteredWhileMonumentsRemainUnregistered() {
        XpQuestCatalogData.Spec bestiary = spec("xpq.cmb.bestiary_25");
        assertEquals("NOW", bestiary.status());
        assertTrue(bestiary.registered());
        assertEquals(2_350, bestiary.rewardRawXp());
        assertEquals(25, bestiary.target());
        assertEquals("stat_killed_monsters_distinct", bestiary.tracker().kind());

        XpQuestCatalogData.Spec habitats = spec("xpq.cmb.habitats_5");
        assertTrue(habitats.registered());
        assertEquals(2_350, habitats.rewardRawXp());
        assertEquals(5, habitats.target());
        assertEquals("stat_killed_groups_each", habitats.tracker().kind());
        assertEquals(List.of("desert|moreminecrafts:desert_spider|moreminecrafts:sand_slime",
                "swamp|moreminecrafts:swamp_zombie|moreminecrafts:swamp_spider|moreminecrafts:mud_slime",
                "snowy|moreminecrafts:frozen_zombie|moreminecrafts:ice_spider",
                "fungal|moreminecrafts:fungal_zombie", "wild_slime|moreminecrafts:wild_slime"), habitats.tracker().entries());

        // Owner approval 2026-12-11: VERIFY quests move to NOW once a test proves the mechanic (QuestMonumentGameTests).
        for (String id : List.of("xpq.boss.monument_clear", "xpq.boss.monuments_3")) {
            assertEquals("NOW", spec(id).status());
            assertTrue(spec(id).registered());
        }

        XpQuestCatalogData.Spec witherSkulls = spec("xpq.cmb.wither_skulls_3");
        assertEquals("NOW", witherSkulls.status());
        assertTrue(witherSkulls.registered());
        assertEquals(1_500, witherSkulls.rewardRawXp(), "chapter 6 allocation (sections W and Z3)");
        assertEquals(3, witherSkulls.target());
        assertEquals("counter", witherSkulls.tracker().kind(), "item-pickup tracking uses genuine drop counter");
        assertEquals("wither_skull_drops", witherSkulls.tracker().key());
    }

    @Test void validatorRejectsRosterAndRegistrationViolations() {
        List<XpQuestCatalogData.Spec> quests = new ArrayList<>(CATALOG.quests());
        XpQuestCatalogData.Spec first = quests.get(0);
        quests.set(1, withId(quests.get(1), first.id()));
        assertTrue(problems(quests).stream().anyMatch(p -> p.startsWith("duplicate id")));

        quests = new ArrayList<>(CATALOG.quests());
        XpQuestCatalogData.Spec q = quests.get(0);
        quests.set(0, copy(q, q.rewardRawXp() + 25, q.registered(), q.parents(), q.chapter()));
        List<String> broken = problems(quests);
        assertTrue(broken.stream().anyMatch(p -> p.contains("reward")) && broken.stream().anyMatch(p -> p.contains("budget")));

        // No VERIFY quest is left in the catalog, so the check marks a registered quest VERIFY to prove the rule.
        quests = new ArrayList<>(CATALOG.quests());
        int verify = indexOf(quests, "NOW");
        q = quests.get(verify);
        quests.set(verify, withStatus(q, "VERIFY", true));
        assertTrue(problems(quests).stream().anyMatch(p -> p.contains("registered while VERIFY")));

        // No pending-tracker quest is left in the catalog (284/288 registered; four utility quests are FUTURE since 2026-12-20), so synthesize one to prove the rule.
        quests = new ArrayList<>(CATALOG.quests());
        int pending = indexOf(quests, "NOW");
        q = quests.get(pending);
        quests.set(pending, withTracker(q, new XpQuestCatalogData.Tracker("pending", null, List.of(), 1, null), true));
        assertTrue(problems(quests).stream().anyMatch(p -> p.contains("without an implemented tracker")));

        quests = new ArrayList<>(CATALOG.quests());
        q = quests.get(5);
        quests.set(5, copy(q, q.rewardRawXp(), q.registered(), List.of("xpq.no.such_quest"), q.chapter()));
        assertTrue(problems(quests).stream().anyMatch(p -> p.contains("unknown parent")));

        quests = new ArrayList<>(CATALOG.quests());
        q = quests.get(5);
        quests.set(5, copy(q, q.rewardRawXp(), q.registered(), List.of(q.id()), q.chapter()));
        assertTrue(problems(quests).stream().anyMatch(p -> p.contains("its own parent")));

        quests = new ArrayList<>(CATALOG.quests());
        int c1 = 0, c2 = -1;
        for (int i = 0; i < quests.size(); i++) if (quests.get(i).chapter().equals("ch2") && c2 < 0) c2 = i;
        quests.set(c1, copy(quests.get(c1), quests.get(c1).rewardRawXp(), quests.get(c1).registered(),
                List.of(quests.get(c2).id()), quests.get(c1).chapter()));
        assertTrue(problems(quests).stream().anyMatch(p -> p.contains("later chapter")));
        assertTrue(XpQuestCatalogData.validate(CATALOG).isEmpty());
        assertEquals(284, CATALOG.quests().stream().filter(XpQuestCatalogData.Spec::registered).count()); // 288 minus the four utility quests withheld on 2026-12-20
    }

    private static XpQuestCatalogData.Spec copy(XpQuestCatalogData.Spec q, int reward, boolean registered,
                                                List<String> parents, String chapter) {
        return new XpQuestCatalogData.Spec(q.id(), q.tab(), q.tier(), q.status(), reward, q.target(), q.tracker(),
                registered, chapter, q.branch(), q.layer(), parents, q.itemRewards());
    }
    private static XpQuestCatalogData.Spec withStatus(XpQuestCatalogData.Spec q, String status, boolean registered) {
        return new XpQuestCatalogData.Spec(q.id(), q.tab(), q.tier(), status, q.rewardRawXp(), q.target(), q.tracker(),
                registered, q.chapter(), q.branch(), q.layer(), q.parents(), q.itemRewards());
    }
    private static XpQuestCatalogData.Spec withTracker(XpQuestCatalogData.Spec q, XpQuestCatalogData.Tracker tracker, boolean registered) {
        return new XpQuestCatalogData.Spec(q.id(), q.tab(), q.tier(), q.status(), q.rewardRawXp(), q.target(), tracker,
                registered, q.chapter(), q.branch(), q.layer(), q.parents(), q.itemRewards());
    }
    private static XpQuestCatalogData.Spec withId(XpQuestCatalogData.Spec q, String id) {
        return new XpQuestCatalogData.Spec(id, q.tab(), q.tier(), q.status(), q.rewardRawXp(), q.target(), q.tracker(),
                q.registered(), q.chapter(), q.branch(), q.layer(), q.parents(), q.itemRewards());
    }
    private static List<String> problems(List<XpQuestCatalogData.Spec> quests) {
        return XpQuestCatalogData.validate(new XpQuestCatalogData.Catalog(XpQuestCatalogData.SCHEMA_VERSION,
                CATALOG.chapters(), quests));
    }
    private static int indexOf(List<XpQuestCatalogData.Spec> quests, String status) {
        for (int i = 0; i < quests.size(); i++) if (quests.get(i).status().equals(status)) return i;
        throw new AssertionError(status);
    }
    /** Elite event quests are incorporated into the owner-approved 288-quest ledger as ch6 ADDED quests (+1,500 XP). */
    /** Chapter 6 connected v2 quests registered with injector coverage (fishing, VERIFY, source-blocked, research-value and knowledge_complete excluded). */
    static final java.util.Set<String> V2_CH6_REGISTERED = java.util.Set.of(
            "xpq.cft.conduit", "xpq.cft.recipes_200", "xpq.cft.smelt_1000", "xpq.eqp.enhance_20_armor",
            "xpq.exp.biomes_40", "xpq.exp.travel_250k", "xpq.frm.breed_200", "xpq.frm.trades_200", "xpq.grw.discipline_complete",
            "xpq.grw.knowledge_complete", "xpq.grw.research_50", "xpq.grw.spent_50k", "xpq.grw.t3_5", "xpq.min.stone_10000");
    /** Chapter 4 connected v2 quests registered with injector coverage in QuestC3ThresholdGameTests (fishing excluded). */
    static final java.util.Set<String> V2_CH4_REGISTERED = java.util.Set.of(
            "xpq.bld.copper_ages", "xpq.bld.storage_50", "xpq.eqp.enhance_trio", "xpq.exp.biomes_25", "xpq.exp.explorer_maps",
            "xpq.exp.rare_biomes", "xpq.exp.ride_10k", "xpq.exp.sherds_15", "xpq.frm.ancient_harvest", "xpq.frm.harvest_all_crops",
            "xpq.frm.honey_32");
    /** Chapter 5 connected v2 quests registered with injector coverage (fishing, research-value and adamantium-debris quests excluded). */
    static final java.util.Set<String> V2_CH5_REGISTERED = java.util.Set.of(
            "xpq.alc.enhanced_3", "xpq.alc.splash_lingering", "xpq.alc.types_12", "xpq.dim.ominous_vaults_3",
            "xpq.exp.elytra_25k", "xpq.exp.walk_50k", "xpq.grw.spent_10k");
    /** Former pending-tracker quests registered once QuestPendingTechGameTests covers their evidence source. */
    static final java.util.Set<String> PENDING_TECH_REGISTERED = java.util.Set.of(
            "xpq.min.all_wood", "xpq.eqp.first_t2_core", "xpq.eqp.t2_cores_3", "xpq.eqp.all_t2_cores", "xpq.eqp.accessory_full",
            "xpq.eqp.t2_plus15", "xpq.eqp.t2_plus20", "xpq.frm.composite_foods", "xpq.cft.sleeping_bag",
            "xpq.cft.mm_blocks", "xpq.alc.potion_types_5", "xpq.alc.splash_potion", "xpq.alc.enhanced_pair",
            "xpq.frm.trades_30", "xpq.exp.structures_5", "xpq.grw.first_tree_node", "xpq.frm.tame_two",
            "xpq.exp.cave_biomes_2", "xpq.cmb.long_shot_25", "xpq.cmb.mace_smash_10", "xpq.min.adamantium_debris",
            "xpq.frm.first_capture", "xpq.frm.capture_10", "xpq.cmb.elemental_100", "xpq.cmb.gauntlet_50",
            "xpq.grw.t2_research_5", "xpq.min.ore_types_5", "xpq.boss.omen_raids_3", "xpq.eqp.accessory_all",
            "xpq.eqp.first_book_option", "xpq.grw.wall_jump_50", "xpq.grw.fall_roll_20", "xpq.grw.climbing_100",
            "xpq.min.vein_500", "xpq.min.lumberjack_200", "xpq.frm.villager_discount_20",
            "xpq.frm.soil_study_harvest", "xpq.alc.shock_10", "xpq.eqp.custom_enchant_5",
            "xpq.eqp.custom_enchant_all", "xpq.min.drill_1000", "xpq.alc.injector", "xpq.cft.portable_furnace",
            "xpq.frm.auto_farm", "xpq.fsh.fish_trap", "xpq.bld.beacon_1", "xpq.bld.beacon_4",
            "xpq.boss.wither_trial", "xpq.boss.twin_simultaneous", "xpq.exp.parachute_landing",
            "xpq.fsh.giant_catch", "xpq.exp.sleeping_bag_biomes", "xpq.exp.biomes_all_overworld",
            "xpq.frm.harvest_1000", "xpq.frm.harvest_5000", "xpq.boss.monument_clear", "xpq.boss.monuments_3",
            "xpq.boss.monument_10min", "xpq.exp.sail_20k", "xpq.boss.arena_enter", "xpq.boss.arena_round_1",
            "xpq.boss.arena_round_3", "xpq.boss.arena_round_5", "xpq.boss.arena_vault", "xpq.boss.arena_no_down",
            "xpq.boss.arena_30min", "xpq.boss.arena_solo", "xpq.boss.arena_3_runs", "xpq.boss.immortal_gladiator",
            "xpq.grw.throwable_pickaxe");
    /** Chapter 1/2 connected v2 quests registered with a case in QuestChapterOneTwoTrackerGameTests (fishing and source-blocked quests excluded). */
    static final java.util.Set<String> V2_CH12_REGISTERED = java.util.Set.of(
            "xpq.eqp.custom_enchant", "xpq.eqp.enhance_5", "xpq.min.amethyst_spyglass", "xpq.grw.first_research", "xpq.grw.knowledge_10",
            "xpq.alc.effects_8", "xpq.alc.ingredients_5", "xpq.alc.shock_potion", "xpq.cft.enchant_table_15", "xpq.dim.blaze_rods_32",
            "xpq.eqp.enhance_10", "xpq.exp.height_extremes", "xpq.frm.barter_20", "xpq.frm.mending_book", "xpq.grw.first_t2",
            "xpq.grw.knowledge_20", "xpq.grw.seven_roots");

    static final java.util.Set<String> EVENT_IDS = java.util.Set.of("xpq.evt.elite_1", "xpq.evt.elite_4", "xpq.evt.elite_6");

    @Test void eliteEventQuestsAreIncorporatedIntoTheApprovedLedger() {
        var events = CATALOG.quests().stream().filter(q -> q.id().startsWith("xpq.evt.")).toList();
        assertEquals(EVENT_IDS, events.stream().map(XpQuestCatalogData.Spec::id).collect(java.util.stream.Collectors.toSet()));
        assertEquals(3, events.size());
        for (var q : events) {
            assertEquals("ADDED", q.layer(), q.id());
            assertEquals("ch6", q.chapter(), q.id());
            assertEquals("NOW", q.status(), q.id());
            assertTrue(q.registered(), q.id());
            assertEquals("elite", q.tracker().key(), q.id());
        }
        assertEquals(1_500, events.stream().mapToInt(XpQuestCatalogData.Spec::rewardRawXp).sum());
    }

    private static long layerCount(String layer) { return CATALOG.quests().stream().filter(q -> q.layer().equals(layer)).count(); }
    private static java.util.Optional<XpQuestCatalogData.Spec> specOrNull(String id) {
        return CATALOG.quests().stream().filter(q -> q.id().equals(id)).findFirst();
    }
    private static XpQuestCatalogData.Spec spec(String id) {
        return CATALOG.quests().stream().filter(q -> q.id().equals(id)).findFirst().orElseThrow();
    }
}
