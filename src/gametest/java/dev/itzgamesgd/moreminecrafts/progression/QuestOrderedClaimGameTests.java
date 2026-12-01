package dev.itzgamesgd.moreminecrafts.progression;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;

/** Ordered claiming and item rewards in the claim transaction (OWNER_DECISIONS sections Y to Z8). */
public final class QuestOrderedClaimGameTests {
    private static XpQuestCatalogData.Spec activate(String id) {
        XpQuestCatalogData.Spec spec = XpQuestCatalogData.catalog().quests().stream()
                .filter(q -> q.id().equals(id)).findFirst().orElseThrow();
        XpQuestTracking.register(spec);
        return spec;
    }

    private static void complete(ServerPlayer player, String id) {
        KnowledgeRuntime.updateState(player, KnowledgeRuntime.state(player).completeQuest(id));
    }

    /** Marks a quest and all its ancestors complete and claimed, as if claimed in order earlier. */
    private static void claimAncestors(ServerPlayer player, String id, java.util.Set<String> done) {
        for (String parent : QuestOrder.current().parents(id)) {
            if (!done.add(parent)) continue;
            claimAncestors(player, parent, done);
            var state = KnowledgeRuntime.state(player).completeQuest(parent);
            KnowledgeRuntime.updateState(player, state.claimQuest(parent));
        }
    }

    private static int count(ServerPlayer player, net.minecraft.world.item.Item item) {
        int total = 0;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            var stack = player.getInventory().getItem(slot);
            if (stack.is(item)) total += stack.getCount();
        }
        return total;
    }

    @GameTest
    public void aChildIsLockedUntilItsParentIsClaimedThenClaimsInOrder(GameTestHelper ctx) {
        activate("xpq.min.first_logs");
        activate("xpq.cft.first_pickaxe");
        ServerPlayer player = ExactXpTransactionGameTests.survival(ctx);
        complete(player, "xpq.cft.first_pickaxe"); // progress accumulates even though the parent is unclaimed
        complete(player, "xpq.min.first_logs");
        ctx.assertTrue(QuestProgressService.claim(player, "xpq.cft.first_pickaxe") == QuestProgressService.ClaimResult.LOCKED,
                "child refused while the parent is unclaimed");
        ctx.assertTrue(RawXp.available(player) == 0, "a refused claim grants nothing");
        ctx.assertTrue(QuestProgressService.claim(player, "xpq.min.first_logs") == QuestProgressService.ClaimResult.CLAIMED,
                "the root claims");
        ctx.assertTrue(QuestProgressService.claim(player, "xpq.cft.first_pickaxe") == QuestProgressService.ClaimResult.CLAIMED,
                "the child claims once the parent is claimed");
        ctx.assertTrue(RawXp.available(player) == 400 + 400, "exact XP of both quests: " + RawXp.available(player));
        ctx.succeed();
    }

    @GameTest
    public void aChapterOpensOnlyAfterThePreviousClearQuestIsClaimed(GameTestHelper ctx) {
        activate("xpq.dim.enter_nether");
        ServerPlayer player = ExactXpTransactionGameTests.survival(ctx);
        complete(player, "xpq.dim.enter_nether");
        ctx.assertTrue(QuestProgressService.claim(player, "xpq.dim.enter_nether") == QuestProgressService.ClaimResult.LOCKED,
                "chapter 2 is closed while chapter 1's clear quest is unclaimed");
        var state = KnowledgeRuntime.state(player).completeQuest("xpq.min.first_diamond");
        KnowledgeRuntime.updateState(player, state.claimQuest("xpq.min.first_diamond"));
        ctx.assertTrue(QuestProgressService.claim(player, "xpq.dim.enter_nether") == QuestProgressService.ClaimResult.CLAIMED,
                "the chapter opens once the clear quest is claimed");
        ctx.succeed();
    }

    @GameTest
    public void itemRewardsAreGrantedWithTheXpAndRolledBackOnFailure(GameTestHelper ctx) {
        activate("xpq.min.first_diamond");
        ServerPlayer player = ExactXpTransactionGameTests.survival(ctx);
        claimAncestors(player, "xpq.min.first_diamond", new java.util.HashSet<>());
        complete(player, "xpq.min.first_diamond");
        QuestProgressService.claimFailureInjectionForTests = () -> { throw new IllegalStateException("injected"); };
        QuestProgressService.ClaimResult failed;
        try {
            failed = QuestProgressService.claim(player, "xpq.min.first_diamond");
        } finally {
            QuestProgressService.claimFailureInjectionForTests = null;
        }
        ctx.assertTrue(failed == QuestProgressService.ClaimResult.INVALID_STATE
                && !KnowledgeRuntime.state(player).questClaimed("xpq.min.first_diamond")
                && RawXp.available(player) == 0 && count(player, Items.DIAMOND) == 0, "a failed claim changes nothing");
        ctx.assertTrue(QuestProgressService.claim(player, "xpq.min.first_diamond") == QuestProgressService.ClaimResult.CLAIMED,
                "the retry claims");
        ctx.assertTrue(RawXp.available(player) == 4_000, "clear reward XP: " + RawXp.available(player));
        ctx.assertTrue(count(player, Items.DIAMOND) == 3 && count(player, Items.LAPIS_LAZULI) == 32,
                "diamonds and lapis were granted");
        ctx.assertTrue(QuestProgressService.claim(player, "xpq.min.first_diamond") == QuestProgressService.ClaimResult.ALREADY_CLAIMED
                && count(player, Items.DIAMOND) == 3, "items are never granted twice");
        ctx.succeed();
    }

    @GameTest
    public void rewardsThatDoNotFitAreDroppedAtThePlayersFeet(GameTestHelper ctx) {
        activate("xpq.min.first_diamond");
        ServerPlayer player = ExactXpTransactionGameTests.survival(ctx);
        claimAncestors(player, "xpq.min.first_diamond", new java.util.HashSet<>());
        complete(player, "xpq.min.first_diamond");
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++)
            player.getInventory().setItem(slot, new net.minecraft.world.item.ItemStack(Items.COBBLESTONE, 64));
        ctx.assertTrue(QuestProgressService.claim(player, "xpq.min.first_diamond") == QuestProgressService.ClaimResult.CLAIMED,
                "a full inventory does not block the claim");
        var nearby = player.level().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                player.getBoundingBox().inflate(4));
        ctx.assertTrue(nearby.stream().anyMatch(e -> e.getItem().is(Items.DIAMOND)), "the overflow was dropped");
        ctx.succeed();
    }
}
