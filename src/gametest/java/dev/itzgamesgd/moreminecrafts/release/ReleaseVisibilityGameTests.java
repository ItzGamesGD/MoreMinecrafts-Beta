package dev.itzgamesgd.moreminecrafts.release;

import dev.itzgamesgd.moreminecrafts.core.ModIds;
import dev.itzgamesgd.moreminecrafts.registry.ReleaseVisibility;
import dev.itzgamesgd.moreminecrafts.special.t3.T3Weapons;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Owner decision 2026-12-20: the T3 weapons and the source-less or temporary items are hidden from the creative tabs
 * for 0.1.0-alpha.1. Hiding blocks only the tab listing: every hidden item stays registered and can still be created.
 */
public final class ReleaseVisibilityGameTests {
    /** Items with a survival source (or plain tab content) that must stay visible or at least not be filtered. */
    private static final List<String> MUST_STAY_UNFILTERED = List.of(
            "whisper_of_the_sea", "heart_of_gravity", "star_covenant", "phantom_mirror",
            "shimmering_soul_glass", "sky_feather", "flame_sword", "lightning_sword", "titanium_ingot",
            "forgemaster_summon_ember", "poseidon_summon_conch", "parachute", "small_backpack");

    /** Items that are listed in a creative tab today and must keep being listed. */
    private static final List<String> MUST_STAY_LISTED = List.of(
            "flame_sword", "lightning_sword", "sky_feather", "shimmering_soul_glass", "titanium_ingot",
            "forgemaster_summon_ember", "poseidon_summon_conch", "parachute", "small_backpack", "titanium_ore");

    private static Item item(GameTestHelper ctx, String path) {
        var id = ModIds.id(path);
        ctx.assertTrue(BuiltInRegistries.ITEM.containsKey(id), path + " is still registered");
        Item item = BuiltInRegistries.ITEM.getValue(id);
        ctx.assertTrue(item != Items.AIR, path + " resolves to a real item");
        return item;
    }

    private static Set<String> tabContents(GameTestHelper ctx) {
        var level = ctx.getLevel();
        CreativeModeTabs.tryRebuildTabContents(level.enabledFeatures(), true, level.registryAccess());
        Set<String> paths = new HashSet<>();
        for (CreativeModeTab tab : CreativeModeTabs.allTabs()) {
            for (ItemStack stack : tab.getDisplayItems()) paths.add(path(stack));
            for (ItemStack stack : tab.getSearchTabDisplayItems()) paths.add(path(stack));
        }
        return paths;
    }

    private static String path(ItemStack stack) {
        var key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return key.getNamespace().equals(ModIds.id("x").getNamespace()) ? key.getPath() : key.toString();
    }

    @GameTest
    public void unfinishedItemsAreHiddenFromCreativeTabsButStayRegistered(GameTestHelper ctx) {
        ctx.assertTrue(!ReleaseVisibility.SHOW_UNFINISHED_IN_CREATIVE, "the 2026-12-20 release hides unfinished items");
        Set<String> t3 = T3Weapons.items().stream().map(i -> BuiltInRegistries.ITEM.getKey(i).getPath())
                .collect(Collectors.toSet());
        ctx.assertTrue(t3.equals(ReleaseVisibility.T3_WEAPONS), "the hidden T3 set is exactly T3Weapons.items(): " + t3);
        ctx.assertTrue(ReleaseVisibility.T3_WEAPONS.size() == 7, "seven T3 weapons are hidden");

        Set<String> hidden = new HashSet<>(ReleaseVisibility.T3_WEAPONS);
        hidden.addAll(ReleaseVisibility.SOURCELESS_OR_TEMPORARY);
        hidden.addAll(ReleaseVisibility.UTILITY_WITHOUT_RECIPE);
        Set<String> listed = tabContents(ctx);
        for (String path : hidden) {
            Item item = item(ctx, path);
            ctx.assertTrue(ReleaseVisibility.hiddenInCreative(item), path + " is classified hidden");
            ctx.assertTrue(!listed.contains(path), path + " is not listed in any creative tab or search");
            ctx.assertTrue(new ItemStack(item).getItem() == item, path + " can still be created as a stack");
        }
        ctx.succeed();
    }

    /** Audit Q5, owner 2026-12-20: the six recipe-less utility items and the captured mob egg are hidden. */
    @GameTest
    public void utilityItemsWithoutARecipeAreHidden(GameTestHelper ctx) {
        Set<String> utility = Set.of("miner_lantern", "potion_injector", "portable_furnace", "mining_drill", "fish_trap",
                "mob_capture_tool", "captured_mob_egg");
        ctx.assertTrue(utility.equals(ReleaseVisibility.UTILITY_WITHOUT_RECIPE), "the hidden utility set is exactly the seven items");
        Set<String> listed = tabContents(ctx);
        for (String path : utility) {
            Item item = item(ctx, path);
            ctx.assertTrue(ReleaseVisibility.hiddenInCreative(item), path + " is classified hidden");
            ctx.assertTrue(!listed.contains(path), path + " is not listed in any creative tab or search");
        }
        ctx.succeed();
    }

    @GameTest
    public void itemsWithASurvivalSourceStayVisible(GameTestHelper ctx) {
        for (String path : MUST_STAY_UNFILTERED) {
            ctx.assertTrue(!ReleaseVisibility.hiddenInCreative(item(ctx, path)), path + " is not filtered");
        }
        ctx.assertTrue(!ReleaseVisibility.hiddenInCreative(Items.MACE), "vanilla items are never filtered");
        Set<String> listed = tabContents(ctx);
        for (String path : MUST_STAY_LISTED) {
            ctx.assertTrue(listed.contains(path), path + " is still listed in a creative tab");
        }
        ctx.succeed();
    }
}
