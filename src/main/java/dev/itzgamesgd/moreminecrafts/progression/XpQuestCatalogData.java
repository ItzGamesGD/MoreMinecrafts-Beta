package dev.itzgamesgd.moreminecrafts.progression;

import com.google.gson.Gson;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The approved 200-quest XP ledger and each quest's tracker, loaded from
 * {@code data/moreminecrafts/xp_quest/catalog.json}. Pure data: no Minecraft classes, so the
 * ledger invariants are checked by plain JUnit as well as at server start.
 */
public final class XpQuestCatalogData {
    public static final String RESOURCE = "/data/moreminecrafts/xp_quest/catalog.json";
    public static final Set<String> STATUSES = Set.of("NOW", "VERIFY", "FUTURE");
    public static final Set<String> TIERS = Set.of("EARLY", "EARLY_MID", "MID", "MID_LATE", "LATE", "ENDGAME");
    /** Tracker kinds Q1-A can evaluate; {@code pending} quests get their hooks in Q1-B and later. */
    public static final Set<String> EVALUABLE_KINDS = Set.of("counter", "stat_custom", "stat_block_items_used",
            "stat_block_items_distinct", "stat_killed", "stat_killed_monsters", "stat_killed_monsters_distinct",
            "stat_mined", "knowledge_seen", "knowledge_count", "research_nodes", "research_roots", "research_tier",
            "research_breadth", "research_discipline_complete", "research_value",
            "counter_sum", "placement", "distinct_set", "distinct_groups", "stat_crafted_distinct",
            "counter_each", "counter_gated", "stat_killed_each", "stat_killed_groups_each",
            "stat_crafted", "stat_picked_up", "stat_mined_distinct", "armor_worn", "advancement");

    public record Tracker(String kind, String key, List<String> entries, int divisor, String seedCondition) {
        public Tracker {
            entries = entries == null ? List.of() : List.copyOf(entries);
            divisor = divisor <= 0 ? 1 : divisor;
            key = key == null ? "" : key;
        }
        public boolean evaluable() { return EVALUABLE_KINDS.contains(kind); }
    }

    /** One item granted with the XP when a quest is claimed. */
    public record ItemReward(String item, int count) {}

    /** A stage of the quest tree. Chapter {@code n} opens when chapter {@code n-1}'s clear quest is claimed. */
    public record Chapter(String id, int number, String titleKey, int budget, int reserveXp, String clearQuest) {}

    /**
     * {@code chapter}/{@code branch}/{@code layer}/{@code parents}/{@code itemRewards} are the 2026-11-29 redesign
     * fields: a quest is claimable only after every parent is claimed and its chapter is open. Layer BASE counts
     * toward the chapter budget; ADDED quests sit on top of it (OWNER_DECISIONS sections V5 and Z5).
     */
    public record Spec(String id, String tab, String tier, String status, int rewardRawXp, int target,
                       Tracker tracker, boolean registered, String chapter, String branch, String layer,
                       List<String> parents, List<ItemReward> itemRewards) {
        public Spec {
            chapter = chapter == null ? "" : chapter;
            branch = branch == null ? "" : branch;
            layer = layer == null ? "" : layer;
            parents = parents == null ? List.of() : List.copyOf(parents);
            itemRewards = itemRewards == null ? List.of() : List.copyOf(itemRewards);
        }
        public QuestDefinition definition() {
            String base = "moreminecrafts." + id;
            return new QuestDefinition(id, tab, base + ".title", base + ".description", base + ".objective",
                    target, rewardRawXp);
        }
    }

    public record Catalog(int schemaVersion, List<Chapter> chapters, List<Spec> quests) {
        public Catalog {
            chapters = chapters == null ? List.of() : List.copyOf(chapters);
            quests = List.copyOf(quests);
        }
        public int total(String status) {
            return quests.stream().filter(q -> q.status().equals(status)).mapToInt(Spec::rewardRawXp).sum();
        }
        public int chapterXp(String chapterId, String layer) {
            return quests.stream().filter(q -> q.chapter().equals(chapterId) && q.layer().equals(layer))
                    .mapToInt(Spec::rewardRawXp).sum();
        }
    }

    private static volatile Catalog loaded;

    private XpQuestCatalogData() {}

    public static Catalog catalog() {
        Catalog current = loaded;
        if (current == null) {
            var stream = XpQuestCatalogData.class.getResourceAsStream(RESOURCE);
            if (stream == null) throw new IllegalStateException("Missing XP Quest catalog " + RESOURCE);
            try (var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                current = parse(reader);
            } catch (java.io.IOException failure) {
                throw new IllegalStateException("Unreadable XP Quest catalog", failure);
            }
            loaded = current;
        }
        return current;
    }

    public static Catalog parse(Reader reader) {
        Catalog catalog = new Gson().fromJson(reader, Catalog.class);
        List<String> problems = validate(catalog);
        if (!problems.isEmpty()) throw new IllegalStateException("Invalid XP Quest catalog: " + problems);
        return catalog;
    }

    public static final Set<String> LAYERS = Set.of("BASE", "ADDED");
    public static final int SCHEMA_VERSION = 2;

    /** Roster, ordering and registration invariants. An empty list means the catalog is valid. */
    public static List<String> validate(Catalog catalog) {
        List<String> problems = new ArrayList<>();
        if (catalog == null || catalog.quests() == null) return List.of("catalog missing");
        if (catalog.schemaVersion() != SCHEMA_VERSION) problems.add("schemaVersion " + catalog.schemaVersion());
        java.util.Map<String, Chapter> chapters = new java.util.HashMap<>();
        int expected = 1;
        for (Chapter chapter : catalog.chapters()) {
            if (chapter.number() != expected++) problems.add("chapter number order at " + chapter.id());
            if (chapters.put(chapter.id(), chapter) != null) problems.add("duplicate chapter " + chapter.id());
        }
        if (chapters.isEmpty()) problems.add("no chapters");
        java.util.Map<String, Spec> byId = new java.util.HashMap<>();
        for (Spec q : catalog.quests()) {
            if (q.id() == null || !q.id().matches("xpq\\.[a-z]+\\.[a-z0-9_]+")) problems.add("bad id " + q.id());
            else if (byId.put(q.id(), q) != null) problems.add("duplicate id " + q.id());
        }
        for (Spec q : catalog.quests()) {
            if (!STATUSES.contains(q.status())) problems.add(q.id() + " status " + q.status());
            if (!TIERS.contains(q.tier())) problems.add(q.id() + " tier " + q.tier());
            if (q.rewardRawXp() <= 0 || q.rewardRawXp() % 50 != 0) problems.add(q.id() + " reward " + q.rewardRawXp());
            if (q.target() <= 0) problems.add(q.id() + " target " + q.target());
            if (q.tracker() == null || q.tracker().kind() == null) problems.add(q.id() + " tracker missing");
            // Authority: VERIFY/FUTURE are never registered; a NOW quest needs an implemented tracker.
            if (q.registered() && !"NOW".equals(q.status())) problems.add(q.id() + " registered while " + q.status());
            if (q.registered() && (q.tracker() == null || !q.tracker().evaluable()))
                problems.add(q.id() + " registered without an implemented tracker");
            if (q.tracker() != null && "counter".equals(q.tracker().kind()) && q.tracker().key().isBlank())
                problems.add(q.id() + " counter without key");
            Chapter chapter = chapters.get(q.chapter());
            if (chapter == null) problems.add(q.id() + " chapter " + q.chapter());
            if (!LAYERS.contains(q.layer())) problems.add(q.id() + " layer " + q.layer());
            for (String parent : q.parents()) {
                Spec p = byId.get(parent);
                if (p == null) problems.add(q.id() + " unknown parent " + parent);
                else if (parent.equals(q.id())) problems.add(q.id() + " is its own parent");
                else if (chapter != null && chapters.get(p.chapter()) != null
                        && chapters.get(p.chapter()).number() > chapter.number())
                    problems.add(q.id() + " depends on a later chapter via " + parent);
            }
            for (ItemReward reward : q.itemRewards())
                if (reward.item() == null || !reward.item().matches("[a-z0-9_.-]+:[a-z0-9_./-]+") || reward.count() <= 0)
                    problems.add(q.id() + " bad item reward " + reward);
            if (q.tracker() != null && "stat_killed_groups_each".equals(q.tracker().kind())) {
                Set<String> assigned = new HashSet<>();
                Set<String> groups = new HashSet<>();
                for (String encoded : q.tracker().entries()) {
                    String[] parts = encoded.split("\\|");
                    if (parts.length < 2 || parts[0].isBlank() || !groups.add(parts[0])) {
                        problems.add(q.id() + " invalid or duplicate kill group " + encoded);
                        continue;
                    }
                    for (int i = 1; i < parts.length; i++)
                        if (parts[i].isBlank() || !assigned.add(parts[i]))
                            problems.add(q.id() + " invalid or duplicate grouped entity " + parts[i]);
                }
            }
        }
        if (hasParentCycle(byId)) problems.add("parent cycle");
        for (Chapter chapter : catalog.chapters()) {
            Spec clear = byId.get(chapter.clearQuest());
            if (clear == null || !chapter.id().equals(clear.chapter()) || !"BASE".equals(clear.layer()))
                problems.add(chapter.id() + " clear quest " + chapter.clearQuest());
            int base = catalog.chapterXp(chapter.id(), "BASE");
            if (base + chapter.reserveXp() != chapter.budget())
                problems.add(chapter.id() + " budget " + chapter.budget() + " != base " + base + " + reserve " + chapter.reserveXp());
        }
        return problems;
    }

    private static boolean hasParentCycle(java.util.Map<String, Spec> byId) {
        Set<String> done = new HashSet<>(), visiting = new HashSet<>();
        for (String id : byId.keySet()) if (visit(id, byId, done, visiting)) return true;
        return false;
    }

    private static boolean visit(String id, java.util.Map<String, Spec> byId, Set<String> done, Set<String> visiting) {
        if (done.contains(id)) return false;
        if (!visiting.add(id)) return true;
        Spec spec = byId.get(id);
        if (spec != null) for (String parent : spec.parents()) if (byId.containsKey(parent) && visit(parent, byId, done, visiting)) return true;
        visiting.remove(id);
        done.add(id);
        return false;
    }
}
