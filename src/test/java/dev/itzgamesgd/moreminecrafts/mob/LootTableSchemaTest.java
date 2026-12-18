package dev.itzgamesgd.moreminecrafts.mob;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Minecraft 26.3 reads loot table modifiers from {@code modifier} (each with a {@code type}) and conditions from a single
 * {@code condition} object (with a {@code type}). The pre-26.3 keys {@code functions}/{@code function} and
 * {@code conditions} are ignored without an error, which made the elite roster drop every 50% item on every kill with a
 * count of 1. This guards every loot table the mod ships against those keys.
 */
class LootTableSchemaTest {
    private static final Path LOOT_DIR = Path.of("src/main/resources/data/moreminecrafts/loot_table");
    private static final Path ENTITY_LOOT_DIR = LOOT_DIR.resolve("entities");

    @Test void noLootTableUsesPre263FunctionOrConditionKeys() throws Exception {
        List<String> offenders = new ArrayList<>();
        try (Stream<Path> files = Files.walk(LOOT_DIR)) {
            for (Path file : files.filter(p -> p.toString().endsWith(".json")).toList()) {
                JsonElement root = JsonParser.parseString(Files.readString(file));
                collectLegacyKeys(root, LOOT_DIR.relativize(file).toString(), "$", offenders);
            }
        }
        assertTrue(offenders.isEmpty(), "pre-26.3 loot keys found:\n" + String.join("\n", offenders));
    }

    /**
     * Pool chances and count ranges of the formerly broken roster tables, as authored before the schema fix, plus the
     * high-tier diamonds (1-2 at 30%, owner 2026-12-18, replacing gold) and ancient debris (8%, owner 2026-12-16), and
     * each high elite's own accessory material (30%, owner 2026-12-18).
     */
    @Test void rosterTablesKeepTheirAuthoredChancesAndCounts() throws Exception {
        Map<String, double[][]> expected = Map.ofEntries(
                // {chance, min, max} per pool, in pool order
                Map.entry("abyssal_crab_juggernaut", new double[][] {{1, 3, 6}, {0.75, 1, 3}, {0.25, 1, 1}, {0.35, 1, 1}, {0.4, 1, 1}}),
                Map.entry("abyssal_diving_bell_automaton", new double[][] {{1, 3, 6}, {0.75, 2, 5}, {1, 1, 2}, {1, 1, 1}, {0.1, 1, 1}}),
                Map.entry("abyssal_trident_guard", new double[][] {{1, 3, 6}, {0.75, 1, 3}, {0.25, 1, 1}, {0.35, 1, 1}, {0.4, 1, 1}}),
                Map.entry("basalt_colossus_golem", new double[][] {{1, 2, 4}, {0.8, 4, 8}, {0.4, 1, 2}, {0.35, 1, 1}, {0.4, 1, 1}, {0.3, 1, 2}, {0.08, 1, 1}, {0.3, 1, 1}}),
                Map.entry("basalt_rift_marauder", new double[][] {{1, 2, 4}, {0.8, 4, 8}, {0.65, 3, 6}, {0.35, 1, 1}, {0.4, 1, 1}, {0.3, 1, 2}, {0.08, 1, 1}, {0.3, 1, 1}}),
                Map.entry("coral_crested_harpooner", new double[][] {{0.6, 1, 2}, {0.25, 1, 1}, {0.1, 1, 1}}),
                Map.entry("crimson_nether_golem", new double[][] {{1, 4, 8}, {0.7, 2, 4}, {0.5, 1, 2}, {0.2, 1, 1}, {0.25, 1, 1}}),
                Map.entry("crimson_pyre_executioner", new double[][] {{1, 2, 4}, {0.8, 4, 8}, {0.4, 1, 2}, {0.35, 1, 1}, {0.4, 1, 1}}),
                Map.entry("floating_jellyfish", new double[][] {{0.75, 1, 2}, {0.5, 1, 3}}),
                Map.entry("magma_core_siege_golem", new double[][] {{1, 2, 4}, {0.8, 4, 8}, {0.4, 1, 2}, {0.35, 1, 1}, {0.4, 1, 1}, {0.3, 1, 2}, {0.08, 1, 1}, {0.3, 1, 1}}),
                Map.entry("magma_wyrm_guard", new double[][] {{1, 2, 4}, {0.8, 4, 8}, {0.4, 1, 2}, {0.35, 1, 1}, {0.4, 1, 1}}),
                // pool 0 is the nested vanilla piglin table
                Map.entry("piglin_bastion_executioner", new double[][] {{1, 1, 1}, {1, 2, 5}, {0.25, 1, 1}, {0.08, 1, 1}}));

        for (var e : expected.entrySet()) {
            JsonObject table = JsonParser.parseString(Files.readString(ENTITY_LOOT_DIR.resolve(e.getKey() + ".json"))).getAsJsonObject();
            assertEquals("moreminecrafts:entities/" + e.getKey(), table.get("random_sequence").getAsString());
            JsonArray pools = table.getAsJsonArray("pools");
            assertEquals(e.getValue().length, pools.size(), e.getKey() + " pool count");
            for (int i = 0; i < pools.size(); i++) {
                double[] want = e.getValue()[i];
                JsonObject pool = pools.get(i).getAsJsonObject();
                String where = e.getKey() + " pool " + i;
                assertEquals(1, pool.get("rolls").getAsInt(), where + " rolls");
                if (want[0] < 1.0) {
                    JsonObject cond = pool.getAsJsonObject("condition");
                    assertNotNull(cond, where + " needs a random_chance condition");
                    assertEquals("minecraft:random_chance", cond.get("type").getAsString(), where);
                    assertEquals(want[0], cond.get("chance").getAsDouble(), 1.0E-9, where + " chance");
                } else {
                    assertFalse(pool.has("condition"), where + " drops every kill");
                }
                JsonObject entry = pool.getAsJsonArray("entries").get(0).getAsJsonObject();
                int min = (int) want[1], max = (int) want[2];
                JsonObject setCount = null;
                if (entry.has("modifier")) {
                    for (JsonElement m : entry.getAsJsonArray("modifier")) {
                        if ("minecraft:set_count".equals(m.getAsJsonObject().get("type").getAsString())) setCount = m.getAsJsonObject();
                    }
                }
                if (min == 1 && max == 1) {
                    assertNull(setCount, where + " needs no set_count for x1");
                } else {
                    assertNotNull(setCount, where + " needs a set_count modifier");
                    JsonObject count = setCount.getAsJsonObject("count");
                    assertEquals("minecraft:uniform", count.get("type").getAsString(), where);
                    assertEquals(min, count.get("min").getAsInt(), where + " min");
                    assertEquals(max, count.get("max").getAsInt(), where + " max");
                }
            }
        }
    }

    private static void collectLegacyKeys(JsonElement el, String file, String path, List<String> out) {
        if (el.isJsonArray()) {
            JsonArray arr = el.getAsJsonArray();
            for (int i = 0; i < arr.size(); i++) collectLegacyKeys(arr.get(i), file, path + "[" + i + "]", out);
        } else if (el.isJsonObject()) {
            for (var e : el.getAsJsonObject().entrySet()) {
                String key = e.getKey();
                if (key.equals("functions") || key.equals("function") || key.equals("conditions")) {
                    out.add(file + " " + path + "." + key);
                }
                collectLegacyKeys(e.getValue(), file, path + "." + key, out);
            }
        }
    }
}
