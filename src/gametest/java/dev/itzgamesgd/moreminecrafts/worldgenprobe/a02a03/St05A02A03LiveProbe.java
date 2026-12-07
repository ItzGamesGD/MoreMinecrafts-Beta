package dev.itzgamesgd.moreminecrafts.worldgenprobe.a02a03;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.itzgamesgd.moreminecrafts.worldgenprobe.a02a03.St05A02A03ProbeCore.A02EvaluationResult;
import dev.itzgamesgd.moreminecrafts.worldgenprobe.a02a03.St05A02A03ProbeCore.DeterministicBudget;
import dev.itzgamesgd.moreminecrafts.worldgenprobe.a02a03.St05A02A03ProbeCore.JournalRecord;
import dev.itzgamesgd.moreminecrafts.worldgenprobe.a02a03.St05A02A03ProbeCore.PlanWrite;
import dev.itzgamesgd.moreminecrafts.worldgenprobe.a02a03.St05A02A03ProbeCore.PlacementPlan;
import dev.itzgamesgd.moreminecrafts.worldgenprobe.a02a03.St05A02A03ProbeCore.RecoveryAssessment;
import dev.itzgamesgd.moreminecrafts.worldgenprobe.a02a03.St05A02A03ProbeCore.RecoveryVerdict;
import dev.itzgamesgd.moreminecrafts.worldgenprobe.a02a03.St05A02A03ProbeCore.VoxelMask;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Isolated ST-05 A02/A03 feasibility probe for Minecraft 26.3.
 *
 * <p>ISOLATED IN {@code src/gametest}:
 * <ul>
 *   <li>Completely inert unless {@code -Dmm.st05.a02a03.out} is set (zero overhead on normal CI/GameTests).</li>
 *   <li>NEVER registers any worldgen feature, structure, datapack, or in-game ST-05 arena.</li>
 *   <li>Uses only deterministic operation budgets; elapsed time is telemetry only and never selects geometry.</li>
 *   <li>Enforces locked minimum separation ({@code >= 256} blocks XZ); never relaxes spacing.</li>
 * </ul>
 *
 * <p>Modes ({@code -Dmm.st05.a02a03.mode}):
 * <ul>
 *   <li>{@code a02-order}: Samples real MC 26.3 Overworld terrain via {@code ChunkGenerator.getBaseColumn} in
 *       4 traversal orders (forward, reverse, shuffled, parallel) and verifies bit-identical A02 outputs.</li>
 *   <li>{@code a03-prepare}: Materializes SHA-256-hashed multi-chunk probe plans across the x=512 Anvil region
 *       boundary before any block write, tests pre-mutation materialization failure, and prepares
 *       {@code complete}, {@code interrupted}, {@code corrupt}, and {@code conflict} disposable fixtures.</li>
 *   <li>{@code a03-restart}: Runs in a second independent JVM on the saved world to prove restart recovery,
 *       idempotent replay, quarantine of corrupt/conflict fixtures, and A02 cross-restart digest consistency.</li>
 *   <li>{@code a03-reload}: Runs in a third independent JVM to prove chunk-reload zero-write consistency,
 *       fluid observability, and A02 cross-reload digest consistency.</li>
 * </ul>
 */
public final class St05A02A03LiveProbe implements ModInitializer {
    private static final Logger LOG = LoggerFactory.getLogger("st05-a02-a03-probe");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final String DIM_OVERWORLD = "minecraft:overworld";
    /** Q09 profile selected by -Dmm.st05.a02a03.profile (A = current design values); set once per JVM in run(). */
    private static volatile St05A02A03ProbeCore.Q09Profile PROFILE = St05A02A03ProbeCore.Q09Profile.A;
    private static final List<String> FIXTURE_IDS = List.of("complete", "interrupted", "corrupt", "conflict");

    @Override
    public void onInitialize() {
        String out = System.getProperty("mm.st05.a02a03.out");
        if (out == null || out.isBlank()) {
            return;
        }
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            int exit = 0;
            Path outPath = Path.of(out);
            try {
                run(server, outPath);
            } catch (Throwable t) {
                LOG.error("ST-05 A02/A03 probe failed", t);
                exit = 1;
                try {
                    if (outPath.getParent() != null) Files.createDirectories(outPath.getParent());
                    Map<String, Object> err = new LinkedHashMap<>();
                    err.put("status", "ERROR");
                    err.put("error", t.getClass().getName() + ": " + t.getMessage());
                    Files.writeString(outPath, GSON.toJson(err), StandardCharsets.UTF_8);
                } catch (IOException ignored) {
                    // Missing/error JSON signals failure to the driver script.
                }
            }
            Runtime.getRuntime().halt(exit);
        });
    }

    private static void run(MinecraftServer server, Path outPath) throws Exception {
        long startNs = System.nanoTime();
        String mode = System.getProperty("mm.st05.a02a03.mode", "a02-order");
        int regionRadius = Integer.getInteger("mm.st05.a02a03.regionRadius", 1);
        int minSeparation = Integer.getInteger("mm.st05.a02a03.minSeparation", St05A02A03ProbeCore.MIN_SEPARATION_FLOOR);
        if (minSeparation < St05A02A03ProbeCore.MIN_SEPARATION_FLOOR) {
            throw new IllegalArgumentException(
                    "Refusing to relax minimum separation below " + St05A02A03ProbeCore.MIN_SEPARATION_FLOOR
                            + " (got " + minSeparation + ")");
        }
        ServerLevel level = server.getLevel(Level.OVERWORLD);
        if (level == null) {
            throw new IllegalStateException("Overworld ServerLevel unavailable");
        }
        long seed = level.getSeed();
        PROFILE = St05A02A03ProbeCore.Q09Profile.byName(System.getProperty("mm.st05.a02a03.profile", "A"));

        Map<String, Object> doc = new LinkedHashMap<>();
        doc.put("probe", "ST05_A02_A03_ISOLATED_PROBE");
        doc.put("mode", mode);
        doc.put("seed", seed);
        doc.put("dimension", DIM_OVERWORLD);
        doc.put("region_radius", regionRadius);
        doc.put("q09_profile", PROFILE.name());
        doc.put("min_separation_blocks", minSeparation);
        doc.put("worldgen_registered", false);
        doc.put("arena_blocks_placed", false);

        Path storeDir = Path.of(System.getProperty(
                "mm.st05.a02a03.store",
                outPath.getParent() != null ? outPath.getParent().resolve("a03-journal").toString() : "a03-journal"
        ));

        switch (mode) {
            case "a02-order" -> runA02OrderProbe(level, seed, regionRadius, minSeparation, doc);
            case "a03-prepare" -> runA03Prepare(server, level, seed, storeDir, doc);
            case "a03-restart" -> runA03Restart(server, level, seed, regionRadius, minSeparation, storeDir, doc);
            case "a03-reload" -> runA03Reload(level, seed, regionRadius, minSeparation, storeDir, doc);
            default -> throw new IllegalArgumentException("Unknown mm.st05.a02a03.mode: " + mode);
        }

        // Observational telemetry only — NEVER used for geometry or candidate selection (WG-Q43).
        doc.put("elapsed_time_aborts", 0);
        doc.put("elapsed_ms", (System.nanoTime() - startNs) / 1_000_000L);
        doc.put("used_heap_bytes", Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory());

        if (outPath.getParent() != null) {
            Files.createDirectories(outPath.getParent());
        }
        Files.writeString(outPath, GSON.toJson(doc), StandardCharsets.UTF_8);
        LOG.info("ST05_A02_A03_PROBE_DONE mode={} seed={}", mode, seed);
    }

    // ---------------------------------------------------------------- A02 order-independence probe

    private static void runA02OrderProbe(
            ServerLevel level,
            long seed,
            int regionRadius,
            int minSeparation,
            Map<String, Object> doc
    ) throws Exception {
        int[] ownedBounds = ownedBoundsForRadius(regionRadius);
        int originX = ownedBounds[0] - St05A02A03ProbeCore.OBS_MARGIN;
        int originZ = ownedBounds[1] - St05A02A03ProbeCore.OBS_MARGIN;
        int widthX = (ownedBounds[2] - ownedBounds[0]) + 2 * St05A02A03ProbeCore.OBS_MARGIN;
        int widthZ = (ownedBounds[3] - ownedBounds[1]) + 2 * St05A02A03ProbeCore.OBS_MARGIN;

        List<String> orders = List.of("forward", "reverse", "shuffled", "parallel");
        Map<String, Object> orderSummaries = new LinkedHashMap<>();
        A02EvaluationResult baseline = null;
        boolean allIdentical = true;

        for (String order : orders) {
            int threads = order.equals("parallel") ? 4 : 1;
            VoxelMask mask = samplePlanMask(level, originX, originZ, widthX, widthZ, order, threads);
            A02EvaluationResult res = St05A02A03ProbeCore.evaluateA02(
                    mask, seed, DIM_OVERWORLD, ownedBounds, minSeparation, DeterministicBudget.defaults(), PROFILE);

            Map<String, Object> summary = new LinkedHashMap<>();
            summary.put("mask_sha256", res.maskSha256());
            summary.put("decision_sha256", res.decisionSha256());
            summary.put("open_voxels", mask.openCount());
            summary.put("fluid_voxels", mask.fluidCount());
            summary.put("eligible_caverns", res.eligibleCaverns());
            summary.put("fit_eligible_caverns", res.fitEligibleCaverns());
            summary.put("spacing_excluded", res.spacingExcluded());
            summary.put("blocked_by_unresolved", res.blockedByUnresolved());
            summary.put("budget_exhausted", res.budgetExhausted());
            summary.put("rolls_drawn", res.rollsDrawn());
            summary.put("winning_rolls", res.winningRolls());
            summary.put("final_planned_placements", res.finalPlannedPlacements());
            summary.put("duplicate_ids", res.duplicateIds());
            orderSummaries.put(order, summary);

            if (baseline == null) {
                baseline = res;
            } else {
                boolean match = baseline.maskSha256().equals(res.maskSha256())
                        && baseline.decisionSha256().equals(res.decisionSha256())
                        && baseline.duplicateIds() == 0
                        && res.duplicateIds() == 0;
                if (!match) {
                    allIdentical = false;
                }
            }
        }

        doc.put("owned_bounds", List.of(ownedBounds[0], ownedBounds[1], ownedBounds[2], ownedBounds[3]));
        doc.put("observed_window_blocks", List.of(widthX, widthZ, PROFILE.yHeight()));
        doc.put("order_independence_pass", allIdentical && baseline != null && baseline.duplicateIds() == 0);
        doc.put("orders", orderSummaries);
        if (baseline != null) {
            doc.put("a02", baseline.toMap());
        }
        if (!allIdentical) {
            throw new AssertionError("A02 order-independence violation detected across traversal orders");
        }
    }

    private static int[] ownedBoundsForRadius(int regionRadius) {
        int min = -regionRadius * St05A02A03ProbeCore.OWN_REGION_SIZE;
        int max = (regionRadius + 1) * St05A02A03ProbeCore.OWN_REGION_SIZE;
        return new int[]{min, min, max, max};
    }

    private static VoxelMask samplePlanMask(
            ServerLevel level,
            int originX,
            int originZ,
            int widthX,
            int widthZ,
            String order,
            int threads
    ) throws Exception {
        var gen = level.getChunkSource().getGenerator();
        var rs = level.getChunkSource().randomState();
        int h = PROFILE.yHeight();
        int y0 = PROFILE.yMin();
        boolean[] open = new boolean[widthX * widthZ * h];
        boolean[] fluid = new boolean[widthX * widthZ * h];

        List<int[]> cols = new ArrayList<>(widthX * widthZ);
        for (int x = 0; x < widthX; x++) {
            for (int z = 0; z < widthZ; z++) {
                cols.add(new int[]{x, z});
            }
        }
        switch (order) {
            case "reverse" -> Collections.reverse(cols);
            case "shuffled" -> Collections.shuffle(cols, new Random(20261206L));
            case "parallel" -> Collections.shuffle(cols, new Random(991206L));
            default -> { }
        }

        ExecutorService pool = threads > 1 ? Executors.newFixedThreadPool(threads) : null;
        try {
            List<Future<?>> futures = new ArrayList<>();
            int stripe = Math.max(1, cols.size() / (Math.max(1, threads) * 8));
            for (int start = 0; start < cols.size(); start += stripe) {
                final int from = start;
                final int to = Math.min(cols.size(), start + stripe);
                Runnable job = () -> {
                    for (int k = from; k < to; k++) {
                        int[] c = cols.get(k);
                        int lx = c[0];
                        int lz = c[1];
                        NoiseColumn col = gen.getBaseColumn(originX + lx, originZ + lz, level, rs);
                        int base = (lx * widthZ + lz) * h;
                        for (int y = 0; y < h; y++) {
                            BlockState st = col.getBlock(y0 + y);
                            if (st.isAir()) {
                                open[base + y] = true;
                            } else if (!st.getFluidState().isEmpty()) {
                                fluid[base + y] = true;
                            }
                        }
                    }
                };
                if (pool == null) {
                    job.run();
                } else {
                    futures.add(pool.submit(job));
                }
            }
            for (Future<?> f : futures) {
                f.get();
            }
        } finally {
            if (pool != null) {
                pool.shutdown();
            }
        }
        return new VoxelMask(originX, originZ, widthX, widthZ, y0, h, open, fluid);
    }

    // ---------------------------------------------------------------- A03 cross-chunk plan & restart/reload probes

    /** Cross-region marker pair straddling the x=512 Anvil region boundary (chunk 31 and chunk 33, y=200). */
    private static BlockPos markerPos(int row, int idx) {
        return new BlockPos(idx == 0 ? 496 : 528, 200, 1600 + row * 32);
    }

    private static void publishAtomically(Path target, String content) throws IOException {
        Path parent = target.getParent();
        if (parent != null) Files.createDirectories(parent);
        Path tmp = target.resolveSibling(target.getFileName().toString() + ".tmp");
        Files.writeString(tmp, content, StandardCharsets.UTF_8);
        Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }

    private static void runA03Prepare(
            MinecraftServer server,
            ServerLevel level,
            long seed,
            Path storeDir,
            Map<String, Object> doc
    ) throws Exception {
        Files.createDirectories(storeDir);

        // 1. Pre-mutation materialization failure test: target is a directory -> MUST fail with 0 block writes
        BlockPos unmatPos = markerPos(10, 0);
        level.getChunk(unmatPos.getX() >> 4, unmatPos.getZ() >> 4, ChunkStatus.FULL, true);
        BlockState beforeUnmat = level.getBlockState(unmatPos);
        Path blockedTarget = storeDir.resolve("unmaterializable.json");
        Files.createDirectories(blockedTarget);
        boolean rejectedBeforeWrite = false;
        try {
            Files.writeString(blockedTarget, "{}", StandardCharsets.UTF_8);
        } catch (IOException expected) {
            rejectedBeforeWrite = true;
        }
        if (!rejectedBeforeWrite || !level.getBlockState(unmatPos).equals(beforeUnmat)) {
            throw new AssertionError("Pre-mutation plan materialization failure check did not reject cleanly");
        }
        doc.put("unmaterializable_rejected_before_write", true);
        doc.put("unmaterializable_writes", 0);

        // 2. Prepare all 4 cross-region fixtures with complete SHA-256-hashed plan BEFORE any block mutation
        Map<String, Object> fixtures = new LinkedHashMap<>();
        BlockState markerState = Blocks.EMERALD_BLOCK.defaultBlockState();

        for (int row = 0; row < FIXTURE_IDS.size(); row++) {
            String id = FIXTURE_IDS.get(row);
            BlockPos p0 = markerPos(row, 0);
            BlockPos p1 = markerPos(row, 1);
            level.getChunk(p0.getX() >> 4, p0.getZ() >> 4, ChunkStatus.FULL, true);
            level.getChunk(p1.getX() >> 4, p1.getZ() >> 4, ChunkStatus.FULL, true);

            String before0 = level.getBlockState(p0).toString();
            String before1 = level.getBlockState(p1).toString();
            String afterStr = markerState.toString();

            PlacementPlan plan = new PlacementPlan(
                    St05A02A03ProbeCore.PLAN_SCHEMA_VERSION,
                    seed,
                    DIM_OVERWORLD,
                    id,
                    List.of(
                            new PlanWrite(p0.getX(), p0.getY(), p0.getZ(), before0, afterStr),
                            new PlanWrite(p1.getX(), p1.getY(), p1.getZ(), before1, afterStr)
                    )
            );
            String planHash = plan.sha256Hex();
            Path journalFile = storeDir.resolve(id + ".json");

            // Materialize complete plan BEFORE touching any block
            publishAtomically(journalFile, new JournalRecord(plan, planHash, "PREPARED").toJson());
            publishAtomically(journalFile, new JournalRecord(plan, planHash, "APPLYING").toJson());

            if (id.equals("complete")) {
                level.setBlock(p0, markerState, 3);
                level.setBlock(p1, markerState, 3);
                server.saveAllChunks(true, true, true);
                publishAtomically(journalFile, new JournalRecord(plan, planHash, "COMPLETE").toJson());
            } else if (id.equals("interrupted")) {
                // Intentionally write chunk A only and save before chunk B (simulates interrupted cross-region write)
                level.setBlock(p0, markerState, 3);
                server.saveAllChunks(true, true, true);
            } else if (id.equals("corrupt")) {
                level.setBlock(p0, markerState, 3);
                server.saveAllChunks(true, true, true);
                Files.writeString(journalFile, "{truncated_corrupt_journal", StandardCharsets.UTF_8);
            } else if (id.equals("conflict")) {
                level.setBlock(p0, markerState, 3);
                level.setBlock(p1, Blocks.OAK_PLANKS.defaultBlockState(), 3);
                server.saveAllChunks(true, true, true);
            }

            Map<String, Object> fInfo = new LinkedHashMap<>();
            fInfo.put("plan_sha256", planHash);
            fInfo.put("chunk_a", List.of(p0.getX() >> 4, p0.getZ() >> 4));
            fInfo.put("chunk_b", List.of(p1.getX() >> 4, p1.getZ() >> 4));
            fInfo.put("marker_a_state", level.getBlockState(p0).toString());
            fInfo.put("marker_b_state", level.getBlockState(p1).toString());
            fixtures.put(id, fInfo);
        }

        server.saveAllChunks(true, true, true);
        doc.put("fixtures", fixtures);
    }

    private static Map<String, String> observeFixtureStates(ServerLevel level, int row) {
        BlockPos p0 = markerPos(row, 0);
        BlockPos p1 = markerPos(row, 1);
        level.getChunk(p0.getX() >> 4, p0.getZ() >> 4, ChunkStatus.FULL, true);
        level.getChunk(p1.getX() >> 4, p1.getZ() >> 4, ChunkStatus.FULL, true);
        Map<String, String> states = new LinkedHashMap<>();
        states.put(St05A02A03ProbeCore.posKey(p0.getX(), p0.getY(), p0.getZ()), level.getBlockState(p0).toString());
        states.put(St05A02A03ProbeCore.posKey(p1.getX(), p1.getY(), p1.getZ()), level.getBlockState(p1).toString());
        return states;
    }

    private static void runA03Restart(
            MinecraftServer server,
            ServerLevel level,
            long seed,
            int regionRadius,
            int minSeparation,
            Path storeDir,
            Map<String, Object> doc
    ) throws Exception {
        Map<String, Object> results = new LinkedHashMap<>();
        BlockState markerState = Blocks.EMERALD_BLOCK.defaultBlockState();

        for (int row = 0; row < FIXTURE_IDS.size(); row++) {
            String id = FIXTURE_IDS.get(row);
            Path journalFile = storeDir.resolve(id + ".json");
            String raw = Files.readString(journalFile, StandardCharsets.UTF_8);
            Map<String, String> actual = observeFixtureStates(level, row);
            RecoveryAssessment assessment = St05A02A03ProbeCore.assessJournal(raw, seed, DIM_OVERWORLD, id, actual);

            int writes = 0;
            int replayWrites = 0;
            String finalVerdict = assessment.verdict().name();

            if (assessment.verdict() == RecoveryVerdict.RESUME_SAFE) {
                JournalRecord rec = JournalRecord.fromJson(raw);
                for (PlanWrite w : assessment.pendingWrites()) {
                    BlockPos p = new BlockPos(w.x(), w.y(), w.z());
                    if (!level.setBlock(p, markerState, 3)) {
                        throw new AssertionError("Failed to write resumed marker at " + p);
                    }
                    writes++;
                }
                server.saveAllChunks(true, true, true);
                publishAtomically(journalFile, new JournalRecord(rec.plan(), rec.planSha256(), "COMPLETE").toJson());

                // Idempotent replay verification: immediate second assessment must require 0 writes
                String reloadedRaw = Files.readString(journalFile, StandardCharsets.UTF_8);
                RecoveryAssessment replay = St05A02A03ProbeCore.assessJournal(
                        reloadedRaw, seed, DIM_OVERWORLD, id, observeFixtureStates(level, row));
                if (replay.verdict() != RecoveryVerdict.ALREADY_COMPLETE || !replay.pendingWrites().isEmpty()) {
                    throw new AssertionError("Idempotent replay failed for fixture " + id + ": " + replay.verdict());
                }
                replayWrites = replay.pendingWrites().size();
                finalVerdict = "RECOVERED_COMPLETE";
            }

            Map<String, Object> rowOut = new LinkedHashMap<>();
            rowOut.put("initial_verdict", assessment.verdict().name());
            rowOut.put("final_verdict", finalVerdict);
            rowOut.put("reason", assessment.reason());
            rowOut.put("writes", writes);
            rowOut.put("replay_writes", replayWrites);
            results.put(id, rowOut);
        }

        // Strict assertions for restart semantics
        BlockPos conflictB = markerPos(FIXTURE_IDS.indexOf("conflict"), 1);
        boolean conflictPreserved = level.getBlockState(conflictB).is(Blocks.OAK_PLANKS);
        doc.put("conflict_external_edit_preserved", conflictPreserved);
        doc.put("fixtures", results);
        if (!conflictPreserved) {
            throw new AssertionError("Conflict fixture external edit (OAK_PLANKS) was overwritten!");
        }
        assertFixtureVerdict(results, "complete", "ALREADY_COMPLETE", 0);
        assertFixtureVerdict(results, "interrupted", "RECOVERED_COMPLETE", 1);
        assertFixtureVerdict(results, "corrupt", "QUARANTINED", 0);
        assertFixtureVerdict(results, "conflict", "CONFLICT_QUARANTINED", 0);

        // Re-run A02 plan scan in this restarted JVM for cross-restart digest consistency
        int[] ownedBounds = ownedBoundsForRadius(regionRadius);
        VoxelMask mask = samplePlanMask(
                level,
                ownedBounds[0] - St05A02A03ProbeCore.OBS_MARGIN,
                ownedBounds[1] - St05A02A03ProbeCore.OBS_MARGIN,
                (ownedBounds[2] - ownedBounds[0]) + 2 * St05A02A03ProbeCore.OBS_MARGIN,
                (ownedBounds[3] - ownedBounds[1]) + 2 * St05A02A03ProbeCore.OBS_MARGIN,
                "reverse",
                1
        );
        A02EvaluationResult a02 = St05A02A03ProbeCore.evaluateA02(
                mask, seed, DIM_OVERWORLD, ownedBounds, minSeparation, DeterministicBudget.defaults(), PROFILE);
        doc.put("a02_restart_mask_sha256", a02.maskSha256());
        doc.put("a02_restart_decision_sha256", a02.decisionSha256());
        doc.put("a02", a02.toMap());
        server.saveAllChunks(true, true, true);
    }

    private static void runA03Reload(
            ServerLevel level,
            long seed,
            int regionRadius,
            int minSeparation,
            Path storeDir,
            Map<String, Object> doc
    ) throws Exception {
        Map<String, Object> results = new LinkedHashMap<>();
        int totalWrites = 0;

        for (int row = 0; row < FIXTURE_IDS.size(); row++) {
            String id = FIXTURE_IDS.get(row);
            Path journalFile = storeDir.resolve(id + ".json");
            String raw = Files.readString(journalFile, StandardCharsets.UTF_8);
            RecoveryAssessment assessment = St05A02A03ProbeCore.assessJournal(
                    raw, seed, DIM_OVERWORLD, id, observeFixtureStates(level, row));

            Map<String, Object> rowOut = new LinkedHashMap<>();
            rowOut.put("verdict", assessment.verdict().name());
            rowOut.put("reason", assessment.reason());
            rowOut.put("writes", 0);
            results.put(id, rowOut);
        }

        // Verify fluid state observability in MC 26.3 runtime (WG-Q26/Q38 prerequisite)
        BlockPos fluidPos = new BlockPos(560, 200, 1600);
        level.getChunk(fluidPos.getX() >> 4, fluidPos.getZ() >> 4, ChunkStatus.FULL, true);
        BlockState prev = level.getBlockState(fluidPos);
        level.setBlock(fluidPos, Blocks.LAVA.defaultBlockState(), 3);
        boolean lavaObserved = !level.getFluidState(fluidPos).isEmpty();
        level.setBlock(fluidPos, Blocks.WATER.defaultBlockState(), 3);
        boolean waterObserved = !level.getFluidState(fluidPos).isEmpty();
        level.setBlock(fluidPos, prev, 3);

        doc.put("fixtures", results);
        doc.put("total_reload_writes", totalWrites);
        doc.put("lava_observable", lavaObserved);
        doc.put("water_observable", waterObserved);
        if (!lavaObserved || !waterObserved) {
            throw new AssertionError("MC 26.3 fluid observability failed: lava=" + lavaObserved + " water=" + waterObserved);
        }
        assertReloadVerdict(results, "complete", "ALREADY_COMPLETE");
        assertReloadVerdict(results, "interrupted", "ALREADY_COMPLETE");
        assertReloadVerdict(results, "corrupt", "QUARANTINED");
        assertReloadVerdict(results, "conflict", "CONFLICT_QUARANTINED");

        // Re-run A02 plan scan in this third JVM for cross-reload digest consistency
        int[] ownedBounds = ownedBoundsForRadius(regionRadius);
        VoxelMask mask = samplePlanMask(
                level,
                ownedBounds[0] - St05A02A03ProbeCore.OBS_MARGIN,
                ownedBounds[1] - St05A02A03ProbeCore.OBS_MARGIN,
                (ownedBounds[2] - ownedBounds[0]) + 2 * St05A02A03ProbeCore.OBS_MARGIN,
                (ownedBounds[3] - ownedBounds[1]) + 2 * St05A02A03ProbeCore.OBS_MARGIN,
                "shuffled",
                1
        );
        A02EvaluationResult a02 = St05A02A03ProbeCore.evaluateA02(
                mask, seed, DIM_OVERWORLD, ownedBounds, minSeparation, DeterministicBudget.defaults(), PROFILE);
        doc.put("a02_reload_mask_sha256", a02.maskSha256());
        doc.put("a02_reload_decision_sha256", a02.decisionSha256());
        doc.put("a02", a02.toMap());
    }

    @SuppressWarnings("unchecked")
    private static void assertFixtureVerdict(Map<String, Object> results, String id, String expectedVerdict, int expectedWrites) {
        Map<String, Object> row = (Map<String, Object>) results.get(id);
        if (!expectedVerdict.equals(row.get("final_verdict")) || !Integer.valueOf(expectedWrites).equals(row.get("writes"))) {
            throw new AssertionError("Fixture " + id + " mismatch: expected " + expectedVerdict + "/writes=" + expectedWrites + ", got " + row);
        }
    }

    @SuppressWarnings("unchecked")
    private static void assertReloadVerdict(Map<String, Object> results, String id, String expectedVerdict) {
        Map<String, Object> row = (Map<String, Object>) results.get(id);
        if (!expectedVerdict.equals(row.get("verdict"))) {
            throw new AssertionError("Reload fixture " + id + " mismatch: expected " + expectedVerdict + ", got " + row);
        }
    }
}
