package dev.itzgamesgd.moreminecrafts.progression;

import com.google.gson.Gson;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/**
 * The 2026-11-29 redesign retired or replaced several quests whose evidence trackers (kill statistics, vault and
 * structure-loot sets, weapon-kill counters) are still live code. Their source-specific tests keep exercising those
 * trackers through these fixtures: the original quest definitions, registered only in the test run and never part
 * of the production roster.
 */
final class LegacyQuestFixtures {
    private static boolean done;

    private LegacyQuestFixtures() {}

    static synchronized void registerAll() {
        if (done) return;
        done = true;
        var stream = LegacyQuestFixtures.class.getResourceAsStream("/legacy_xp_quests.json");
        if (stream == null) throw new IllegalStateException("missing legacy_xp_quests.json");
        try (var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            for (XpQuestCatalogData.Spec spec : new Gson().fromJson(reader, XpQuestCatalogData.Spec[].class))
                XpQuestTracking.register(spec);
        } catch (java.io.IOException failure) {
            throw new IllegalStateException(failure);
        }
    }

    /**
     * Claims every ancestor of a real roster quest, and every earlier chapter's clear quest with its ancestors, so a
     * test can claim the quest under ordered claiming as if the player had progressed in order.
     */
    static void openChain(net.minecraft.server.level.ServerPlayer player, String questId) {
        var order = QuestOrder.current();
        var catalog = XpQuestCatalogData.catalog();
        java.util.Set<String> done = new java.util.HashSet<>();
        int chapter = order.chapterNumber(questId);
        for (var ch : catalog.chapters())
            if (ch.number() < chapter) claimWithAncestors(player, ch.clearQuest(), done);
        for (String parent : order.parents(questId)) claimWithAncestors(player, parent, done);
    }

    private static void claimWithAncestors(net.minecraft.server.level.ServerPlayer player, String id, java.util.Set<String> done) {
        if (!done.add(id)) return;
        for (String parent : QuestOrder.current().parents(id)) claimWithAncestors(player, parent, done);
        var state = KnowledgeRuntime.state(player);
        KnowledgeRuntime.updateState(player, state.completeQuest(id).claimQuest(id));
    }
}
