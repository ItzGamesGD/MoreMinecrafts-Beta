package dev.itzgamesgd.moreminecrafts.progression;

import java.util.Optional;
import java.util.Set;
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
 * Villager and explorer-map quest tracking:
 * <ul>
 *   <li>M2 ({@code xpq.frm.cartographer_lv4}): cartographer level observed via interaction, trade, or level-up.</li>
 *   <li>M3 ({@code xpq.exp.explorer_map}) and W1 ({@code xpq.exp.mansion_map}): explorer/mansion map received in trade.</li>
 *   <li>V2 ({@code xpq.frm.professions_5}): distinct non-unemployed villager professions traded.</li>
 *   <li>V3 ({@code xpq.frm.master_trade}): trade completed with a level 5 (Master) villager.</li>
 *   <li>{@code xpq.frm.mending_book}: Mending enchanted book obtained from a Librarian trade.</li>
 *   <li>{@code xpq.exp.explorer_maps}: Ocean Monument, Woodland Mansion, and Trial Chambers explorer maps from Cartographer trades.</li>
 * </ul>
 */
public final class QuestVillagerTrade {
    static final String CARTOGRAPHER_LEVEL = "cartographer_max_level";
    static final String EXPLORER_MAP = "explorer_map_traded";
    static final String MANSION_MAP = "mansion_map_traded";
    static final String MASTER_TRADES = "master_villager_trades";
    static final String PROFESSIONS_SET = "set.villager_professions_traded";
    static final String LIBRARIAN_MENDING_TRADES = "librarian_mending_trades";
    static final String EXPLORER_MAPS_SET = "set.explorer_maps";
    /** Trades made while the Villager Trading research discount reduced the offer (xpq.frm.villager_discount_20). */
    static final String DISCOUNTED_TRADES = "research_discounted_trades";
    static final Set<String> EXPLORER_MAP_DECORATIONS = Set.of(
            "minecraft:monument", "minecraft:mansion", "minecraft:trial_chambers");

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
        if (result != null && !result.isEmpty()) {
            if (data.profession().is(VillagerProfession.LIBRARIAN)
                    && result.is(Items.ENCHANTED_BOOK)
                    && T1Operations.enchantments(result).getOrDefault("minecraft:mending", 0) > 0) {
                next = QuestRules.addCounter(next, LIBRARIAN_MENDING_TRADES, 1);
            }
            if (result.is(Items.FILLED_MAP)) {
                MapDecorations decorations = result.get(DataComponents.MAP_DECORATIONS);
                if (decorations != null && !decorations.decorations().isEmpty()) {
                    next = QuestRules.seedCounter(next, EXPLORER_MAP, 1);
                    boolean mansion = decorations.decorations().values().stream()
                            .anyMatch(entry -> entry.type().is(MapDecorationTypes.WOODLAND_MANSION));
                    if (mansion) {
                        next = QuestRules.seedCounter(next, MANSION_MAP, 1);
                    }
                    if (data.profession().is(VillagerProfession.CARTOGRAPHER)) {
                        for (MapDecorations.Entry entry : decorations.decorations().values()) {
                            var typeKey = entry.type().unwrapKey();
                            if (typeKey.isPresent()) {
                                String id = typeKey.get().identifier().toString();
                                if (EXPLORER_MAP_DECORATIONS.contains(id)) {
                                    next = QuestRules.observeDistinct(next, EXPLORER_MAPS_SET, id);
                                }
                            }
                        }
                    }
                }
            }
        }

        if (discountApplied(player, offer)) {
            next = QuestRules.addCounter(next, DISCOUNTED_TRADES, 1);
        }

        if (!next.equals(before)) {
            KnowledgeRuntime.updateState(player, next);
            XpQuestTracking.reconcile(player);
        }
    }

    /** Mirrors ResearchVillagerDiscount.apply: researched, not a fixed book offer, and a base price it can lower. */
    static boolean discountApplied(ServerPlayer player, MerchantOffer offer) {
        int level = ResearchBatch2Runtime.level(player, ResearchVillagerDiscount.ID);
        if (level <= 0 || T1Supply.isFixedBookOffer(offer)) return false;
        int base = offer.getBaseCostA().getCount();
        return ResearchVillagerDiscount.discountedCost(base, level) < base;
    }
}
