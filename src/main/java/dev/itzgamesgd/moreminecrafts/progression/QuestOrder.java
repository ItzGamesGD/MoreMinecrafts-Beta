package dev.itzgamesgd.moreminecrafts.progression;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Ordered-claiming rules (OWNER_DECISIONS section Y and the 2026-11-29 progression amendment). Pure data: progress
 * accumulates for every quest, but a quest can only be claimed once every parent is claimed and its chapter is open.
 * Chapter 1 is always open; chapter {@code n} opens when chapter {@code n-1}'s clear quest has been claimed.
 */
public final class QuestOrder {
    public enum Lock { NONE, PARENT, CHAPTER }

    private final Map<String, XpQuestCatalogData.Spec> byId = new HashMap<>();
    private final Map<String, XpQuestCatalogData.Chapter> chapters = new HashMap<>();
    private final Map<Integer, XpQuestCatalogData.Chapter> byNumber = new HashMap<>();

    public QuestOrder(XpQuestCatalogData.Catalog catalog) {
        for (XpQuestCatalogData.Spec spec : catalog.quests()) byId.put(spec.id(), spec);
        for (XpQuestCatalogData.Chapter chapter : catalog.chapters()) {
            chapters.put(chapter.id(), chapter);
            byNumber.put(chapter.number(), chapter);
        }
    }

    private static volatile QuestOrder current;

    public static QuestOrder current() {
        QuestOrder order = current;
        if (order == null) current = order = new QuestOrder(XpQuestCatalogData.catalog());
        return order;
    }

    public boolean known(String questId) { return byId.containsKey(questId); }

    public List<String> parents(String questId) {
        XpQuestCatalogData.Spec spec = byId.get(questId);
        return spec == null ? List.of() : spec.parents();
    }

    public int chapterNumber(String questId) {
        XpQuestCatalogData.Spec spec = byId.get(questId);
        XpQuestCatalogData.Chapter chapter = spec == null ? null : chapters.get(spec.chapter());
        return chapter == null ? 0 : chapter.number();
    }

    public boolean chapterOpen(int number, Predicate<String> claimed) {
        if (number <= 1) return true;
        XpQuestCatalogData.Chapter previous = byNumber.get(number - 1);
        return previous == null || claimed.test(previous.clearQuest());
    }

    /** Why the quest cannot be claimed yet, ignoring completion. Unknown quests are never locked. */
    public Lock lock(String questId, Predicate<String> claimed) {
        XpQuestCatalogData.Spec spec = byId.get(questId);
        if (spec == null) return Lock.NONE;
        XpQuestCatalogData.Chapter chapter = chapters.get(spec.chapter());
        if (chapter != null && !chapterOpen(chapter.number(), claimed)) return Lock.CHAPTER;
        for (String parent : spec.parents()) if (!claimed.test(parent)) return Lock.PARENT;
        return Lock.NONE;
    }
}
