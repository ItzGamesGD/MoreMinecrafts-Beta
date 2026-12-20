package dev.itzgamesgd.moreminecrafts.progression;

import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;

/**
 * Owner decision 2026-12-20 (Q5 of the play-loop audit): four utility quests are withheld from 0.1.0-alpha.1 because
 * their items have no recipe yet. They are FUTURE and unregistered, so they are never tracked or rewarded, and every
 * other quest is unchanged.
 */
public final class ReleasePrepQuestGameTests {
    static final Set<String> WITHHELD = Set.of(
            "xpq.cft.portable_furnace", "xpq.fsh.fish_trap", "xpq.frm.first_capture", "xpq.frm.capture_10");
    static final int WITHHELD_XP = 2_600;
    static final int CATALOG_XP = 408_050;

    private static XpQuestCatalogData.Spec spec(String id) {
        return XpQuestCatalogData.catalog().quests().stream().filter(q -> q.id().equals(id)).findFirst().orElseThrow();
    }

    @GameTest
    public void withheldUtilityQuestsAreNeitherTrackedNorRewarded(GameTestHelper ctx) {
        int xp = 0;
        for (String id : WITHHELD) {
            XpQuestCatalogData.Spec spec = spec(id);
            ctx.assertTrue("FUTURE".equals(spec.status()) && !spec.registered(), id + " is FUTURE and unregistered");
            ctx.assertTrue(QuestCatalog.byId(id) == null, id + " is not in the live quest catalog");
            ctx.assertTrue(XpQuestTracking.active().stream().noneMatch(s -> s.id().equals(id)), id + " is not tracked");
            boolean refused = false;
            try {
                XpQuestTracking.register(spec);
            } catch (IllegalArgumentException expected) {
                refused = true;
            }
            ctx.assertTrue(refused, id + " cannot be registered while FUTURE");
            xp += spec.rewardRawXp();
        }
        ctx.assertTrue(xp == WITHHELD_XP, "the withheld quests carry " + WITHHELD_XP + " raw XP, got " + xp);

        // Their evidence keeps being recorded (so re-enabling later is a data change), but nothing completes.
        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        XpQuestTracking.addCounter(player, "portable_furnace_smelted", 64);
        XpQuestTracking.addCounter(player, "fish_trap_catches", 1);
        XpQuestTracking.reconcile(player);
        ResearchProgressState state = KnowledgeRuntime.state(player);
        ctx.assertTrue(QuestRules.counter(state, "portable_furnace_smelted") == 64, "furnace evidence is recorded");
        for (String id : WITHHELD)
            ctx.assertTrue(state.questProgress(id) == 0 && !state.questComplete(id), id + " gains no progress");
        ctx.succeed();
    }

    @GameTest
    public void everyOtherQuestStaysRegisteredAndTheChapterBudgetsHold(GameTestHelper ctx) {
        var catalog = XpQuestCatalogData.catalog();
        ctx.assertTrue(catalog.quests().size() == 288, "the catalog still has 288 quests");
        List<XpQuestCatalogData.Spec> registered = catalog.quests().stream().filter(XpQuestCatalogData.Spec::registered).toList();
        ctx.assertTrue(registered.size() == 284, "284 quests stay registered, got " + registered.size());
        ctx.assertTrue(catalog.quests().stream().filter(q -> !q.registered()).allMatch(q -> WITHHELD.contains(q.id())),
                "only the four withheld quests are unregistered");
        ctx.assertTrue(registered.stream().allMatch(q -> "NOW".equals(q.status())), "every registered quest is NOW");
        int live = registered.stream().mapToInt(XpQuestCatalogData.Spec::rewardRawXp).sum();
        ctx.assertTrue(live == CATALOG_XP - WITHHELD_XP, "registered quests carry " + (CATALOG_XP - WITHHELD_XP) + " raw XP, got " + live);
        for (XpQuestCatalogData.Spec spec : registered)
            ctx.assertTrue(QuestCatalog.byId(spec.id()) != null, spec.id() + " is registered at startup");
        ctx.assertTrue(XpQuestCatalogData.validate(catalog).isEmpty(), "catalog validation: " + XpQuestCatalogData.validate(catalog));
        ctx.succeed();
    }
}
