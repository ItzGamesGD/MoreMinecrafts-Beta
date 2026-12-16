package dev.itzgamesgd.moreminecrafts.st11;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.stream.IntStream;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.Vec3;

/**
 * ST-11 design-round capture (gated by {@code -Dmm.st11.capture=true}). NOT worldgen registration: a real client joins a
 * dedicated server (normal world generation, vanilla structures off), the server searches the Nether for wide open lava
 * seas with the noise generator's base columns, and the test places each candidate template from
 * {@code tools/st11-nether-lava} on its own site with the authored y 0 on the top lava block. Every view in the
 * candidate manifest is then captured from a spectator camera. Screenshots and {@code manifest.json} go to
 * {@code -Dmm.st11.capture.out}.
 *
 * <p>Round 2: {@code -Dmm.st11.capture.reserved=x,z;x,z;...} keeps new sites 288 blocks away from
 * sites already published (round 1), and a candidate whose manifest entry has a {@code section_view} gets a second, cut
 * copy on its own site: only the kept half of the template is placed and the cut face is shot head-on.
 */
public final class St11CandidateClientCapture implements FabricClientGameTest {
    private static final String NS = "moreminecrafts-gametest";
    private static final int STEP = 8;
    /** Candidate sites stay this far apart so no candidate shows up in another's views (Nether fog ends at 96). */
    private static final int SITE_SEPARATION = 288;
    /**
     * Which template set to capture: "st11_candidates" (default) or "st11_final" (the furnished finals). Both sets keep
     * their manifest at {@code <set>/manifest.json} and their templates under {@code structure/<set>/}.
     */
    private static String set = "st11_candidates";
    /** Place the template's entities (the finals' guards), frozen with NoAI so the shots stay comparable. */
    private static boolean withEntities = false;

    private record Site(int ox, int oz, double score, double footprint, double sky, double margin, double views, int feasible, int biomeSkipped) {}

    @Override
    public void runTest(ClientGameTestContext context) {
        if (!Boolean.getBoolean("mm.st11.capture")) return;
        Path out = Path.of(System.getProperty("mm.st11.capture.out", "build/st11-nether-lava/captures"));
        long seed = Long.getLong("mm.st11.capture.seed", 1101L);
        int radius = Integer.getInteger("mm.st11.capture.radius", 1536);
        String only = System.getProperty("mm.st11.capture.only", "");
        int settle = Integer.getInteger("mm.st11.capture.settle", 120);
        double gamma = Double.parseDouble(System.getProperty("mm.st11.capture.gamma", "1.0"));
        String reserved = System.getProperty("mm.st11.capture.reserved", "");
        set = System.getProperty("mm.st11.capture.set", "st11_candidates");
        withEntities = Boolean.getBoolean("mm.st11.capture.entities");
        // optional fixed sites, "id=x,z;id=x,z": a final goes on the exact site its original was captured on
        Map<String, int[]> fixedSites = new LinkedHashMap<>();
        for (String f : System.getProperty("mm.st11.capture.sites", "").split(";")) {
            if (f.isBlank()) continue;
            String[] kv = f.trim().split("=");
            String[] xz = kv[1].split(",");
            fixedSites.put(kv[0].trim(), new int[] {Integer.parseInt(xz[0].trim()), Integer.parseInt(xz[1].trim())});
        }
        // optional void mode (owner request 2026-12-16): each candidate in the End's outer void on a barrier-held lava
        // sheet, night vision on, so the design is seen with no terrain, fog or biome colour around it
        boolean voidMode = Boolean.getBoolean("mm.st11.capture.void");
        int voidY = Integer.getInteger("mm.st11.capture.void_y", 100);
        // optional: biomes in which neither the site origin nor any exterior camera (eye or look point) may sit, so fog
        // colour stays comparable between capture runs; empty keeps the round-1 behaviour
        Set<String> excludedBiomes = new java.util.TreeSet<>();
        for (String b : System.getProperty("mm.st11.capture.exclude_biomes", "").split(",")) if (!b.isBlank()) excludedBiomes.add(b.trim());

        Map<String, Object> manifest = new LinkedHashMap<>();
        List<Map<String, Object>> results = new ArrayList<>();
        manifest.put("minecraft", "26.3");
        manifest.put("seed", seed);
        manifest.put("world", "normal world generation, generate-structures=false (no fortress/bastion/mod structures); "
                + "each candidate placed by this test on a lava-sea site found with ChunkGenerator.getBaseColumn");
        manifest.put("search_radius", radius);
        manifest.put("excluded_biomes", List.copyOf(excludedBiomes));
        manifest.put("night_vision", false);
        manifest.put("gamma", gamma);
        manifest.put("reserved_sites", reserved);
        manifest.put("template_set", set);
        manifest.put("template_entities_placed", withEntities);
        manifest.put("candidates", results);

        Properties properties = new Properties();
        properties.setProperty("online-mode", "false");
        properties.setProperty("level-seed", Long.toString(seed));
        properties.setProperty("level-type", "minecraft:normal");
        properties.setProperty("generate-structures", "false");
        properties.setProperty("spawn-protection", "0");
        properties.setProperty("spawn-monsters", "false");
        properties.setProperty("view-distance", voidMode ? "12" : "8");
        properties.setProperty("simulation-distance", "4");
        properties.setProperty("max-tick-time", "-1");
        try (TestDedicatedServerContext server = context.worldBuilder().setUseConsistentSettings(false)
                .adjustSettings(settings -> {
                    settings.setSeed(Long.toString(seed));
                    // the server.properties flag alone is overridden by the world creation state
                    settings.setGenerateStructures(false);
                }).createServer(properties);
             TestDedicatedServerConnection connection = server.connect()) {
            context.waitFor(c -> c.player != null && c.level != null);
            context.runOnClient(c -> {
                if (!c.gui.hud.isHidden()) c.gui.hud.toggle();
                // Nether fog ends at 96 blocks (dimension attribute fog_end_distance), so 8 chunks (128) shows everything visible
                c.options.renderDistance().set(8);
                c.options.gamma().set(gamma);
            });

            JsonObject candidates = new JsonObject();
            int[] lavaTop = new int[1];
            short[][] map = new short[3][];
            long[] searchMillis = new long[1];
            java.util.function.BiFunction<Integer, Integer, String>[] biomeAt = new java.util.function.BiFunction[1];
            server.runOnServer(s -> {
                try (Reader r = s.getResourceManager().openAsReader(Identifier.fromNamespaceAndPath(NS, set + "/manifest.json"))) {
                    candidates.add("m", JsonParser.parseReader(r));
                } catch (java.io.IOException ex) {
                    throw new AssertionError("ST-11 candidate manifest missing", ex);
                }
                ServerLevel nether = s.getLevel(Level.NETHER);
                long t0 = System.currentTimeMillis();
                lavaTop[0] = nether.getChunkSource().getGenerator().getSeaLevel() - 1;
                short[][] m = scan(nether, voidMode ? STEP : radius, lavaTop[0]);
                map[0] = m[0]; map[1] = m[1]; map[2] = m[2];
                searchMillis[0] = System.currentTimeMillis() - t0;
                var resolver = nether.getChunkSource().getGenerator().getBiomeSource().createUncachedResolver(nether.getChunkSource().randomState());
                int by = QuartPos.fromBlock(lavaTop[0] + 8);
                biomeAt[0] = (x, z) -> resolver.getNoiseBiome(QuartPos.fromBlock(x), by, QuartPos.fromBlock(z)).getRegisteredName();
                ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
                player.setGameMode(GameType.SPECTATOR);
            });
            JsonObject m = candidates.getAsJsonObject("m");
            int lavaY = lavaTop[0];
            manifest.put("lava_top_world_y", lavaY);
            manifest.put("lava_scan_millis", searchMillis[0]);
            int n = 2 * radius / STEP + 1;
            long open = 0;
            for (short v : map[0]) if (v > 0) open++;
            manifest.put("lava_scan_columns", n * n);
            manifest.put("lava_scan_open_lava_columns", open);
            if (m.get("lava_top_world_y").getAsInt() != lavaY) throw new AssertionError("lava top mismatch: generator " + lavaY);

            List<int[]> taken = new ArrayList<>();
            for (String r : reserved.split(";")) {
                if (r.isBlank()) continue;
                String[] xz = r.trim().split(",");
                taken.add(new int[] {Integer.parseInt(xz[0].trim()), Integer.parseInt(xz[1].trim())});
            }
            if (voidMode) {
                manifest.put("world", "The End, outer void between the main island and the outer islands (no terrain in any shot); "
                        + "each candidate on a lava sheet at y " + voidY + " held by invisible barrier blocks, so the lava line sits where "
                        + "the design puts it; render distance 12");
                manifest.put("night_vision", true);
                manifest.put("search_radius", 0);
                manifest.put("lava_top_world_y", voidY);
                context.runOnClient(c -> c.options.renderDistance().set(12));
                int k = 0;
                for (JsonElement ce : m.getAsJsonArray("candidates")) {
                    JsonObject c = ce.getAsJsonObject();
                    String id = c.get("id").getAsString();
                    if (!only.isEmpty() && !Arrays.asList(only.split(",")).contains(id)) continue;
                    double ang = Math.toRadians(40.0 * k++);
                    Site site = new Site((int) Math.round(760 * Math.cos(ang)), (int) Math.round(760 * Math.sin(ang)), 1, 1, 1, 1, 1, 0, 0);
                    Map<String, Object> res = new LinkedHashMap<>();
                    res.put("id", id);
                    res.put("site_origin_world", List.of(site.ox, voidY, site.oz));
                    List<Map<String, Object>> captures = new ArrayList<>();
                    res.put("captures", captures);
                    results.add(res);
                    server.runOnServer(s -> {
                        ServerLevel end = s.getLevel(Level.END);
                        voidBed(end, c, site, voidY, res);
                        place(end, c, site, voidY, res);
                    });
                    for (JsonElement ve : c.getAsJsonArray("views")) {
                        captures.add(capture(context, server, connection, out, id, ve.getAsJsonObject(), site, voidY, c, settle, captures.isEmpty(), Level.END));
                    }
                    release(server, Level.END);
                }
            }
            for (JsonElement ce : voidMode ? new JsonArray() : m.getAsJsonArray("candidates")) {
                JsonObject c = ce.getAsJsonObject();
                String id = c.get("id").getAsString();
                if (!only.isEmpty() && !Arrays.asList(only.split(",")).contains(id)) continue;
                Site site = fixedSites.containsKey(id)
                        ? new Site(fixedSites.get(id)[0], fixedSites.get(id)[1], 1, 1, 1, 1, 1, 0, 0)
                        : bestSite(c, map, radius, lavaY, taken, excludedBiomes, biomeAt[0]);
                if (site == null) throw new AssertionError("no lava-sea site found for " + id + " within radius " + radius);
                taken.add(new int[] {site.ox, site.oz});
                Map<String, Object> res = new LinkedHashMap<>();
                res.put("id", id);
                res.put("site_origin_world", List.of(site.ox, lavaY, site.oz));
                res.put("site_score", round(site.score));
                res.put("site_footprint_open", round(site.footprint));
                res.put("site_open_sky_to_top", round(site.sky));
                res.put("site_margin_open", round(site.margin));
                res.put("site_view_lines_clear", round(site.views));
                res.put("feasible_sites_in_scan", site.feasible);
                if (!excludedBiomes.isEmpty()) res.put("windows_skipped_for_excluded_biomes", site.biomeSkipped());
                List<Map<String, Object>> captures = new ArrayList<>();
                res.put("captures", captures);
                results.add(res);

                server.runOnServer(s -> place(s.getLevel(Level.NETHER), c, site, lavaY, res));
                for (JsonElement ve : c.getAsJsonArray("views")) {
                    captures.add(capture(context, server, connection, out, id, ve.getAsJsonObject(), site, lavaY, c, settle, captures.isEmpty(), Level.NETHER));
                }
                release(server, Level.NETHER);
                if (c.has("section_view")) {
                    // the cut copy: its own site (scored with the section camera as its only view), kept half only
                    JsonObject sv = c.getAsJsonObject("section_view");
                    JsonObject cut = c.deepCopy();
                    JsonArray only1 = new JsonArray();
                    only1.add(sv);
                    cut.add("views", only1);
                    Site site2 = bestSite(cut, map, radius, lavaY, taken, excludedBiomes, biomeAt[0]);
                    if (site2 == null) throw new AssertionError("no lava-sea site found for the cut copy of " + id + " within radius " + radius);
                    taken.add(new int[] {site2.ox, site2.oz});
                    Map<String, Object> sec = new LinkedHashMap<>();
                    sec.put("site_origin_world", List.of(site2.ox, lavaY, site2.oz));
                    sec.put("site_score", round(site2.score));
                    sec.put("site_view_lines_clear", round(site2.views));
                    res.put("section_cut", sec);
                    server.runOnServer(s -> placeCut(s.getLevel(Level.NETHER), c, sv, site2, lavaY, sec));
                    captures.add(capture(context, server, connection, out, id, sv, site2, lavaY, c, settle, true, Level.NETHER));
                    release(server, Level.NETHER);
                }
            }
            manifest.put("client", context.computeOnClient(c -> Map.of("window", c.getWindow().getWidth() + "x" + c.getWindow().getHeight(),
                    "fov", c.options.fov().get(), "render_distance", c.options.renderDistance().get(), "gamma", c.options.gamma().get())));
        }
        manifest.put("status", "PASS");
        try {
            Files.createDirectories(out);
            Files.writeString(out.resolve("manifest.json"), new GsonBuilder().setPrettyPrinting().create().toJson(manifest), StandardCharsets.UTF_8);
        } catch (Exception e) { throw new AssertionError(e); }
        int shots = results.stream().mapToInt(r -> ((List<?>) r.get("captures")).size()).sum();
        System.out.println("ST11_CLIENT_CAPTURE_COMPLETE " + shots);
    }

    /**
     * Noise-only scan of the Nether on an 8-block grid. map[0] = air run above the top lava block (0 = not lava there),
     * map[1]/map[2] = lowest/highest y of the first air run above the lava line (any column) for line-of-sight checks.
     */
    private static short[][] scan(ServerLevel level, int radius, int lavaY) {
        ChunkGenerator gen = level.getChunkSource().getGenerator();
        RandomState rs = level.getChunkSource().randomState();
        int n = 2 * radius / STEP + 1;
        short[] clear = new short[n * n], lo = new short[n * n], hi = new short[n * n];
        int top = Math.min(level.getMinY() + level.dimensionType().logicalHeight() - 2, lavaY + 96);
        IntStream.range(0, n * n).parallel().forEach(i -> {
            int x = -radius + (i % n) * STEP, z = -radius + (i / n) * STEP;
            NoiseColumn col = gen.getBaseColumn(x, z, level, rs);
            BlockState surface = col.getBlock(lavaY);
            int y = lavaY + 1;
            while (y <= top && !col.getBlock(y).isAir()) y++;
            int low = y;
            while (y <= top && col.getBlock(y).isAir()) y++;
            lo[i] = (short) low;
            hi[i] = (short) (y - 1);
            clear[i] = (short) (surface.getFluidState().is(FluidTags.LAVA) && low == lavaY + 1 ? y - low : 0);
        });
        return new short[][] {clear, lo, hi};
    }

    private static Site bestSite(JsonObject c, short[][] map, int radius, int lavaY, List<int[]> taken,
            Set<String> excludedBiomes, java.util.function.BiFunction<Integer, Integer, String> biomeAt) {
        int n = 2 * radius / STEP + 1;
        JsonObject hg = c.getAsJsonObject("height_grid");
        int cell = hg.get("cell").getAsInt();
        if (cell != STEP) throw new AssertionError("height grid cell " + cell);
        int gx0 = hg.getAsJsonArray("origin_xz").get(0).getAsInt(), gz0 = hg.getAsJsonArray("origin_xz").get(1).getAsInt();
        JsonArray rows = hg.getAsJsonArray("rows_z");
        int nv = rows.size(), nu = rows.get(0).getAsJsonArray().size();
        int[][] need = new int[nv][nu];
        for (int v = 0; v < nv; v++) for (int u = 0; u < nu; u++) need[v][u] = rows.get(v).getAsJsonArray().get(u).getAsInt();
        short[] clear = map[0];
        // authored origin sits at world (gx - gx0, gz - gz0) where (gx, gz) is a scan grid point: cells line up with samples
        int ring = 2;
        // open sky over the whole footprint up to the candidate's top: no ceiling or overhang hanging into the view
        int skyReq = c.get("height_above_lava").getAsInt() + 6;
        List<double[]> ranked = new ArrayList<>();
        for (int j = ring; j + nv + ring < n; j++) {
            for (int i = ring; i + nu + ring < n; i++) {
                int ox = -radius + i * STEP - gx0, oz = -radius + j * STEP - gz0;
                boolean near = false;
                for (int[] t : taken) if (Math.hypot(t[0] - ox, t[1] - oz) < SITE_SEPARATION) near = true;
                int occ = 0, ok = 0, skyOk = 0, mOcc = 0, mOk = 0;
                for (int v = -ring; v < nv + ring; v++) {
                    for (int u = -ring; u < nu + ring; u++) {
                        boolean inside = v >= 0 && v < nv && u >= 0 && u < nu;
                        int h = inside ? need[v][u] : -1;
                        int req = h >= 0 ? h + 4 : 6;
                        int least = Integer.MAX_VALUE;
                        for (int dv = 0; dv <= 1; dv++)
                            for (int du = 0; du <= 1; du++)
                                least = Math.min(least, clear[(j + v + dv) * n + (i + u + du)]);
                        boolean good = least >= req;
                        if (h >= 0) { occ++; if (good) ok++; if (least >= skyReq) skyOk++; } else { mOcc++; if (good) mOk++; }
                    }
                }
                double fp = occ == 0 ? 0 : ok / (double) occ, mg = mOcc == 0 ? 1 : mOk / (double) mOcc;
                double sky = occ == 0 ? 0 : skyOk / (double) occ;
                if (fp >= 0.80) ranked.add(new double[] {fp * 0.5 + sky * 0.3 + mg * 0.2, ox, oz, fp, mg, sky, near ? 1 : 0});
            }
        }
        ranked.sort((a, b) -> Double.compare(b[0], a[0]));
        // how often this candidate could be placed at all: distinct windows (>=160 blocks apart) in the scanned square
        // whose footprint is >=95% open lava with >=85% open sky to the candidate's top
        List<double[]> distinct = new ArrayList<>();
        for (double[] r : ranked) {
            if (r[3] < 0.95 || r[5] < 0.85) continue;
            boolean close = false;
            for (double[] d : distinct) if (Math.hypot(d[1] - r[1], d[2] - r[2]) < 160) { close = true; break; }
            if (!close) distinct.add(r);
        }
        int feasible = distinct.size();
        Site best = null;
        ranked.removeIf(r -> r[6] > 0);
        int evaluated = 0, skipped = 0;
        for (int k = 0; k < ranked.size() && evaluated < 600; k++) {
            double[] r = ranked.get(k);
            if (!excludedBiomes.isEmpty() && !biomesOk(c, excludedBiomes, biomeAt, (int) r[1], (int) r[2])) { skipped++; continue; }
            evaluated++;
            double views = viewScore(c, map, radius, lavaY, (int) r[1], (int) r[2]);
            double score = r[3] * 0.40 + r[5] * 0.20 + r[4] * 0.15 + views * 0.25;
            if (best == null || score > best.score + 1e-9
                    || (Math.abs(score - best.score) < 1e-9 && Math.hypot(r[1], r[2]) < Math.hypot(best.ox, best.oz))) {
                best = new Site((int) r[1], (int) r[2], score, r[3], r[5], r[4], views, feasible, 0);
            }
        }
        return best == null ? null : new Site(best.ox, best.oz, best.score, best.footprint, best.sky, best.margin, best.views, best.feasible, skipped);
    }

    /** The site origin and every exterior camera (eye and look point) lie outside the excluded biomes. */
    private static boolean biomesOk(JsonObject c, Set<String> excluded, java.util.function.BiFunction<Integer, Integer, String> biomeAt, int ox, int oz) {
        if (excluded.contains(biomeAt.apply(ox, oz))) return false;
        for (JsonElement ve : c.getAsJsonArray("views")) {
            JsonObject v = ve.getAsJsonObject();
            if (v.get("kind").getAsString().equals("interior")) continue;
            for (String k : new String[] {"eye", "look"}) {
                double[] p = vec(v.getAsJsonArray(k));
                if (excluded.contains(biomeAt.apply(ox + (int) Math.floor(p[0]), oz + (int) Math.floor(p[2])))) return false;
            }
        }
        return true;
    }

    /** Fraction of exterior view lines (eye to look target, outside the template footprint) that stay in open air. */
    private static double viewScore(JsonObject c, short[][] map, int radius, int lavaY, int ox, int oz) {
        int n = 2 * radius / STEP + 1;
        JsonArray b = c.getAsJsonArray("authored_bounds");
        int x0 = b.get(0).getAsJsonArray().get(0).getAsInt(), z0 = b.get(0).getAsJsonArray().get(2).getAsInt();
        int x1 = b.get(1).getAsJsonArray().get(0).getAsInt(), z1 = b.get(1).getAsJsonArray().get(2).getAsInt();
        int total = 0, clearPts = 0;
        for (JsonElement ve : c.getAsJsonArray("views")) {
            JsonObject v = ve.getAsJsonObject();
            if (v.get("kind").getAsString().equals("interior")) continue;
            double[] e = vec(v.getAsJsonArray("eye")), l = vec(v.getAsJsonArray("look"));
            e[1] += 1.62;
            double len = Math.sqrt(sq(l[0] - e[0]) + sq(l[1] - e[1]) + sq(l[2] - e[2]));
            for (double t = 0; t <= len; t += 2) {
                double ax = e[0] + (l[0] - e[0]) * t / len, ay = e[1] + (l[1] - e[1]) * t / len, az = e[2] + (l[2] - e[2]) * t / len;
                if (ax >= x0 && ax <= x1 && az >= z0 && az <= z1 && t > 0) continue;
                int i = (int) Math.round((ox + ax + radius) / STEP), j = (int) Math.round((oz + az + radius) / STEP);
                total++;
                if (i < 0 || j < 0 || i >= n || j >= n) continue;
                int wy = (int) Math.floor(lavaY + ay);
                if (wy >= map[1][j * n + i] && wy <= map[2][j * n + i]) clearPts++;
            }
        }
        return total == 0 ? 1 : clearPts / (double) total;
    }

    /** Release this site's forced chunks before the next one so the (software-rendered, CPU-shared) server stays responsive. */
    private static void release(TestDedicatedServerContext server, ResourceKey<Level> dim) {
        server.runOnServer(s -> {
            ServerLevel nether = s.getLevel(dim);
            for (long key : nether.getForceLoadedChunks().toLongArray())
                nether.setChunkForced(net.minecraft.world.level.ChunkPos.getX(key), net.minecraft.world.level.ChunkPos.getZ(key), false);
        });
    }

    /**
     * Places only the kept half of the template (a placement bounding box ending on the cut plane). Template lava on the
     * cut plane becomes orange stained glass and template air below the lava top on the plane becomes glass, so neither
     * the candidate's own lava nor the sea runs across the cut face while it is shot.
     */
    private static void placeCut(ServerLevel level, JsonObject c, JsonObject sv, Site site, int lavaY, Map<String, Object> res) {
        String id = c.get("id").getAsString();
        StructureTemplate template = level.getStructureTemplateManager()
                .get(Identifier.fromNamespaceAndPath(NS, set + "/" + id))
                .orElseThrow(() -> new AssertionError("missing template " + set + "/" + id));
        JsonArray o = c.getAsJsonArray("origin_in_template");
        BlockPos pos = new BlockPos(site.ox - o.get(0).getAsInt(), lavaY - o.get(1).getAsInt(), site.oz - o.get(2).getAsInt());
        var size = template.getSize();
        for (int cx = (pos.getX() >> 4) - 1; cx <= (pos.getX() + size.getX()) >> 4; cx++)
            for (int cz = (pos.getZ() >> 4) - 1; cz <= (pos.getZ() + size.getZ()) >> 4; cz++) {
                level.getChunk(cx, cz);
                level.setChunkForced(cx, cz, true);
            }
        String axis = sv.get("axis").getAsString();
        boolean plus = sv.get("keep").getAsString().equals("+");
        int plane = (axis.equals("x") ? site.ox : site.oz) + sv.get("at").getAsInt();
        int x0 = pos.getX(), x1 = pos.getX() + size.getX() - 1, z0 = pos.getZ(), z1 = pos.getZ() + size.getZ() - 1;
        if (axis.equals("x")) { if (plus) x0 = plane; else x1 = plane; } else { if (plus) z0 = plane; else z1 = plane; }
        BoundingBox keep = new BoundingBox(x0, pos.getY(), z0, x1, pos.getY() + size.getY() - 1, z1);
        StructurePlaceSettings settings = new StructurePlaceSettings().setIgnoreEntities(true).setKnownShape(true)
                .setLiquidSettings(LiquidSettings.IGNORE_WATERLOGGING).setBoundingBox(keep);
        boolean placed = template.placeInWorld(level, pos, pos, settings, level.getRandom(), Block.UPDATE_CLIENTS);
        if (!placed) throw new AssertionError("cut placement returned false for " + id);
        int lavaSealed = 0, airSealed = 0;
        for (var info : template.filterBlocks(pos, settings, Blocks.LAVA)) {
            BlockPos p = info.pos();
            if ((axis.equals("x") ? p.getX() : p.getZ()) != plane) continue;
            level.setBlock(p, BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace("orange_stained_glass")).defaultBlockState(), Block.UPDATE_CLIENTS);
            lavaSealed++;
        }
        for (var info : template.filterBlocks(pos, settings, Blocks.AIR)) {
            BlockPos p = info.pos();
            if ((axis.equals("x") ? p.getX() : p.getZ()) != plane || p.getY() > lavaY) continue;
            level.setBlock(p, Blocks.GLASS.defaultBlockState(), Block.UPDATE_CLIENTS);
            airSealed++;
        }
        res.put("template_pos_world", List.of(pos.getX(), pos.getY(), pos.getZ()));
        res.put("kept_box_world", List.of(x0, pos.getY(), z0, x1, pos.getY() + size.getY() - 1, z1));
        res.put("cut_plane", axis + "=" + plane + " (world), kept side " + (plus ? "+" : "-"));
        res.put("cut_face_lava_to_orange_glass", lavaSealed);
        res.put("cut_face_dry_cells_to_glass", airSealed);
    }

    /**
     * Void mode: a lava sheet at lavaY over the candidate's bounds plus a 14-block margin, held up by barrier blocks from
     * one row under the template down, with a barrier rim so the sheet cannot run off. The template is placed over it
     * afterwards and overwrites its own cells, as on a real lava sea.
     */
    private static void voidBed(ServerLevel level, JsonObject c, Site site, int lavaY, Map<String, Object> res) {
        int margin = 14;
        JsonArray b = c.getAsJsonArray("authored_bounds");
        int x0 = site.ox + b.get(0).getAsJsonArray().get(0).getAsInt() - margin, x1 = site.ox + b.get(1).getAsJsonArray().get(0).getAsInt() + margin;
        int z0 = site.oz + b.get(0).getAsJsonArray().get(2).getAsInt() - margin, z1 = site.oz + b.get(1).getAsJsonArray().get(2).getAsInt() + margin;
        int y0 = lavaY - c.getAsJsonArray("origin_in_template").get(1).getAsInt() - 1;
        for (int cx = (x0 >> 4) - 1; cx <= (x1 >> 4) + 1; cx++)
            for (int cz = (z0 >> 4) - 1; cz <= (z1 >> 4) + 1; cz++) {
                level.getChunk(cx, cz);
                level.setChunkForced(cx, cz, true);
            }
        BlockState barrier = Blocks.BARRIER.defaultBlockState(), lava = Blocks.LAVA.defaultBlockState();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = x0; x <= x1; x++)
            for (int z = z0; z <= z1; z++) {
                for (int y = y0; y < lavaY; y++) level.setBlock(p.set(x, y, z), barrier, Block.UPDATE_CLIENTS);
                boolean rim = x == x0 || x == x1 || z == z0 || z == z1;
                level.setBlock(p.set(x, lavaY, z), rim ? barrier : lava, Block.UPDATE_CLIENTS);
            }
        res.put("void_bed_box_world", List.of(x0, y0, z0, x1, lavaY, z1));
        res.put("void_bed_margin", margin);
    }

    private static void place(ServerLevel level, JsonObject c, Site site, int lavaY, Map<String, Object> res) {
        String id = c.get("id").getAsString();
        StructureTemplate template = level.getStructureTemplateManager()
                .get(Identifier.fromNamespaceAndPath(NS, set + "/" + id))
                .orElseThrow(() -> new AssertionError("missing template " + set + "/" + id));
        JsonArray o = c.getAsJsonArray("origin_in_template");
        BlockPos pos = new BlockPos(site.ox - o.get(0).getAsInt(), lavaY - o.get(1).getAsInt(), site.oz - o.get(2).getAsInt());
        var size = template.getSize();
        long t0 = System.currentTimeMillis();
        int chunks = 0;
        for (int cx = (pos.getX() >> 4) - 1; cx <= (pos.getX() + size.getX()) >> 4; cx++)
            for (int cz = (pos.getZ() >> 4) - 1; cz <= (pos.getZ() + size.getZ()) >> 4; cz++) {
                level.getChunk(cx, cz);
                level.setChunkForced(cx, cz, true);
                chunks++;
            }
        long t1 = System.currentTimeMillis();
        // terrain or features already inside the box above the lava, recorded before placement (the template overwrites
        // only its own cells; everything else in the box stays as generated)
        JsonObject hg = c.getAsJsonObject("height_grid");
        int gx0 = hg.getAsJsonArray("origin_xz").get(0).getAsInt(), gz0 = hg.getAsJsonArray("origin_xz").get(1).getAsInt();
        JsonArray rows = hg.getAsJsonArray("rows_z");
        int intruding = 0, envelope = 0, lavaUnder = 0, lavaCols = 0;
        for (int x = pos.getX(); x < pos.getX() + size.getX(); x++)
            for (int z = pos.getZ(); z < pos.getZ() + size.getZ(); z++) {
                int u = (x - site.ox - gx0) / STEP, v = (z - site.oz - gz0) / STEP;
                int h = rows.get(v).getAsJsonArray().get(u).getAsInt();
                if (h < 0) continue;
                lavaCols++;
                if (level.getFluidState(new BlockPos(x, lavaY, z)).is(FluidTags.LAVA)) lavaUnder++;
                for (int y = lavaY + 1; y <= lavaY + h; y++) {
                    envelope++;
                    if (!level.getBlockState(new BlockPos(x, y, z)).isAir()) intruding++;
                }
            }
        StructurePlaceSettings settings = new StructurePlaceSettings().setIgnoreEntities(!withEntities).setKnownShape(true)
                .setLiquidSettings(LiquidSettings.IGNORE_WATERLOGGING);
        boolean placed = template.placeInWorld(level, pos, pos, settings, level.getRandom(), Block.UPDATE_CLIENTS);
        if (!placed) throw new AssertionError("template placement returned false for " + id);
        if (withEntities) {
            int frozen = 0;
            for (Mob mob : level.getEntitiesOfClass(Mob.class, new AABB(pos.getX(), pos.getY(), pos.getZ(),
                    pos.getX() + size.getX(), pos.getY() + size.getY(), pos.getZ() + size.getZ()))) {
                mob.setNoAi(true);
                frozen++;
            }
            res.put("template_mobs_placed", frozen);
        }
        Map<String, Integer> containers = new LinkedHashMap<>();
        for (Block block : List.of(Blocks.VAULT, Blocks.CHEST, Blocks.BARREL)) {
            int found = 0;
            for (var info : template.filterBlocks(pos, settings, block))
                if (level.getBlockState(info.pos()).is(block)) found++;
            containers.put(BuiltInRegistries.BLOCK.getKey(block).getPath(), found);
        }
        BlockPos center = new BlockPos(site.ox, lavaY + 8, site.oz);
        res.put("template_pos_world", List.of(pos.getX(), pos.getY(), pos.getZ()));
        res.put("biome_at_origin", level.getBiome(center).getRegisteredName());
        res.put("chunks_generated", chunks);
        res.put("chunk_generation_millis", t1 - t0);
        res.put("placement_millis", System.currentTimeMillis() - t1);
        // generated terrain/feature blocks inside the candidate's own 8x8-column envelope (lava top .. cell height),
        // recorded before placement; the template overwrites only its own cells
        res.put("terrain_blocks_inside_envelope", intruding);
        res.put("terrain_fraction_of_envelope", round(intruding / (double) Math.max(1, envelope)));
        res.put("lava_at_top_fraction_of_occupied_columns", round(lavaUnder / (double) Math.max(1, lavaCols)));
        res.put("reward_containers_in_world", containers);
    }

    private static Map<String, Object> capture(ClientGameTestContext context, TestDedicatedServerContext server, TestDedicatedServerConnection connection,
            Path out, String id, JsonObject v, Site site, int lavaY, JsonObject c, int settle, boolean first, ResourceKey<Level> dim) {
        long t0 = System.currentTimeMillis();
        double[] e = vec(v.getAsJsonArray("eye")), l = vec(v.getAsJsonArray("look"));
        double x = site.ox + e[0] + 0.5, y = lavaY + e[1], z = site.oz + e[2] + 0.5;
        double tx = site.ox + l[0] + 0.5, ty = lavaY + l[1] + 0.5, tz = site.oz + l[2] + 0.5;
        float yaw = (float) Math.toDegrees(Math.atan2(-(tx - x), tz - z));
        float pitch = (float) -Math.toDegrees(Math.atan2(ty - (y + 1.62), Math.hypot(tx - x, tz - z)));
        String name = "st11-" + v.get("name").getAsString();
        Map<String, Object> cap = new LinkedHashMap<>();
        cap.put("name", name);
        cap.put("kind", v.get("kind").getAsString());
        cap.put("note", v.get("note").getAsString());
        cap.put("world_feet", List.of(x, y, z));
        cap.put("yaw", yaw);
        cap.put("pitch", pitch);
        cap.put("distance_to_look", round(Math.sqrt(sq(tx - x) + sq(ty - y - 1.62) + sq(tz - z))));
        server.runOnServer(s -> {
            ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
            p.teleportTo(s.getLevel(dim), x, y, z, Set.of(), yaw, pitch, true);
            if (dim == Level.END) p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, MobEffectInstance.INFINITE_DURATION, 0, false, false));
        });
        boolean reached = true;
        try {
            context.waitFor(cl -> cl.level != null && cl.level.dimension() == dim && cl.player.position().distanceTo(new Vec3(x, y, z)) < 0.6, 1200);
        } catch (RuntimeException | AssertionError ex) {
            reached = false;
        }
        JsonArray b = c.getAsJsonArray("authored_bounds");
        int bx0 = site.ox + b.get(0).getAsJsonArray().get(0).getAsInt(), bz0 = site.oz + b.get(0).getAsJsonArray().get(2).getAsInt();
        int bx1 = site.ox + b.get(1).getAsJsonArray().get(0).getAsInt(), bz1 = site.oz + b.get(1).getAsJsonArray().get(2).getAsInt();
        // chunks of the candidate within the render distance of this camera
        int camCx = ((int) Math.floor(x)) >> 4, camCz = ((int) Math.floor(z)) >> 4;
        boolean loaded = true;
        try {
            context.waitFor(cl -> {
                for (int cx = bx0 >> 4; cx <= bx1 >> 4; cx++)
                    for (int cz = bz0 >> 4; cz <= bz1 >> 4; cz++)
                        if (Math.max(Math.abs(cx - camCx), Math.abs(cz - camCz)) <= 6 && !cl.level.getChunkSource().hasChunk(cx, cz)) return false;
                return true;
            }, first ? 4800 : 2400);
        } catch (RuntimeException | AssertionError ex) {
            loaded = false;
        }
        long t1 = System.currentTimeMillis();
        connection.waitForClientboundPackets();
        context.waitTicks(first ? settle * 2 : settle);
        boolean compiled = true;
        try {
            context.waitFor(cl -> cl.levelRenderer.hasRenderedAllSections(), 1200);
        } catch (RuntimeException | AssertionError ex) {
            compiled = false;
        }
        context.waitTicks(20);
        BlockPos look = BlockPos.containing(tx, ty, tz);
        cap.put("chunk_wait_millis", t1 - t0);
        cap.put("total_millis", System.currentTimeMillis() - t0);
        cap.put("position_reached", reached);
        cap.put("candidate_chunks_loaded_on_client", loaded);
        cap.put("all_sections_rendered", compiled);
        cap.put("client_look_target_block", context.computeOnClient(cl -> String.valueOf(BuiltInRegistries.BLOCK.getKey(cl.level.getBlockState(look).getBlock()))));
        Path shot = context.takeScreenshot(name);
        try {
            Files.createDirectories(out);
            Files.copy(shot, out.resolve(shot.getFileName()), StandardCopyOption.REPLACE_EXISTING);
            cap.put("file", shot.getFileName().toString());
        } catch (Exception ex) { throw new AssertionError(ex); }
        System.out.println("ST11_SCREENSHOT " + id + " " + shot.getFileName());
        return cap;
    }

    private static double[] vec(JsonArray a) {
        return new double[] {a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble()};
    }

    private static double sq(double d) { return d * d; }

    private static double round(double d) { return Math.round(d * 1000.0) / 1000.0; }
}
