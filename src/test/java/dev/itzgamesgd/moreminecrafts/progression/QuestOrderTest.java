package dev.itzgamesgd.moreminecrafts.progression;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Ordered claiming (OWNER_DECISIONS sections Y to Z7): parents first, previous chapter's clear quest first. */
final class QuestOrderTest {
    private static final QuestOrder ORDER = new QuestOrder(XpQuestCatalogData.catalog());

    private static QuestOrder.Lock lock(String id, Set<String> claimed) { return ORDER.lock(id, claimed::contains); }

    @Test void chapterOneRootIsOpenAndItsChildIsLockedUntilTheParentIsClaimed() {
        assertEquals(QuestOrder.Lock.NONE, lock("xpq.min.first_logs", Set.of()));
        assertEquals(QuestOrder.Lock.PARENT, lock("xpq.cft.first_pickaxe", Set.of()));
        assertEquals(QuestOrder.Lock.NONE, lock("xpq.cft.first_pickaxe", Set.of("xpq.min.first_logs")));
    }

    @Test void aChapterOpensOnlyWhenThePreviousClearQuestIsClaimed() {
        assertEquals(QuestOrder.Lock.CHAPTER, lock("xpq.dim.enter_nether", Set.of()));
        assertEquals(QuestOrder.Lock.NONE, lock("xpq.dim.enter_nether", Set.of("xpq.min.first_diamond")));
        assertEquals(QuestOrder.Lock.CHAPTER, lock("xpq.dim.gateway", Set.of("xpq.min.first_diamond")));
        assertTrue(ORDER.chapterOpen(3, Set.of("xpq.boss.ender_dragon")::contains));
        assertEquals(3, ORDER.chapterNumber("xpq.eqp.elytra"));
    }

    @Test void everyParentChainEndsAtAnOpenRootSoNoQuestIsUnreachable() {
        var catalog = XpQuestCatalogData.catalog();
        Set<String> claimed = new HashSet<>();
        int guard = 0;
        boolean progress = true;
        while (progress && guard++ < 400) {
            progress = false;
            for (var spec : catalog.quests())
                if (!claimed.contains(spec.id()) && ORDER.lock(spec.id(), claimed::contains) == QuestOrder.Lock.NONE) {
                    claimed.add(spec.id());
                    progress = true;
                }
        }
        assertEquals(catalog.quests().size(), claimed.size(), "every quest becomes claimable in some order");
    }

    @Test void unknownQuestsAreNeverLocked() {
        assertEquals(QuestOrder.Lock.NONE, lock("xpq.not.in_catalog", Set.of()));
    }
}
