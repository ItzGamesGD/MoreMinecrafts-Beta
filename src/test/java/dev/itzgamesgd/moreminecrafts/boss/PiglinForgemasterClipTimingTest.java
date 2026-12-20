package dev.itzgamesgd.moreminecrafts.boss;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/**
 * Locks the Forgemaster's skill clips to the server's timing table ({@link PiglinForgemaster.Skill}): every clip is
 * exactly {@code ticks / 20} seconds long and carries a {@code hit} marker at {@code hit / 20}, so reworking the poses
 * (tools/bbmodel/forgemaster_clips.py) can never move the moment the skill takes effect.
 */
class PiglinForgemasterClipTimingTest {
    private static final Path MODEL = Path.of("src/main/resources/assets/moreminecrafts/entity_models/piglin_forgemaster.json");
    private static final double EPS = 0.001;

    @Test void everySkillClipMatchesTheServerTimingTable() throws Exception {
        JsonObject animations = JsonParser.parseString(Files.readString(MODEL)).getAsJsonObject().getAsJsonObject("animations");
        int checked = 0;
        for (PiglinForgemaster.Skill skill : PiglinForgemaster.Skill.values()) {
            if (skill == PiglinForgemaster.Skill.NONE) continue;
            assertTrue(animations.has(skill.animation), "missing clip " + skill.animation);
            JsonObject clip = animations.getAsJsonObject(skill.animation);
            assertEquals(skill.ticks / 20.0, clip.get("length").getAsDouble(), EPS, skill.animation + " length");
            assertTrue(clip.has("markers") && clip.getAsJsonObject("markers").has("hit"), skill.animation + " needs a hit marker");
            assertEquals(skill.hit / 20.0, clip.getAsJsonObject("markers").get("hit").getAsDouble(), EPS, skill.animation + " hit time");
            checked++;
        }
        assertEquals(8, checked, "the Forgemaster has eight skill clips");
    }

    @Test void locomotionAndDeathClipsExist() throws Exception {
        JsonObject animations = JsonParser.parseString(Files.readString(MODEL)).getAsJsonObject().getAsJsonObject("animations");
        for (String name : new String[]{"idle", "walk", "death"}) assertTrue(animations.has(name), name);
        assertEquals("loop", animations.getAsJsonObject("walk").get("loop").getAsString());
    }
}
