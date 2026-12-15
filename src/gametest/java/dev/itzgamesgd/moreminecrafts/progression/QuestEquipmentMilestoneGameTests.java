package dev.itzgamesgd.moreminecrafts.progression;

import dev.itzgamesgd.moreminecrafts.registry.ModItems;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import dev.itzgamesgd.moreminecrafts.accessory.AccessoryDefinition;
import dev.itzgamesgd.moreminecrafts.accessory.AccessoryLoadout;
import dev.itzgamesgd.moreminecrafts.accessory.AccessorySlotRules;
import dev.itzgamesgd.moreminecrafts.equipment.EquipmentAttachments;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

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
    private static ItemStack accessoryStack(AccessoryDefinition definition) {
        return new ItemStack(BuiltInRegistries.ITEM.getOptional(Identifier.parse("moreminecrafts:" + definition.registryId()))
                .orElseThrow(() -> new IllegalStateException("Missing accessory item " + definition.registryId())));
    }

    @GameTest
    public void accessoryAllCountsTwelveDistinctAccessoriesHeldOrEquipped(GameTestHelper ctx) {
        String id = "xpq.eqp.accessory_all";
        XpQuestTracking.register(spec(id));
        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        ServerPlayer other = ctx.makeMockServerPlayerInLevel();
        List<AccessoryDefinition> all = AccessoryDefinition.ALL;
        ctx.assertTrue(all.size() >= 12, "at least twelve accessory types exist, found " + all.size());

        // Ten distinct accessories in the inventory, the same one twice counting once.
        for (int i = 0; i < 10; i++) player.getInventory().setItem(i, accessoryStack(all.get(i)));
        player.getInventory().setItem(10, accessoryStack(all.get(0)));
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(KnowledgeRuntime.state(player).questProgress(id) == 10
                && !KnowledgeRuntime.state(player).questComplete(id), id + " counts distinct accessories only");

        // The eleventh is equipped in its category slot; the twelfth is held.
        ItemStack worn = accessoryStack(all.get(10));
        int slot = AccessorySlotRules.slotFor(worn);
        player.setAttached(EquipmentAttachments.ACCESSORIES, AccessoryLoadout.empty().with(slot, worn));
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(KnowledgeRuntime.state(player).questProgress(id) == 11, "an equipped accessory counts too");

        player.getInventory().setItem(11, accessoryStack(all.get(11)));
        XpQuestTracking.reconcile(player);
        XpQuestTracking.reconcile(other);
        ResearchProgressState done = KnowledgeRuntime.state(player);
        ctx.assertTrue(done.questComplete(id), id + " completes at twelve distinct accessories");
        ctx.assertTrue(KnowledgeRuntime.state(other).questProgress(id) == 0, id + " stays isolated per player");

        // Dropping everything never revokes the record.
        for (int i = 0; i < 12; i++) player.getInventory().setItem(i, ItemStack.EMPTY);
        XpQuestTracking.reconcile(player);
        ctx.assertTrue(KnowledgeRuntime.state(player).questComplete(id), "the record survives dropping the accessories");
        ctx.succeed();
    }
}
