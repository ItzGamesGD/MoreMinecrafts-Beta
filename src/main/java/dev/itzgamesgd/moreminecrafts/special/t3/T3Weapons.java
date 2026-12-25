package dev.itzgamesgd.moreminecrafts.special.t3;

import dev.itzgamesgd.moreminecrafts.registry.ModItems;
import java.util.List;
import java.util.Optional;
import net.minecraft.world.item.Item;

/** Runtime wiring of the T3 Special weapons and the list of those implemented so far. */
public final class T3Weapons {
    private T3Weapons() {}

    /**
     * Registry paths of all seven LOCKED T3 weapons (EQUIPMENT_PROGRESSION_FINALIZATION §3). All are excluded from
     * ordinary enhancement by {@code EnhancementCatalog}; only the implemented ones are items yet.
     */
    public static final List<String> ALL_IDS = List.of(ThanatosMaceItem.ID, PoseidonSpearItem.ID, FlameAxeItem.ID,
            ThunderGodsAxeItem.ID, SolarisItem.ID, MoonlitAfterglowItem.ID, FrozenSwordItem.ID);

    /** All seven implemented T3 Special weapon items (batches 1, 2 and 3). */
    public static List<Item> items() {
        return List.of(ModItems.FLAME_AXE, ModItems.HOLY_SWORD_SOLARIS, ModItems.THUNDER_GODS_AXE,
                ModItems.THANATOS_MACE, ModItems.MOONLIT_AFTERGLOW,
                ModItems.POSEIDON_SPEAR, ModItems.FROZEN_SWORD);
    }

    public static Optional<T3Weapon> byId(String id) {
        return items().stream().map(i -> (T3Weapon) i).filter(w -> w.weaponId().equals(id)).findFirst();
    }

    public static void initialize() {
        dev.itzgamesgd.moreminecrafts.sfx.SfxCues.register();
        T3Entities.initialize();
        T3Scheduler.initialize();
        PoseidonSpearItem.initialize();
        FrozenSwordItem.initialize();
        T3DebugCommand.initialize();
    }
}
