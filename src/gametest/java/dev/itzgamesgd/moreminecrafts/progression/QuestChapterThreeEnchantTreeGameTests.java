package dev.itzgamesgd.moreminecrafts.progression;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

/**
 * Chapter 3 Y6 (인챈트 다섯): verifies {@link T1Operations#purchase} increments
 * {@code enchant_tree_purchases} only on successful purchases and completes Y6 at 5 purchases.
 */
public final class QuestChapterThreeEnchantTreeGameTests {
    private static final String QUEST = "xpq.grw.tree_nodes_5";
    private static final String COUNTER = "enchant_tree_purchases";

    @GameTest
    public void successfulEnchantTreePurchasesCountCumulativelyAndCompleteY6(GameTestHelper ctx) {
        var spec = XpQuestCatalogData.catalog().quests().stream().filter(q -> q.id().equals(QUEST)).findFirst().orElseThrow();
        XpQuestTracking.register(spec);
        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.giveExperiencePoints(10_000);
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(QUEST), "starts incomplete");
        ctx.assertTrue(QuestRules.counter(KnowledgeRuntime.state(player), COUNTER) == 0, "counter starts at 0");

        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        ctx.assertTrue(!T1Operations.purchase(player, sword, "minecraft:mending"), "prerequisite failure rejected");
        ctx.assertTrue(!T1Operations.purchase(player, sword, "minecraft:efficiency"), "wrong equipment tree rejected");
        ServerPlayer broke = ctx.makeMockServerPlayerInLevel();
        broke.setGameMode(GameType.SURVIVAL);
        ctx.assertTrue(!T1Operations.purchase(broke, new ItemStack(Items.DIAMOND_SWORD), "minecraft:sharpness"),
                "insufficient XP rejected");
        ctx.assertTrue(QuestRules.counter(KnowledgeRuntime.state(player), COUNTER) == 0,
                "failed purchases do not increment counter");
        ctx.assertTrue(QuestRules.counter(KnowledgeRuntime.state(broke), COUNTER) == 0,
                "failed purchase on broke player does not increment counter");

        ctx.assertTrue(T1Operations.purchase(player, sword, "minecraft:sharpness"), "purchase 1: Sharpness I");
        ctx.assertTrue(T1Operations.purchase(player, sword, "minecraft:sharpness"), "purchase 2: Sharpness II");
        ctx.assertTrue(T1Operations.purchase(player, sword, "minecraft:sharpness"), "purchase 3: Sharpness III");
        ctx.assertTrue(T1Operations.purchase(player, sword, "minecraft:fire_aspect"), "purchase 4: Fire Aspect I");
        ctx.assertTrue(QuestRules.counter(KnowledgeRuntime.state(player), COUNTER) == 4, "4 successful purchases recorded");
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(QUEST), "stays incomplete at 4 purchases");

        ItemStack pickaxe = new ItemStack(Items.DIAMOND_PICKAXE);
        ctx.assertTrue(T1Operations.purchase(player, pickaxe, "minecraft:efficiency"), "purchase 5: Efficiency I");
        ctx.assertTrue(QuestRules.counter(KnowledgeRuntime.state(player), COUNTER) == 5, "5th purchase recorded");

        XpQuestTracking.reconcile(player);
        ctx.assertTrue(KnowledgeRuntime.state(player).questComplete(QUEST), "completes at 5 successful purchases");
        ResearchProgressState settled = KnowledgeRuntime.state(player);
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(KnowledgeRuntime.state(player) == settled, "reconciles idempotently");
        ctx.succeed();
    }
}
