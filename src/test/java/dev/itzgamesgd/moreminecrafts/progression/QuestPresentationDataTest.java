package dev.itzgamesgd.moreminecrafts.progression;

import static org.junit.jupiter.api.Assertions.*;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class QuestPresentationDataTest {
    @Test void everyRegisteredQuestHasExactlyOneNodeAndUnregisteredQuestsStayOut() {
        Set<String> registered = XpQuestCatalogData.catalog().quests().stream().filter(XpQuestCatalogData.Spec::registered)
                .map(XpQuestCatalogData.Spec::id).collect(Collectors.toSet());
        var tree = QuestPresentationData.tree(registered);
        assertFalse(registered.isEmpty());
        assertEquals(registered, Set.copyOf(tree.allNodeIds()));
        assertEquals(registered.size(), tree.allNodeIds().size());
        assertTrue(tree.validate().isEmpty());
        // Edges are the catalog's parent links, drawn only when both quests are registered.
        var catalog = XpQuestCatalogData.catalog().quests();
        long expectedEdges = catalog.stream().filter(q -> registered.contains(q.id()))
                .mapToLong(q -> q.parents().stream().filter(registered::contains).count()).sum();
        assertEquals(expectedEdges, tree.edges().size());
        assertTrue(tree.chapters().stream().allMatch(ch -> ch.id().matches("ch[1-7]")));
        assertTrue(QuestPresentationData.tree(Set.of()).chapters().isEmpty());
        assertTrue(QuestPresentationData.tree(Set.of("xpq.not.registered")).allNodeIds().isEmpty());
        for (String id : registered) assertTrue(QuestPresentationData.icon(id).matches("[a-z]+:[a-z0-9_./]+"));
    }
}
