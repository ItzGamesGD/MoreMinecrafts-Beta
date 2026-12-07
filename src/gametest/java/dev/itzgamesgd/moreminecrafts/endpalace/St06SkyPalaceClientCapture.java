package dev.itzgamesgd.moreminecrafts.endpalace;

import com.google.gson.GsonBuilder;
import dev.itzgamesgd.moreminecrafts.endpalace.worldgen.St06SkyPalaceLayout;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;

/**
 * Rendered-client capture of NATURALLY GENERATED ST-06 palaces (gated by {@code -Dmm.st06.client=true}). A real client
 * joins a dedicated server with normal world generation and the given seed ({@code -Dmm.st06.client.seed}); the server
 * finds starts in the End through the vanilla locate path and verifies every template cell; the test places nothing.
 * Screenshots and {@code manifest.json} go to {@code -Dmm.st06.client.out}.
 */
public final class St06SkyPalaceClientCapture implements FabricClientGameTest {
    /** Camera feet and look target in the authored frame (authored (0,0,0) = island top under the keep). */
    private record View(String name, double x, double y, double z, double tx, double ty, double tz) {}

    private static final List<View> VIEWS = List.of(
            new View("exterior-south-oblique", 40, 40, 95, 0, 30, 0),
            new View("exterior-north-oblique", -40, 40, -95, 0, 30, 0),
            new View("exterior-east", 100, 35, -10, 0, 25, 0),
            new View("exterior-west", -100, 35, 10, 0, 25, 0),
            new View("aerial", -60, 150, -60, 0, 20, 0),
            new View("island-underside-and-terrain", 70, -40, 70, 0, -10, 0),
            new View("keep-interior", 0, 7, 0, 0, 9, -10),
            new View("west-tower-interior", -46, 10, -14, -46, 12, -4),
            new View("northeast-bridge", 44, 29, -38, 50, 30, -10));

    @Override
    public void runTest(ClientGameTestContext context) {
        if (!Boolean.getBoolean("mm.st06.client")) return;
        Path out = Path.of(System.getProperty("mm.st06.client.out", "build/st06-sky-palace/captures"));
        long seed = Long.getLong("mm.st06.client.seed", 10079L);
        int maxTargets = Integer.getInteger("mm.st06.client.max", 2);
        Map<String, Object> manifest = new LinkedHashMap<>();
        List<Map<String, Object>> captures = new ArrayList<>();
        List<Map<String, Object>> targets = new ArrayList<>();
        manifest.put("minecraft", "26.3");
        manifest.put("seed", seed);
        manifest.put("world", "default world generation; palaces found in the End by the vanilla locate path; nothing placed by the test");
        manifest.put("night_vision", true);
        manifest.put("targets", targets);
        manifest.put("captures", captures);
        Properties properties = new Properties();
        properties.setProperty("online-mode", "false");
        properties.setProperty("level-seed", Long.toString(seed));
        properties.setProperty("level-type", "minecraft:normal");
        properties.setProperty("generate-structures", "true");
        properties.setProperty("spawn-protection", "0");
        properties.setProperty("spawn-monsters", "false");
        properties.setProperty("view-distance", "12");
        properties.setProperty("simulation-distance", "6");
        properties.setProperty("max-tick-time", "-1");
        try (TestDedicatedServerContext server = context.worldBuilder().setUseConsistentSettings(false)
                .adjustSettings(settings -> settings.setSeed(Long.toString(seed))).createServer(properties);
             TestDedicatedServerConnection connection = server.connect()) {
            context.waitFor(c -> c.player != null && c.level != null);
            context.runOnClient(c -> { c.gui.hud.toggle(); c.options.renderDistance().set(12); });
            List<St06PlacementCheck.Found> found = new ArrayList<>();
            server.runOnServer(s -> {
                ServerLevel end = s.getLevel(Level.END);
                var cells = St06PlacementCheck.authoredCells(end.getStructureTemplateManager());
                for (var f : St06PlacementCheck.locate(end, St06NaturalProbe.ORIGINS, maxTargets)) {
                    Map<String, Object> t = new LinkedHashMap<>();
                    t.put("chunk", f.chunk().x() + "," + f.chunk().z());
                    t.put("ground", f.ground().toShortString());
                    t.put("rotation", f.rotation().name());
                    t.put("pieces", f.pieces());
                    t.putAll(St06PlacementCheck.verify(end, f, cells));
                    targets.add(t);
                    found.add(f);
                }
                ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
                player.setGameMode(GameType.SPECTATOR);
                player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 20 * 3600, 0, false, false, false));
            });
            if (found.isEmpty()) throw new AssertionError("no ST-06 palace found in the End for seed " + seed);
            for (int i = 0; i < found.size(); i++) {
                var f = found.get(i);
                for (View v : VIEWS) captures.add(capture(context, server, connection, out, "st06-" + i + "-" + v.name, f.ground(), f.rotation(), v, true));
            }
            manifest.put("client", context.computeOnClient(c -> Map.of("window", c.getWindow().getWidth() + "x" + c.getWindow().getHeight(),
                    "fov", c.options.fov().get(), "render_distance", c.options.renderDistance().get())));
        }
        manifest.put("status", "PASS");
        try {
            Files.createDirectories(out);
            Files.writeString(out.resolve("manifest.json"), new GsonBuilder().setPrettyPrinting().create().toJson(manifest), StandardCharsets.UTF_8);
        } catch (Exception e) { throw new AssertionError(e); }
        System.out.println("ST06_CLIENT_CAPTURE_COMPLETE " + captures.size());
    }

    private static Map<String, Object> capture(ClientGameTestContext context, TestDedicatedServerContext server, TestDedicatedServerConnection connection,
            Path out, String name, BlockPos ground, Rotation rotation, View v, boolean longWait) {
        BlockPos feet = St06SkyPalaceLayout.worldPos(BlockPos.containing(v.x, v.y, v.z), ground, rotation);
        BlockPos look = St06SkyPalaceLayout.worldPos(BlockPos.containing(v.tx, v.ty, v.tz), ground, rotation);
        double x = feet.getX() + 0.5, y = feet.getY(), z = feet.getZ() + 0.5;
        double tx = look.getX() + 0.5, ty = look.getY() + 0.5, tz = look.getZ() + 0.5;
        float yaw = (float) Math.toDegrees(Math.atan2(-(tx - x), tz - z));
        float pitch = (float) -Math.toDegrees(Math.atan2(ty - (y + 1.62), Math.hypot(tx - x, tz - z)));
        Map<String, Object> cap = new LinkedHashMap<>();
        cap.put("name", name);
        cap.put("world_feet", List.of(x, y, z));
        cap.put("yaw", yaw);
        cap.put("pitch", pitch);
        server.runOnServer(s -> s.getPlayerList().getPlayers().getFirst().teleportTo(s.getLevel(Level.END), x, y, z, Set.of(), yaw, pitch, true));
        boolean reached = true;
        try {
            context.waitFor(c -> c.level != null && c.level.dimension() == Level.END && c.player.position().distanceTo(new Vec3(x, y, z)) < 0.6, 1200);
        } catch (RuntimeException e) {
            reached = false;
        }
        // Wait until the client holds every chunk of this palace (not the whole view area), then let them render.
        var box = St06SkyPalaceLayout.completionBox(ground, rotation);
        boolean palaceLoaded = true;
        try {
            context.waitFor(c -> {
                for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++)
                    for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++)
                        if (!c.level.getChunkSource().hasChunk(cx, cz)) return false;
                return true;
            }, 2400);
        } catch (AssertionError | RuntimeException e) {
            palaceLoaded = false;
        }
        connection.waitForClientboundPackets();
        String target = context.computeOnClient(c -> String.valueOf(BuiltInRegistries.BLOCK.getKey(c.level.getBlockState(look).getBlock())));
        context.waitTicks(longWait ? 160 : 40);
        connection.waitForClientboundPackets();
        context.waitTicks(10);
        cap.put("position_reached", reached);
        cap.put("palace_chunks_loaded_on_client", palaceLoaded);
        cap.put("client_look_target_block", target);
        cap.put("client_look_target_loaded", context.computeOnClient(c -> c.level.getChunkSource().hasChunk(look.getX() >> 4, look.getZ() >> 4)));
        Path shot = context.takeScreenshot(name);
        try {
            Files.createDirectories(out);
            Files.copy(shot, out.resolve(shot.getFileName()), StandardCopyOption.REPLACE_EXISTING);
            cap.put("file", shot.getFileName().toString());
        } catch (Exception e) { throw new AssertionError(e); }
        return cap;
    }
}
