package dev.itzgamesgd.moreminecrafts.progression;

import dev.itzgamesgd.moreminecrafts.enhancement.EnhancementCatalog;
import dev.itzgamesgd.moreminecrafts.enhancement.EnhancementProfile;
import dev.itzgamesgd.moreminecrafts.fishing.FishingEquipmentFamily;
import dev.itzgamesgd.moreminecrafts.fishing.RodEquipment;
import dev.itzgamesgd.moreminecrafts.registry.ModDataComponents;
import dev.itzgamesgd.moreminecrafts.registry.ModItems;
import java.util.EnumSet;
import java.util.Set;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.Equippable;

/**
 * Scans only the player's direct inventory (36 main, 4 armor, 1 offhand) for simultaneous-possession
 * and fitted-equipment v2 quests ({@code xpq.eqp.enhance_trio}, {@code xpq.eqp.enhance_20_armor},
 * {@code xpq.eqp.custom_enchant}, {@code xpq.fsh.first_module}, {@code xpq.fsh.tier3_rig}).
 *
 * <p>Nested containers (shulker boxes, bundles, backpacks), ender chests, and transient menus are
 * intentionally excluded. Single-item enhancement milestones use outcome-recording in
 * {@link XpQuestHooks#enhancementApplied} per OWNER_DECISIONS section Z9, and T2 core acquisition
 * is recorded here as distinct first-held observations (Z12 follow-up).</p>
 */
final class QuestInventoryScanner {
    /** Distinct-set key recording each T2 elemental core a player has ever held (never revoked). */
    static final String T2_CORES_SET = "set.t2_cores_obtained";

    /** Distinct-set key recording each accessory type a player has ever held or equipped (never revoked). */
    static final String ACCESSORIES_SET = "set.accessories_obtained";

    /** Distinct-set key recording each MoreMinecrafts enchantment ever held on an item (never revoked). */
    static final String MM_ENCHANTS_SET = "set.mm_enchantments_held";

    /** The five T2 elemental cores; only those with a live acquisition source can be observed in practice. */
    private static final Set<Item> T2_CORES = Set.of(ModItems.EYE_OF_TYPHOON, ModItems.HEART_OF_THUNDER,
            ModItems.BURNING_HEART, ModItems.HEART_OF_CURRENTS, ModItems.ANCIENT_HEART);

    private QuestInventoryScanner() {}

    static ResearchProgressState scan(ServerPlayer player, ResearchProgressState state) {
        Inventory inventory = player.getInventory();
        boolean weapon10 = false;
        boolean tool10 = false;
        boolean armor10 = false;
        EnumSet<EquipmentSlot> armor20Slots = EnumSet.noneOf(EquipmentSlot.class);
        boolean customEnchant = false;
        boolean moduleT2 = false;
        boolean tier3Rig = false;

        int size = Math.min(41, inventory.getContainerSize());
        for (int i = 0; i < size; i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.isEmpty()) continue;

            if (stack.getItem() instanceof dev.itzgamesgd.moreminecrafts.accessory.AccessoryItem accessory) {
                state = QuestRules.observeDistinct(state, ACCESSORIES_SET, accessory.definition().registryId());
            }

            if (T2_CORES.contains(stack.getItem())) {
                // Achievement recording (OWNER_DECISIONS Z9 style): the first time a core is held counts for good.
                state = QuestRules.observeDistinct(state, T2_CORES_SET,
                        BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
            }

            int enhanceLevel = stack.getOrDefault(ModDataComponents.ENHANCEMENT_LEVEL, 0);
            if (enhanceLevel >= 10) {
                var def = EnhancementCatalog.definition(stack.getItem());
                if (def.isPresent()) {
                    EnhancementProfile profile = def.get().profile();
                    switch (profile) {
                        case SWORD, MACE, RANGED, SPEAR -> weapon10 = true;
                        case TOOL, AXE -> tool10 = true;
                        case ARMOR -> {
                            armor10 = true;
                            if (enhanceLevel >= 20) {
                                Equippable equippable = stack.get(DataComponents.EQUIPPABLE);
                                if (equippable != null && isArmorSlot(equippable.slot())) {
                                    armor20Slots.add(equippable.slot());
                                }
                            }
                        }
                        default -> {}
                    }
                }
            }

            for (String enchantment : T1Operations.enchantments(stack).keySet()) {
                if (!enchantment.startsWith("moreminecrafts:")) continue;
                customEnchant = true;
                // xpq.eqp.custom_enchant_5 / _all: each MoreMinecrafts enchantment ever held (gear or book).
                state = QuestRules.observeDistinct(state, MM_ENCHANTS_SET, enchantment);
            }

            RodEquipment rod = stack.get(ModDataComponents.ROD_EQUIPMENT);
            if (rod != null) {
                if (rod.tier(FishingEquipmentFamily.REEL) >= 2
                        || rod.tier(FishingEquipmentFamily.MINNOW) >= 2
                        || rod.tier(FishingEquipmentFamily.CRANKBAIT) >= 2) {
                    moduleT2 = true;
                }
                if (rod.tier(FishingEquipmentFamily.REEL) >= 3
                        && rod.tier(FishingEquipmentFamily.MINNOW) >= 3
                        && rod.tier(FishingEquipmentFamily.CRANKBAIT) >= 3) {
                    tier3Rig = true;
                }
            }
        }

        // Equipped accessories live in their own attachment, not in the 41 inventory slots.
        for (ItemStack worn : player.getAttachedOrElse(dev.itzgamesgd.moreminecrafts.equipment.EquipmentAttachments.ACCESSORIES,
                dev.itzgamesgd.moreminecrafts.accessory.AccessoryLoadout.empty()).stacks()) {
            if (worn.getItem() instanceof dev.itzgamesgd.moreminecrafts.accessory.AccessoryItem accessory)
                state = QuestRules.observeDistinct(state, ACCESSORIES_SET, accessory.definition().registryId());
        }

        int trio = (weapon10 ? 1 : 0) + (tool10 ? 1 : 0) + (armor10 ? 1 : 0);
        if (trio > 0) state = QuestRules.seedCounter(state, "enhance_trio_simultaneous", trio);
        if (!armor20Slots.isEmpty()) {
            state = QuestRules.seedCounter(state, "enhance_20_armor_simultaneous", armor20Slots.size());
        }
        if (customEnchant) state = QuestRules.seedCounter(state, "custom_enchant_owned", 1);
        if (moduleT2) state = QuestRules.seedCounter(state, "fishing_module_t2", 1);
        if (tier3Rig) state = QuestRules.seedCounter(state, "fishing_tier3_rig", 1);
        return state;
    }

    private static boolean isArmorSlot(EquipmentSlot slot) {
        return slot == EquipmentSlot.HEAD || slot == EquipmentSlot.CHEST
                || slot == EquipmentSlot.LEGS || slot == EquipmentSlot.FEET;
    }
}
