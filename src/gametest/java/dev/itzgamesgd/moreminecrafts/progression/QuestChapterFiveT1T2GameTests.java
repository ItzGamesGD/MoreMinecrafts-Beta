package dev.itzgamesgd.moreminecrafts.progression;

import dev.itzgamesgd.moreminecrafts.enhancement.EnhancementOperation;
import dev.itzgamesgd.moreminecrafts.registry.ModDataComponents;
import dev.itzgamesgd.moreminecrafts.registry.ModItems;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

/**
 * Automated gate for Chapter 5 T1 (xpq.eqp.t2_plus5) and T2 (xpq.eqp.t2_enchant_nodes_3)
 * per OWNER_DECISIONS section Z15.
 */
public final class QuestChapterFiveT1T2GameTests {
    private static final String T1 = "xpq.eqp.t2_plus5";
    private static final String T2 = "xpq.eqp.t2_enchant_nodes_3";
    private static final String T1_COUNTER = "t2_enhance_reached_5";
    private static final String T2_COUNTER = "t2_enchant_tree_purchases";

    private static XpQuestCatalogData.Spec spec(String id) {
        return XpQuestCatalogData.catalog().quests().stream()
                .filter(q -> q.id().equals(id))
                .findFirst()
                .orElseThrow();
    }

    @GameTest
    public void t1EnhancementReachesPlus5OnT2WeaponOnlyAndPersists(GameTestHelper ctx) {
        XpQuestTracking.register(spec(T1));

        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        ServerPlayer other = ctx.makeMockServerPlayerInLevel();
        ServerPlayer broke = ctx.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        broke.setGameMode(GameType.SURVIVAL);
        player.giveExperiencePoints(50_000);

        XpQuestTracking.reconcile(player);
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(T1)
                && QuestRules.counter(KnowledgeRuntime.state(player), T1_COUNTER) == 0,
                "T1 starts incomplete");

        // Non-T2 weapon reaching +5 must NOT complete T1.
        ItemStack diamondSword = new ItemStack(Items.DIAMOND_SWORD);
        ItemStack stones = new ItemStack(ModItems.ENHANCEMENT_STONE, 64);
        for (int i = 1; i <= 5; i++) {
            ctx.assertTrue(EnhancementOperation.apply(player, diamondSword, stones), "diamond sword +" + i);
        }
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(T1)
                && QuestRules.counter(KnowledgeRuntime.state(player), T1_COUNTER) == 0,
                "non-T2 weapon +5 must not complete T1");

        // Failed enhancement on T2 weapon (no XP / no stones) must NOT count.
        ItemStack t2Sword = new ItemStack(ModItems.WIND_SWORD);
        t2Sword.set(ModDataComponents.ENHANCEMENT_LEVEL, 4);
        ctx.assertTrue(!EnhancementOperation.apply(broke, t2Sword, new ItemStack(ModItems.ENHANCEMENT_STONE, 64)),
                "insufficient XP enhancement rejected");
        ctx.assertTrue(!EnhancementOperation.apply(player, t2Sword, ItemStack.EMPTY),
                "missing material enhancement rejected");
        ctx.assertTrue(QuestRules.counter(KnowledgeRuntime.state(broke), T1_COUNTER) == 0
                && QuestRules.counter(KnowledgeRuntime.state(player), T1_COUNTER) == 0,
                "failed enhancement never sets T1 counter");

        // T2 weapon enhanced from +0 to +4 stays incomplete.
        ItemStack freshT2 = new ItemStack(ModItems.WIND_SWORD);
        ItemStack t2Stones = new ItemStack(ModItems.ENHANCEMENT_STONE, 64);
        for (int i = 1; i <= 4; i++) {
            ctx.assertTrue(EnhancementOperation.apply(player, freshT2, t2Stones), "wind sword +" + i);
        }
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(T1)
                && KnowledgeRuntime.state(player).questProgress(T1) == 0,
                "T1 stays incomplete at +4");

        // Reaching +5 completes T1 for player only.
        ctx.assertTrue(EnhancementOperation.apply(player, freshT2, t2Stones), "wind sword +5");
        XpQuestTracking.reconcile(player);
        XpQuestTracking.reconcile(other);
        ResearchProgressState settled = KnowledgeRuntime.state(player);
        ctx.assertTrue(settled.questComplete(T1) && settled.questProgress(T1) == 1,
                "T1 completes when T2 weapon reaches +5");
        ctx.assertTrue(!KnowledgeRuntime.state(other).questComplete(T1),
                "T1 stays isolated from other players");

        // Removing enhancement level from the weapon never revokes T1 completion.
        freshT2.remove(ModDataComponents.ENHANCEMENT_LEVEL);
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(KnowledgeRuntime.state(player).questComplete(T1)
                && KnowledgeRuntime.state(player).equals(settled),
                "T1 stays complete and idempotent after weapon enhancement is reverted");

        ctx.succeed();
    }

    @GameTest
    public void t2EnchantNodesCumulateAcrossT2WeaponsOnly(GameTestHelper ctx) {
        XpQuestTracking.register(spec(T2));

        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        ServerPlayer other = ctx.makeMockServerPlayerInLevel();
        ServerPlayer broke = ctx.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        broke.setGameMode(GameType.SURVIVAL);
        player.giveExperiencePoints(20_000);

        XpQuestTracking.reconcile(player);
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(T2)
                && QuestRules.counter(KnowledgeRuntime.state(player), T2_COUNTER) == 0,
                "T2 starts incomplete");

        // Non-T2 equipment purchase must NOT increment t2_enchant_tree_purchases.
        ItemStack diamondSword = new ItemStack(Items.DIAMOND_SWORD);
        ctx.assertTrue(T1Operations.purchase(player, diamondSword, "minecraft:sharpness"),
                "diamond sword Sharpness I succeeds");
        ctx.assertTrue(QuestRules.counter(KnowledgeRuntime.state(player), T2_COUNTER) == 0,
                "non-T2 purchase must not count for T2");

        // Failed purchases on T2 weapon must NOT increment counter.
        ItemStack windSword = new ItemStack(ModItems.WIND_SWORD);
        ctx.assertTrue(!T1Operations.purchase(player, windSword, "minecraft:mending"),
                "prerequisite failure rejected");
        ctx.assertTrue(!T1Operations.purchase(player, windSword, "minecraft:efficiency"),
                "wrong tree rejected");
        ctx.assertTrue(!T1Operations.purchase(broke, new ItemStack(ModItems.WIND_SWORD), "minecraft:sharpness"),
                "insufficient XP rejected");
        ctx.assertTrue(QuestRules.counter(KnowledgeRuntime.state(player), T2_COUNTER) == 0
                && QuestRules.counter(KnowledgeRuntime.state(broke), T2_COUNTER) == 0,
                "failed purchases never increment T2 counter");

        // Purchase 1 & 2 on Wind Sword -> incomplete with progress 1, then 2.
        ctx.assertTrue(T1Operations.purchase(player, windSword, "minecraft:sharpness"), "T2 purchase 1");
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(T2)
                && KnowledgeRuntime.state(player).questProgress(T2) == 1,
                "T2 incomplete at 1 purchase");

        ctx.assertTrue(T1Operations.purchase(player, windSword, "minecraft:sharpness"), "T2 purchase 2");
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(T2)
                && KnowledgeRuntime.state(player).questProgress(T2) == 2,
                "T2 incomplete at 2 purchases");

        // Purchase 3 on a different T2 weapon (Wind Bow) -> cumulative 3 -> completes T2.
        ItemStack windBow = new ItemStack(ModItems.WIND_ARCHERS_BOW);
        ctx.assertTrue(T1Operations.purchase(player, windBow, "minecraft:power"), "T2 purchase 3 on second T2 weapon");
        XpQuestTracking.reconcile(player);
        XpQuestTracking.reconcile(other);

        ResearchProgressState settled = KnowledgeRuntime.state(player);
        ctx.assertTrue(settled.questComplete(T2) && settled.questProgress(T2) == 3,
                "T2 completes at 3 cumulative T2 weapon node purchases");
        ctx.assertTrue(!KnowledgeRuntime.state(other).questComplete(T2),
                "T2 stays isolated from other players");

        // Re-reconciling causes no state change.
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(KnowledgeRuntime.state(player).equals(settled),
                "T2 reconciliation must be idempotent");

        ctx.succeed();
    }
}
