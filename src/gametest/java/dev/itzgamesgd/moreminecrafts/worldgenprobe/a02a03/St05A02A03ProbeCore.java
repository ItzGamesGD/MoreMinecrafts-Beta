package dev.itzgamesgd.moreminecrafts.worldgenprobe.a02a03;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Pure-Java deterministic A02/A03 feasibility probe engine for ST-05.
 *
 * <p>ISOLATED probe logic only: never registers any worldgen feature/structure, never places arena geometry,
 * never relaxes minimum separation below {@link #MIN_SEPARATION_FLOOR}, and never uses wall-clock elapsed time
 * to abort or select geometry (WG-Q43).
 */
public final class St05A02A03ProbeCore {
    private St05A02A03ProbeCore() {
    }

    public static final int MIN_SEPARATION_FLOOR = 256;
    public static final int MAX_CANDIDATES_PER_CAVERN = 8;
    public static final int OWN_REGION_SIZE = 256;
    public static final int OBS_MARGIN = 128;
    public static final int Y_MIN = -48;
    public static final int Y_MAX = 0;
    public static final int Y_HEIGHT = Y_MAX - Y_MIN;
    public static final int REF_Y_MIN = -40;
    public static final int REF_Y_MAX = -10;
    public static final int CHAMBER_MIN_WIDTH = 32;
    public static final int CHAMBER_MIN_HEIGHT = 18;
    public static final int MIN_CONNECTED_SPAN = 64;
    public static final double ROLL_PROBABILITY = 0.75D;
    public static final int PLAN_SCHEMA_VERSION = 1;

    /** 2026-12-07: raised from 250_000. The 3-seed smoke (47763989605) had 9 of 10 eligible caverns hit the per-component cap;
     * 8M exceeds the ~4.7M open voxels of a whole 3x3-region mask, so every component can be labelled completely. */
    public static final int DEFAULT_MAX_FLOOD_VOXELS_PER_COMPONENT = 8_000_000;
    /**
     * Total deterministic flood/scan ops. 2026-12-07: raised from 2_000_000 because the 30-seed run (47748076858) measured
     * ~4.7M open voxels per 3x3-region mask, so the old cap was reached during the first components and every cavern was
     * marked BUDGET_EXHAUSTED (0 fit checks, 0 rolls, 0 placements). 40M is ~8x the observed open voxel count and stays a
     * fixed deterministic cap (no elapsed-time input).
     */
    public static final int DEFAULT_MAX_TOTAL_OPS = 40_000_000;
    public static final int DEFAULT_MAX_PROPAGATION_STEPS = 4_096;

    private static final long SALT_PRIORITY = 0x5DEECE66DL;
    private static final long SALT_ROLL = 0xB5297A4DL;
    private static final double WILSON_Z_95 = 1.959963984540054D;
    private static final Gson CANONICAL_GSON = new GsonBuilder().disableHtmlEscaping().create();

    /**
     * Q09 qualification + observed Y window profile. MEASUREMENT ONLY (2026-12-07): profile A is the current design
     * value set; B and C are relaxation candidates measured side by side. Choosing any of them as a rule is an owner decision.
     */
    public record Q09Profile(String name, int chamberMinWidth, int chamberMinHeight, int minConnectedSpan, int yMin, int yMax, int minClearanceOpenVoxels,
            boolean componentFrontierBlocks, boolean fluidBlocksFit) {
        public static final Q09Profile A = new Q09Profile("A", CHAMBER_MIN_WIDTH, CHAMBER_MIN_HEIGHT, MIN_CONNECTED_SPAN, Y_MIN, Y_MAX, 64, true, true);
        public static final Q09Profile B = new Q09Profile("B", 24, 14, 48, Y_MIN, Y_MAX, 64, true, true);
        public static final Q09Profile C = new Q09Profile("C", 24, 14, 48, -56, 16, 64, true, true);
        /** Q09 identical to A; only the candidate clearance check drops the open-air requirement (embedded-in-rock fit). Fluid check unchanged. */
        public static final Q09Profile D = new Q09Profile("D", CHAMBER_MIN_WIDTH, CHAMBER_MIN_HEIGHT, MIN_CONNECTED_SPAN, Y_MIN, Y_MAX, 0, true, true);
        /**
         * D plus the two owner decisions of 2026-12-13, as a MEASUREMENT: a candidate is unresolved only when its own
         * min-separation neighbourhood is not fully observed (not when its cavern touches the observation frontier
         * somewhere else), and water inside the 9x9x8 clearance box no longer fails the fit (water is covered, not avoided).
         */
        public static final Q09Profile E = new Q09Profile("E", CHAMBER_MIN_WIDTH, CHAMBER_MIN_HEIGHT, MIN_CONNECTED_SPAN, Y_MIN, Y_MAX, 0, false, false);

        public int yHeight() {
            return yMax - yMin;
        }

        public static Q09Profile byName(String name) {
            return switch (name == null ? "A" : name.trim().toUpperCase(java.util.Locale.ROOT)) {
                case "A" -> A;
                case "B" -> B;
                case "C" -> C;
                case "D" -> D;
                case "E" -> E;
                default -> throw new IllegalArgumentException("Unknown Q09 profile: " + name + " (expected A, B, C, D or E)");
            };
        }
    }

    public record DeterministicBudget(
            int maxFloodVoxelsPerComponent,
            int maxTotalOps,
            int maxCandidatesPerCavern,
            int maxPropagationSteps
    ) {
        public DeterministicBudget {
            if (maxFloodVoxelsPerComponent <= 0) throw new IllegalArgumentException("maxFloodVoxelsPerComponent must be > 0");
            if (maxTotalOps <= 0) throw new IllegalArgumentException("maxTotalOps must be > 0");
            if (maxCandidatesPerCavern <= 0 || maxCandidatesPerCavern > MAX_CANDIDATES_PER_CAVERN) {
                throw new IllegalArgumentException("maxCandidatesPerCavern must be in 1.." + MAX_CANDIDATES_PER_CAVERN);
            }
            if (maxPropagationSteps <= 0) throw new IllegalArgumentException("maxPropagationSteps must be > 0");
        }

        public static DeterministicBudget defaults() {
            return new DeterministicBudget(
                    DEFAULT_MAX_FLOOD_VOXELS_PER_COMPONENT,
                    DEFAULT_MAX_TOTAL_OPS,
                    MAX_CANDIDATES_PER_CAVERN,
                    DEFAULT_MAX_PROPAGATION_STEPS
            );
        }
    }

    public record VoxelMask(
            int originX,
            int originZ,
            int widthX,
            int widthZ,
            int yMin,
            int heightY,
            boolean[] open,
            boolean[] fluid
    ) {
        public int index(int x, int z, int y) {
            return (x * widthZ + z) * heightY + y;
        }

        public String sha256Hex() {
            MessageDigest digest = sha256();
            byte[] row = new byte[heightY];
            for (int x = 0; x < widthX; x++) {
                for (int z = 0; z < widthZ; z++) {
                    int base = (x * widthZ + z) * heightY;
                    for (int y = 0; y < heightY; y++) {
                        int v = (open[base + y] ? 1 : 0) | (fluid[base + y] ? 2 : 0);
                        row[y] = (byte) v;
                    }
                    digest.update(row);
                }
            }
            return HexFormat.of().formatHex(digest.digest());
        }

        public long openCount() {
            long count = 0;
            for (boolean b : open) if (b) count++;
            return count;
        }

        public long fluidCount() {
            long count = 0;
            for (boolean b : fluid) if (b) count++;
            return count;
        }
    }

    public record CavernComponent(
            long canonicalId,
            int anchorX,
            int anchorY,
            int anchorZ,
            int voxelCount,
            int minX,
            int maxX,
            int minY,
            int maxY,
            int minZ,
            int maxZ,
            boolean touchesFrontier,
            boolean budgetExhausted
    ) {
        public int spanX() {
            return maxX - minX + 1;
        }

        public int spanY() {
            return maxY - minY + 1;
        }

        public int spanZ() {
            return maxZ - minZ + 1;
        }

        public int maxHorizontalSpan() {
            return Math.max(spanX(), spanZ());
        }
    }

    public record CandidateCheck(
            int cx,
            int cy,
            int cz,
            int orientation,
            boolean passed,
            String reason
    ) {
    }

    public record CavernDecision(
            long canonicalId,
            int cx,
            int cy,
            int cz,
            String status,
            String reason,
            int candidatesEvaluated,
            boolean rollWon,
            long priority
    ) {
    }

    public record WilsonInterval(
            int successes,
            int trials,
            Double pointEstimate,
            Double standardError,
            Double wilson95Low,
            Double wilson95High,
            Double halfWidth
    ) {
        public Map<String, Object> toMap() {
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("k", successes);
            out.put("n", trials);
            out.put("point_estimate", pointEstimate);
            out.put("standard_error", standardError);
            out.put("wilson_95_low", wilson95Low);
            out.put("wilson_95_high", wilson95High);
            out.put("half_width", halfWidth);
            return out;
        }
    }

    public record A02EvaluationResult(
            long seed,
            String dimension,
            int minSeparationBlocks,
            String maskSha256,
            String decisionSha256,
            int totalComponents,
            int eligibleCaverns,
            int fitEligibleCaverns,
            int fitFailedCaverns,
            int candidatesEvaluated,
            int spacingConflictPairs,
            int spacingExcluded,
            int blockedByUnresolved,
            int budgetExhausted,
            int rollsDrawn,
            int winningRolls,
            int finalPlannedPlacements,
            int duplicateIds,
            Double minObservedSeparationXz,
            long deterministicOpCount,
            int elapsedTimeAborts,
            WilsonInterval wilsonRollRate,
            WilsonInterval wilsonFinalPlacementRate,
            WilsonInterval wilsonFitRate,
            List<CavernDecision> decisions,
            Map<String, Object> telemetry
    ) {
        public Map<String, Object> toMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("seed", seed);
            m.put("dimension", dimension);
            m.put("min_separation_blocks", minSeparationBlocks);
            m.put("mask_sha256", maskSha256);
            m.put("decision_sha256", decisionSha256);
            m.put("total_components", totalComponents);
            m.put("eligible_caverns", eligibleCaverns);
            m.put("fit_eligible_caverns", fitEligibleCaverns);
            m.put("fit_failed_caverns", fitFailedCaverns);
            m.put("candidates_evaluated", candidatesEvaluated);
            m.put("fit_pass_rate", eligibleCaverns == 0 ? null : (double) fitEligibleCaverns / eligibleCaverns);
            m.put("spacing_conflict_pairs", spacingConflictPairs);
            m.put("spacing_excluded", spacingExcluded);
            m.put("blocked_by_unresolved", blockedByUnresolved);
            m.put("budget_exhausted", budgetExhausted);
            m.put("rolls_drawn", rollsDrawn);
            m.put("winning_rolls", winningRolls);
            m.put("final_planned_placements", finalPlannedPlacements);
            m.put("duplicate_ids", duplicateIds);
            m.put("min_observed_separation_xz", minObservedSeparationXz);
            m.put("deterministic_op_count", deterministicOpCount);
            m.put("elapsed_time_aborts", elapsedTimeAborts);
            Map<String, Object> uncertainty = new LinkedHashMap<>();
            uncertainty.put("realized_roll_rate", wilsonRollRate.toMap());
            uncertainty.put("final_placement_rate_per_eligible", wilsonFinalPlacementRate.toMap());
            uncertainty.put("fit_rate", wilsonFitRate.toMap());
            m.put("sample_uncertainty", uncertainty);
            List<Map<String, Object>> decList = new ArrayList<>(decisions.size());
            for (CavernDecision d : decisions) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("canonical_id", Long.toUnsignedString(d.canonicalId(), 16));
                row.put("center", List.of(d.cx(), d.cy(), d.cz()));
                row.put("status", d.status());
                row.put("reason", d.reason());
                row.put("candidates_evaluated", d.candidatesEvaluated());
                row.put("roll_won", d.rollWon());
                row.put("priority", Long.toUnsignedString(d.priority(), 16));
                decList.add(row);
            }
            m.put("decisions", decList);
            m.put("telemetry", telemetry);
            return m;
        }
    }

    public record PlanWrite(int x, int y, int z, String beforeState, String afterState) {
    }

    public record PlacementPlan(
            int schemaVersion,
            long seed,
            String dimension,
            String fixtureId,
            List<PlanWrite> writes
    ) {
        public String canonicalJson() {
            return CANONICAL_GSON.toJson(this);
        }

        public String sha256Hex() {
            return sha256HexOf(canonicalJson());
        }
    }

    public record JournalRecord(PlacementPlan plan, String planSha256, String state) {
        public String toJson() {
            return CANONICAL_GSON.toJson(this);
        }

        public static JournalRecord fromJson(String json) {
            return CANONICAL_GSON.fromJson(json, JournalRecord.class);
        }
    }

    public enum RecoveryVerdict {
        ALREADY_COMPLETE,
        RESUME_SAFE,
        CONFLICT_QUARANTINED,
        QUARANTINED
    }

    public record RecoveryAssessment(RecoveryVerdict verdict, String reason, List<PlanWrite> pendingWrites) {
    }

    // ---------------------------------------------------------------- hashing & statistics

    public static long mix64(long z) {
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    public static long canonicalCavernId(long seed, String dimension, int anchorX, int anchorY, int anchorZ) {
        long dimHash = mix64(dimension.hashCode() * 0x9E3779B97F4A7C15L);
        return mix64(seed ^ dimHash
                ^ mix64(anchorX * 0x9E3779B97F4A7C15L
                + mix64(anchorY * 0xC2B2AE3D27D4EB4FL
                + mix64(anchorZ * 0x165667B19E3779F9L))));
    }

    public static long deterministicPriority(long seed, long canonicalId) {
        return mix64(seed ^ canonicalId ^ SALT_PRIORITY);
    }

    public static boolean roll75(long seed, long canonicalId) {
        double u = (mix64(seed ^ canonicalId ^ SALT_ROLL) >>> 11) * 0x1.0p-53;
        return u < ROLL_PROBABILITY;
    }

    public static WilsonInterval wilson95(int successes, int trials) {
        if (trials < 0 || successes < 0 || successes > trials) {
            throw new IllegalArgumentException("Invalid binomial counts: k=" + successes + ", n=" + trials);
        }
        if (trials == 0) {
            return new WilsonInterval(0, 0, null, null, null, null, null);
        }
        double p = (double) successes / trials;
        double n = trials;
        double z2 = WILSON_Z_95 * WILSON_Z_95;
        double denom = 1.0D + z2 / n;
        double center = (p + z2 / (2.0D * n)) / denom;
        double radius = (WILSON_Z_95 * Math.sqrt((p * (1.0D - p) + z2 / (4.0D * n)) / n)) / denom;
        double low = Math.max(0.0D, center - radius);
        double high = Math.min(1.0D, center + radius);
        double se = Math.sqrt(p * (1.0D - p) / n);
        return new WilsonInterval(successes, trials, p, se, low, high, (high - low) / 2.0D);
    }

    public static String sha256HexOf(String utf8) {
        MessageDigest digest = sha256();
        digest.update(utf8.getBytes(StandardCharsets.UTF_8));
        return HexFormat.of().formatHex(digest.digest());
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    // ---------------------------------------------------------------- A02 deterministic pipeline

    /**
     * Evaluates A02 (cavern segmentation, Q09 eligibility, FIX-01 A pre-roll <=8 candidate fit,
     * locked minimum separation >=256, fail-closed unresolved blocking, single 75% roll, and deduplication).
     *
     * <p>The {@code ownedBounds} array is {@code [minWorldX, minWorldZ, maxWorldXExclusive, maxWorldZExclusive]}
     * defining the owned interior region inside the larger observed {@link VoxelMask}.
     */
    public static A02EvaluationResult evaluateA02(
            VoxelMask mask,
            long seed,
            String dimension,
            int[] ownedBounds,
            int minSeparationBlocks,
            DeterministicBudget budget
    ) {
        return evaluateA02(mask, seed, dimension, ownedBounds, minSeparationBlocks, budget, Q09Profile.A);
    }

    public static A02EvaluationResult evaluateA02(
            VoxelMask mask,
            long seed,
            String dimension,
            int[] ownedBounds,
            int minSeparationBlocks,
            DeterministicBudget budget,
            Q09Profile profile
    ) {
        if (minSeparationBlocks < MIN_SEPARATION_FLOOR) {
            throw new IllegalArgumentException(
                    "Minimum separation must never be relaxed below " + MIN_SEPARATION_FLOOR
                            + " blocks (got " + minSeparationBlocks + ")");
        }
        if (ownedBounds == null || ownedBounds.length != 4) {
            throw new IllegalArgumentException("ownedBounds must have 4 elements [minX, minZ, maxX, maxZ]");
        }

        long opCount = 0L;
        int totalVoxels = mask.widthX() * mask.widthZ() * mask.heightY();
        int[] labels = new int[totalVoxels];
        Arrays.fill(labels, -1);

        List<CavernComponent> components = new ArrayList<>();
        int[] stack = new int[1 << 14];
        boolean globalBudgetHit = false;

        // 1. Canonical (x, z, y) scan -> 6-connected components under fixed deterministic op budget
        outer:
        for (int x = 0; x < mask.widthX(); x++) {
            for (int z = 0; z < mask.widthZ(); z++) {
                for (int y = 0; y < mask.heightY(); y++) {
                    int idx = mask.index(x, z, y);
                    if (!mask.open()[idx] || labels[idx] != -1) continue;
                    if (opCount >= budget.maxTotalOps()) {
                        globalBudgetHit = true;
                        break outer;
                    }

                    int label = components.size();
                    int anchorWx = mask.originX() + x;
                    int anchorWy = mask.yMin() + y;
                    int anchorWz = mask.originZ() + z;
                    int minX = anchorWx, maxX = anchorWx;
                    int minY = anchorWy, maxY = anchorWy;
                    int minZ = anchorWz, maxZ = anchorWz;
                    boolean touchesFrontier = false;
                    boolean compBudgetExhausted = false;
                    int voxelCount = 0;

                    int sp = 0;
                    stack[sp++] = idx;
                    labels[idx] = label;

                    while (sp > 0) {
                        int cur = stack[--sp];
                        int cy = cur % mask.heightY();
                        int rest = cur / mask.heightY();
                        int cz = rest % mask.widthZ();
                        int cx = rest / mask.widthZ();
                        int wx = mask.originX() + cx;
                        int wy = mask.yMin() + cy;
                        int wz = mask.originZ() + cz;

                        voxelCount++;
                        opCount++;
                        if (wx < minX) minX = wx;
                        if (wx > maxX) maxX = wx;
                        if (wy < minY) minY = wy;
                        if (wy > maxY) maxY = wy;
                        if (wz < minZ) minZ = wz;
                        if (wz > maxZ) maxZ = wz;
                        if (cx == 0 || cx == mask.widthX() - 1 || cz == 0 || cz == mask.widthZ() - 1) {
                            touchesFrontier = true;
                        }
                        if (voxelCount >= budget.maxFloodVoxelsPerComponent() || opCount >= budget.maxTotalOps()) {
                            compBudgetExhausted = true;
                            touchesFrontier = true;
                            break;
                        }

                        for (int d = 0; d < 6; d++) {
                            int nx = cx + (d == 0 ? 1 : d == 1 ? -1 : 0);
                            int nz = cz + (d == 2 ? 1 : d == 3 ? -1 : 0);
                            int ny = cy + (d == 4 ? 1 : d == 5 ? -1 : 0);
                            if (nx < 0 || nx >= mask.widthX() || nz < 0 || nz >= mask.widthZ() || ny < 0 || ny >= mask.heightY()) {
                                continue;
                            }
                            int ni = mask.index(nx, nz, ny);
                            if (!mask.open()[ni] || labels[ni] != -1) continue;
                            labels[ni] = label;
                            if (sp == stack.length) stack = Arrays.copyOf(stack, sp * 2);
                            stack[sp++] = ni;
                        }
                    }

                    long id = canonicalCavernId(seed, dimension, anchorWx, anchorWy, anchorWz);
                    components.add(new CavernComponent(
                            id, anchorWx, anchorWy, anchorWz, voxelCount,
                            minX, maxX, minY, maxY, minZ, maxZ,
                            touchesFrontier, compBudgetExhausted
                    ));
                }
            }
        }

        // Verify duplicate canonical IDs across all segmented components
        Set<Long> seenIds = new HashSet<>();
        int duplicateIds = 0;
        for (CavernComponent comp : components) {
            if (!seenIds.add(comp.canonicalId())) {
                duplicateIds++;
            }
        }

        // 2. Ownership + Q09 qualification + FIX-01 A bounded pre-roll fit (<= 8 candidates)
        List<FitCandidate> fitEligible = new ArrayList<>();
        List<CavernDecision> finalDecisions = new ArrayList<>();
        int eligibleCaverns = 0;
        int fitFailedCaverns = 0;
        int candidatesEvaluated = 0;
        int budgetExhaustedCount = 0;

        for (int label = 0; label < components.size(); label++) {
            CavernComponent comp = components.get(label);
            if (!isOwned(comp.anchorX(), comp.anchorZ(), ownedBounds)) {
                continue;
            }
            if (comp.budgetExhausted() || globalBudgetHit) {
                eligibleCaverns++;
                budgetExhaustedCount++;
                finalDecisions.add(new CavernDecision(
                        comp.canonicalId(), comp.anchorX(), comp.anchorY(), comp.anchorZ(),
                        "BUDGET_EXHAUSTED", "DETERMINISTIC_OP_BUDGET_REACHED", 0, false,
                        deterministicPriority(seed, comp.canonicalId())
                ));
                continue;
            }
            if (!qualifiesQ09(mask, labels, label, comp, profile)) {
                continue;
            }
            eligibleCaverns++;

            // FIX-01 A: deterministic bounded candidate fit check (<= 8 candidates) BEFORE any roll
            List<CandidateCheck> checks = evaluatePreRollCandidates(mask, labels, label, comp, budget.maxCandidatesPerCavern(), profile);
            candidatesEvaluated += checks.size();
            opCount += checks.size();

            CandidateCheck chosen = null;
            for (CandidateCheck ck : checks) {
                if (ck.passed()) {
                    chosen = ck;
                    break;
                }
            }
            if (chosen == null) {
                fitFailedCaverns++;
                finalDecisions.add(new CavernDecision(
                        comp.canonicalId(), comp.anchorX(), comp.anchorY(), comp.anchorZ(),
                        "FIT_FAILED", checks.isEmpty() ? "NO_CANDIDATES" : checks.getFirst().reason(),
                        checks.size(), false, deterministicPriority(seed, comp.canonicalId())
                ));
            } else {
                boolean unobservedBorder = touchesUnobservedSpacingBorder(chosen.cx(), chosen.cz(), ownedBounds, minSeparationBlocks);
                boolean componentFrontier = profile.componentFrontierBlocks() && comp.touchesFrontier();
                boolean unresolved = componentFrontier || unobservedBorder;
                String unresolvedReason = componentFrontier ? "OPEN_FRONTIER_COMPONENT" : "UNOBSERVED_SPACING_NEIGHBORHOOD";
                fitEligible.add(new FitCandidate(
                        comp, chosen.cx(), chosen.cy(), chosen.cz(),
                        checks.size(), deterministicPriority(seed, comp.canonicalId()),
                        unresolved, unresolvedReason
                ));
            }
        }

        // Count spacing conflict pairs among all fit-eligible candidates
        int spacingConflictPairs = 0;
        for (int i = 0; i < fitEligible.size(); i++) {
            for (int j = i + 1; j < fitEligible.size(); j++) {
                if (withinSeparation(fitEligible.get(i), fitEligible.get(j), minSeparationBlocks)) {
                    spacingConflictPairs++;
                }
            }
        }

        // 3. Order-independent deterministic greedy spacing resolution + unresolved dependency propagation
        fitEligible.sort((a, b) -> {
            int p = Long.compareUnsigned(b.priority, a.priority);
            return p != 0 ? p : Long.compareUnsigned(a.comp.canonicalId(), b.comp.canonicalId());
        });

        int spacingExcluded = 0;
        int blockedByUnresolved = 0;
        int rollsDrawn = 0;
        int winningRolls = 0;
        int finalPlannedPlacements = 0;

        List<FitCandidate> acceptedForRoll = new ArrayList<>();
        List<FitCandidate> unresolvedResolved = new ArrayList<>();
        List<FitCandidate> plannedCenters = new ArrayList<>();
        int propSteps = 0;

        for (FitCandidate cand : fitEligible) {
            propSteps++;
            opCount++;
            if (propSteps > budget.maxPropagationSteps()) {
                budgetExhaustedCount++;
                finalDecisions.add(new CavernDecision(
                        cand.comp.canonicalId(), cand.cx, cand.cy, cand.cz,
                        "BUDGET_EXHAUSTED", "PROPAGATION_STEP_BUDGET_REACHED",
                        cand.candidatesEvaluated, false, cand.priority
                ));
                continue;
            }

            boolean excludedByAccepted = false;
            for (FitCandidate acc : acceptedForRoll) {
                if (withinSeparation(cand, acc, minSeparationBlocks)) {
                    excludedByAccepted = true;
                    break;
                }
            }
            if (excludedByAccepted) {
                spacingExcluded++;
                finalDecisions.add(new CavernDecision(
                        cand.comp.canonicalId(), cand.cx, cand.cy, cand.cz,
                        "SPACING_EXCLUDED", "WITHIN_MIN_SEPARATION_OF_HIGHER_PRIORITY",
                        cand.candidatesEvaluated, false, cand.priority
                ));
                continue;
            }

            boolean blockedByHigherUnresolved = cand.initiallyUnresolved;
            String blockReason = cand.unresolvedReason;
            if (!blockedByHigherUnresolved) {
                for (FitCandidate unres : unresolvedResolved) {
                    if (withinSeparation(cand, unres, minSeparationBlocks)) {
                        blockedByHigherUnresolved = true;
                        blockReason = "HIGHER_PRIORITY_NEIGHBOR_UNRESOLVED";
                        break;
                    }
                }
            }
            if (blockedByHigherUnresolved) {
                blockedByUnresolved++;
                unresolvedResolved.add(cand);
                finalDecisions.add(new CavernDecision(
                        cand.comp.canonicalId(), cand.cx, cand.cy, cand.cz,
                        "BLOCKED_BY_UNRESOLVED", blockReason,
                        cand.candidatesEvaluated, false, cand.priority
                ));
                continue;
            }

            // Accepted survivor -> single deterministic 75% roll (FIX-01 A)
            acceptedForRoll.add(cand);
            rollsDrawn++;
            boolean won = roll75(seed, cand.comp.canonicalId());
            if (won) {
                winningRolls++;
                finalPlannedPlacements++;
                plannedCenters.add(cand);
                finalDecisions.add(new CavernDecision(
                        cand.comp.canonicalId(), cand.cx, cand.cy, cand.cz,
                        "PLANNED_PLACEMENT", "ROLL_75_WON",
                        cand.candidatesEvaluated, true, cand.priority
                ));
            } else {
                finalDecisions.add(new CavernDecision(
                        cand.comp.canonicalId(), cand.cx, cand.cy, cand.cz,
                        "ROLL_FAILED", "ROLL_75_LOST",
                        cand.candidatesEvaluated, false, cand.priority
                ));
            }
        }

        // Canonical sort of decisions by unsigned canonical ID for bit-identical hashing
        finalDecisions.sort(Comparator.comparingLong(CavernDecision::canonicalId));
        Double minObservedSep = computeMinObservedSeparation(plannedCenters);
        if (minObservedSep != null && minObservedSep < minSeparationBlocks) {
            throw new IllegalStateException("Minimum separation invariant violated: " + minObservedSep);
        }

        int fitEligibleCaverns = fitEligible.size();
        int segBudget = countReason(finalDecisions, "DETERMINISTIC_OP_BUDGET_REACHED");
        int propBudget = countReason(finalDecisions, "PROPAGATION_STEP_BUDGET_REACHED");
        if (eligibleCaverns != fitEligibleCaverns + fitFailedCaverns + segBudget) {
            throw new IllegalStateException("Eligible cavern conservation invariant failed");
        }
        if (fitEligibleCaverns != rollsDrawn + spacingExcluded + blockedByUnresolved + propBudget) {
            throw new IllegalStateException("Fit-eligible conservation invariant failed");
        }

        String maskHash = mask.sha256Hex();
        String decisionHash = sha256HexOf(canonicalDecisionString(seed, dimension, minSeparationBlocks, finalDecisions));

        return new A02EvaluationResult(
                seed,
                dimension,
                minSeparationBlocks,
                maskHash,
                decisionHash,
                components.size(),
                eligibleCaverns,
                fitEligibleCaverns,
                fitFailedCaverns,
                candidatesEvaluated,
                spacingConflictPairs,
                spacingExcluded,
                blockedByUnresolved,
                budgetExhaustedCount,
                rollsDrawn,
                winningRolls,
                finalPlannedPlacements,
                duplicateIds,
                minObservedSep,
                opCount,
                0, // elapsed_time_aborts: strictly 0 by design (WG-Q43)
                wilson95(winningRolls, rollsDrawn),
                wilson95(finalPlannedPlacements, eligibleCaverns),
                wilson95(fitEligibleCaverns, eligibleCaverns),
                List.copyOf(finalDecisions),
                componentTelemetry(components, mask, labels, ownedBounds, budget, finalDecisions, profile)
        );
    }

    private record FitCandidate(
            CavernComponent comp,
            int cx,
            int cy,
            int cz,
            int candidatesEvaluated,
            long priority,
            boolean initiallyUnresolved,
            String unresolvedReason
    ) {
    }

    /**
     * Measurement-only telemetry (2026-12-07). Not part of any decision or hash: size distribution of owned components,
     * how many touch the XZ observation frontier, how many are clipped by the fixed Y window, and decision reason counts.
     */
    private static Map<String, Object> componentTelemetry(
            List<CavernComponent> components, VoxelMask mask, int[] labels, int[] ownedBounds, DeterministicBudget budget,
            List<CavernDecision> decisions, Q09Profile profile) {
        long[] edges = {1_000L, 10_000L, 100_000L, 250_000L, 1_000_000L, Long.MAX_VALUE};
        String[] names = {"lt_1k", "1k_10k", "10k_100k", "100k_250k", "250k_1m", "ge_1m"};
        Map<String, Object> hist = new LinkedHashMap<>();
        for (String n : names) hist.put(n, 0);
        int owned = 0, frontier = 0, yClipped = 0, exhausted = 0, largeFrontier = 0;
        long maxVoxels = 0, ownedVoxels = 0;
        int yTop = mask.yMin() + mask.heightY() - 1;
        for (CavernComponent c : components) {
            if (!isOwned(c.anchorX(), c.anchorZ(), ownedBounds)) continue;
            owned++;
            ownedVoxels += c.voxelCount();
            maxVoxels = Math.max(maxVoxels, c.voxelCount());
            for (int i = 0; i < edges.length; i++) {
                if (c.voxelCount() < edges[i]) { hist.put(names[i], (Integer) hist.get(names[i]) + 1); break; }
            }
            if (c.touchesFrontier()) frontier++;
            if (c.minY() <= mask.yMin() || c.maxY() >= yTop) yClipped++;
            if (c.budgetExhausted()) exhausted++;
            if (c.touchesFrontier() && c.voxelCount() >= 250_000) largeFrontier++;
        }
        Map<String, Object> reasons = new java.util.TreeMap<>();
        for (CavernDecision d : decisions) reasons.merge(d.status() + "/" + d.reason(), 1, (a, b) -> (Integer) a + (Integer) b);
        Map<String, Object> t = new LinkedHashMap<>();
        t.put("q09_profile", profile.name());
        t.put("q09_chamber_min_width", profile.chamberMinWidth());
        t.put("q09_chamber_min_height", profile.chamberMinHeight());
        t.put("q09_min_connected_span", profile.minConnectedSpan());
        t.put("clearance_min_open_voxels", profile.minClearanceOpenVoxels());
        t.put("component_frontier_blocks", profile.componentFrontierBlocks());
        t.put("fluid_blocks_fit", profile.fluidBlocksFit());
        t.put("y_window", List.of(profile.yMin(), profile.yMax()));
        t.put("owned_components", owned);
        t.put("owned_component_voxels", ownedVoxels);
        t.put("max_component_voxels", maxVoxels);
        t.put("component_size_histogram", hist);
        t.put("frontier_touching_components", frontier);
        t.put("large_frontier_components_ge_250k", largeFrontier);
        t.put("y_window_clipped_components", yClipped);
        t.put("component_budget_exhausted", exhausted);
        t.put("max_flood_voxels_per_component", budget.maxFloodVoxelsPerComponent());
        t.put("max_total_ops", budget.maxTotalOps());
        t.put("decision_reason_counts", reasons);
        // Measurement-only (2026-12-11): arena footprint metrics for every candidate that passed the fit check.
        Map<Long, Integer> labelById = new java.util.HashMap<>();
        for (int i = 0; i < components.size(); i++) labelById.put(components.get(i).canonicalId(), i);
        List<Map<String, Object>> footprints = new ArrayList<>();
        for (CavernDecision d : decisions) {
            String st = d.status();
            if (!(st.equals("PLANNED_PLACEMENT") || st.equals("ROLL_FAILED")
                    || st.equals("BLOCKED_BY_UNRESOLVED") || st.equals("SPACING_EXCLUDED"))) continue;
            Integer lbl = labelById.get(d.canonicalId());
            if (lbl == null) continue;
            footprints.add(footprintMetrics(mask, labels, lbl, d));
        }
        t.put("footprints", footprints);
        return t;
    }

    /** WG-Q02 exterior diameter 68 (radius 34), total height 23; WG-Q08 cave connection cap 32 (straight-line proxy only). */
    private static final int ARENA_RADIUS = 34;
    private static final int ARENA_HEIGHT = 23;
    private static final int ARENA_REACH = 32;

    /**
     * Measurement-only. Cylinder footprint of the arena at the chosen candidate center (center Y = middle of the 23-block height,
     * an assumption recorded in the output). Counts what the footprint would replace and how exposed the outer wall would be.
     * Fluid inside the footprint is reported separately (WG-Q44 blocker); nothing here changes any decision.
     */
    private static Map<String, Object> footprintMetrics(VoxelMask mask, int[] labels, int label, CavernDecision d) {
        final int cx = d.cx();
        final int cz = d.cz();
        final int y0 = d.cy() - ARENA_HEIGHT / 2;
        final int y1 = y0 + ARENA_HEIGHT - 1;
        final int reach = ARENA_RADIUS + ARENA_REACH;
        final int winY0 = mask.yMin();
        final int winY1 = mask.yMin() + mask.heightY() - 1;
        boolean yInside = y0 >= winY0 && y1 <= winY1;
        boolean xzInside = cx - reach >= mask.originX() && cx + reach < mask.originX() + mask.widthX()
                && cz - reach >= mask.originZ() && cz + reach < mask.originZ() + mask.widthZ();
        int total = 0, fluid = 0, caveSame = 0, caveOther = 0, solid = 0;
        int shell = 0, shellOpenAny = 0, shellOpenSame = 0;
        int gap = -1;
        final int rr = ARENA_RADIUS * ARENA_RADIUS;
        final int shellR = (ARENA_RADIUS + 1) * (ARENA_RADIUS + 1);
        final int ya = Math.max(y0, winY0);
        final int yb = Math.min(y1, winY1);
        for (int x = cx - reach; x <= cx + reach; x++) {
            int lx = x - mask.originX();
            if (lx < 0 || lx >= mask.widthX()) continue;
            for (int z = cz - reach; z <= cz + reach; z++) {
                int lz = z - mask.originZ();
                if (lz < 0 || lz >= mask.widthZ()) continue;
                int dx = x - cx;
                int dz = z - cz;
                int r2 = dx * dx + dz * dz;
                if (r2 > reach * reach) continue;
                for (int y = ya; y <= yb; y++) {
                    int idx = mask.index(lx, lz, y - winY0);
                    boolean open = mask.open()[idx];
                    boolean fl = mask.fluid()[idx];
                    boolean same = open && labels[idx] == label;
                    if (r2 <= rr) {
                        total++;
                        if (fl) fluid++;
                        else if (open) { if (same) caveSame++; else caveOther++; }
                        else solid++;
                    } else {
                        if (r2 <= shellR) {
                            shell++;
                            if (open) { shellOpenAny++; if (same) shellOpenSame++; }
                        }
                        if (same) {
                            int dist = (int) Math.ceil(Math.sqrt(r2)) - ARENA_RADIUS;
                            if (gap < 0 || dist < gap) gap = dist;
                        }
                    }
                }
            }
        }
        if (caveSame > 0) gap = 0;
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("status", d.status());
        m.put("canonical_id", d.canonicalId());
        m.put("center", List.of(cx, d.cy(), cz));
        m.put("center_y_is_arena_middle_assumption", true);
        m.put("y_inside_window", yInside);
        m.put("xz_inside_window_with_reach", xzInside);
        m.put("footprint_voxels_in_window", total);
        m.put("fluid_voxels", fluid);
        m.put("solid_voxels_replaced", solid);
        m.put("same_cave_voxels_consumed", caveSame);
        m.put("other_cave_voxels_consumed", caveOther);
        m.put("shell_voxels", shell);
        m.put("shell_open_voxels", shellOpenAny);
        m.put("shell_open_same_cave_voxels", shellOpenSame);
        m.put("nearest_same_cave_gap_blocks", gap);
        m.put("cave_within_reach_32", gap >= 0 && gap <= ARENA_REACH);
        return m;
    }

    private static boolean isOwned(int wx, int wz, int[] ownedBounds) {
        return wx >= ownedBounds[0] && wx < ownedBounds[2] && wz >= ownedBounds[1] && wz < ownedBounds[3];
    }

    private static boolean touchesUnobservedSpacingBorder(int cx, int cz, int[] ownedBounds, int minSep) {
        return cx - minSep < ownedBounds[0] - OBS_MARGIN
                || cz - minSep < ownedBounds[1] - OBS_MARGIN
                || cx + minSep >= ownedBounds[2] + OBS_MARGIN
                || cz + minSep >= ownedBounds[3] + OBS_MARGIN;
    }

    private static boolean withinSeparation(FitCandidate a, FitCandidate b, int minSep) {
        long dx = (long) a.cx - b.cx;
        long dz = (long) a.cz - b.cz;
        return dx * dx + dz * dz < (long) minSep * minSep;
    }

    private static Double computeMinObservedSeparation(List<FitCandidate> planned) {
        if (planned.size() < 2) return null;
        double min = Double.POSITIVE_INFINITY;
        for (int i = 0; i < planned.size(); i++) {
            for (int j = i + 1; j < planned.size(); j++) {
                double dx = planned.get(i).cx - planned.get(j).cx;
                double dz = planned.get(i).cz - planned.get(j).cz;
                double d = Math.hypot(dx, dz);
                if (d < min) min = d;
            }
        }
        return min;
    }

    /**
     * Q09 qualification proxy: representative open chamber width >= 32, height >= 18,
     * and connected horizontal span >= 64. Pure function of the deterministic mask.
     */
    private static boolean qualifiesQ09(VoxelMask mask, int[] labels, int label, CavernComponent comp, Q09Profile profile) {
        final int minW = profile.chamberMinWidth();
        final int minH = profile.chamberMinHeight();
        if (comp.spanX() < minW || comp.spanZ() < minW) return false;
        if (comp.spanY() < minH) return false;
        if (comp.maxHorizontalSpan() < profile.minConnectedSpan()) return false;
        // Verify at least one 32x32 XZ footprint of columns with vertical run >= 18 open voxels in this component
        int lx0 = comp.minX() - mask.originX();
        int lx1 = comp.maxX() - mask.originX() + 1;
        int lz0 = comp.minZ() - mask.originZ();
        int lz1 = comp.maxZ() - mask.originZ() + 1;
        int wx = lx1 - lx0;
        int wz = lz1 - lz0;
        int[] sat = new int[(wx + 1) * (wz + 1)];
        for (int x = 0; x < wx; x++) {
            for (int z = 0; z < wz; z++) {
                int run = 0;
                boolean tallEnough = false;
                for (int y = 0; y < mask.heightY(); y++) {
                    if (labels[mask.index(lx0 + x, lz0 + z, y)] == label) {
                        if (++run >= minH) {
                            tallEnough = true;
                            break;
                        }
                    } else {
                        run = 0;
                    }
                }
                sat[(x + 1) * (wz + 1) + (z + 1)] = (tallEnough ? 1 : 0)
                        + sat[x * (wz + 1) + (z + 1)]
                        + sat[(x + 1) * (wz + 1) + z]
                        - sat[x * (wz + 1) + z];
            }
        }
        for (int x = 0; x + minW <= wx; x++) {
            for (int z = 0; z + minW <= wz; z++) {
                int sum = sat[(x + minW) * (wz + 1) + (z + minW)]
                        - sat[x * (wz + 1) + (z + minW)]
                        - sat[(x + minW) * (wz + 1) + z]
                        + sat[x * (wz + 1) + z];
                if (sum == minW * minW) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * FIX-01 A / WG-Q31 / WG-Q32: deterministically evaluates up to {@code maxCandidates} (<=8)
     * candidate centers/orientations inside the cavern BEFORE any 75% roll.
     */
    private static List<CandidateCheck> evaluatePreRollCandidates(
            VoxelMask mask,
            int[] labels,
            int label,
            CavernComponent comp,
            int maxCandidates,
            Q09Profile profile
    ) {
        int midX = (comp.minX() + comp.maxX()) / 2;
        int midZ = (comp.minZ() + comp.maxZ()) / 2;
        int midY = Math.max(REF_Y_MIN, Math.min(REF_Y_MAX, (comp.minY() + comp.maxY()) / 2));
        int[][] offsets = {
                {0, 0, 0}, {8, 0, 0}, {-8, 0, 0}, {0, 0, 8},
                {0, 0, -8}, {8, 0, 8}, {-8, 0, -8}, {0, -4, 0}
        };
        List<CandidateCheck> results = new ArrayList<>(maxCandidates);
        int limit = Math.min(maxCandidates, offsets.length);
        for (int i = 0; i < limit; i++) {
            int cx = midX + offsets[i][0];
            int cy = midY + offsets[i][1];
            int cz = midZ + offsets[i][2];
            int orientation = i % 4;
            if (cy < REF_Y_MIN || cy > REF_Y_MAX) {
                results.add(new CandidateCheck(cx, cy, cz, orientation, false, "REF_Y_OUT_OF_BAND"));
                continue;
            }
            int lx = cx - mask.originX();
            int lz = cz - mask.originZ();
            int ly = cy - mask.yMin();
            if (lx < 4 || lx >= mask.widthX() - 4 || lz < 4 || lz >= mask.widthZ() - 4 || ly < 0 || ly >= mask.heightY() - 8) {
                results.add(new CandidateCheck(cx, cy, cz, orientation, false, "CANDIDATE_OUT_OF_OBSERVED_WINDOW"));
                continue;
            }
            // Check conservative fluid-free & connected-cavern clearance around candidate center
            boolean fluidHit = false;
            int openVoxels = 0;
            for (int dx = -4; dx <= 4 && !fluidHit; dx++) {
                for (int dz = -4; dz <= 4 && !fluidHit; dz++) {
                    for (int dy = 0; dy < 8; dy++) {
                        int idx = mask.index(lx + dx, lz + dz, ly + dy);
                        if (mask.fluid()[idx] && profile.fluidBlocksFit()) {
                            fluidHit = true;
                            break;
                        }
                        if (labels[idx] == label) {
                            openVoxels++;
                        }
                    }
                }
            }
            if (fluidHit) {
                results.add(new CandidateCheck(cx, cy, cz, orientation, false, "FLUID_HAZARD_IN_CLEARANCE"));
            } else if (openVoxels < profile.minClearanceOpenVoxels()) {
                results.add(new CandidateCheck(cx, cy, cz, orientation, false, "INSUFFICIENT_CAVERN_CLEARANCE"));
            } else {
                results.add(new CandidateCheck(cx, cy, cz, orientation, true, "OK"));
            }
        }
        return results;
    }

    private static int countStatus(List<CavernDecision> list, String status) {
        int c = 0;
        for (CavernDecision d : list) if (d.status().equals(status)) c++;
        return c;
    }

    private static int countReason(List<CavernDecision> list, String reason) {
        int c = 0;
        for (CavernDecision d : list) if (d.reason().equals(reason)) c++;
        return c;
    }

    private static String canonicalDecisionString(long seed, String dimension, int minSep, List<CavernDecision> decisions) {
        StringBuilder sb = new StringBuilder();
        sb.append(seed).append('|').append(dimension).append('|').append(minSep).append('\n');
        for (CavernDecision d : decisions) {
            sb.append(Long.toUnsignedString(d.canonicalId(), 16)).append(',')
                    .append(d.cx()).append(',').append(d.cy()).append(',').append(d.cz()).append(',')
                    .append(d.status()).append(',').append(d.reason()).append(',')
                    .append(d.candidatesEvaluated()).append(',').append(d.rollWon()).append('\n');
        }
        return sb.toString();
    }

    // ---------------------------------------------------------------- A03 journal & recovery validator

    /**
     * Validates a persisted A03 journal against expected seed/dimension/fixtureId/plan SHA-256
     * and actual block states read from the world.
     *
     * <p>Note: Per PR #218 lessons, state-only reconciliation detects external conflicts (blocks matching neither
     * {@code beforeState} nor {@code afterState}) and corrupt/tampered journals fail-closed as QUARANTINED.
     */
    public static RecoveryAssessment assessJournal(
            String rawJournalJson,
            long expectedSeed,
            String expectedDimension,
            String expectedFixtureId,
            Map<String, String> actualStatesByKey
    ) {
        JournalRecord rec;
        try {
            rec = JournalRecord.fromJson(rawJournalJson);
        } catch (RuntimeException e) {
            return new RecoveryAssessment(RecoveryVerdict.QUARANTINED, "MALFORMED_JSON:" + e.getClass().getSimpleName(), List.of());
        }
        if (rec == null || rec.plan() == null || rec.planSha256() == null || rec.state() == null) {
            return new RecoveryAssessment(RecoveryVerdict.QUARANTINED, "MISSING_REQUIRED_FIELDS", List.of());
        }
        PlacementPlan p = rec.plan();
        if (p.schemaVersion() != PLAN_SCHEMA_VERSION) {
            return new RecoveryAssessment(RecoveryVerdict.QUARANTINED, "SCHEMA_VERSION_MISMATCH", List.of());
        }
        if (p.seed() != expectedSeed) {
            return new RecoveryAssessment(RecoveryVerdict.QUARANTINED, "SEED_MISMATCH", List.of());
        }
        if (!expectedDimension.equals(p.dimension()) || !expectedFixtureId.equals(p.fixtureId())) {
            return new RecoveryAssessment(RecoveryVerdict.QUARANTINED, "IDENTITY_MISMATCH", List.of());
        }
        if (p.writes() == null || p.writes().isEmpty()) {
            return new RecoveryAssessment(RecoveryVerdict.QUARANTINED, "EMPTY_WRITES", List.of());
        }
        String computedHash = p.sha256Hex();
        if (!computedHash.equals(rec.planSha256())) {
            return new RecoveryAssessment(RecoveryVerdict.QUARANTINED, "PLAN_HASH_MISMATCH", List.of());
        }

        List<PlanWrite> pending = new ArrayList<>();
        for (PlanWrite w : p.writes()) {
            String key = posKey(w.x(), w.y(), w.z());
            String actual = actualStatesByKey.get(key);
            if (actual == null) {
                return new RecoveryAssessment(RecoveryVerdict.QUARANTINED, "UNOBSERVED_POSITION:" + key, List.of());
            }
            if (actual.equals(w.afterState())) {
                continue;
            }
            if (actual.equals(w.beforeState())) {
                pending.add(w);
                continue;
            }
            return new RecoveryAssessment(
                    RecoveryVerdict.CONFLICT_QUARANTINED,
                    "EXTERNAL_MODIFICATION_AT_" + key + "_ACTUAL_" + actual,
                    List.of()
            );
        }

        if (pending.isEmpty()) {
            return new RecoveryAssessment(RecoveryVerdict.ALREADY_COMPLETE, "ALL_WRITES_VERIFIED", List.of());
        }
        return new RecoveryAssessment(RecoveryVerdict.RESUME_SAFE, "PENDING_WRITES_" + pending.size(), List.copyOf(pending));
    }

    public static String posKey(int x, int y, int z) {
        return x + "," + y + "," + z;
    }

    /** Convenience helper for building a canonical ordered map of fixture results. */
    public static Map<String, Object> sortedMap(Map<String, Object> source) {
        return new TreeMap<>(source);
    }
}
