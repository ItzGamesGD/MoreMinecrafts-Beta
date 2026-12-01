package dev.itzgamesgd.moreminecrafts.progression;

import net.minecraft.server.level.ServerPlayer;

/** Server-authoritative progress and one-time raw-XP claims. */
public final class QuestProgressService {
    /** Appended values keep existing client ordinal mapping stable. */
    public enum ClaimResult { CLAIMED, UNKNOWN_QUEST, INCOMPLETE, ALREADY_CLAIMED, UNAVAILABLE, INVALID_STATE, LOCKED }
    /** GameTest seam: runs after the claimed flag is recorded and before the XP grant. */
    static volatile Runnable claimFailureInjectionForTests;
    private QuestProgressService() {}

    public static void recordProgress(ServerPlayer player, String questId, int amount) {
        QuestDefinition quest = QuestCatalog.byId(questId);
        if (quest == null || amount <= 0) return;
        ResearchProgressState before = KnowledgeRuntime.state(player);
        ResearchProgressState after = QuestRules.addProgress(before, quest, amount);
        if (after != before) KnowledgeRuntime.updateState(player, after);
    }

    /**
     * Claim-once transaction on the server thread: check, record claimed, grant exact raw XP.
     * If the grant fails, the claimed flag and all XP fields are restored before returning.
     */
    public static ClaimResult claim(ServerPlayer player, String questId) {
        QuestDefinition quest = QuestCatalog.byId(questId);
        if (quest == null) return ClaimResult.UNKNOWN_QUEST;
        if (!player.isAlive() || player.hasDisconnected()) return ClaimResult.UNAVAILABLE;
        var server = player.level().getServer();
        if (server == null || !server.isSameThread()) return ClaimResult.INVALID_STATE;
        ResearchProgressState before = KnowledgeRuntime.state(player);
        if (before.questClaimed(questId)) return ClaimResult.ALREADY_CLAIMED;
        if (!QuestRules.canClaim(before, quest)) return ClaimResult.INCOMPLETE;
        // Ordered claiming: progress accumulates, but a parent quest or the previous chapter must be claimed first.
        if (QuestOrder.current().lock(questId, before::questClaimed) != QuestOrder.Lock.NONE) return ClaimResult.LOCKED;
        java.util.List<net.minecraft.world.item.ItemStack> items = rewardItems(questId);
        if (items == null) return ClaimResult.INVALID_STATE; // unknown reward item: nothing is changed
        RawXp.Snapshot xpBefore = RawXp.Snapshot.of(player);
        // Mark first on the single server thread; duplicate client requests observe the claim.
        KnowledgeRuntime.updateState(player, QuestRules.claim(before, quest));
        try {
            Runnable injection = claimFailureInjectionForTests;
            if (injection != null) injection.run();
            RawXp.grant(player, quest.rewardRawXp());
            giveItems(player, items); // last: the XP grant above is the only step that can still fail
            return ClaimResult.CLAIMED;
        } catch (RuntimeException failure) {
            xpBefore.restore(player);
            KnowledgeRuntime.updateState(player, before);
            return ClaimResult.INVALID_STATE;
        }
    }

    /** Resolves a quest's item rewards, or null if any item id is unknown. Empty when the quest has none. */
    static java.util.List<net.minecraft.world.item.ItemStack> rewardItems(String questId) {
        var spec = XpQuestCatalogData.catalog().quests().stream().filter(q -> q.id().equals(questId)).findFirst().orElse(null);
        if (spec == null || spec.itemRewards().isEmpty()) return java.util.List.of();
        java.util.List<net.minecraft.world.item.ItemStack> stacks = new java.util.ArrayList<>();
        for (XpQuestCatalogData.ItemReward reward : spec.itemRewards()) {
            var item = net.minecraft.core.registries.BuiltInRegistries.ITEM
                    .getOptional(net.minecraft.resources.Identifier.parse(reward.item()));
            if (item.isEmpty()) return null;
            stacks.add(new net.minecraft.world.item.ItemStack(item.get(), reward.count()));
        }
        return stacks;
    }

    /** Items go into the inventory; whatever does not fit is dropped at the player's feet. */
    static void giveItems(ServerPlayer player, java.util.List<net.minecraft.world.item.ItemStack> items) {
        for (net.minecraft.world.item.ItemStack stack : items) {
            net.minecraft.world.item.ItemStack remaining = stack.copy();
            player.getInventory().add(remaining);
            if (!remaining.isEmpty()) player.spawnAtLocation((net.minecraft.server.level.ServerLevel) player.level(), remaining);
        }
    }
}
