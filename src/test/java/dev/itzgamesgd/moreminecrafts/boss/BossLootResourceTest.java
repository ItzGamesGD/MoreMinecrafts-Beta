package dev.itzgamesgd.moreminecrafts.boss;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Verifies the Piglin Forgemaster (2026-11-15 §2.1) and Hydrothermal Prismarine Sea Dragon (2026-12-14 + §2.2
 * provisional rates) loot table resources and their link to the survival recipes that depend on them.
 */
class BossLootResourceTest {
    private static final Path ENTITY_LOOT_DIR = Path.of("src/main/resources/data/moreminecrafts/loot_table/entities");
    private static final Path RECIPE_DIR = Path.of("src/main/resources/data/moreminecrafts/recipe");

    @Test void forgemasterLootTableMatchesAuthority() throws Exception {
        JsonObject table = parse(ENTITY_LOOT_DIR.resolve("piglin_forgemaster.json"));
        assertEquals("minecraft:entity", table.get("type").getAsString());
        assertEquals("moreminecrafts:entities/piglin_forgemaster", table.get("random_sequence").getAsString());
        JsonArray pools = table.getAsJsonArray("pools");
        assertEquals(6, pools.size());
        assertNoLootingOrPlayerKillCondition(table);

        assertPool(pools.get(0).getAsJsonObject(), "moreminecrafts:burning_heart", 0.5, 1, 1);
        assertPool(pools.get(1).getAsJsonObject(), "moreminecrafts:lava_heartstone", 1.0, 1, 1);
        assertPool(pools.get(2).getAsJsonObject(), "moreminecrafts:blazing_relic_core", 1.0, 1, 2);
        assertPool(pools.get(3).getAsJsonObject(), "minecraft:gold_block", 1.0, 1, 2);
        assertPool(pools.get(4).getAsJsonObject(), "minecraft:ancient_debris", 0.15, 1, 1);
        assertPool(pools.get(5).getAsJsonObject(), "minecraft:magma_cream", 1.0, 2, 4);
    }

    @Test void seaDragonLootTableMatchesDecidedAndProvisionalDropsOnly() throws Exception {
        JsonObject table = parse(ENTITY_LOOT_DIR.resolve("hydrothermal_prismarine_sea_dragon.json"));
        assertEquals("minecraft:entity", table.get("type").getAsString());
        assertEquals("moreminecrafts:entities/hydrothermal_prismarine_sea_dragon", table.get("random_sequence").getAsString());
        JsonArray pools = table.getAsJsonArray("pools");
        assertEquals(2, pools.size());
        assertNoLootingOrPlayerKillCondition(table);

        assertPool(pools.get(0).getAsJsonObject(), "moreminecrafts:heart_of_currents", 0.5, 1, 1);
        assertPool(pools.get(1).getAsJsonObject(), "minecraft:nautilus_shell", 1.0, 1, 2);

        String raw = table.toString();
        for (String undecided : List.of("abyssal_pearl_core", "mermaid_scale", "enhancement_stone",
                "prismarine_shard", "prismarine_crystals", "tidal_relic_core")) {
            assertFalse(raw.contains(undecided), "undecided item must not be in sea dragon loot table: " + undecided);
        }
    }

    @Test void bossDropRecipeIngredientsHaveAtLeastOneEntityLootTableSource() throws Exception {
        Set<String> allDroppedItems = new HashSet<>();
        try (Stream<Path> files = Files.list(ENTITY_LOOT_DIR)) {
            for (Path file : files.filter(p -> p.toString().endsWith(".json")).toList()) {
                JsonObject table = parse(file);
                if (!table.has("pools")) continue;
                for (JsonElement poolEl : table.getAsJsonArray("pools")) {
                    JsonObject pool = poolEl.getAsJsonObject();
                    if (!pool.has("entries")) continue;
                    for (JsonElement entryEl : pool.getAsJsonArray("entries")) {
                        JsonObject entry = entryEl.getAsJsonObject();
                        if ("minecraft:item".equals(entry.get("type").getAsString())) {
                            allDroppedItems.add(entry.get("name").getAsString());
                        }
                    }
                }
            }
        }

        assertTrue(allDroppedItems.contains("moreminecrafts:burning_heart"), "burning_heart must have a loot table source");
        assertTrue(allDroppedItems.contains("moreminecrafts:heart_of_currents"), "heart_of_currents must have a loot table source");
        assertTrue(allDroppedItems.contains("moreminecrafts:lava_heartstone"), "lava_heartstone must have a loot table source");

        assertTrue(Files.readString(RECIPE_DIR.resolve("flame_sword.json")).contains("moreminecrafts:burning_heart"));
        assertTrue(Files.readString(RECIPE_DIR.resolve("flowing_water_sword.json")).contains("moreminecrafts:heart_of_currents"));
        assertTrue(Files.readString(RECIPE_DIR.resolve("ember_ring.json")).contains("moreminecrafts:lava_heartstone"));
    }

    private static JsonObject parse(Path path) throws IOException {
        return JsonParser.parseString(Files.readString(path)).getAsJsonObject();
    }

    private static void assertNoLootingOrPlayerKillCondition(JsonObject table) {
        String raw = table.toString();
        assertFalse(raw.contains("enchanted_count_increase"), "no looting bonus");
        assertFalse(raw.contains("killed_by_player"), "no killed_by_player condition");
    }

    private static void assertPool(JsonObject pool, String itemId, double expectedChance, int minCount, int maxCount) {
        assertEquals(1, pool.get("rolls").getAsInt(), itemId + " rolls");
        if (expectedChance < 1.0) {
            JsonObject cond = pool.getAsJsonObject("condition");
            assertNotNull(cond, itemId + " needs random_chance condition");
            assertEquals("minecraft:random_chance", cond.get("type").getAsString());
            assertEquals(expectedChance, cond.get("chance").getAsDouble(), 1.0E-9);
        } else {
            assertFalse(pool.has("condition"), itemId + " should have no chance condition");
        }
        JsonArray entries = pool.getAsJsonArray("entries");
        assertEquals(1, entries.size());
        JsonObject entry = entries.get(0).getAsJsonObject();
        assertEquals("minecraft:item", entry.get("type").getAsString());
        assertEquals(itemId, entry.get("name").getAsString());
        if (minCount == 1 && maxCount == 1) {
            assertFalse(entry.has("modifier"), itemId + " needs no count modifier for x1");
        } else {
            JsonArray modifiers = entry.getAsJsonArray("modifier");
            assertNotNull(modifiers, itemId + " needs set_count modifier");
            assertEquals(1, modifiers.size());
            JsonObject mod = modifiers.get(0).getAsJsonObject();
            assertEquals("minecraft:set_count", mod.get("type").getAsString());
            JsonObject count = mod.getAsJsonObject("count");
            assertEquals("minecraft:uniform", count.get("type").getAsString());
            assertEquals(minCount, count.get("min").getAsInt());
            assertEquals(maxCount, count.get("max").getAsInt());
        }
    }
}
