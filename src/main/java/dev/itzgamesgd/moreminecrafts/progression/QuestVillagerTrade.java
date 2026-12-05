package dev.itzgamesgd.moreminecrafts.progression;

import java.util.Optional;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerData;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.MapDecorations;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.saveddata.maps.MapDecorationTypes;

/**
 * Chapter 4 villager and explorer-map quest tracking:
 * <ul>
 *   <li>M2 ({@code xpq.frm.cartographer_lv4}): cartographer level observed via interaction, trade, or level-up.</li>
 *   <li>M3 ({@code xpq.exp.explorer_map}) and W1 ({@code xpq.exp.mansion_map}): explorer/mansion map received in trade.</li>
 *   <li>V2 ({@code xpq.frm.professions_5}): distinct non-unemployed villager professions traded.</li>
 *   <li>V3 ({@code xpq.frm.master_trade}): trade completed with a level 5 (Master) villager.</li>
 * </ul>
 */
public final class QuestVillagerTrade {
    static final String CARTOGRAPHER_LEVEL = "cartographer_max_level";
    static final String EXPLORER_MAP = "explorer_map_traded";
    static final String MANSION_MAP = "mansion_map_traded";
    static final String MASTER_TRADES = "master_villager_trades";
    static final String PROFESSIONS_SET = "set.villager_professions_traded";

    private QuestVillagerTrade() {}

    public static void observeCartographer(ServerPlayer player, Villager villager) {
        if (player == null || villager == null || !player.isAlive() || player.isSpectator() || player.hasDisconnected()) return;
        VillagerData data = villager.getVillagerData();
        if (!data.profession().is(VillagerProfession.CARTOGRAPHER) || data.level() <= 0) return;
        ResearchProgressState before = KnowledgeRuntime.state(player);
        ResearchProgressState next = QuestRules.seedCounter(before, CARTOGRAPHER_LEVEL, data.level());
        if (!next.equals(before)) {
            KnowledgeRuntime.updateState(player, next);
            XpQuestTracking.reconcile(player);
        }
    }

    public static void onTrade(ServerPlayer player, Villager villager, MerchantOffer offer) {
        if (player == null || villager == null || offer == null || !player.isAlive() || player.isSpectator()) return;
        VillagerData data = villager.getVillagerData();
        ResearchProgressState before = KnowledgeRuntime.state(player);
        ResearchProgressState next = before;

        if (data.profession().is(VillagerProfession.CARTOGRAPHER) && data.level() > 0) {
            next = QuestRules.seedCounter(next, CARTOGRAPHER_LEVEL, data.level());
        }

        Optional<ResourceKey<VillagerProfession>> professionKey = data.profession().unwrapKey();
        if (professionKey.isPresent()
                && !professionKey.get().equals(VillagerProfession.NONE)
                && !professionKey.get().equals(VillagerProfession.NITWIT)) {
            next = QuestRules.observeDistinct(next, PROFESSIONS_SET, professionKey.get().identifier().toString());
        }

        if (data.level() >= 5) {
            next = QuestRules.addCounter(next, MASTER_TRADES, 1);
        }

        ItemStack result = offer.getResult();
        if (result != null && !result.isEmpty() && result.is(Items.FILLED_MAP)) {
            MapDecorations decorations = result.get(DataComponents.MAP_DECORATIONS);
            if (decorations != null && !decorations.decorations().isEmpty()) {
                next = QuestRules.seedCounter(next, EXPLORER_MAP, 1);
                boolean mansion = decorations.decorations().values().stream()
                        .anyMatch(entry -> entry.type().is(MapDecorationTypes.WOODLAND_MANSION));
                if (mansion) {
                    next = QuestRules.seedCounter(next, MANSION_MAP, 1);
                }
            }
        }

        if (!next.equals(before)) {
            KnowledgeRuntime.updateState(player, next);
            XpQuestTracking.reconcile(player);
        }
    }
}
