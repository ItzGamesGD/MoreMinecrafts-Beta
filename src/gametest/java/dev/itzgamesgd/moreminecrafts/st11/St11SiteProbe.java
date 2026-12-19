package dev.itzgamesgd.moreminecrafts.st11;

import com.google.gson.GsonBuilder;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import com.mojang.serialization.JsonOps;
import com.google.gson.JsonObject;
import dev.itzgamesgd.moreminecrafts.st11.worldgen.St11Layout;
import dev.itzgamesgd.moreminecrafts.st11.worldgen.St11LavaStructure;
import dev.itzgamesgd.moreminecrafts.st11.worldgen.St11SiteEvaluator;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.IntStream;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterLists;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.BuiltinStructureSets;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;

/**
 * ST-11 site-rule probe (gated by {@code -Dmm.st11.site_probe.out}; tools/st11-nether-lava/run_site_probe.sh). Runs the
 * real {@link St11LavaStructure#site} with the real Nether {@code getBaseColumn} over 5 seeds x 16,384 chunks
 * ([-1024, 1024) blocks), for each of the eight builds: does it find a site, which rotation and offset. Then it
 * replays vanilla's weighted pick of a multi-structure set (26.3 {@code ChunkGenerator.createStructures}: a
 * {@code WorldgenRandom} with {@code setLargeFeatureSeed(levelSeed, chunkX, chunkZ)}, draw by weight, try, remove on
 * failure, draw again) to get each weight plan's shares, derives spacing/separation for the target density, simulates
 * the full random_spread grid (with the nether_complexes exclusion) for density and overlaps, and times
 * {@code findValidGenerationPoint} on a sequential sample without any shared cache. Writes result.json and exits.
 *
 * <p>The bulk evaluation shares one column memo across calls (a column depends only on seed and position, so results
 * are identical; the JUnit test checks cached and uncached calls agree). Timing never uses it.
 */
public final class St11SiteProbe implements ModInitializer {
    static final long[] SEEDS = {1101L, 10079L, 314159265L, 867530926L, 20261218L};
    static final int CHUNK_HALF = 64;
    static final double TARGET_CHUNKS_PER_STRUCTURE = 1333.0;
    static final double TARGET_MIN = 1000.0, TARGET_MAX = 2000.0;
    static final double SHARE_MIN = 0.06, SHARE_MAX = 0.20, A_FLOOR = 0.04;
    static final int TIMING_EVERY = 8;

    @Override
    public void onInitialize() {
        String out = System.getProperty("mm.st11.site_probe.out");
        if (out == null) return;
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            Map<String, Object> result = new LinkedHashMap<>();
            long t0 = System.nanoTime();
            Throwable error = null;
            try {
                run(server, result);
                result.put("status", "PASS");
            } catch (Throwable t) {
                error = t;
                result.put("status", "FAIL");
                result.put("error", t.toString());
                result.put("stack", Arrays.toString(t.getStackTrace()));
            }
            result.put("elapsed_seconds", (System.nanoTime() - t0) / 1e9);
            try {
                Path dir = Path.of(out);
                Files.createDirectories(dir);
                Files.writeString(dir.resolve("result.json"), new GsonBuilder().setPrettyPrinting().serializeSpecialFloatingPointValues().create().toJson(result));
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
            Runtime.getRuntime().halt(error == null ? 0 : 1);
        });
    }

    /** One chunk's outcome for one build: rotation index or -1 when no site. */
    record Hit(int rotation, int dx, int dz, int openLava, int occupied) {}

    static final class SeedData {
        final long seed;
        final Hit[][] hits;          // [chunk index][structure]
        final double[][] roll;       // [chunk index][structure]: St11LavaStructure.acceptanceRoll
        final String[] biome;        // chunk-centre biome
        SeedData(long seed, int chunks, int structures) {
            this.seed = seed;
            this.hits = new Hit[chunks][structures];
            this.roll = new double[chunks][structures];
            this.biome = new String[chunks];
        }
    }

    static int index(int cx, int cz) { return (cz + CHUNK_HALF) * (2 * CHUNK_HALF) + (cx + CHUNK_HALF); }

    private static void run(MinecraftServer server, Map<String, Object> result) {
        ServerLevel nether = server.getLevel(Level.NETHER);
        RegistryAccess access = server.registryAccess();
        BiomeSource biomeSource = MultiNoiseBiomeSource.createFromPreset(access.lookupOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST)
                .getOrThrow(MultiNoiseBiomeSourceParameterLists.NETHER));
        Holder<NoiseGeneratorSettings> settings = access.lookupOrThrow(Registries.NOISE_SETTINGS).getOrThrow(NoiseGeneratorSettings.NETHER);
        NoiseBasedChunkGenerator gen = new NoiseBasedChunkGenerator(biomeSource, settings);
        List<St11Layout.Def> defs = St11Layout.DEFS;
        List<St11LavaStructure> structures = new ArrayList<>();
        for (St11Layout.Def d : defs) structures.add(St11WorldgenCheck.lavaStructure(nether, d.id()));
        int n = defs.size();
        int side = 2 * CHUNK_HALF, chunks = side * side;
        result.put("seeds", SEEDS);
        result.put("chunks_per_seed", chunks);
        result.put("rule", "occupied 8x8 cells: open lava share >= 70%, ceiling - 1 >= 31 + top + 2 in every cell; entrance cells (1-3 out, "
                + "feet to +2, template cells excluded) air or lava in the original terrain; 4 rotations; offsets step 8 within 7 chunks; "
                + "coarse 3x3/16 lava pre-check");
        // the committed structure set and acceptances (what the world generates with)
        RandomSpreadStructurePlacement committed = (RandomSpreadStructurePlacement) access.lookupOrThrow(Registries.STRUCTURE_SET)
                .getValue(Identifier.fromNamespaceAndPath("moreminecrafts", "st11_lava_sea")).placement();
        JsonObject committedJson = StructurePlacement.CODEC.encodeStart(RegistryOps.create(JsonOps.INSTANCE, access), committed)
                .getOrThrow().getAsJsonObject();
        int salt = committedJson.get("salt").getAsInt();
        int exclusion = committedJson.getAsJsonObject("exclusion_zone").get("chunk_count").getAsInt();
        int[] committedWeights = new int[n];
        for (var entry : access.lookupOrThrow(Registries.STRUCTURE_SET).getValue(Identifier.fromNamespaceAndPath("moreminecrafts", "st11_lava_sea")).structures())
            committedWeights[indexOf(defs, entry.structure().unwrapKey().orElseThrow().identifier().getPath())] = entry.weight();
        double[] committedAcc = new double[n];
        for (int s = 0; s < n; s++) committedAcc[s] = structures.get(s).acceptance();
        double[] noAcc = new double[n];
        Arrays.fill(noAcc, 1.0);
        Map<String, Object> committedOut = new LinkedHashMap<>();
        committedOut.put("spacing", committed.spacing());
        committedOut.put("separation", committed.separation());
        committedOut.put("salt", salt);
        committedOut.put("exclusion_chunk_count", exclusion);
        committedOut.put("weights", weightMap(defs, committedWeights));
        committedOut.put("acceptance", accMap(defs, committedAcc));
        result.put("committed", committedOut);

        List<SeedData> data = new ArrayList<>();
        Map<String, Object> timing = new LinkedHashMap<>();
        for (long seed : SEEDS) {
            RandomState rs = RandomState.create(access.lookupOrThrow(Registries.NOISE), seed, settings.value());
            ConcurrentHashMap<Long, St11SiteEvaluator.Column> memo = new ConcurrentHashMap<>();
            St11SiteEvaluator.ColumnSampler shared = (x, z) -> memo.computeIfAbsent(((long) x << 32) ^ (z & 0xFFFFFFFFL),
                    k -> St11LavaStructure.column(gen.getBaseColumn(x, z, nether, rs)));
            SeedData sd = new SeedData(seed, chunks, n);
            IntStream.range(0, chunks).parallel().forEach(i -> {
                int cx = i % side - CHUNK_HALF, cz = i / side - CHUNK_HALF;
                ChunkPos cp = new ChunkPos(cx, cz);
                // a fresh uncached climate sampler per chunk: the samplers are not shared between threads
                var climate = rs.createClimateSampler(SamplerContext.builder().build());
                sd.biome[i] = biomeSource.createResolver(climate).getNoiseBiome(QuartPos.fromBlock(cp.getMiddleBlockX()),
                        QuartPos.fromBlock(St11Layout.LAVA_Y + 8), QuartPos.fromBlock(cp.getMiddleBlockZ())).getRegisteredName();
                for (int s = 0; s < n; s++) {
                    St11LavaStructure st = structures.get(s);
                    Structure.GenerationContext ctx = new Structure.GenerationContext(access, gen, biomeSource, climate, rs,
                            server.getStructureTemplateManager(), seed, cp, nether, st.biomes()::contains);
                    Optional<St11SiteEvaluator.Site> site = st.site(ctx, shared);
                    sd.hits[i][s] = site.map(h -> new Hit(h.rotation(), h.dx(), h.dz(), h.openLava(), h.occupied())).orElse(new Hit(-1, 0, 0, 0, 0));
                    sd.roll[i][s] = St11LavaStructure.acceptanceRoll(seed, cx, cz, st.finalId());
                }
            });
            data.add(sd);
            if (seed == SEEDS[0]) timing = timing(server, access, gen, biomeSource, rs, seed, structures, nether);
        }

        // per-chunk site hits for offline replay: hits-<seed>.bin, one byte per chunk (index(cx, cz)), bit s = build s fits
        String dumpDir = System.getProperty("mm.st11.site_probe.out");
        if (dumpDir != null) {
            for (SeedData sd : data) {
                byte[] bits = new byte[chunks];
                for (int i = 0; i < chunks; i++) for (int s = 0; s < n; s++) if (sd.hits[i][s].rotation() >= 0) bits[i] |= (byte) (1 << s);
                try { Files.write(Path.of(dumpDir).resolve("hits-" + sd.seed + ".bin"), bits); } catch (Exception e) { throw new RuntimeException(e); }
            }
            result.put("hits_dump", "hits-<seed>.bin: byte per chunk, index = (cz + " + CHUNK_HALF + ") * " + (2 * CHUNK_HALF) + " + (cx + " + CHUNK_HALF + "), bit = structure order " + defs.stream().map(St11Layout.Def::id).toList());
        }

        // per-structure pass rates, rotations, offsets, biomes
        long total = (long) chunks * SEEDS.length;
        List<Map<String, Object>> perStructure = new ArrayList<>();
        double[] passRate = new double[n];
        for (int s = 0; s < n; s++) {
            long pass = 0, moved = 0;
            long[] rot = new long[4];
            double lavaSum = 0;
            Map<String, long[]> biome = new LinkedHashMap<>();
            for (SeedData sd : data) for (int i = 0; i < chunks; i++) {
                Hit h = sd.hits[i][s];
                long[] b = biome.computeIfAbsent(sd.biome[i], k -> new long[2]);
                b[1]++;
                if (h.rotation() < 0) continue;
                pass++;
                b[0]++;
                rot[h.rotation()]++;
                if (h.dx() != 0 || h.dz() != 0) moved++;
                lavaSum += h.openLava() / (double) h.occupied();
            }
            passRate[s] = pass / (double) total;
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", defs.get(s).id());
            m.put("letter", String.valueOf(defs.get(s).letter()));
            m.put("pass_chunks", pass);
            m.put("pass_rate", round(passRate[s], 5));
            m.put("rotations", rot);
            m.put("moved_share", pass == 0 ? 0 : round(moved / (double) pass, 4));
            m.put("mean_lava_share", pass == 0 ? 0 : round(lavaSum / pass, 4));
            Map<String, Double> br = new LinkedHashMap<>();
            for (var e : biome.entrySet()) br.put(e.getKey(), round(e.getValue()[0] / (double) e.getValue()[1], 5));
            m.put("biome_pass_rate", br);
            perStructure.add(m);
        }
        result.put("structures", perStructure);

        // chunk success (any build fits) -> q for a single set holding all eight; shares under weight plans
        long any = 0, large = 0, small = 0;
        for (SeedData sd : data) for (int i = 0; i < chunks; i++) {
            boolean a = false, l = false, sm = false;
            for (int s = 0; s < n; s++) if (sd.hits[i][s].rotation() >= 0) {
                a = true;
                if (isLarge(defs.get(s))) l = true; else sm = true;
            }
            if (a) any++;
            if (l) large++;
            if (sm) small++;
        }
        double q = any / (double) total, qLarge = large / (double) total, qSmall = small / (double) total;
        result.put("q_single_set", round(q, 5));
        result.put("q_large_set", round(qLarge, 5));
        result.put("q_small_set", round(qSmall, 5));
        Map<String, Object> aMax = new LinkedHashMap<>();
        int aIdx = indexOf(defs, "st11_chainhold");
        aMax.put("a_pass_rate", round(passRate[aIdx], 5));
        aMax.put("a_max_share_single_set", round(passRate[aIdx] / q, 4));
        aMax.put("a_max_share_large_set", round(passRate[aIdx] / qLarge, 4));
        result.put("a_ceiling", aMax);

        Map<String, int[]> plans = new LinkedHashMap<>();
        plans.put("equal", fill(n, 1));
        plans.put("large_x3", byLarge(defs, 3, 1));
        plans.put("large_x6", byLarge(defs, 6, 1));
        plans.put("inverse_pass", inverse(passRate, 1));
        plans.put("inverse_pass_squared", inverseSquared(passRate));
        Map<String, Object> planResults = new LinkedHashMap<>();
        String bestPlan = null;
        double bestScore = Double.MAX_VALUE;
        for (var e : plans.entrySet()) {
            double[] share = shares(data, chunks, e.getValue(), allIndices(n));
            Map<String, Object> pr = new LinkedHashMap<>();
            pr.put("weights", weightMap(defs, e.getValue()));
            pr.put("shares", shareMap(defs, share));
            double score = score(defs, share);
            pr.put("score", round(score, 5));
            pr.put("others_within_6_20", othersWithin(defs, share));
            planResults.put(e.getKey(), pr);
            if (score < bestScore) { bestScore = score; bestPlan = e.getKey(); }
        }
        result.put("single_set_plans", planResults);
        result.put("single_set_best_plan", bestPlan);

        // plan (b): small {G,B,H,I} and large {A,D,E,C} sets; equal weights inside each, and inverse-pass inside each
        int[] largeIdx = IntStream.range(0, n).filter(s -> isLarge(defs.get(s))).toArray();
        int[] smallIdx = IntStream.range(0, n).filter(s -> !isLarge(defs.get(s))).toArray();
        Map<String, Object> split = new LinkedHashMap<>();
        for (String w : List.of("equal", "inverse_pass")) {
            int[] weights = w.equals("equal") ? fill(n, 1) : inverse(passRate, 1);
            double[] ls = shares(data, chunks, weights, largeIdx), ss = shares(data, chunks, weights, smallIdx);
            Map<String, Object> sr = new LinkedHashMap<>();
            sr.put("weights", weightMap(defs, weights));
            sr.put("large_set_shares", shareMap(defs, ls));
            sr.put("small_set_shares", shareMap(defs, ss));
            // same spacing for both sets: total = 1/S^2*(qL + qS)*f -> combined shares
            double[] combined = new double[n];
            for (int s = 0; s < n; s++) combined[s] = (ls[s] * qLarge + ss[s] * qSmall) / (qLarge + qSmall);
            sr.put("combined_shares_same_spacing", shareMap(defs, combined));
            sr.put("score_same_spacing", round(score(defs, combined), 5));
            split.put(w, sr);
        }
        result.put("split_sets", split);

        RandomSpreadStructurePlacement complexes = (RandomSpreadStructurePlacement) access.lookupOrThrow(Registries.STRUCTURE_SET)
                .getOrThrow(BuiltinStructureSets.NETHER_COMPLEXES).value().placement();
        double survive = 1 - Math.pow(2 * exclusion + 1, 2) / Math.pow(complexes.spacing(), 2);
        result.put("exclusion_survival_model", round(survive, 4));

        // the committed configuration as the world generates it (weights, acceptances, spacing, exclusion)
        double[] cs = shares(data, chunks, committedWeights, allIndices(n), committedAcc);
        committedOut.put("shares", shareMap(defs, cs));
        committedOut.put("q", round(cs[n], 5));
        committedOut.put("model_chunks_per_structure", round(committed.spacing() * committed.spacing() / (survive * cs[n]), 1));
        committedOut.putAll(simulateGrid(data, defs, committedWeights, committedAcc, allIndices(n), committed.spacing(), committed.separation(),
                salt, exclusion, complexes, server, nether));

        // recommendation (owner decision 2026-12-19, PR #394 item 1): weights by inverse pass rate squared; H and I to about
        // 22 % and 19 % (+-1 point) with acceptance r in 0.05 steps, not below 0.5; the other six (not A) refitted into 6-20 %
        int hIdx = indexOf(defs, "st11_barter_exchange"), iIdx = indexOf(defs, "st11_scriptorium_abbey");
        Map<String, Object> rec = new LinkedHashMap<>();
        // weights on a x10 scale (H = I = 10 from the inverse-squared plan) so the 1.15 steps of the fit are not lost to rounding
        int[] w0 = inverseSquared(passRate);
        double[] wd = new double[n];
        for (int s = 0; s < n; s++) wd[s] = w0[s] * 10.0;
        int[] w = roundWeights(wd);
        double[] acc = noAcc.clone();
        double[] sh = shares(data, chunks, w, allIndices(n), acc);
        rec.put("inverse_pass_squared_weights", weightMap(defs, w0));
        rec.put("shares_without_acceptance", shareMap(defs, shares(data, chunks, w0, allIndices(n), acc)));
        List<Map<String, Object>> rounds = new ArrayList<>();
        for (int round = 0; round < 8; round++) {
            if (!hiOnTarget(sh, hIdx, iIdx)) {
                double bestErr = Double.MAX_VALUE;
                double[] bestAcc = acc;
                for (int a = 20; a >= 10; a--) for (int b = 20; b >= 10; b--) {
                    double[] tryAcc = noAcc.clone();
                    tryAcc[hIdx] = a / 20.0;
                    tryAcc[iIdx] = b / 20.0;
                    double[] t = shares(data, chunks, w, allIndices(n), tryAcc);
                    double err = Math.abs(t[hIdx] - H_TARGET) + Math.abs(t[iIdx] - I_TARGET);
                    if (err < bestErr - 1e-9) { bestErr = err; bestAcc = tryAcc; }
                }
                acc = bestAcc;
                sh = shares(data, chunks, w, allIndices(n), acc);
            }
            for (int k = 0; k < 80; k++) {
                boolean changed = false;
                for (int s = 0; s < n; s++) {
                    if (defs.get(s).letter() == 'A' || s == hIdx || s == iIdx) continue;
                    if (sh[s] < SHARE_MIN + 0.002) { wd[s] *= 1.15; changed = true; }
                    else if (sh[s] > SHARE_MAX - 0.002) { wd[s] /= 1.15; changed = true; }
                }
                if (!changed) break;
                w = roundWeights(wd);
                sh = shares(data, chunks, w, allIndices(n), acc);
            }
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("weights", weightMap(defs, w));
            r.put("acceptance", accMap(defs, acc));
            r.put("shares", shareMap(defs, sh));
            rounds.add(r);
            if (hiOnTarget(sh, hIdx, iIdx) && othersWithin(defs, sh)) break;
        }
        rec.put("rounds", rounds);
        rec.put("weights", weightMap(defs, w));
        rec.put("acceptance", accMap(defs, acc));
        rec.put("shares", shareMap(defs, sh));
        rec.put("h_i_on_target", hiOnTarget(sh, hIdx, iIdx));
        rec.put("acceptance_at_lower_bound_0_5", acc[hIdx] <= 0.5 || acc[iIdx] <= 0.5);
        rec.put("others_within_6_20", othersWithin(defs, sh));
        rec.put("q", round(sh[n], 5));
        double qRec = sh[n];
        List<Map<String, Object>> grid = new ArrayList<>();
        for (int spacing = 8; spacing <= 48; spacing++) {
            int separation = (int) Math.round(spacing * 12 / 32.0);
            if (separation >= spacing) continue;
            Map<String, Object> g = new LinkedHashMap<>();
            g.put("spacing", spacing);
            g.put("separation", separation);
            g.put("model_chunks_per_structure", round(spacing * spacing / (survive * qRec), 1));
            g.putAll(simulateGrid(data, defs, w, acc, allIndices(n), spacing, separation, salt, exclusion, complexes, server, nether));
            grid.add(g);
        }
        result.put("single_set_grid", grid);
        Map<String, Object> pick = null;
        double bestGap = Double.MAX_VALUE;
        // nearest to the target among the spacings inside 1,000-2,000 whose grid simulation has no ST-11 overlap
        for (Map<String, Object> g : grid) {
            double model = (Double) g.get("model_chunks_per_structure");
            if (model < 1000 || model > 2000 || ((Number) g.get("st11_overlapping_pairs")).longValue() != 0) continue;
            double gap = Math.abs(model - TARGET_CHUNKS_PER_STRUCTURE);
            if (gap < bestGap) { bestGap = gap; pick = g; }
        }
        rec.put("spacing_pick", pick);
        result.put("recommendation", rec);
        result.put("single_set_pick", pick);
        result.put("timing", timing);
    }

    static final double H_TARGET = 0.22, I_TARGET = 0.19, HI_TOLERANCE = 0.01;

    static boolean hiOnTarget(double[] sh, int h, int i) {
        return Math.abs(sh[h] - H_TARGET) <= HI_TOLERANCE + 1e-9 && Math.abs(sh[i] - I_TARGET) <= HI_TOLERANCE + 1e-9;
    }

    static boolean isLarge(St11Layout.Def d) { return "ADEC".indexOf(d.letter()) >= 0; }

    static int indexOf(List<St11Layout.Def> defs, String id) {
        for (int i = 0; i < defs.size(); i++) if (defs.get(i).id().equals(id)) return i;
        throw new IllegalArgumentException(id);
    }

    static int[] fill(int n, int v) { int[] w = new int[n]; Arrays.fill(w, v); return w; }

    static int[] allIndices(int n) { return IntStream.range(0, n).toArray(); }

    static int[] byLarge(List<St11Layout.Def> defs, int large, int small) {
        int[] w = new int[defs.size()];
        for (int i = 0; i < w.length; i++) w[i] = isLarge(defs.get(i)) ? large : small;
        return w;
    }

    /** Weights proportional to 1 / pass rate, scaled so the most common build gets {@code base} x 1 (integers, >= 1). */
    static int[] inverse(double[] rate, int base) {
        double max = Arrays.stream(rate).max().orElse(1);
        int[] w = new int[rate.length];
        for (int i = 0; i < w.length; i++) w[i] = rate[i] <= 0 ? 1 : Math.max(1, (int) Math.round(base * max / rate[i]));
        return w;
    }

    static int[] roundWeights(double[] wd) {
        int[] w = new int[wd.length];
        for (int s = 0; s < w.length; s++) w[s] = Math.max(1, (int) Math.round(wd[s]));
        return w;
    }

    static int[] inverseSquared(double[] rate) {
        double max = Arrays.stream(rate).max().orElse(1);
        int[] w = new int[rate.length];
        for (int i = 0; i < w.length; i++) w[i] = rate[i] <= 0 ? 1 : Math.max(1, (int) Math.round(Math.pow(max / rate[i], 2)));
        return w;
    }

    /** Vanilla's weighted pick for one placement chunk: which entry generates (-1 = none). */
    static int pick(long seed, int cx, int cz, int[] weights, int[] entries, Hit[] hits, double[] roll, double[] acc) {
        List<Integer> options = new ArrayList<>();
        int total = 0;
        for (int e : entries) { options.add(e); total += weights[e]; }
        WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(0L));
        random.setLargeFeatureSeed(seed, cx, cz);
        while (!options.isEmpty()) {
            int choice = random.nextInt(total);
            int index = 0;
            for (int o : options) {
                choice -= weights[o];
                if (choice < 0) break;
                index++;
            }
            int selected = options.get(index);
            // St11LavaStructure.findGenerationPoint: a build that does not accept the chunk reports no site
            if (hits[selected].rotation() >= 0 && (acc[selected] >= 1.0 || roll[selected] < acc[selected])) return selected;
            options.remove(index);
            total -= weights[selected];
        }
        return -1;
    }

    static double[] shares(List<SeedData> data, int chunks, int[] weights, int[] entries) {
        double[] acc = new double[weights.length];
        Arrays.fill(acc, 1.0);
        return shares(data, chunks, weights, entries, acc);
    }

    /** Shares of the builds among the chunks that get one; element [length] is q (chunks with a build / all chunks). */
    static double[] shares(List<SeedData> data, int chunks, int[] weights, int[] entries, double[] acc) {
        int side = 2 * CHUNK_HALF;
        long[] count = new long[weights.length];
        long sum = 0, all = 0;
        for (SeedData sd : data) for (int i = 0; i < chunks; i++) {
            all++;
            int got = pick(sd.seed, i % side - CHUNK_HALF, i / side - CHUNK_HALF, weights, entries, sd.hits[i], sd.roll[i], acc);
            if (got >= 0) { count[got]++; sum++; }
        }
        double[] share = new double[weights.length + 1];
        for (int s = 0; s < weights.length; s++) share[s] = sum == 0 ? 0 : count[s] / (double) sum;
        share[weights.length] = sum / (double) all;
        return share;
    }

    static Map<String, Double> accMap(List<St11Layout.Def> defs, double[] acc) {
        Map<String, Double> m = new LinkedHashMap<>();
        for (int s = 0; s < acc.length; s++) m.put(defs.get(s).id(), round(acc[s], 2));
        return m;
    }

    /** Distance of a share vector from the targets: A as high as possible (to 1/8), the others inside 6-20%. */
    static double score(List<St11Layout.Def> defs, double[] share) {
        double sc = 0;
        for (int s = 0; s < defs.size(); s++) {
            if (defs.get(s).letter() == 'A') sc += Math.max(0, 0.125 - share[s]) * 2;
            else if (share[s] < SHARE_MIN) sc += SHARE_MIN - share[s];
            else if (share[s] > SHARE_MAX) sc += share[s] - SHARE_MAX;
            sc += Math.abs(share[s] - 0.125) * 0.01;
        }
        return sc;
    }

    static boolean othersWithin(List<St11Layout.Def> defs, double[] share) {
        for (int s = 0; s < defs.size(); s++) {
            if (defs.get(s).letter() != 'A' && (share[s] < SHARE_MIN || share[s] > SHARE_MAX)) return false;
        }
        return true;
    }

    static Map<String, Integer> weightMap(List<St11Layout.Def> defs, int[] w) {
        Map<String, Integer> m = new LinkedHashMap<>();
        for (int s = 0; s < w.length; s++) m.put(defs.get(s).id(), w[s]);
        return m;
    }

    static Map<String, Double> shareMap(List<St11Layout.Def> defs, double[] share) {
        Map<String, Double> m = new LinkedHashMap<>();
        for (int s = 0; s < defs.size(); s++) m.put(defs.get(s).id(), round(share[s], 4));
        return m;
    }

    /** The actual random_spread grid over the probe area: placement chunks, exclusion, weighted pick, density, overlaps. */
    static Map<String, Object> simulateGrid(List<SeedData> data, List<St11Layout.Def> defs, int[] weights, double[] acc, int[] entries, int spacing,
            int separation, int salt, int exclusion, RandomSpreadStructurePlacement complexes, MinecraftServer server, ServerLevel nether) {
        RandomSpreadStructurePlacement p = new RandomSpreadStructurePlacement(spacing, separation, RandomSpreadType.LINEAR, salt);
        int side = 2 * CHUNK_HALF;
        long starts = 0, candidates = 0, excluded = 0, overlaps = 0;
        int floor = nether.getMinY() + St11Layout.SUPPORT_FLOOR_ABOVE_MIN_Y;
        for (SeedData sd : data) {
            List<BoundingBox> boxes = new ArrayList<>();
            for (int cz = -CHUNK_HALF; cz < CHUNK_HALF; cz++) for (int cx = -CHUNK_HALF; cx < CHUNK_HALF; cx++) {
                ChunkPos c = p.getPotentialStructureChunk(sd.seed, cx, cz);
                if (c.x() != cx || c.z() != cz) continue;
                candidates++;
                if (nearComplex(complexes, sd.seed, cx, cz, exclusion)) { excluded++; continue; }
                Hit[] hits = sd.hits[index(cx, cz)];
                int got = pick(sd.seed, cx, cz, weights, entries, hits, sd.roll[index(cx, cz)], acc);
                if (got < 0) continue;
                starts++;
                Hit h = hits[got];
                BlockPos ground = new BlockPos(cx * 16 + 8 + h.dx(), St11Layout.LAVA_Y, cz * 16 + 8 + h.dz());
                boxes.add(St11Layout.completionBox(defs.get(got), ground, St11Layout.rotation(h.rotation()), floor));
            }
            for (int a = 0; a < boxes.size(); a++) for (int b = a + 1; b < boxes.size(); b++) if (boxes.get(a).intersects(boxes.get(b))) overlaps++;
        }
        Map<String, Object> g = new LinkedHashMap<>();
        long area = (long) side * side * data.size();
        g.put("placement_chunks", candidates);
        g.put("exclusion_survival_measured", candidates == 0 ? null : round(1 - excluded / (double) candidates, 4));
        g.put("excluded_by_nether_complexes", excluded);
        g.put("starts", starts);
        g.put("measured_chunks_per_structure", starts == 0 ? null : round(area / (double) starts, 1));
        g.put("st11_overlapping_pairs", overlaps);
        return g;
    }

    static boolean nearComplex(RandomSpreadStructurePlacement complexes, long seed, int cx, int cz, int range) {
        for (int x = cx - range; x <= cx + range; x++) for (int z = cz - range; z <= cz + range; z++) {
            ChunkPos c = complexes.getPotentialStructureChunk(seed, x, z);
            if (c.x() == x && c.z() == z) return true;
        }
        return false;
    }

    /** findValidGenerationPoint on a sequential sample (every 8th chunk of the first seed), real columns, no shared cache. */
    static Map<String, Object> timing(MinecraftServer server, RegistryAccess access, NoiseBasedChunkGenerator gen, BiomeSource biomeSource,
            RandomState rs, long seed, List<St11LavaStructure> structures, ServerLevel nether) {
        int side = 2 * CHUNK_HALF;
        var cache = St11LavaStructure.columnCache(rs);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("sample", "every " + TIMING_EVERY + "th chunk of seed " + seed + ", sequential, real findValidGenerationPoint");
        m.put("cold", timingPass(server, access, gen, biomeSource, rs, seed, structures, nether, side, cache, true));
        m.put("cold_note", "shared column cache cleared before every call: each call samples every column it needs");
        m.put("in_chunk", timingPass(server, access, gen, biomeSource, rs, seed, structures, nether, side, cache, false));
        m.put("in_chunk_note", "shared column cache cleared once per chunk, then the eight structures in order: the later calls reuse "
                + "the columns of the earlier ones, as when vanilla tries several structures of the set in one start chunk");
        cache.clear();
        return m;
    }

    static Map<String, Object> timingPass(MinecraftServer server, RegistryAccess access, NoiseBasedChunkGenerator gen, BiomeSource biomeSource,
            RandomState rs, long seed, List<St11LavaStructure> structures, ServerLevel nether, int side,
            St11SiteEvaluator.SharedColumnCache cache, boolean cold) {
        List<Long> all = new ArrayList<>();
        List<Long> perChunk = new ArrayList<>();
        Map<String, List<Long>> per = new LinkedHashMap<>();
        for (int i = 0; i < side * side; i += TIMING_EVERY) {
            ChunkPos cp = new ChunkPos(i % side - CHUNK_HALF, i / side - CHUNK_HALF);
            long chunkSum = 0;
            cache.clear();
            for (St11LavaStructure st : structures) {
                if (cold) cache.clear();
                // as in ChunkGenerator.createStructures: one caching climate sampler per call
                var climate = rs.createClimateSampler(SamplerContext.builder().enableCaches().build());
                Structure.GenerationContext ctx = new Structure.GenerationContext(access, gen, biomeSource, climate, rs,
                        server.getStructureTemplateManager(), seed, cp, nether, st.biomes()::contains);
                long t = System.nanoTime();
                st.findValidGenerationPoint(ctx);
                long dt = System.nanoTime() - t;
                all.add(dt);
                chunkSum += dt;
                per.computeIfAbsent(st.finalId(), k -> new ArrayList<>()).add(dt);
            }
            perChunk.add(chunkSum);
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("calls", all.size());
        m.put("all_calls_ms", dist(all));
        m.put("all_eight_per_chunk_ms", dist(perChunk));
        Map<String, Object> ps = new LinkedHashMap<>();
        for (var e : per.entrySet()) ps.put(e.getKey(), dist(e.getValue()));
        m.put("per_structure_ms", ps);
        return m;
    }

    static Map<String, Double> dist(List<Long> nanos) {
        long[] v = nanos.stream().mapToLong(Long::longValue).sorted().toArray();
        Map<String, Double> m = new LinkedHashMap<>();
        m.put("p50", round(v[(int) (v.length * 0.50)] / 1e6, 3));
        m.put("p95", round(v[Math.min(v.length - 1, (int) (v.length * 0.95))] / 1e6, 3));
        m.put("p99", round(v[Math.min(v.length - 1, (int) (v.length * 0.99))] / 1e6, 3));
        m.put("max", round(v[v.length - 1] / 1e6, 3));
        m.put("mean", round(Arrays.stream(v).average().orElse(0) / 1e6, 3));
        return m;
    }

    static double round(double v, int places) {
        double f = Math.pow(10, places);
        return Math.round(v * f) / f;
    }
}
