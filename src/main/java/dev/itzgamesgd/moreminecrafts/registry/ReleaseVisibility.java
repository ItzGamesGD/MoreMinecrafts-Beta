package dev.itzgamesgd.moreminecrafts.registry;

import java.util.Set;

import dev.itzgamesgd.moreminecrafts.MoreMinecrafts;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ItemLike;

/**
 * Creative-tab visibility for the 0.1.0-alpha.1 release (owner decision, 2026-12-20).
 *
 * <p>Hiding only removes these items from the vanilla creative tabs the mod adds to. Their
 * registration, item classes, skills, models, textures, tests, enhancement-catalog entries and
 * save compatibility are unchanged, and operator commands such as {@code /give} and
 * {@code /mmt3 give} still produce them.
 *
 * <p>To show them again, set {@link #SHOW_UNFINISHED_IN_CREATIVE} to {@code true}.
 */
public final class ReleaseVisibility {
    /** Owner decision 2026-12-20: hide unfinished content in this release. Set {@code true} to show it again. */
    public static final boolean SHOW_UNFINISHED_IN_CREATIVE = false;

    /** The seven T3 weapons (audit Q6; owner: hidden in this release). */
    public static final Set<String> T3_WEAPONS = Set.of(
            "thanatos_mace", "poseidon_spear", "flame_axe", "thunder_gods_axe",
            "holy_sword_solaris", "moonlit_afterglow", "frozen_sword");

    /**
     * Items with no survival source, or temporary registrations (audit Q1–Q4, Q7, Q8). Some are not
     * in any creative tab today; they are listed so that adding them to a tab later keeps them hidden.
     */
    public static final Set<String> SOURCELESS_OR_TEMPORARY = Set.of(
            // Q1: sea dragon drops not wired; deep_sea_pearl needs both
            "abyssal_pearl_core", "mermaid_scale", "deep_sea_pearl",
            // Q2: snowy boss not implemented; snow_charm needs the crystal
            "permafrost_crystal", "snow_charm",
            // Q3: TEMP St03 materials
            "void_star_shard", "void_gravity_core",
            // Q4: T1 accessories with no source
            "t1_double_jump", "t1_sprint_acceleration", "t1_sustained_recovery",
            // Q7: TEMP registrations
            "rift_core", "void_rift_gauntlet", "dark_energy_staff",
            // Q8: Skeleton King is command-only
            "skeleton_king_chain");

    /**
     * Audit Q5, owner 2026-12-20: hidden until their recipes are decided. The six utility items have no
     * recipe, and {@code captured_mob_egg} is only produced by {@code mob_capture_tool}.
     */
    public static final Set<String> UTILITY_WITHOUT_RECIPE = Set.of(
            "miner_lantern", "potion_injector", "portable_furnace", "mining_drill", "fish_trap",
            "mob_capture_tool", "captured_mob_egg");

    private ReleaseVisibility() {
    }

    public static boolean hiddenInCreative(ItemLike itemLike) {
        if (SHOW_UNFINISHED_IN_CREATIVE) {
            return false;
        }
        Item item = itemLike.asItem();
        var key = BuiltInRegistries.ITEM.getKey(item);
        if (!MoreMinecrafts.MOD_ID.equals(key.getNamespace())) {
            return false;
        }
        String path = key.getPath();
        return T3_WEAPONS.contains(path) || SOURCELESS_OR_TEMPORARY.contains(path) || UTILITY_WITHOUT_RECIPE.contains(path);
    }

    /** Wraps a creative-tab output so hidden items are skipped; every other entry passes through unchanged. */
    public static CreativeModeTab.Output filtered(CreativeModeTab.Output output) {
        return (stack, visibility) -> {
            if (!hiddenInCreative(stack.getItem())) {
                output.accept(stack, visibility);
            }
        };
    }
}
