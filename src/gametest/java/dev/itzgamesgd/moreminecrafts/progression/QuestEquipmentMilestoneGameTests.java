package dev.itzgamesgd.moreminecrafts.progression;

import dev.itzgamesgd.moreminecrafts.registry.ModItems;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Automated gate for {@code xpq.eqp.t2_plus15}, {@code xpq.eqp.t2_plus20} (T2 weapon enhancement milestones,
 * recorded once and never revoked) and {@code xpq.eqp.accessory_full} (all five accessory slots equipped).
 */
public final class QuestEquipmentMilestoneGameTests {
    private static XpQuestCatalogData.Spec spec(String id) {
        return XpQuestCatalogData.catalog().quests().stream()
                .filter(q -> q.id().equals(id)).findFirst().orElseThrow();
    }

    @GameTest
    public void t2EnhancementMilestonesCountOnT2WeaponsOnly(GameTestHelper ctx) {
        String p15 = "xpq.eqp.t2_plus15";
        String p20 = "xpq.eqp.t2_plus20";
        XpQuestTracking.register(spec(p15));
        XpQuestTracking.register(spec(p20));
        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        ServerPlayer other = ctx.makeMockServerPlayerInLevel();

        // A non-T2 weapon at +20 counts for neither quest.
        XpQuestHooks.enhancementApplied(player, new ItemStack(Items.DIAMOND_SWORD), 20);
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(p15)
                && !KnowledgeRuntime.state(player).questComplete(p20), "non-T2 weapon must not complete T2 milestones");

        ItemStack sword = new ItemStack(ModItems.WIND_SWORD);
        XpQuestHooks.enhancementApplied(player, sword, 14);
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(p15), p15 + " stays incomplete at +14");

        XpQuestHooks.enhancementApplied(player, sword, 15);
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(KnowledgeRuntime.state(player).questComplete(p15), p15 + " completes at +15");
        ctx.assertTrue(!KnowledgeRuntime.state(player).questComplete(p20), p20 + " stays incomplete at +15");

        XpQuestHooks.enhancementApplied(player, sword, 20);
        XpQuestTracking.reconcile(player);
        XpQuestTracking.reconcile(other);
        ResearchProgressState done = KnowledgeRuntime.state(player);
        ctx.assertTrue(done.questComplete(p20), p20 + " completes at +20");
        ctx.assertTrue(!KnowledgeRuntime.state(other).questComplete(p15)
                && !KnowledgeRuntime.state(other).questComplete(p20), "milestones stay isolated per player");
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(KnowledgeRuntime.state(player).equals(done), "reconciliation is idempotent");
        ctx.succeed();
    }

    @GameTest
    public void accessoryFullNeedsAllFiveSlots(GameTestHelper ctx) {
        String id = "xpq.eqp.accessory_full";
        XpQuestTracking.register(spec(id));
        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        ServerPlayer other = ctx.makeMockServerPlayerInLevel();

        XpQuestHooks.accessoryEquipped(player, 4);
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(KnowledgeRuntime.state(player).questProgress(id) == 4
                && !KnowledgeRuntime.state(player).questComplete(id), id + " incomplete with four slots");

        XpQuestHooks.accessoryEquipped(player, 5);
        XpQuestTracking.reconcile(player);
        XpQuestTracking.reconcile(other);
        ResearchProgressState done = KnowledgeRuntime.state(player);
        ctx.assertTrue(done.questComplete(id), id + " completes with five slots");
        ctx.assertTrue(KnowledgeRuntime.state(other).questProgress(id) == 0, id + " stays isolated per player");

        // Unequipping later never revokes the record.
        XpQuestHooks.accessoryEquipped(player, 1);
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(KnowledgeRuntime.state(player).equals(done), id + " is idempotent and never revoked");
        ctx.succeed();
    }
}
