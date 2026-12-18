package dev.itzgamesgd.moreminecrafts.sample;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Validation-only preview catalog written by scripts/visual_validation/sample_model_prepare.py (CI-generated; absent in normal
 * runs, in which case no sample entity exists). Entries are NOT gameplay content: no stats, spawns, loot or authority.
 */
public final class SampleModelCatalog {
    public record Entry(String key, float width, float height) {}

    private SampleModelCatalog() {}

    public static List<Entry> load() {
        List<Entry> out = new ArrayList<>();
        try (InputStream in = SampleModelCatalog.class.getResourceAsStream("/assets/moreminecrafts/sample_catalog.json")) {
            if (in == null) return out;
            for (JsonElement e : JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonArray()) {
                var o = e.getAsJsonObject();
                out.add(new Entry(o.get("key").getAsString(), o.get("width").getAsFloat(), o.get("height").getAsFloat()));
            }
        } catch (IOException ex) {
            throw new IllegalStateException("Cannot read sample catalog", ex);
        }
        return out;
    }
}
