package dev.itzgamesgd.moreminecrafts.progression;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.CustomTestMethodInvoker;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.MobCategory;

/**
 * Persisted-evidence threshold for every quest registered by Q1-C (those without a Q1-B style
 * {@code threshold_*} test): target - 1 is incomplete with exact progress, target completes, another player
 * has nothing. Source-specific positive, negative, attribution and persistence tests live in the
 * subsystem test classes; this proves the tracker, target and registration agree for each quest.
 */
public final class QuestC3ThresholdGameTests implements CustomTestMethodInvoker {
    private static Set<String> alreadyCovered() {
        Set<String> ids = new HashSet<>();
        for (Method m : XpQuestEventTrackingGameTests.class.getDeclaredMethods())
            if (m.getName().startsWith("threshold_")) {
                String rest = m.getName().substring("threshold_".length());
                int cut = rest.indexOf('_');
                ids.add("xpq." + rest.substring(0, cut) + "." + rest.substring(cut + 1));
            }
        return ids;
    }

    /** Same filter as production: a blank or namespace key selects ordinary monsters, key "elite" selects the six elites. */
    private static List<EntityType<?>> monsters(String key) {
        return BuiltInRegistries.ENTITY_TYPE.stream().filter(t -> t.getCategory() == MobCategory.MONSTER)
                .filter(t -> EliteQuestKey.matches(key, t))
                .toList();
    }

    private static void clearKills(ServerPlayer player) {
        for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE)
            player.getStats().setValue(player, Stats.ENTITY_KILLED.get(type), 0);
    }

    /** Writes persisted evidence worth {@code amount} units of the quest target. */
    private static void inject(ServerPlayer player, XpQuestCatalogData.Spec spec, int amount) {
        XpQuestCatalogData.Tracker t = spec.tracker();
        ResearchProgressState s = KnowledgeRuntime.state(player);
        switch (t.kind()) {
            case "counter" -> s = s.with("quest.counter." + t.key(), amount);
            case "counter_sum" -> s = s.with("quest.counter." + t.entries().get(0), amount);
            case "knowledge_seen" -> {
                for (int i = 0; i < amount; i++)
                    s = s.with(KnowledgeConditionSemantics.distinctObservationKey(t.key(),
                            t.entries().isEmpty() ? "test_" + i : t.entries().get(i)), 1);
            }
            case "research_discipline_complete" -> {
                if (amount >= 1) {
                    var all = ResearchCatalog.allCatalogEntries();
                    String discipline = all.get(0).discipline();
                    for (var def : all)
                        if (def.discipline().equals(discipline)) s = s.with("research." + def.id(), def.maximumLevel());
                }
            }
            case "counter_each" -> { for (int i = 0; i < amount; i++) s = s.with("quest.counter." + t.entries().get(i), 1); }
            case "counter_gated" -> {
                for (int i = 1; i < t.entries().size(); i++) s = s.with("quest.counter." + t.entries().get(i), 1);
                s = s.with("quest.counter." + t.entries().get(0), amount - (t.entries().size() - 1));
            }
            case "distinct_set" -> {
                for (int i = 0; i < amount; i++)
                    s = QuestRules.observeDistinct(s, t.key(), t.entries().isEmpty() ? "test:entry_" + i : t.entries().get(i));
            }
            case "stat_killed" -> {
                clearKills(player);
                var type = BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.parse(t.entries().get(0)));
                player.getStats().setValue(player, Stats.ENTITY_KILLED.get(type), amount);
            }
            case "stat_killed_each" -> {
                clearKills(player);
                for (int i = 0; i < amount; i++)
                    player.getStats().setValue(player, Stats.ENTITY_KILLED.get(
                            BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.parse(t.entries().get(i)))), 3);
            }
            case "stat_killed_groups_each" -> {
                clearKills(player);
                for (int i = 0; i < amount; i++) {
                    String typeId = t.entries().get(i).split("\\|")[1];
                    player.getStats().setValue(player, Stats.ENTITY_KILLED.get(
                            BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.parse(typeId))), 2);
                }
            }
            case "stat_killed_monsters" -> {
                clearKills(player);
                player.getStats().setValue(player, Stats.ENTITY_KILLED.get(EntityTypes.ZOMBIE), amount);
            }
            case "stat_killed_monsters_distinct" -> {
                clearKills(player);
                List<EntityType<?>> pool = monsters(t.key());
                for (int i = 0; i < amount; i++) player.getStats().setValue(player, Stats.ENTITY_KILLED.get(pool.get(i)), 2);
            }
            case "stat_mined" -> player.getStats().setValue(player, Stats.BLOCK_MINED.get(
                    BuiltInRegistries.BLOCK.getValue(Identifier.parse(t.entries().get(0)))), amount);
            case "stat_mined_distinct" -> {
                for (int i = 0; i < amount; i++) player.getStats().setValue(player, Stats.BLOCK_MINED.get(
                        BuiltInRegistries.BLOCK.getValue(Identifier.parse(t.entries().get(i)))), 1);
            }
            case "stat_crafted" -> player.getStats().setValue(player, Stats.ITEM_CRAFTED.get(
                    BuiltInRegistries.ITEM.getValue(Identifier.parse(t.entries().get(0)))), amount);
            case "stat_crafted_distinct" -> {
                for (int i = 0; i < amount; i++) player.getStats().setValue(player, Stats.ITEM_CRAFTED.get(
                        BuiltInRegistries.ITEM.getValue(Identifier.parse(t.entries().get(i)))), 1);
            }
            case "stat_picked_up" -> player.getStats().setValue(player, Stats.ITEM_PICKED_UP.get(
                    BuiltInRegistries.ITEM.getValue(Identifier.parse(t.entries().get(0)))), amount);
            case "stat_custom" -> player.getStats().setValue(player, Stats.CUSTOM.get(
                    BuiltInRegistries.CUSTOM_STAT.getValue(Identifier.parse(t.entries().get(0)))), amount * t.divisor());
            case "armor_worn" -> {
                var slots = new net.minecraft.world.entity.EquipmentSlot[]{net.minecraft.world.entity.EquipmentSlot.HEAD,
                        net.minecraft.world.entity.EquipmentSlot.CHEST, net.minecraft.world.entity.EquipmentSlot.LEGS,
                        net.minecraft.world.entity.EquipmentSlot.FEET};
                String[] parts = {"helmet", "chestplate", "leggings", "boots"};
                for (int i = 0; i < slots.length; i++)
                    player.setItemSlot(slots[i], i < amount ? new net.minecraft.world.item.ItemStack(
                            BuiltInRegistries.ITEM.getValue(Identifier.parse(t.entries().get(0) + parts[i]))) : net.minecraft.world.item.ItemStack.EMPTY);
            }
            case "advancement" -> {
                if (amount >= 1) {
                    var holder = player.level().getServer().getAdvancements().get(Identifier.parse(t.key()));
                    var progress = player.getAdvancements().getOrStartProgress(holder);
                    for (String criterion : List.copyOf((java.util.Collection<String>) progress.getRemainingCriteria()))
                        player.getAdvancements().award(holder, criterion);
                }
            }
            case "research_roots" -> {
                var roots = ResearchCatalog.allCatalogEntries().stream().filter(XpQuestResearchValue::isRoot).toList();
                for (int i = 0; i < amount; i++) s = s.with("research." + roots.get(i).id(), 1);
            }
            case "research_nodes" -> {
                var nodes = ResearchCatalog.allCatalogEntries().stream().filter(d -> !XpQuestResearchValue.isRoot(d)).toList();
                for (int i = 0; i < amount; i++) s = s.with("research." + nodes.get(i).id(), 1);
            }
            case "research_breadth" -> {
                Set<String> seen = new HashSet<>();
                for (var node : ResearchCatalog.allCatalogEntries()) {
                    if (!XpQuestResearchValue.isRoot(node) && seen.add(node.discipline())) {
                        s = s.with("research." + node.id(), 1);
                        if (seen.size() >= amount) break;
                    }
                }
            }
            case "research_tier" -> {
                var nodes = ResearchCatalog.allCatalogEntries().stream()
                        .filter(d -> t.key().equals(d.tier())).toList();
                for (int i = 0; i < amount; i++) s = s.with("research." + nodes.get(i).id(), 1);
            }
            case "knowledge_count" -> {
                // The "resolved" tracker counts only resolved entries, so the injector must too.
                var entries = KnowledgeCatalog.entries().stream()
                        .filter(e -> !"resolved".equals(t.key()) || !e.unresolved()).toList();
                for (int i = 0; i < amount; i++) s = s.with("knowledge." + entries.get(i).number(), 1);
            }
            default -> throw new IllegalStateException("No injector for " + t.kind());
        }
        KnowledgeRuntime.updateState(player, s);
    }

    @GameTest(maxTicks = 400)
    public void everyQ1cRegisteredQuestCompletesExactlyAtItsTarget(GameTestHelper ctx) {
        Set<String> covered = alreadyCovered();
        List<String> failures = new ArrayList<>();
        int checked = 0;
        for (XpQuestCatalogData.Spec spec : XpQuestCatalogData.catalog().quests()) {
            if (!spec.registered() || covered.contains(spec.id())) continue;
            if (spec.tracker().kind().equals("distinct_groups") || spec.id().startsWith("xpq.exp.first_structure_loot")
                    || spec.tracker().key().startsWith("set.structure_loot")) continue; // C1 loot has its own live tests
            checked++;
            ServerPlayer player = ctx.makeMockServerPlayerInLevel();
            List<XpQuestCatalogData.Spec> one = List.of(spec);
            // Observation quests (biomes_visited) already credit a fresh player's spawn biome, so the injected
            // evidence supplies target minus that baseline; the baseline is measured on a player with no injection.
            int base = 0;
            if (spec.tracker().kind().equals("knowledge_seen")) {
                ServerPlayer fresh = ctx.makeMockServerPlayerInLevel();
                base = XpQuestTracking.reconcile(fresh, KnowledgeRuntime.state(fresh), one).questProgress(spec.id());
            }
            inject(player, spec, spec.target() - 1 - base);
            ResearchProgressState partial = XpQuestTracking.reconcile(player, KnowledgeRuntime.state(player), one);
            if (partial.questComplete(spec.id()) || partial.questProgress(spec.id()) != spec.target() - 1)
                failures.add(spec.id() + " at target-1: progress " + partial.questProgress(spec.id()));
            inject(player, spec, spec.target() - base);
            ResearchProgressState full = XpQuestTracking.reconcile(player, KnowledgeRuntime.state(player), one);
            if (!full.questComplete(spec.id())) failures.add(spec.id() + " not complete at target");
            ServerPlayer other = ctx.makeMockServerPlayerInLevel();
            ResearchProgressState nothing = XpQuestTracking.reconcile(other, KnowledgeRuntime.state(other), one);
            if (nothing.questComplete(spec.id()) || nothing.questProgress(spec.id()) != base)
                failures.add(spec.id() + " gives another player progress " + nothing.questProgress(spec.id()) + " (baseline " + base + ")");
        }
        System.out.println("QUEST_C3_THRESHOLDS checked=" + checked);
        ctx.assertTrue(checked > 0, "the table covered the registered quests without a Q1-B threshold test: " + checked);
        ctx.assertTrue(failures.isEmpty(), "threshold failures: " + failures);
        ctx.succeed();
    }

    @Override public void invokeTestMethod(GameTestHelper context, Method method) throws ReflectiveOperationException {
        method.invoke(this, context);
    }
}
