package dev.itzgamesgd.moreminecrafts.st11;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterLists;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;

/**
 * ST-11 Nether lava-sea placement feasibility probe (gated by {@code -Dmm.st11.lava_probe.out}).
 * Evaluates 5 Nether seeds across [-1024, +1024) blocks (128x128 = 16,384 chunks per seed; 81,920 chunks total)
 * using {@link NoiseBasedChunkGenerator#getBaseColumn} without modifying worldgen registries.
 */
public final class St11LavaSeaProbe implements ModInitializer {
    private static final String NS = "moreminecrafts-gametest";
    private static final long[] SEEDS = {1101L, 10079L, 314159265L, 867530926L, 20261218L};
    private static final int STEP = 8;
    private static final int CHUNK_HALF = 64; // [-64..63] => 128x128 = 16,384 chunks/seed
    private static final int SCAN_RADIUS = 1152; // [-1152..+1152] covers max half-extent (~96 blocks) around [-1024..1024)
    private static final int LAVA_Y = 31;

    private record StructureGrid(String id, String title, int[] size, int heightAboveLava, int gx0, int gz0, int nu, int nv, int[][] need, int occupied) {}

    @Override
    public void onInitialize() {
        String out = System.getProperty("mm.st11.lava_probe.out");
        if (out == null) return;
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            long t0 = System.nanoTime();
            Map<String, Object> result = new LinkedHashMap<>();
            Throwable error = null;
            try {
                JsonObject manifest;
                try (Reader r = server.getResourceManager().openAsReader(Identifier.fromNamespaceAndPath(NS, "st11_final/manifest.json"))) {
                    manifest = JsonParser.parseReader(r).getAsJsonObject();
                }
                List<StructureGrid> structures = parseStructures(manifest);
                ServerLevel nether = server.getLevel(Level.NETHER);
                RegistryAccess access = server.registryAccess();
                BiomeSource biomeSource = MultiNoiseBiomeSource.createFromPreset(
                        access.lookupOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST)
                                .getOrThrow(MultiNoiseBiomeSourceParameterLists.NETHER));
                Holder<NoiseGeneratorSettings> settings = access.lookupOrThrow(Registries.NOISE_SETTINGS)
                        .getOrThrow(NoiseGeneratorSettings.NETHER);
                NoiseBasedChunkGenerator gen = new NoiseBasedChunkGenerator(biomeSource, settings);

                int n = 2 * SCAN_RADIUS / STEP + 1;
                int chunksPerSeed = (2 * CHUNK_HALF) * (2 * CHUNK_HALF);
                long totalChunks = (long) SEEDS.length * chunksPerSeed;

                // Accumulators per structure
                int S = structures.size();
                long[] pass50 = new long[S], pass70 = new long[S], pass90 = new long[S], pass100 = new long[S];
                long[] rotAny50 = new long[S], rotAny70 = new long[S], rotAny90 = new long[S];
                Map<String, long[]> biomePass70 = new LinkedHashMap<>();
                Map<String, Long> biomeTotalChunks = new LinkedHashMap<>();
                List<Map<String, Object>> perSeedSummaries = new ArrayList<>();

                for (long seed : SEEDS) {
                    RandomState rs = RandomState.create(access.lookupOrThrow(Registries.NOISE), seed, settings.value());
                    Climate.Sampler sampler = rs.createClimateSampler(SamplerContext.builder().enableCaches().build());
                    boolean[] openLava = new boolean[n * n];
                    short[] ceilY = new short[n * n];

                    IntStream.range(0, n * n).parallel().forEach(idx -> {
                        int x = -SCAN_RADIUS + (idx % n) * STEP;
                        int z = -SCAN_RADIUS + (idx / n) * STEP;
                        NoiseColumn col = gen.getBaseColumn(x, z, nether, rs);
                        boolean lava = col.getBlock(LAVA_Y).getFluidState().is(FluidTags.LAVA) && col.getBlock(LAVA_Y + 1).isAir();
                        openLava[idx] = lava;
                        int y = LAVA_Y + 1;
                        if (lava) {
                            while (y <= 126 && col.getBlock(y).isAir()) y++;
                            ceilY[idx] = (short) y;
                        } else {
                            // If shore/island at y=32, walk up past solid shore (up to y=64) to find cavity air & ceiling above it
                            while (y <= 64 && !col.getBlock(y).isAir()) y++;
                            if (y > 64 && !col.getBlock(y).isAir()) {
                                ceilY[idx] = (short) (LAVA_Y + 1); // solid wall
                            } else {
                                while (y <= 126 && col.getBlock(y).isAir()) y++;
                                ceilY[idx] = (short) y;
                            }
                        }
                    });

                    long[] seedPass70 = new long[S];
                    for (int cz = -CHUNK_HALF; cz < CHUNK_HALF; cz++) {
                        for (int cx = -CHUNK_HALF; cx < CHUNK_HALF; cx++) {
                            int ox = cx * 16 + 8;
                            int oz = cz * 16 + 8;
                            String biome = biomeSource.getNoiseBiome(
                                    QuartPos.fromBlock(ox), QuartPos.fromBlock(LAVA_Y + 8), QuartPos.fromBlock(oz), sampler)
                                    .getRegisteredName();
                            biomeTotalChunks.merge(biome, 1L, Long::sum);

                            for (int sIdx = 0; sIdx < S; sIdx++) {
                                StructureGrid sg = structures.get(sIdx);
                                Eval r0 = evalRotation(sg, openLava, ceilY, n, ox, oz, 0);
                                if (r0.ceilingOk) {
                                    if (r0.lavaRatio >= 0.50) pass50[sIdx]++;
                                    if (r0.lavaRatio >= 0.70) {
                                        pass70[sIdx]++;
                                        seedPass70[sIdx]++;
                                        biomePass70.computeIfAbsent(biome, k -> new long[S])[sIdx]++;
                                    }
                                    if (r0.lavaRatio >= 0.90) pass90[sIdx]++;
                                    if (r0.lavaRatio >= 1.00 - 1e-9) pass100[sIdx]++;
                                }
                                double bestLava = r0.ceilingOk ? r0.lavaRatio : -1;
                                for (int rot = 1; rot < 4; rot++) {
                                    Eval rr = evalRotation(sg, openLava, ceilY, n, ox, oz, rot);
                                    if (rr.ceilingOk && rr.lavaRatio > bestLava) bestLava = rr.lavaRatio;
                                }
                                if (bestLava >= 0.50) rotAny50[sIdx]++;
                                if (bestLava >= 0.70) rotAny70[sIdx]++;
                                if (bestLava >= 0.90) rotAny90[sIdx]++;
                            }
                        }
                    }
                    Map<String, Object> ss = new LinkedHashMap<>();
                    ss.put("seed", seed);
                    Map<String, Long> p70Map = new LinkedHashMap<>();
                    for (int sIdx = 0; sIdx < S; sIdx++) p70Map.put(structures.get(sIdx).id, seedPass70[sIdx]);
                    ss.put("pass70_chunks", p70Map);
                    perSeedSummaries.add(ss);
                }

                result.put("status", "PASS");
                result.put("seeds", SEEDS);
                result.put("chunks_per_seed", chunksPerSeed);
                result.put("total_chunks", totalChunks);
                result.put("biome_chunks", biomeTotalChunks);

                List<Map<String, Object>> structResults = new ArrayList<>();
                for (int sIdx = 0; sIdx < S; sIdx++) {
                    StructureGrid sg = structures.get(sIdx);
                    Map<String, Object> sr = new LinkedHashMap<>();
                    sr.put("id", sg.id);
                    sr.put("size", sg.size);
                    sr.put("height_above_lava", sg.heightAboveLava);
                    sr.put("occupied_8x8_cells", sg.occupied);
                    sr.put("pass_50_chunks", pass50[sIdx]);
                    sr.put("pass_70_chunks", pass70[sIdx]);
                    sr.put("pass_90_chunks", pass90[sIdx]);
                    sr.put("pass_100_chunks", pass100[sIdx]);
                    sr.put("rate_50", round4(pass50[sIdx] / (double) totalChunks));
                    sr.put("rate_70", round4(pass70[sIdx] / (double) totalChunks));
                    sr.put("rate_90", round4(pass90[sIdx] / (double) totalChunks));
                    sr.put("rate_100", round4(pass100[sIdx] / (double) totalChunks));
                    sr.put("one_in_chunks_50", pass50[sIdx] == 0 ? null : round2(totalChunks / (double) pass50[sIdx]));
                    sr.put("one_in_chunks_70", pass70[sIdx] == 0 ? null : round2(totalChunks / (double) pass70[sIdx]));
                    sr.put("one_in_chunks_90", pass90[sIdx] == 0 ? null : round2(totalChunks / (double) pass90[sIdx]));
                    sr.put("rot_any_rate_50", round4(rotAny50[sIdx] / (double) totalChunks));
                    sr.put("rot_any_rate_70", round4(rotAny70[sIdx] / (double) totalChunks));
                    sr.put("rot_any_rate_90", round4(rotAny90[sIdx] / (double) totalChunks));
                    Map<String, Double> bRates = new LinkedHashMap<>();
                    for (var e : biomeTotalChunks.entrySet()) {
                        long bc = biomePass70.getOrDefault(e.getKey(), new long[S])[sIdx];
                        bRates.put(e.getKey(), round4(bc / (double) e.getValue()));
                    }
                    sr.put("biome_pass70_rates", bRates);
                    structResults.add(sr);
                }
                result.put("structures", structResults);
                result.put("per_seed", perSeedSummaries);
            } catch (Throwable t) {
                error = t;
                result.put("status", "FAIL");
                result.put("error", t.toString());
            }
            result.put("elapsed_seconds", (System.nanoTime() - t0) / 1e9);
            try {
                Path dir = Path.of(out);
                Files.createDirectories(dir);
                Files.writeString(dir.resolve("result.json"), new GsonBuilder().setPrettyPrinting().create().toJson(result));
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
            Runtime.getRuntime().halt(error == null ? 0 : 1);
        });
    }

    private record Eval(double lavaRatio, boolean ceilingOk) {}

    private static Eval evalRotation(StructureGrid sg, boolean[] openLava, short[] ceilY, int n, int ox, int oz, int rot) {
        int lavaOk = 0;
        for (int v = 0; v < sg.nv; v++) {
            for (int u = 0; u < sg.nu; u++) {
                int h = sg.need[v][u];
                if (h < 0) continue;
                int lx = sg.gx0 + u * STEP + 4;
                int lz = sg.gz0 + v * STEP + 4;
                int rx, rz;
                switch (rot) {
                    case 1 -> { rx = -lz; rz = lx; }
                    case 2 -> { rx = -lx; rz = -lz; }
                    case 3 -> { rx = lz; rz = -lx; }
                    default -> { rx = lx; rz = lz; }
                }
                int gi = Math.round((float) (ox + rx + SCAN_RADIUS) / STEP);
                int gj = Math.round((float) (oz + rz + SCAN_RADIUS) / STEP);
                if (gi < 0 || gj < 0 || gi >= n || gj >= n) return new Eval(0, false);
                int idx = gj * n + gi;
                if (ceilY[idx] <= LAVA_Y + h) return new Eval(0, false);
                if (openLava[idx]) lavaOk++;
            }
        }
        return new Eval(lavaOk / (double) sg.occupied, true);
    }

    private static List<StructureGrid> parseStructures(JsonObject manifest) {
        List<StructureGrid> list = new ArrayList<>();
        for (JsonElement ce : manifest.getAsJsonArray("candidates")) {
            JsonObject c = ce.getAsJsonObject();
            String id = c.get("id").getAsString();
            String title = c.get("title").getAsString();
            JsonArray sz = c.getAsJsonArray("size");
            int[] size = new int[] {sz.get(0).getAsInt(), sz.get(1).getAsInt(), sz.get(2).getAsInt()};
            int above = c.get("height_above_lava").getAsInt();
            JsonObject hg = c.getAsJsonObject("height_grid");
            int gx0 = hg.getAsJsonArray("origin_xz").get(0).getAsInt();
            int gz0 = hg.getAsJsonArray("origin_xz").get(1).getAsInt();
            JsonArray rows = hg.getAsJsonArray("rows_z");
            int nv = rows.size(), nu = rows.get(0).getAsJsonArray().size();
            int[][] need = new int[nv][nu];
            int occ = 0;
            for (int v = 0; v < nv; v++) {
                JsonArray row = rows.get(v).getAsJsonArray();
                for (int u = 0; u < nu; u++) {
                    need[v][u] = row.get(u).getAsInt();
                    if (need[v][u] >= 0) occ++;
                }
            }
            list.add(new StructureGrid(id, title, size, above, gx0, gz0, nu, nv, need, occ));
        }
        return list;
    }

    private static double round4(double v) { return Math.round(v * 10000.0) / 10000.0; }
    private static double round2(double v) { return Math.round(v * 100.0) / 100.0; }
}
