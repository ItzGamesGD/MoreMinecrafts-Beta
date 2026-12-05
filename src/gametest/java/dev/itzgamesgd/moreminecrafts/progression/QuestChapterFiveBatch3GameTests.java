package dev.itzgamesgd.moreminecrafts.progression;

import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.item.Item;

/**
 * Automated gate for Chapter 5 Batch 3 quests (OWNER_DECISIONS section Z13):
 * X (xpq.eqp.first_t2_weapon) and G2 (xpq.grw.first_t3).
 */
public final class QuestChapterFiveBatch3GameTests {
    private static final List<String> ALLOWED_T2_WEAPONS = List.of(
            "moreminecrafts:wind_archers_bow",
            "moreminecrafts:wind_sword",
            "moreminecrafts:earth_mace",
            "moreminecrafts:lightning_sword");

    private static final List<String> EXCLUDED_T2_WEAPONS = List.of(
            "moreminecrafts:flame_sword",
            "moreminecrafts:flowing_water_sword");

    private static XpQuestCatalogData.Spec spec(String id) {
        return XpQuestCatalogData.catalog().quests().stream()
                .filter(q -> q.id().equals(id))
                .findFirst()
                .orElseThrow();
    }

    @GameTest
    public void firstT2WeaponCompletesForImplementableWeaponsOnly(GameTestHelper ctx) {
        String id = "xpq.eqp.first_t2_weapon";
        XpQuestTracking.register(spec(id));

        // Excluded weapons (flame_sword, flowing_water_sword) must not complete X.
        ServerPlayer excludedPlayer = ctx.makeMockServerPlayerInLevel();
        for (String itemId : EXCLUDED_T2_WEAPONS) {
            Item item = BuiltInRegistries.ITEM.getOptional(Identifier.parse(itemId)).orElseThrow(
                    () -> new IllegalStateException("Missing item " + itemId));
            excludedPlayer.awardStat(Stats.ITEM_CRAFTED.get(item), 1);
        }
        XpQuestTracking.reconcile(excludedPlayer);
        ctx.assertTrue(!KnowledgeRuntime.state(excludedPlayer).questComplete(id),
                "excluded T2 weapons must not complete " + id);

        // Each implementable T2 weapon completes X independently and idempotently.
        for (String itemId : ALLOWED_T2_WEAPONS) {
            ServerPlayer player = ctx.makeMockServerPlayerInLevel();
            ServerPlayer other = ctx.makeMockServerPlayerInLevel();
            XpQuestTracking.reconcile(player);
            ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(id)
                    && KnowledgeRuntime.state(player).questProgress(id) == 0,
                    id + " starts incomplete");

            Item item = BuiltInRegistries.ITEM.getOptional(Identifier.parse(itemId)).orElseThrow(
                    () -> new IllegalStateException("Missing item " + itemId));
            player.awardStat(Stats.ITEM_CRAFTED.get(item), 1);
            XpQuestTracking.reconcile(player);
            XpQuestTracking.reconcile(other);

            ResearchProgressState after = KnowledgeRuntime.state(player);
            ctx.assertTrue(after.questComplete(id), id + " must complete when " + itemId + " is crafted");
            ctx.assertTrue(!KnowledgeRuntime.state(other).questComplete(id),
                    id + " must stay isolated from other players");

            // Re-reconciling causes no state change.
            XpQuestTracking.reconcile(player);
            ctx.assertTrue(KnowledgeRuntime.state(player).equals(after),
                    id + " reconciliation must be idempotent");
        }

        ctx.succeed();
    }

    @GameTest
    public void firstT3ResearchCompletesOnlyForT3Tier(GameTestHelper ctx) {
        String id = "xpq.grw.first_t3";
        XpQuestTracking.register(spec(id));

        ResearchDefinition nonT3 = ResearchCatalog.allCatalogEntries().stream()
                .filter(d -> !"T3".equals(d.tier()) && !XpQuestResearchValue.isRoot(d))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("No non-T3 research node found"));
        ResearchDefinition t3 = ResearchCatalog.allCatalogEntries().stream()
                .filter(d -> "T3".equals(d.tier()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("No T3 research node found"));

        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        ServerPlayer other = ctx.makeMockServerPlayerInLevel();

        // Non-T3 research must not complete G2.
        KnowledgeRuntime.updateState(player, KnowledgeRuntime.state(player).with("research." + nonT3.id(), 1));
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(id)
                && KnowledgeRuntime.state(player).questProgress(id) == 0,
                "non-T3 research must not complete " + id);

        // Owning 1 level of a T3 research node completes G2.
        KnowledgeRuntime.updateState(player, KnowledgeRuntime.state(player).with("research." + t3.id(), 1));
        XpQuestTracking.reconcile(player);
        XpQuestTracking.reconcile(other);

        ResearchProgressState after = KnowledgeRuntime.state(player);
        ctx.assertTrue(after.questComplete(id), id + " must complete when a T3 research level is owned");
        ctx.assertTrue(!KnowledgeRuntime.state(other).questComplete(id),
                id + " must stay isolated from other players");

        // Re-reconciling causes no state change.
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(KnowledgeRuntime.state(player).equals(after),
                id + " reconciliation must be idempotent");

        ctx.succeed();
    }
}
