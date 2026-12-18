package dev.itzgamesgd.moreminecrafts.accessory;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Owner 2026-12-18: each high-tier elite drops its own material on 30% of kills, and four craft its accessory. */
class EliteAccessoryResourceTest {
    private static final Path DATA = Path.of("src/main/resources/data/moreminecrafts");
    private static final Path ASSETS = Path.of("src/main/resources/assets/moreminecrafts");

    private record Line(String elite, String material, AccessoryDefinition accessory) {}

    private static final List<Line> LINES = List.of(
            new Line("basalt_colossus_golem", "basalt_carapace_shard", AccessoryDefinition.T1_BASALT_CREST),
            new Line("magma_core_siege_golem", "siege_piston_core", AccessoryDefinition.T1_PISTON_GAUNTLET),
            new Line("basalt_rift_marauder", "rift_horn_fragment", AccessoryDefinition.T1_RIFT_HORN));

    @Test void eachHighEliteDropsOnlyItsOwnMaterialAtThirtyPercent() throws IOException {
        for (Line line : LINES) {
            JsonObject table = json(DATA.resolve("loot_table/entities/" + line.elite() + ".json"));
            int found = 0;
            for (JsonElement poolElement : table.getAsJsonArray("pools")) {
                JsonObject pool = poolElement.getAsJsonObject();
                for (JsonElement entry : pool.getAsJsonArray("entries")) {
                    JsonElement nameElement = entry.getAsJsonObject().get("name");
                    if (nameElement == null) continue;
                    String name = nameElement.getAsString();
                    for (Line other : LINES) {
                        if (!name.equals("moreminecrafts:" + other.material())) continue;
                        assertEquals(line, other, line.elite() + " must not drop " + name);
                        JsonObject condition = pool.getAsJsonObject("condition");
                        assertEquals("minecraft:random_chance", condition.get("type").getAsString());
                        assertEquals(EliteAccessoryRules.MATERIAL_DROP_CHANCE, condition.get("chance").getAsFloat(), 1e-6);
                        assertFalse(entry.getAsJsonObject().has("modifier"), "one material per drop");
                        found++;
                    }
                }
            }
            assertEquals(1, found, line.elite() + " drops its material from exactly one pool");
        }
    }

    @Test void fourMaterialsCraftTheAccessoryInATwoByTwoGrid() throws IOException {
        for (Line line : LINES) {
            JsonObject recipe = json(DATA.resolve("recipe/" + line.accessory().registryId() + ".json"));
            assertEquals("minecraft:crafting_shaped", recipe.get("type").getAsString());
            assertEquals(List.of("MM", "MM"), recipe.getAsJsonArray("pattern").asList().stream().map(JsonElement::getAsString).toList());
            assertEquals(1, recipe.getAsJsonObject("key").size());
            assertEquals(EliteAccessoryRules.MATERIALS_PER_ACCESSORY, String.join("", recipe.getAsJsonArray("pattern").asList().stream().map(JsonElement::getAsString).toList()).length());
            assertEquals("moreminecrafts:" + line.material(), recipe.getAsJsonObject("key").get("M").getAsString());
            assertEquals("moreminecrafts:" + line.accessory().registryId(), recipe.getAsJsonObject("result").get("id").getAsString());
            assertEquals(1, recipe.getAsJsonObject("result").get("count").getAsInt());
        }
    }

    @Test void materialsAndAccessoriesHaveModelsAndBothLanguages() throws IOException {
        JsonObject ko = json(ASSETS.resolve("lang/ko_kr.json"));
        JsonObject en = json(ASSETS.resolve("lang/en_us.json"));
        for (Line line : LINES) {
            assertTrue(line.accessory().isT1(), line.accessory() + " uses T1 stone-only enhancement");
            for (String id : List.of(line.material(), line.accessory().registryId())) {
                assertTrue(Files.exists(ASSETS.resolve("items/" + id + ".json")), id + " item definition");
                assertTrue(Files.exists(ASSETS.resolve("models/item/" + id + ".json")), id + " model");
                assertTrue(ko.has("item.moreminecrafts." + id), id + " Korean name");
                assertTrue(en.has("item.moreminecrafts." + id), id + " English name");
            }
        }
    }

    @Test void growthTablesCoverPlusZeroToPlusFive() {
        assertEquals(6, AccessoryEnhancementCatalog.table(AccessoryDefinition.T1_BASALT_CREST).get(EliteAccessoryRules.CREST_CHANCE_STAT).size());
        assertEquals(6, AccessoryEnhancementCatalog.table(AccessoryDefinition.T1_PISTON_GAUNTLET).get(EliteAccessoryRules.PISTON_KNOCKBACK_STAT).size());
        assertEquals(6, AccessoryEnhancementCatalog.table(AccessoryDefinition.T1_RIFT_HORN).get(EliteAccessoryRules.RIFT_FIRE_STAT).size());
    }

    private static JsonObject json(Path path) throws IOException {
        return JsonParser.parseString(Files.readString(path)).getAsJsonObject();
    }
}
