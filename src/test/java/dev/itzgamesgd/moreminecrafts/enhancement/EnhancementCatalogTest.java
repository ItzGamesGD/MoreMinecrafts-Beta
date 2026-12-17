package dev.itzgamesgd.moreminecrafts.enhancement;

import dev.itzgamesgd.moreminecrafts.core.ModIds;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EnhancementCatalogTest {
    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void vanillaItemsRetainExplicitVanillaDefinitions() {
        var sword = EnhancementCatalog.definition(Items.IRON_SWORD).orElseThrow();
        assertEquals(EnhancementCategory.VANILLA, sword.category());
        assertEquals(EnhancementProfile.SWORD, sword.profile());
        assertEquals(EnhancementProfile.MACE, EnhancementCatalog.definition(Items.MACE).orElseThrow().profile());
    }

    @Test
    void everyVanillaSpearHasTheVanillaSpearEnhancementAndCanAdvance() {
        for (var spear : new net.minecraft.world.item.Item[]{Items.WOODEN_SPEAR, Items.STONE_SPEAR,
                Items.COPPER_SPEAR, Items.IRON_SPEAR, Items.GOLDEN_SPEAR, Items.DIAMOND_SPEAR,
                Items.NETHERITE_SPEAR}) {
            var definition = EnhancementCatalog.definition(spear).orElseThrow(
                    () -> new AssertionError("Missing Enhancement definition for " + spear));
            assertEquals(EnhancementCategory.VANILLA, definition.category());
            assertEquals(EnhancementProfile.SPEAR, definition.profile());
            assertEquals(1, EnhancementOperation.plan(definition, 0, 1).orElseThrow().targetLevel());
            assertEquals(20, EnhancementOperation.plan(definition, 19, 2).orElseThrow().targetLevel());
        }
    }

    @Test
    void elementalSwordsResolveByRegistryIdWithoutInitializingModItems() {
        var flame = EnhancementCatalog.customDefinition(ModIds.id("flame_sword")).orElseThrow();
        var wind = EnhancementCatalog.customDefinition(ModIds.id("wind_sword")).orElseThrow();

        assertEquals(EnhancementCategory.ELEMENTAL, flame.category());
        assertEquals(EnhancementCategory.ELEMENTAL, wind.category());
        assertEquals(EnhancementProfile.SWORD, flame.profile());
        assertEquals(EnhancementProfile.SWORD, wind.profile());
        for (String id : new String[]{"flame_sword", "flowing_water_sword", "wind_sword",
                "wind_archers_bow", "earth_mace", "lightning_sword"}) {
            assertEquals(EnhancementCategory.ELEMENTAL,
                    EnhancementCatalog.customDefinition(ModIds.id(id)).orElseThrow().category());
        }
        assertTrue(EnhancementCatalog.customDefinition(ModIds.id("dark_energy_staff")).isEmpty());
        assertTrue(EnhancementCatalog.customDefinition(ModIds.id("not_registered")).isEmpty());
    }

    @Test
    void allSevenT3SpecialWeaponsAreExplicitlySpecialAndRefused() {
        // T3 Special [LOCKED]: excluded from ordinary Enhancement; the anvil planner must refuse every level.
        for (String id : new String[]{"thanatos_mace", "poseidon_spear", "flame_axe", "thunder_gods_axe",
                "holy_sword_solaris", "moonlit_afterglow", "frozen_sword"}) {
            var definition = EnhancementCatalog.customDefinition(ModIds.id(id)).orElseThrow(
                    () -> new AssertionError("T3 weapon not catalogued: " + id));
            assertEquals(EnhancementCategory.SPECIAL, definition.category(), id);
            assertFalse(definition.category().enhanceable(), id);
            assertTrue(EnhancementOperation.plan(definition, 0, Integer.MAX_VALUE).isEmpty(), id);
        }
    }

    @Test
    void unsupportedItemsRemainRejected() {
        assertTrue(EnhancementCatalog.definition(Items.SHIELD).isEmpty());
        assertTrue(EnhancementCatalog.definition(Items.DIRT).isEmpty());
    }
}
