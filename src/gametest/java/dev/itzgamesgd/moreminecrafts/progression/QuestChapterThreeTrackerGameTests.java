package dev.itzgamesgd.moreminecrafts.progression;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.item.Items;

/**
 * Per-quest automated gate for the chapter 3 quests that already have an evaluable tracker (OWNER_DECISIONS Z8 step 1).
 * Each case drives one quest through its real tracker: below target it stays incomplete, at target it completes, and a
 * second reconciliation changes nothing.
 */
public final class QuestChapterThreeTrackerGameTests {
    private record Case(String id, Consumer<ServerPlayer> below, Consumer<ServerPlayer> atTarget) {}

    private static void nothing(ServerPlayer p) {}

    static List<Case> cases() {
        List<Case> cases = new ArrayList<>();
        cases.add(new Case("xpq.dim.chorus_fruit_4",
                p -> p.awardStat(Stats.ITEM_PICKED_UP.get(Items.CHORUS_FRUIT), 3),
                p -> p.awardStat(Stats.ITEM_PICKED_UP.get(Items.CHORUS_FRUIT), 1)));
        cases.add(new Case("xpq.dim.shulker_shells_2",
                p -> p.awardStat(Stats.ITEM_PICKED_UP.get(Items.SHULKER_SHELL), 1),
                p -> p.awardStat(Stats.ITEM_PICKED_UP.get(Items.SHULKER_SHELL), 1)));
        cases.add(new Case("xpq.boss.dragon_egg", QuestChapterThreeTrackerGameTests::nothing,
                p -> p.awardStat(Stats.ITEM_PICKED_UP.get(Items.DRAGON_EGG), 1)));
        cases.add(new Case("xpq.cft.end_crystal", QuestChapterThreeTrackerGameTests::nothing,
                p -> p.awardStat(Stats.ITEM_CRAFTED.get(Items.END_CRYSTAL), 1)));
        cases.add(new Case("xpq.cft.shulker_box", QuestChapterThreeTrackerGameTests::nothing,
                p -> p.awardStat(Stats.ITEM_CRAFTED.get(Items.SHULKER_BOX), 1)));
        cases.add(new Case("xpq.exp.glide_500",
                p -> p.awardStat(Stats.CUSTOM.get(Stats.AVIATE_ONE_CM), 49_900),
                p -> p.awardStat(Stats.CUSTOM.get(Stats.AVIATE_ONE_CM), 100)));
        cases.add(new Case("xpq.cft.netherite_tools",
                p -> p.awardStat(Stats.ITEM_CRAFTED.get(Items.NETHERITE_HELMET), 1),
                p -> p.awardStat(Stats.ITEM_CRAFTED.get(Items.NETHERITE_SWORD), 1)));
        cases.add(new Case("xpq.grw.research_10",
                p -> grantResearch(p, 9),
                p -> grantResearch(p, 10)));
        cases.add(new Case("xpq.grw.knowledge_35",
                p -> grantKnowledge(p, 34),
                p -> grantKnowledge(p, 35)));
        return cases;
    }

    /** Grants the first {@code count} non-root research nodes (the tracker counts owned nodes). */
    private static void grantResearch(ServerPlayer p, int count) {
        var nodes = ResearchCatalog.allCatalogEntries().stream().filter(d -> !XpQuestResearchValue.isRoot(d)).toList();
        var state = KnowledgeRuntime.state(p);
        for (int i = 0; i < count; i++) state = state.with("research." + nodes.get(i).id(), 1);
        KnowledgeRuntime.updateState(p, state);
    }

    /** Unlocks the first {@code count} Knowledge entries of the catalog. */
    private static void grantKnowledge(ServerPlayer p, int count) {
        var entries = KnowledgeCatalog.entries();
        var state = KnowledgeRuntime.state(p);
        for (int i = 0; i < count; i++) state = state.with("knowledge." + entries.get(i).number(), 1);
        KnowledgeRuntime.updateState(p, state);
    }

    @GameTest
    public void everyChapterThreeTrackerQuestReachesItsTargetThroughItsOwnTracker(GameTestHelper ctx) {
        for (Case c : cases()) {
            var spec = XpQuestCatalogData.catalog().quests().stream().filter(q -> q.id().equals(c.id())).findFirst().orElse(null);
            ctx.assertTrue(spec != null && spec.chapter().equals("ch3") && "NOW".equals(spec.status()), c.id() + " is a NOW chapter 3 quest");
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

}
