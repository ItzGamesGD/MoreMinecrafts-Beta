package dev.itzgamesgd.moreminecrafts.special.t3;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.itzgamesgd.moreminecrafts.sfx.SfxCues;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.phys.Vec3;

/** T3 shared sound cues (owner 2026-12-19, design §1.5): registration, sounds.json, subtitles and the replace hook. */
public final class T3SfxGameTests {
    private static JsonObject json(String path) {
        try (InputStream in = SfxCues.class.getClassLoader().getResourceAsStream(path)) {
            if (in == null) throw new IllegalStateException("missing resource " + path);
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @GameTest
    public void t3_sfx_everyLayerIsAModEventThatPointsAtItsVanillaSound(GameTestHelper ctx) {
        JsonObject sounds = json("assets/moreminecrafts/sounds.json");
        JsonObject en = json("assets/moreminecrafts/lang/en_us.json");
        JsonObject ko = json("assets/moreminecrafts/lang/ko_kr.json");
        Set<String> expected = new HashSet<>();
        for (SfxCues.Cue cue : SfxCues.Cue.values()) {
            ctx.assertTrue(!cue.layers().isEmpty(), cue + " has at least one layer");
            for (int i = 0; i < cue.layers().size(); i++) {
                SoundEvent vanilla = cue.layers().get(i).vanilla();
                SoundEvent event = cue.event(i);
                String path = cue.eventId(i).getPath();
                expected.add(path);
                ctx.assertTrue(event != null && BuiltInRegistries.SOUND_EVENT.containsKey(cue.eventId(i)),
                        cue + " layer " + (i + 1) + " is registered as " + cue.eventId(i));
                ctx.assertTrue(event.fixedRange().equals(vanilla.fixedRange()),
                        cue + " layer " + (i + 1) + " keeps the vanilla hearing range rule");
                JsonObject entry = sounds.getAsJsonObject(path);
                ctx.assertTrue(entry != null, "sounds.json has " + path);
                JsonArray list = entry.getAsJsonArray("sounds");
                ctx.assertTrue(list.size() == 1, path + " has exactly one placeholder sound");
                JsonObject s = list.get(0).getAsJsonObject();
                ctx.assertTrue("event".equals(s.get("type").getAsString())
                                && vanilla.location().toString().equals(s.get("name").getAsString()),
                        path + " points at the vanilla event " + vanilla.location() + " (was " + s + ")");
                JsonElement subtitle = entry.get("subtitle");
                if (i == 0) {
                    ctx.assertTrue(subtitle != null && cue.subtitleKey().equals(subtitle.getAsString()),
                            path + " carries the weapon subtitle " + cue.subtitleKey());
                    ctx.assertTrue(en.has(cue.subtitleKey()) && ko.has(cue.subtitleKey()),
                            cue.subtitleKey() + " is translated in en_us and ko_kr");
                } else {
                    ctx.assertTrue(subtitle == null, path + " (a later layer) has no subtitle, one subtitle per moment");
                }
            }
        }
        ctx.assertTrue(sounds.keySet().equals(expected), "sounds.json holds exactly the SfxCues layers");
        ctx.succeed();
    }

    @GameTest
    public void t3_sfx_replacementTakesOverAndCanBeRemoved(GameTestHelper ctx) {
        SfxCues.Cue cue = SfxCues.Cue.T3_THUNDER_STRIKE_BOLT;
        float[] seen = {Float.NaN};
        Vec3[] at = {null};
        SfxCues.replace(cue, (level, c, pos, pitchOffset) -> {
            seen[0] = pitchOffset;
            at[0] = pos;
            return true;
        });
        try {
            Vec3 pos = ctx.absoluteVec(new Vec3(1.5, 1.0, 1.5));
            SfxCues.play(ctx.getLevel(), cue, pos, 0.3F);
            ctx.assertTrue(seen[0] == 0.3F && pos.equals(at[0]), "the replacement received the cue position and pitch offset");
        } finally {
            SfxCues.replace(cue, null);
        }
        seen[0] = Float.NaN;
        SfxCues.play(ctx.getLevel(), cue, ctx.absoluteVec(new Vec3(1.5, 1.0, 1.5)), 0.0F);
        ctx.assertTrue(Float.isNaN(seen[0]), "after removal the placeholder plays again (replacement not called)");
        ctx.succeed();
    }
}
