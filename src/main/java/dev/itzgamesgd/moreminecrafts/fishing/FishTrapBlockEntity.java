package dev.itzgamesgd.moreminecrafts.fishing;

import dev.itzgamesgd.moreminecrafts.equipment.LowerEquipmentRules;
import dev.itzgamesgd.moreminecrafts.registry.ModBlockEntities;
import dev.itzgamesgd.moreminecrafts.registry.ModDataComponents;
import dev.itzgamesgd.moreminecrafts.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public final class FishTrapBlockEntity extends BaseContainerBlockEntity {
    private NonNullList<ItemStack> items = NonNullList.withSize(LowerEquipmentRules.FISH_TRAP_SLOTS, ItemStack.EMPTY);
    private int productionTicks;
    /** The player who placed this trap; credited for xpq.fsh.fish_trap when it catches a fish. */
    private java.util.UUID owner;

    public void setOwner(java.util.UUID owner) { this.owner = owner; setChanged(); }
    public java.util.UUID owner() { return owner; }
    private dev.itzgamesgd.moreminecrafts.progression.BlockEntityResearchAttribution.State researchAttribution =
            dev.itzgamesgd.moreminecrafts.progression.BlockEntityResearchAttribution.State.empty();

    public FishTrapBlockEntity(BlockPos pos, BlockState state) { super(ModBlockEntities.FISH_TRAP, pos, state); }

    public dev.itzgamesgd.moreminecrafts.progression.BlockEntityResearchAttribution.State researchAttribution() {
        return researchAttribution;
    }

    public void recordPlaced(java.util.UUID playerId) {
        var next = researchAttribution.openedBy(playerId);
        if (!next.equals(researchAttribution)) {
            researchAttribution = next;
            setChanged();
        }
    }

    public void recordInteracted(java.util.UUID playerId) {
        var next = researchAttribution.interactedBy(playerId);
        if (!next.equals(researchAttribution)) {
            researchAttribution = next;
            setChanged();
        }
    }

    public static void serverTick(ServerLevel level, BlockPos pos, BlockState state, FishTrapBlockEntity trap) {
        if (trap.isFull()) return; // timer is intentionally paused, not reset, while full
        int level26 = dev.itzgamesgd.moreminecrafts.progression.BlockEntityResearchAttribution.resolveLevel(
                level.getServer(), trap.researchAttribution, "v3.research.26");
        int interval = LowerEquipmentRules.fishTrapIntervalTicks(level26);
        trap.productionTicks = LowerEquipmentRules.advanceFishTrapTimer(trap.productionTicks, false, interval);
        trap.setChanged();
        if (trap.productionTicks < interval) return;
        trap.productionTicks = 0;
        var random = level.getRandom();
        FishSpecies species = FishingLogic.selectSpecies(java.util.List.of(FishSpecies.values()), random);
        int grade = FishingLogic.rollGrade(0, random);
        int length = FishingLogic.rollLength(species, random);
        ItemStack fish = new ItemStack(ModItems.fishItem(species));
        fish.set(ModDataComponents.FISH_GRADE, grade);
        fish.set(ModDataComponents.FISH_LENGTH_TENTHS_CM, length);
        fish.set(ModDataComponents.FISH_WEIGHT_TENTHS_KG, FishingLogic.rollWeight(species, length, random));
        for (int i = 0; i < trap.items.size(); i++) if (trap.items.get(i).isEmpty()) {
            trap.items.set(i, fish); trap.setChanged();
            if (trap.owner != null && level.getServer().getPlayerList().getPlayer(trap.owner)
                    instanceof net.minecraft.server.level.ServerPlayer placer)
                dev.itzgamesgd.moreminecrafts.progression.XpQuestTracking.addCounter(placer, "fish_trap_catches", 1);
            return;
        }
    }

    private boolean isFull() { for (ItemStack item : items) if (item.isEmpty()) return false; return true; }
    public int productionTicks() { return productionTicks; }

    @Override protected Component getDefaultName() { return Component.translatable("container.moreminecrafts.fish_trap"); }
    @Override protected NonNullList<ItemStack> getItems() { return items; }
    @Override protected void setItems(NonNullList<ItemStack> items) { this.items = items; }
    @Override public int getContainerSize() { return LowerEquipmentRules.FISH_TRAP_SLOTS; }
    @Override public int getMaxStackSize() { return 1; }
    @Override protected AbstractContainerMenu createMenu(int id, Inventory inventory) {
        return new ChestMenu(net.minecraft.world.inventory.MenuType.GENERIC_9x1, id, inventory, this, 1);
    }
    @Override protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input); ContainerHelper.loadAllItems(input, items);
        productionTicks = Math.max(0, Math.min(LowerEquipmentRules.FISH_TRAP_INTERVAL_TICKS - 1,
                input.getIntOr("ProductionTicks", 0)));
        owner = input.getString("Owner").flatMap(value -> {
            try {
                return java.util.Optional.of(java.util.UUID.fromString(value));
            } catch (IllegalArgumentException malformed) {
                return java.util.Optional.empty();
            }
        }).orElse(null);
        researchAttribution = dev.itzgamesgd.moreminecrafts.progression.BlockEntityResearchAttribution.load(
                input, "MoreMinecraftsResearchAttribution");
    }
    @Override protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output); ContainerHelper.saveAllItems(output, items);
        output.putInt("ProductionTicks", productionTicks);
        if (owner != null) output.putString("Owner", owner.toString());
        dev.itzgamesgd.moreminecrafts.progression.BlockEntityResearchAttribution.save(
                output, "MoreMinecraftsResearchAttribution", researchAttribution);
    }
}
