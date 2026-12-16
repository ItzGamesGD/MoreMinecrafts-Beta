package dev.itzgamesgd.moreminecrafts.progression;

import dev.itzgamesgd.moreminecrafts.registry.ModItems;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Automated gate for the former pending-tracker quests that gained an evidence source:
 * {@code xpq.min.all_wood} (logs and stems mined), {@code xpq.eqp.first_t2_core},
 * {@code xpq.eqp.t2_cores_3}, and {@code xpq.eqp.all_t2_cores} (distinct T2 cores ever held in the direct inventory).
 */
public final class QuestPendingTechGameTests {
    private static final List<String> WOODS = List.of(
            "minecraft:oak_log", "minecraft:spruce_log", "minecraft:birch_log", "minecraft:jungle_log",
            "minecraft:acacia_log", "minecraft:dark_oak_log", "minecraft:mangrove_log", "minecraft:cherry_log",
            "minecraft:pale_oak_log", "minecraft:crimson_stem", "minecraft:warped_stem");

    private static XpQuestCatalogData.Spec spec(String id) {
        return XpQuestCatalogData.catalog().quests().stream()
                .filter(q -> q.id().equals(id)).findFirst().orElseThrow();
    }

    private static void mine(ServerPlayer player, String blockId) {
        var block = BuiltInRegistries.BLOCK.getOptional(Identifier.parse(blockId)).orElseThrow(
                () -> new IllegalStateException("Missing block " + blockId));
        player.awardStat(Stats.BLOCK_MINED.get(block), 1);
    }

    @GameTest
    public void allWoodNeedsEveryLogAndStemType(GameTestHelper ctx) {
        String id = "xpq.min.all_wood";
        XpQuestTracking.register(spec(id));
        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        ServerPlayer other = ctx.makeMockServerPlayerInLevel();

        // Mining the same log type repeatedly must not count as a second type.
        for (int i = 0; i < 5; i++) mine(player, WOODS.get(0));
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(KnowledgeRuntime.state(player).questProgress(id) == 1, id + " counts distinct types only");

        for (int i = 1; i < 10; i++) mine(player, WOODS.get(i));
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(KnowledgeRuntime.state(player).questProgress(id) == 10
                && !KnowledgeRuntime.state(player).questComplete(id), id + " incomplete at 10 of 11 types");

        mine(player, WOODS.get(10));
        XpQuestTracking.reconcile(player);
        XpQuestTracking.reconcile(other);
        ResearchProgressState done = KnowledgeRuntime.state(player);
        ctx.assertTrue(done.questComplete(id), id + " completes at all 11 types");
        ctx.assertTrue(KnowledgeRuntime.state(other).questProgress(id) == 0, id + " stays isolated per player");
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(KnowledgeRuntime.state(player).equals(done), id + " reconciliation is idempotent");
        ctx.succeed();
    }

    @GameTest
    public void t2CoresRecordFirstHoldingAndNeverRevoke(GameTestHelper ctx) {
        String first = "xpq.eqp.first_t2_core";
        String three = "xpq.eqp.t2_cores_3";
        String all = "xpq.eqp.all_t2_cores";
        XpQuestTracking.register(spec(first));
        XpQuestTracking.register(spec(three));
        XpQuestTracking.register(spec(all));
        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        ServerPlayer other = ctx.makeMockServerPlayerInLevel();

        XpQuestTracking.reconcile(player);
        ctx.assertTrue(KnowledgeRuntime.state(player).questProgress(first) == 0, "no core, no progress");

        // The same core twice is one distinct core; holding it records it.
        player.getInventory().setItem(0, new ItemStack(ModItems.ANCIENT_HEART));
        player.getInventory().setItem(1, new ItemStack(ModItems.ANCIENT_HEART));
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(KnowledgeRuntime.state(player).questComplete(first), first + " completes on the first core");
        ctx.assertTrue(KnowledgeRuntime.state(player).questProgress(three) == 1
                && !KnowledgeRuntime.state(player).questComplete(three), three + " counts distinct cores only");

        // Dropping the core does not revoke the record.
        player.getInventory().setItem(0, ItemStack.EMPTY);
        player.getInventory().setItem(1, ItemStack.EMPTY);
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(KnowledgeRuntime.state(player).questProgress(three) == 1, "record survives dropping the core");

        // Non-core items never count.
        player.getInventory().setItem(2, new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse("minecraft:diamond"))));
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(KnowledgeRuntime.state(player).questProgress(three) == 1, "ordinary items do not count");

        // Two more distinct cores complete the three-core quest, while all_t2_cores stays at 3/5.
        for (Item core : List.of(ModItems.EYE_OF_TYPHOON, ModItems.HEART_OF_THUNDER)) {
            player.getInventory().setItem(3, new ItemStack(core));
            XpQuestTracking.reconcile(player);
        }
        ctx.assertTrue(KnowledgeRuntime.state(player).questComplete(three), three + " completes at three distinct cores");
        ctx.assertTrue(KnowledgeRuntime.state(player).questProgress(all) == 3
                && !KnowledgeRuntime.state(player).questComplete(all), all + " incomplete at 3 of 5 cores");

        // Burning Heart (Forgemaster) and Heart of Currents (Sea Dragon) complete all_t2_cores.
        for (Item core : List.of(ModItems.BURNING_HEART, ModItems.HEART_OF_CURRENTS)) {
            player.getInventory().setItem(3, new ItemStack(core));
            XpQuestTracking.reconcile(player);
        }
        XpQuestTracking.reconcile(other);
        ResearchProgressState done = KnowledgeRuntime.state(player);
        ctx.assertTrue(spec(all).registered() && done.questComplete(all), all + " completes at all 5 distinct cores");
        ctx.assertTrue(KnowledgeRuntime.state(other).questProgress(first) == 0
                && KnowledgeRuntime.state(other).questProgress(all) == 0, "cores stay isolated per player");
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(KnowledgeRuntime.state(player).equals(done), "reconciliation is idempotent");
        ctx.succeed();
    }
}
