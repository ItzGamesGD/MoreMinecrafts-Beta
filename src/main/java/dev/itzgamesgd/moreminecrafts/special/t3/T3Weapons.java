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
    public static final List<String> ALL_IDS = List.of(ThanatosMaceItem.ID, "poseidon_spear", FlameAxeItem.ID,
            ThunderGodsAxeItem.ID, SolarisItem.ID, MoonlitAfterglowItem.ID, "frozen_sword");

    /** Implemented T3 weapon items (batch 1: Flame Axe, Holy Sword Solaris, Thunder God's Axe; batch 2: Thanatos Mace, Moonlit Afterglow). */
    public static List<Item> items() {
        return List.of(ModItems.FLAME_AXE, ModItems.HOLY_SWORD_SOLARIS, ModItems.THUNDER_GODS_AXE,
                ModItems.THANATOS_MACE, ModItems.MOONLIT_AFTERGLOW);
    }

    public static Optional<T3Weapon> byId(String id) {
        return items().stream().map(i -> (T3Weapon) i).filter(w -> w.weaponId().equals(id)).findFirst();
    }

    public static void initialize() {
        T3Scheduler.initialize();
        T3DebugCommand.initialize();
    }
}
