package dev.itzgamesgd.moreminecrafts.client;

import dev.itzgamesgd.moreminecrafts.network.ProgressionSyncRequestPayload;
import dev.itzgamesgd.moreminecrafts.network.QuestClaimRequestPayload;
import dev.itzgamesgd.moreminecrafts.network.ResearchPurchaseRequestPayload;
import dev.itzgamesgd.moreminecrafts.progression.ProgressionScreenData;
import dev.itzgamesgd.moreminecrafts.progression.ProgressionPurchaseGate;
import dev.itzgamesgd.moreminecrafts.progression.ProgressionPurchasePolicy;
import dev.itzgamesgd.moreminecrafts.progression.RawXp;
import dev.itzgamesgd.moreminecrafts.progression.ResearchMaterials;
import dev.itzgamesgd.moreminecrafts.progression.ResearchProgressState;
import java.util.Map;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;

/** Read-only screen data and validated request helpers for future progression screens. */
public final class ProgressionClientApi {
    private static int revision = -1;
    private static Map<String,Integer> values = Map.of();
    private static String lastAction = "";
    private static int lastActionResult = -1;
    private static final dev.itzgamesgd.moreminecrafts.progression.QuestClaimGate CLAIM_GATE = new dev.itzgamesgd.moreminecrafts.progression.QuestClaimGate();
    private static final ProgressionPurchaseGate PURCHASE_GATE = new ProgressionPurchaseGate();
    private ProgressionClientApi() {}

    static synchronized void replace(int nextRevision, Map<String,Integer> next) {
        var updated = dev.itzgamesgd.moreminecrafts.progression.ProgressionSyncRules.snapshot(
                revision, values, nextRevision, next);
        revision = updated.revision();
        values = updated.values();
        CLAIM_GATE.synchronizedState(values);
        PURCHASE_GATE.synchronizedAt(revision);
    }
    static synchronized boolean apply(int nextRevision, Map<String,Integer> changes) {
        var updated = dev.itzgamesgd.moreminecrafts.progression.ProgressionSyncRules.delta(
                revision, values, nextRevision, changes);
        if (updated.status() == dev.itzgamesgd.moreminecrafts.progression.ProgressionSyncRules.Status.NEED_SNAPSHOT)
            return false;
        if (updated.status() == dev.itzgamesgd.moreminecrafts.progression.ProgressionSyncRules.Status.APPLIED) {
            for (String id : dev.itzgamesgd.moreminecrafts.progression.QuestClaimGate.newCompletions(values, changes)) {
                var quest = dev.itzgamesgd.moreminecrafts.progression.QuestCatalog.byId(id);
                if (quest != null) net.minecraft.client.gui.components.toasts.SystemToast.add(
                        Minecraft.getInstance().gui.toastManager(),
                        new net.minecraft.client.gui.components.toasts.SystemToast.SystemToastId(),
                        net.minecraft.network.chat.Component.translatable("moreminecrafts.ui.quest.completed"),
                        net.minecraft.network.chat.Component.translatable(quest.titleKey()));
            }
        }
        values = updated.values();
        CLAIM_GATE.synchronizedState(values);
        revision = updated.revision();
        PURCHASE_GATE.synchronizedAt(revision);
        return true;
    }
    static synchronized void actionResult(String id, int result, int resultRevision) {
        if (id.startsWith("quest:")) CLAIM_GATE.result(id.substring("quest:".length()));
        lastAction = id;
        lastActionResult = result;
        PURCHASE_GATE.actionResult(id, resultRevision);
    }
    static synchronized void reset() {
        revision = -1; values = Map.of(); lastAction = ""; lastActionResult = -1; PURCHASE_GATE.reset(); CLAIM_GATE.reset();
    }
    public record BrewingAutoStatus(boolean autoEnabled, int queuedCount, int outputCount) {}

    private static dev.itzgamesgd.moreminecrafts.progression.HopperFilterState hopperFilterState =
            dev.itzgamesgd.moreminecrafts.progression.HopperFilterState.emptyWhitelist();
    private static BrewingAutoStatus brewingAutoStatus = new BrewingAutoStatus(false, 0, 0);
    private static java.util.List<dev.itzgamesgd.moreminecrafts.network.NearbyChestSyncPayload.Entry> nearbyChestEntries =
            java.util.List.of();

    public static synchronized dev.itzgamesgd.moreminecrafts.progression.HopperFilterState hopperFilterState() {
        return hopperFilterState;
    }
    static synchronized void setHopperFilterState(dev.itzgamesgd.moreminecrafts.progression.HopperFilterState next) {
        hopperFilterState = next == null
                ? dev.itzgamesgd.moreminecrafts.progression.HopperFilterState.emptyWhitelist() : next;
    }
    public static synchronized BrewingAutoStatus brewingAutoStatus() { return brewingAutoStatus; }
    static synchronized void setBrewingAutoStatus(boolean autoEnabled, int queuedCount, int outputCount) {
        brewingAutoStatus = new BrewingAutoStatus(autoEnabled, queuedCount, outputCount);
    }
    public static synchronized java.util.List<dev.itzgamesgd.moreminecrafts.network.NearbyChestSyncPayload.Entry> nearbyChestEntries() {
        return nearbyChestEntries;
    }
    static synchronized void setNearbyChestEntries(
            java.util.List<dev.itzgamesgd.moreminecrafts.network.NearbyChestSyncPayload.Entry> entries) {
        nearbyChestEntries = entries == null ? java.util.List.of() : java.util.List.copyOf(entries);
    }

    public static synchronized int revision() { return revision; }
    public static synchronized String lastAction() { return lastAction; }
    public static synchronized int lastActionResult() { return lastActionResult; }
    public static synchronized boolean purchasePending(String id) { return PURCHASE_GATE.pending("research:" + id); }
    public static synchronized int researchLevel(String researchId) { return state().researchLevel(researchId); }
    private static synchronized ResearchProgressState state() { return new ResearchProgressState(values); }

    public static java.util.List<ProgressionScreenData.KnowledgeRow> knowledge(String discipline) {
        return ProgressionScreenData.knowledge(state(), discipline);
    }
    public static java.util.List<ProgressionScreenData.ResearchRow> research(String discipline) {
        var player = Minecraft.getInstance().player;
        if (player == null) return java.util.List.of();
        java.util.List<ItemStack> stacks = new java.util.ArrayList<>();
        for (int slot = 0; slot < Math.min(36, player.getInventory().getContainerSize()); slot++)
            stacks.add(player.getInventory().getItem(slot));
        Map<String,Integer> materials = ResearchMaterials.totals(stacks);
        return ProgressionScreenData.research(state(), discipline, materials, RawXp.available(player));
    }
    public static java.util.List<ProgressionScreenData.QuestRow> quests(String category) {
        return ProgressionScreenData.quests(state(), category);
    }
    public static String materialName(String itemId) {
        ItemStack icon = ResearchMaterials.icon(itemId);
        if (ResearchMaterials.isTag(itemId)) {
            String fallback = icon.isEmpty() ? itemId : icon.getHoverName().getString();
            return net.minecraft.network.chat.Component.translatableWithFallback(
                    ResearchMaterials.tagTranslationKey(itemId), fallback).getString();
        }
        return icon.isEmpty() ? itemId : icon.getHoverName().getString();
    }
    public static int materialCount(String itemId) {
        var player = Minecraft.getInstance().player;
        if (player == null) return 0;
        int count = 0;
        for (int slot = 0; slot < Math.min(36, player.getInventory().getContainerSize()); slot++) {
            var stack = player.getInventory().getItem(slot);
            if (ResearchMaterials.matches(itemId, stack)) count += stack.getCount();
        }
        return count;
    }
    public static int availableXp() {
        var player = Minecraft.getInstance().player;
        return player == null ? 0 : RawXp.available(player);
    }
    public static void requestSnapshot() {
        if (ClientPlayNetworking.canSend(ProgressionSyncRequestPayload.TYPE))
            ClientPlayNetworking.send(ProgressionSyncRequestPayload.INSTANCE);
    }
    public static synchronized boolean purchaseIfEligible(ProgressionScreenData.ResearchRow row) {
        if (row == null || !ProgressionPurchasePolicy.canRequest(true, row.prerequisitesDefined(), row.level(),
                row.maximumLevel(), row.nextCost() != null, row.availability())
                || !ClientPlayNetworking.canSend(ResearchPurchaseRequestPayload.TYPE))
            return false;
        String actionId = "research:" + row.id();
        if (!PURCHASE_GATE.begin(actionId, revision)) return false;
        ClientPlayNetworking.send(new ResearchPurchaseRequestPayload(row.id(), row.level() + 1));
        return true;
    }
    /** Ordered-claiming lock of a quest from the synchronized claimed flags; the server stays the authority. */
    public static synchronized dev.itzgamesgd.moreminecrafts.progression.QuestOrder.Lock questLock(String id) {
        return dev.itzgamesgd.moreminecrafts.progression.QuestOrder.current()
                .lock(id, quest -> values.getOrDefault("quest.claimed." + quest, 0) > 0);
    }
    public static synchronized boolean claimPending(String id) { return CLAIM_GATE.pending(id, net.minecraft.util.Util.getMillis()); }
    public static synchronized void resetClaimRequests() { CLAIM_GATE.reset(); }
    public static synchronized boolean claim(String id) {
        var row = quests(null).stream().filter(q -> q.id().equals(id)).findFirst().orElse(null);
        if (row == null || questLock(id) != dev.itzgamesgd.moreminecrafts.progression.QuestOrder.Lock.NONE
                || !ClientPlayNetworking.canSend(QuestClaimRequestPayload.TYPE)
                || !CLAIM_GATE.begin(id, row.complete(), row.claimed(), net.minecraft.util.Util.getMillis())) return false;
        try { ClientPlayNetworking.send(new QuestClaimRequestPayload(id)); }
        catch (RuntimeException failure) { CLAIM_GATE.result(id); throw failure; }
        return true;
    }
}
