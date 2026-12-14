package dev.itzgamesgd.moreminecrafts.mob.elite;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** Owner 2026-12-14: the Abyssal Diving-Bell Automaton always drops a tidal relic core (100%). */
class AutomatonLootResourceTest {
    @Test void tidalRelicCoreIsAGuaranteedDrop() throws Exception {
        JsonObject table = JsonParser.parseString(Files.readString(
                Path.of("src/main/resources/data/moreminecrafts/loot_table/entities/abyssal_diving_bell_automaton.json"))).getAsJsonObject();
        boolean found = false;
        for (JsonElement p : table.getAsJsonArray("pools")) {
            JsonObject pool = p.getAsJsonObject();
            for (JsonElement e : pool.getAsJsonArray("entries")) {
                if (e.getAsJsonObject().get("name").getAsString().equals("moreminecrafts:tidal_relic_core")) {
                    found = true;
                    assertFalse(pool.has("conditions"), "the core pool has no chance condition");
                    assertEquals(1, pool.get("rolls").getAsInt());
                }
            }
        }
        assertTrue(found, "the automaton loot table contains the tidal relic core");
    }
}
