package dev.itzgamesgd.moreminecrafts.progression;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

/** Chapter 3 E1 (엔드 게이트웨이): the vanilla advancement {@code end/enter_end_gateway} is the tracker. */
public final class QuestChapterThreeEndGatewayGameTests {
    private static final String QUEST = "xpq.dim.gateway";

    private static void award(ServerPlayer player, String advancement) {
        var holder = player.level().getServer().getAdvancements().get(Identifier.parse(advancement));
        if (holder == null) throw new IllegalStateException("unknown advancement " + advancement);
        var progress = player.getAdvancements().getOrStartProgress(holder);
        for (String criterion : java.util.List.copyOf((java.util.Collection<String>) progress.getRemainingCriteria()))
            player.getAdvancements().award(holder, criterion);
    }

    @GameTest
    public void enteringTheEndGatewayCompletesTheGatewayQuest(GameTestHelper ctx) {
        var spec = XpQuestCatalogData.catalog().quests().stream().filter(q -> q.id().equals(QUEST)).findFirst().orElseThrow();
        XpQuestTracking.register(spec);
        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(QUEST), "starts incomplete");
        // The advancement is granted by the vanilla gateway trigger; reconcile must read it.
        award(player, "minecraft:end/enter_end_gateway");
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(KnowledgeRuntime.state(player).questComplete(QUEST), "the vanilla advancement completes the quest");
        ctx.succeed();
    }
}
