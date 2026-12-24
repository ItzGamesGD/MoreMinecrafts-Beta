package dev.itzgamesgd.moreminecrafts.st11;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.itzgamesgd.moreminecrafts.st11.worldgen.St11Layout;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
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
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.phys.Vec3;

/**
 * Rendered-client capture of NATURALLY GENERATED ST-11 structures (gated by {@code -Dmm.st11.worldgen.client=true}). A
 * real client joins a dedicated server with normal world generation ({@code -Dmm.st11.worldgen.client.seed}); the
 * server finds one start of each build in the Nether through the vanilla locate path (placement-grid scan when locate
 * finds none) and generates it; the test places nothing. For each build it takes the manifest's first two {@code far}
 * views and its first {@code mid} view (the entrance side), turned with the start's rotation. Screenshots and
 * {@code manifest.json} go to {@code -Dmm.st11.worldgen.client.out}.
 */
public final class St11WorldgenClientCapture implements FabricClientGameTest {
    private record View(String name, BlockPos eye, BlockPos look) {}

    @Override
    public void runTest(ClientGameTestContext context) {
        if (!Boolean.getBoolean("mm.st11.worldgen.client")) return;
        Path out = Path.of(System.getProperty("mm.st11.worldgen.client.out", "build/st11-worldgen/captures"));
        long seed = Long.getLong("mm.st11.worldgen.client.seed", 10079L);
        Map<String, Object> manifest = new LinkedHashMap<>();
        List<Map<String, Object>> captures = new ArrayList<>();
        List<Map<String, Object>> targets = new ArrayList<>();
        manifest.put("minecraft", "26.3");
        manifest.put("seed", seed);
        manifest.put("world", "default world generation; ST-11 starts found in the Nether by the vanilla locate path; nothing placed by the test");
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
                .adjustSettings(settings -> settings.setSeed(Long.toString(seed))).createServer(properties)) {
            // locate and verify before the client joins: the search blocks the server thread long enough to time a client out
            List<St11NaturalCheck.Found> found = new ArrayList<>();
            List<List<View>> views = new ArrayList<>();
            List<JsonObject> entries = new ArrayList<>();
            server.runOnServer(s -> {
                ServerLevel nether = s.getLevel(Level.NETHER);
                JsonObject json = St11WorldgenCheck.manifest(s);
                var set = nether.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET).getValue(Identifier.fromNamespaceAndPath("moreminecrafts", "st11_lava_sea"));
                RandomSpreadStructurePlacement placement = (RandomSpreadStructurePlacement) set.placement();
                Set<Long> seen = new HashSet<>();
                for (St11Layout.Def def : St11Layout.DEFS) {
                    List<St11NaturalCheck.Found> list = St11NaturalCheck.locate(nether, def, St11NaturalProbe.ORIGINS, 1, 64, seen);
                    if (list.isEmpty()) list = St11NaturalCheck.scanGrid(nether, def, placement, BlockPos.ZERO, 40, 1, seen);
                    if (list.isEmpty()) continue;
                    St11NaturalCheck.Found f = list.getFirst();
                    JsonObject entry = St11WorldgenCheck.entry(json, def.id());
                    St11WorldgenCheck.Build build = St11WorldgenCheck.build(nether.getStructureTemplateManager(), def);
                    Map<String, Object> t = new LinkedHashMap<>();
                    t.put("id", def.id());
                    t.put("method", f.method());
                    t.put("chunk", f.chunk().x() + "," + f.chunk().z());
                    t.put("ground", f.ground().toShortString());
                    t.put("rotation", f.rotation().name());
                    t.put("biome", nether.getBiome(f.ground()).getRegisteredName());
                    Map<String, Object> v = St11NaturalCheck.verify(nether, f, build, entry);
                    for (String k : List.of("cells_checked", "non_air_mismatch", "air_mismatch", "original_open_lava_share", "entrance_blocked",
                            "support_columns_floating", "st11_overlaps")) t.put(k, v.get(k));
                    targets.add(t);
                    found.add(f);
                    views.add(pickViews(entry));
                    entries.add(entry);
                }
            });
            if (found.isEmpty()) throw new AssertionError("no ST-11 structure found in the Nether for seed " + seed);
            try (TestDedicatedServerConnection connection = server.connect()) {
                context.waitFor(c -> c.player != null && c.level != null);
                context.runOnClient(c -> { c.gui.hud.toggle(); c.options.renderDistance().set(10); });
                server.runOnServer(s -> {
                    ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
                    player.setGameMode(GameType.SPECTATOR);
                    player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 20 * 3600, 0, false, false, false));
                });
                for (int i = 0; i < found.size(); i++) {
                    St11NaturalCheck.Found f = found.get(i);
                    for (View v : views.get(i)) captures.add(capture(context, server, connection, out, "st11-" + f.id().substring(5) + "-" + v.name(), f, v));
                }
                // fire proofing (owner decision, PR #394): the same views of G and B as generated (after) and with the
                // replaced cells put back to the design-branch blocks (before); the world is restored afterwards
                List<Map<String, Object>> fire = new ArrayList<>();
                for (int i = 0; i < found.size(); i++) {
                    St11NaturalCheck.Found f = found.get(i);
                    if (!FIRE_COMPARE.contains(f.id())) continue;
                    var replaced = entries.get(i).getAsJsonObject("fire_proofing").getAsJsonArray("replaced");
                    if (replaced.isEmpty()) continue;
                    Map<BlockPos, String[]> cells = new LinkedHashMap<>();
                    for (JsonElement r : replaced) {
                        var a = r.getAsJsonArray();
                        cells.put(St11WorldgenCheck.pos(a.get(0).getAsJsonArray()), new String[] {a.get(1).getAsString(), a.get(2).getAsString()});
                    }
                    for (View v : fireViews(entries.get(i), cells.keySet())) {
                        String base = "st11-" + f.id().substring(5) + "-fire-" + v.name();
                        Map<String, Object> after = capture(context, server, connection, out, base + "-after", f, v);
                        int changed = setCells(server, f, cells, 0);
                        Map<String, Object> before = capture(context, server, connection, out, base + "-before", f, v);
                        setCells(server, f, cells, 1);
                        Map<String, Object> pair = new LinkedHashMap<>();
                        pair.put("structure", f.id());
                        pair.put("view", v.name());
                        pair.put("before", before.get("file"));
                        pair.put("after", after.get("file"));
                        pair.put("cells_reverted", changed);
                        fire.add(pair);
                    }
                }
                manifest.put("fire_before_after", fire);
                manifest.put("client", context.computeOnClient(c -> Map.of("window", c.getWindow().getWidth() + "x" + c.getWindow().getHeight(),
                        "fov", c.options.fov().get(), "render_distance", c.options.renderDistance().get())));
            }
        }
        manifest.put("status", "PASS");
        try {
            Files.createDirectories(out);
            Files.writeString(out.resolve("manifest.json"), new GsonBuilder().setPrettyPrinting().create().toJson(manifest), StandardCharsets.UTF_8);
        } catch (Exception e) { throw new AssertionError(e); }
        System.out.println("ST11_WORLDGEN_CLIENT_CAPTURE_COMPLETE " + captures.size());
    }

    static final Set<String> FIRE_COMPARE = Set.of("st11_penal_galley", "st11_ossuary");

    /** The far view aimed closest to a fire-proofed cell, and the two interior or mid views closest to one (within 12 blocks). */
    static List<View> fireViews(JsonObject entry, Set<BlockPos> cells) {
        List<Map.Entry<Double, View>> scored = new ArrayList<>();
        View far = null;
        double farBest = Double.MAX_VALUE;
        for (JsonElement e : entry.getAsJsonArray("views")) {
            JsonObject v = e.getAsJsonObject();
            String kind = v.get("kind").getAsString();
            if (kind.equals("far")) {
                View view = new View(v.get("name").getAsString(), St11WorldgenCheck.pos(v.getAsJsonArray("eye")), St11WorldgenCheck.pos(v.getAsJsonArray("look")));
                double d = Double.MAX_VALUE;
                for (BlockPos c : cells) d = Math.min(d, Math.sqrt(c.distSqr(view.look())));
                if (d < farBest) { farBest = d; far = view; }
                continue;
            }
            if (!kind.equals("interior") && !kind.equals("mid")) continue;
            View view = new View(v.get("name").getAsString(), St11WorldgenCheck.pos(v.getAsJsonArray("eye")), St11WorldgenCheck.pos(v.getAsJsonArray("look")));
            double best = Double.MAX_VALUE;
            for (BlockPos c : cells) best = Math.min(best, Math.sqrt(c.distSqr(view.look())) + 0.25 * Math.sqrt(c.distSqr(view.eye())));
            if (best <= 12) scored.add(Map.entry(best, view));
        }
        scored.sort(Map.Entry.comparingByKey());
        List<View> out = new ArrayList<>();
        if (far != null && farBest <= 24) out.add(far);
        for (int i = 0; i < Math.min(2, scored.size()); i++) out.add(scored.get(i).getValue());
        return out;
    }

    /** Sets the listed authored cells of a found start to column {@code which} (0 = design-branch block, 1 = look-alike). */
    private static int setCells(TestDedicatedServerContext server, St11NaturalCheck.Found f, Map<BlockPos, String[]> cells, int which) {
        int[] n = {0};
        server.runOnServer(s -> {
            ServerLevel nether = s.getLevel(Level.NETHER);
            for (var e : cells.entrySet()) {
                BlockPos at = St11Layout.worldPos(e.getKey(), f.ground(), f.rotation());
                net.minecraft.world.level.block.state.BlockState state;
                try {
                    state = net.minecraft.commands.arguments.blocks.BlockStateParser.parseForBlock(
                            nether.registryAccess().lookupOrThrow(Registries.BLOCK), e.getValue()[which], false).blockState();
                } catch (com.mojang.brigadier.exceptions.CommandSyntaxException ex) { throw new AssertionError(ex); }
                if (nether.setBlock(at, state.rotate(f.rotation()), net.minecraft.world.level.block.Block.UPDATE_CLIENTS)) n[0]++;
            }
        });
        return n[0];
    }

    /** The first two far views and the first mid view (entrance side) of a build. */
    static List<View> pickViews(JsonObject entry) {
        List<View> far = new ArrayList<>(), mid = new ArrayList<>();
        for (JsonElement e : entry.getAsJsonArray("views")) {
            JsonObject v = e.getAsJsonObject();
            View view = new View(v.get("name").getAsString(), St11WorldgenCheck.pos(v.getAsJsonArray("eye")), St11WorldgenCheck.pos(v.getAsJsonArray("look")));
            String kind = v.get("kind").getAsString();
            if (kind.equals("far") && far.size() < 2) far.add(view);
            if (kind.equals("mid") && mid.isEmpty()) mid.add(view);
        }
        List<View> out = new ArrayList<>(far);
        out.addAll(mid);
        return out;
    }

    private static Map<String, Object> capture(ClientGameTestContext context, TestDedicatedServerContext server, TestDedicatedServerConnection connection,
            Path out, String name, St11NaturalCheck.Found f, View v) {
        Rotation rotation = f.rotation();
        BlockPos feet = St11Layout.worldPos(v.eye(), f.ground(), rotation);
        BlockPos look = St11Layout.worldPos(v.look(), f.ground(), rotation);
        double x = feet.getX() + 0.5, y = feet.getY() - 1.62, z = feet.getZ() + 0.5;
        double tx = look.getX() + 0.5, ty = look.getY() + 0.5, tz = look.getZ() + 0.5;
        float yaw = (float) Math.toDegrees(Math.atan2(-(tx - x), tz - z));
        float pitch = (float) -Math.toDegrees(Math.atan2(ty - (y + 1.62), Math.hypot(tx - x, tz - z)));
        Map<String, Object> cap = new LinkedHashMap<>();
        cap.put("name", name);
        cap.put("structure", f.id());
        cap.put("rotation", rotation.name());
        cap.put("world_eye", List.of(x, y + 1.62, z));
        cap.put("yaw", yaw);
        cap.put("pitch", pitch);
        server.runOnServer(s -> s.getPlayerList().getPlayers().getFirst().teleportTo(s.getLevel(Level.NETHER), x, y, z, Set.of(), yaw, pitch, true));
        boolean reached = true;
        try {
            context.waitFor(c -> c.level != null && c.level.dimension() == Level.NETHER && c.player.position().distanceTo(new Vec3(x, y, z)) < 0.6, 1200);
        } catch (AssertionError | RuntimeException e) {
            reached = false;
        }
        var box = f.box();
        boolean loaded = true;
        try {
            context.waitFor(c -> {
                for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++)
                    for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++)
                        if (!c.level.getChunkSource().hasChunk(cx, cz)) return false;
                return true;
            }, 2400);
        } catch (AssertionError | RuntimeException e) {
            loaded = false;
        }
        connection.waitForClientboundPackets();
        String target = context.computeOnClient(c -> String.valueOf(BuiltInRegistries.BLOCK.getKey(c.level.getBlockState(look).getBlock())));
        context.waitTicks(100);
        connection.waitForClientboundPackets();
        context.waitTicks(10);
        cap.put("position_reached", reached);
        cap.put("structure_chunks_loaded_on_client", loaded);
        cap.put("client_look_target_block", target);
        Path shot = context.takeScreenshot(name);
        try {
            Files.createDirectories(out);
            Files.copy(shot, out.resolve(shot.getFileName()), StandardCopyOption.REPLACE_EXISTING);
            cap.put("file", shot.getFileName().toString());
        } catch (Exception e) { throw new AssertionError(e); }
        return cap;
    }
}
