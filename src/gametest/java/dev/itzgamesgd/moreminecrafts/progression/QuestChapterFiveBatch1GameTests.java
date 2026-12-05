package dev.itzgamesgd.moreminecrafts.progression;

import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/**
 * Automated gate for Chapter 5 Batch 1 crafting quests:
 * C3 (etherium_ingot), M1 (titanium_ingot), M4 (adamantium_ingot), W5 (gale_shard),
 * T4 (feather_charm), W1 (wind_bow), W2 (wind_sword), W3 (earth_mace), W4 (lightning_sword).
 */
public final class QuestChapterFiveBatch1GameTests {
    private record CraftCase(String questId, String itemId) {}

    private static final List<CraftCase> CASES = List.of(
            new CraftCase("xpq.cft.etherium_ingot", "moreminecrafts:etherium_ingot"),
            new CraftCase("xpq.cft.titanium_ingot", "moreminecrafts:titanium_ingot"),
            new CraftCase("xpq.cft.adamantium_ingot", "moreminecrafts:adamantium_ingot"),
            new CraftCase("xpq.cft.gale_shard", "moreminecrafts:gale_shard"),
            new CraftCase("xpq.cft.feather_charm", "moreminecrafts:feather_charm"),
            new CraftCase("xpq.eqp.wind_bow", "moreminecrafts:wind_archers_bow"),
            new CraftCase("xpq.eqp.wind_sword", "moreminecrafts:wind_sword"),
            new CraftCase("xpq.eqp.earth_mace", "moreminecrafts:earth_mace"),
            new CraftCase("xpq.eqp.lightning_sword", "moreminecrafts:lightning_sword"));

    private static XpQuestCatalogData.Spec spec(String id) {
        return XpQuestCatalogData.catalog().quests().stream()
                .filter(q -> q.id().equals(id))
                .findFirst()
                .orElseThrow();
    }

    @GameTest
    public void batch1CraftingQuestsCompleteOnlyForTheirTargetItem(GameTestHelper ctx) {
        for (CraftCase c : CASES) {
            XpQuestTracking.register(spec(c.questId()));
        }

        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        ServerPlayer other = ctx.makeMockServerPlayerInLevel();

        // Crafting an unrelated item must not complete any Batch 1 quest.
        player.awardStat(Stats.ITEM_CRAFTED.get(Items.STICK), 5);
        XpQuestTracking.reconcile(player);
        for (CraftCase c : CASES) {
            ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(c.questId()),
                    c.questId() + " must stay incomplete for unrelated craft");
        }

        // Crafting each target item completes only its own quest for the acting player.
        for (CraftCase c : CASES) {
            Item item = BuiltInRegistries.ITEM.getOptional(Identifier.parse(c.itemId())).orElseThrow(
                    () -> new IllegalStateException("Missing item " + c.itemId()));
            player.awardStat(Stats.ITEM_CRAFTED.get(item), 1);
            XpQuestTracking.reconcile(player);
            XpQuestTracking.reconcile(other);
            ctx.assertTrue(KnowledgeRuntime.state(player).questComplete(c.questId()),
                    c.questId() + " must complete when " + c.itemId() + " is crafted");
            ctx.assertTrue(!KnowledgeRuntime.state(other).questComplete(c.questId()),
                    c.questId() + " must stay isolated from other players");
        }

        ctx.succeed();
    }
}
