package dev.itzgamesgd.moreminecrafts.progression;

import com.google.gson.Gson;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Quest tree presentation derived from the catalog's chapters, branches and parents, plus recovered icons. No game rules. */
public final class QuestPresentationData {
    private record Data(Map<String, String> icons) {}
    private static final Data DATA = load();
    private QuestPresentationData() {}
    private static Data load() {
        var stream = QuestPresentationData.class.getResourceAsStream(
                "/assets/moreminecrafts/progression/quest_presentation.json");
        if (stream == null) throw new IllegalStateException("Missing recovered quest presentation");
        try (var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            return new Gson().fromJson(reader, Data.class);
        } catch (java.io.IOException failure) { throw new IllegalStateException(failure); }
    }
    /**
     * The chapter/branch tree of the registered quests: one lane per chapter, one sub-branch per branch of that
     * chapter (the main path first), and an edge for every parent link whose two ends are both registered.
     */
    public static QuestTreeStructure tree(Set<String> registered) {
        var catalog = XpQuestCatalogData.catalog();
        var chapters = new java.util.ArrayList<QuestTreeStructure.Chapter>();
        for (var chapter : catalog.chapters()) {
            var byBranch = new java.util.LinkedHashMap<String, java.util.List<String>>();
            for (var quest : catalog.quests())
                if (quest.chapter().equals(chapter.id()) && registered.contains(quest.id()))
                    byBranch.computeIfAbsent(quest.branch(), key -> new java.util.ArrayList<>()).add(quest.id());
            var subs = new java.util.ArrayList<QuestTreeStructure.SubBranch>();
            var core = byBranch.remove("core");
            if (core != null) subs.add(new QuestTreeStructure.SubBranch(chapter.id() + ".core",
                    "moreminecrafts.ui.quest.sub.core", core));
            byBranch.forEach((branch, ids) -> subs.add(new QuestTreeStructure.SubBranch(chapter.id() + "." + branch,
                    "moreminecrafts.ui.quest.sub." + branch, ids)));
            if (!subs.isEmpty()) chapters.add(new QuestTreeStructure.Chapter(chapter.id(), chapter.titleKey(), subs));
        }
        var edges = new java.util.ArrayList<QuestTreeStructure.Edge>();
        for (var quest : catalog.quests())
            if (registered.contains(quest.id()))
                for (String parent : quest.parents())
                    if (registered.contains(parent)) edges.add(new QuestTreeStructure.Edge(parent, quest.id()));
        return new QuestTreeStructure(chapters, edges);
    }
    public static QuestTreeStructure registeredTree() {
        return tree(XpQuestCatalogData.catalog().quests().stream().filter(XpQuestCatalogData.Spec::registered)
                .map(XpQuestCatalogData.Spec::id).collect(java.util.stream.Collectors.toSet()));
    }
    public static String icon(String id) { return DATA.icons().getOrDefault(id, "minecraft:book"); }
}
