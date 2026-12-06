package dev.itzgamesgd.moreminecrafts.worldgenprobe.a02a03;

import dev.itzgamesgd.moreminecrafts.worldgenprobe.a02a03.St05A02A03ProbeCore.A02EvaluationResult;
import dev.itzgamesgd.moreminecrafts.worldgenprobe.a02a03.St05A02A03ProbeCore.DeterministicBudget;
import dev.itzgamesgd.moreminecrafts.worldgenprobe.a02a03.St05A02A03ProbeCore.JournalRecord;
import dev.itzgamesgd.moreminecrafts.worldgenprobe.a02a03.St05A02A03ProbeCore.PlanWrite;
import dev.itzgamesgd.moreminecrafts.worldgenprobe.a02a03.St05A02A03ProbeCore.PlacementPlan;
import dev.itzgamesgd.moreminecrafts.worldgenprobe.a02a03.St05A02A03ProbeCore.RecoveryAssessment;
import dev.itzgamesgd.moreminecrafts.worldgenprobe.a02a03.St05A02A03ProbeCore.RecoveryVerdict;
import dev.itzgamesgd.moreminecrafts.worldgenprobe.a02a03.St05A02A03ProbeCore.VoxelMask;
import dev.itzgamesgd.moreminecrafts.worldgenprobe.a02a03.St05A02A03ProbeCore.WilsonInterval;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

/**
 * Fast, pure-memory GameTests verifying the isolated ST-05 A02/A03 probe invariants on MC 26.3 / JDK 25
 * without mutating any worldgen registry or placing any arena blocks.
 */
public final class St05A02A03ProbeIsolationGameTests {
    private static VoxelMask twoConflictingSyntheticChambers() {
        int originX = -128;
        int originZ = -128;
        int widthX = 768;
        int widthZ = 768;
        int yMin = -36;
        int heightY = 24;
        boolean[] open = new boolean[widthX * widthZ * heightY];
        boolean[] fluid = new boolean[widthX * widthZ * heightY];
        VoxelMask mask = new VoxelMask(originX, originZ, widthX, widthZ, yMin, heightY, open, fluid);

        // Chamber 1: x=140..203 (span 64), z=236..275 (span 40), y=-34..-15 (height 20) -> center (171, -25, 255)
        carveBox(mask, 140, 203, 236, 275, -34, -15);
        // Chamber 2: x=240..303 (span 64), z=236..275 (span 40), y=-34..-15 (height 20) -> center (271, -25, 255)
        // Euclidean XZ separation = 100 < 256 (locked minimum separation) -> guaranteed 1 spacing conflict pair.
        carveBox(mask, 240, 303, 236, 275, -34, -15);
        return mask;
    }

    private static void carveBox(VoxelMask mask, int x0, int x1, int z0, int z1, int y0, int y1) {
        for (int wx = x0; wx <= x1; wx++) {
            for (int wz = z0; wz <= z1; wz++) {
                for (int wy = y0; wy <= y1; wy++) {
                    mask.open()[mask.index(wx - mask.originX(), wz - mask.originZ(), wy - mask.yMin())] = true;
                }
            }
        }
    }

    @GameTest
    public void a02ProbeEnforcesLockedMinimumSeparationAndDeterministicAccounting(GameTestHelper ctx) {
        VoxelMask mask = twoConflictingSyntheticChambers();
        int[] ownedBounds = {0, 0, 512, 512};

        boolean rejectedRelaxation = false;
        try {
            St05A02A03ProbeCore.evaluateA02(mask, 7001L, "minecraft:overworld", ownedBounds, 255, DeterministicBudget.defaults());
        } catch (IllegalArgumentException expected) {
            rejectedRelaxation = true;
        }
        ctx.assertTrue(rejectedRelaxation, "Minimum separation < 256 must always be rejected");

        A02EvaluationResult r1 = St05A02A03ProbeCore.evaluateA02(
                mask, 7001L, "minecraft:overworld", ownedBounds, St05A02A03ProbeCore.MIN_SEPARATION_FLOOR, DeterministicBudget.defaults());
        A02EvaluationResult r2 = St05A02A03ProbeCore.evaluateA02(
                mask, 7001L, "minecraft:overworld", ownedBounds, St05A02A03ProbeCore.MIN_SEPARATION_FLOOR, DeterministicBudget.defaults());

        ctx.assertTrue(r1.maskSha256().equals(r2.maskSha256()), "Mask SHA-256 must be deterministic");
        ctx.assertTrue(r1.decisionSha256().equals(r2.decisionSha256()), "Decision SHA-256 must be deterministic");
        ctx.assertTrue(r1.eligibleCaverns() == 2, "Expected 2 eligible synthetic caverns, got " + r1.eligibleCaverns());
        ctx.assertTrue(r1.fitEligibleCaverns() == 2, "Expected 2 fit-eligible caverns, got " + r1.fitEligibleCaverns());
        ctx.assertTrue(r1.spacingConflictPairs() == 1, "Expected 1 spacing conflict pair, got " + r1.spacingConflictPairs());
        ctx.assertTrue(r1.spacingExcluded() == 1, "Expected 1 spacing exclusion, got " + r1.spacingExcluded());
        ctx.assertTrue(r1.rollsDrawn() == 1, "Expected exactly 1 roll drawn, got " + r1.rollsDrawn());
        ctx.assertTrue(r1.duplicateIds() == 0, "Expected 0 duplicate canonical IDs");
        ctx.assertTrue(r1.elapsedTimeAborts() == 0, "Elapsed-time aborts must always be 0");
        ctx.succeed();
    }

    @GameTest
    public void a02ProbeBudgetExhaustionIsDeterministicWithoutElapsedTimeAbort(GameTestHelper ctx) {
        VoxelMask mask = twoConflictingSyntheticChambers();
        int[] ownedBounds = {0, 0, 512, 512};
        DeterministicBudget tight = new DeterministicBudget(100, 10_000, 8, 64);

        A02EvaluationResult r1 = St05A02A03ProbeCore.evaluateA02(mask, 7002L, "minecraft:overworld", ownedBounds, 256, tight);
        A02EvaluationResult r2 = St05A02A03ProbeCore.evaluateA02(mask, 7002L, "minecraft:overworld", ownedBounds, 256, tight);

        ctx.assertTrue(r1.budgetExhausted() >= 1, "Expected deterministic BUDGET_EXHAUSTED under tight op cap");
        ctx.assertTrue(r1.rollsDrawn() == 0 && r1.finalPlannedPlacements() == 0, "Budget-exhausted caverns must never roll or place");
        ctx.assertTrue(r1.elapsedTimeAborts() == 0, "Budget exhaustion must never be an elapsed-time abort");
        ctx.assertTrue(r1.decisionSha256().equals(r2.decisionSha256()), "Budget exhaustion must be bit-identical across runs");
        ctx.succeed();
    }

    @GameTest
    public void a03JournalValidatorAndWilsonUncertaintyContract(GameTestHelper ctx) {
        PlacementPlan plan = new PlacementPlan(
                St05A02A03ProbeCore.PLAN_SCHEMA_VERSION,
                7001L,
                "minecraft:overworld",
                "interrupted",
                List.of(
                        new PlanWrite(496, 200, 1600, "Block{minecraft:air}", "Block{minecraft:emerald_block}"),
                        new PlanWrite(528, 200, 1600, "Block{minecraft:air}", "Block{minecraft:emerald_block}")
                )
        );
        String validJson = new JournalRecord(plan, plan.sha256Hex(), "APPLYING").toJson();
        String keyA = St05A02A03ProbeCore.posKey(496, 200, 1600);
        String keyB = St05A02A03ProbeCore.posKey(528, 200, 1600);

        RecoveryAssessment resume = St05A02A03ProbeCore.assessJournal(
                validJson, 7001L, "minecraft:overworld", "interrupted",
                Map.of(keyA, "Block{minecraft:emerald_block}", keyB, "Block{minecraft:air}")
        );
        ctx.assertTrue(resume.verdict() == RecoveryVerdict.RESUME_SAFE && resume.pendingWrites().size() == 1,
                "Interrupted plan must identify exactly 1 pending write");

        RecoveryAssessment complete = St05A02A03ProbeCore.assessJournal(
                validJson, 7001L, "minecraft:overworld", "interrupted",
                Map.of(keyA, "Block{minecraft:emerald_block}", keyB, "Block{minecraft:emerald_block}")
        );
        ctx.assertTrue(complete.verdict() == RecoveryVerdict.ALREADY_COMPLETE && complete.pendingWrites().isEmpty(),
                "Fully written plan must report ALREADY_COMPLETE with 0 pending writes");

        RecoveryAssessment conflict = St05A02A03ProbeCore.assessJournal(
                validJson, 7001L, "minecraft:overworld", "interrupted",
                Map.of(keyA, "Block{minecraft:emerald_block}", keyB, "Block{minecraft:oak_planks}")
        );
        ctx.assertTrue(conflict.verdict() == RecoveryVerdict.CONFLICT_QUARANTINED && conflict.pendingWrites().isEmpty(),
                "External block edit must quarantine with 0 writes");

        RecoveryAssessment corrupt = St05A02A03ProbeCore.assessJournal(
                "{partial", 7001L, "minecraft:overworld", "interrupted",
                Map.of(keyA, "Block{minecraft:air}", keyB, "Block{minecraft:air}")
        );
        ctx.assertTrue(corrupt.verdict() == RecoveryVerdict.QUARANTINED, "Truncated journal must quarantine");

        String tamperedJson = new JournalRecord(plan, "0000000000000000", "APPLYING").toJson();
        RecoveryAssessment tampered = St05A02A03ProbeCore.assessJournal(
                tamperedJson, 7001L, "minecraft:overworld", "interrupted",
                Map.of(keyA, "Block{minecraft:air}", keyB, "Block{minecraft:air}")
        );
        ctx.assertTrue(tampered.verdict() == RecoveryVerdict.QUARANTINED, "Hash-tampered journal must quarantine");

        WilsonInterval w = St05A02A03ProbeCore.wilson95(75, 100);
        ctx.assertTrue(w.pointEstimate() != null && Math.abs(w.pointEstimate() - 0.75D) < 1e-9, "Wilson point estimate mismatch");
        ctx.assertTrue(w.wilson95Low() > 0.65D && w.wilson95Low() < 0.75D, "Wilson lower bound out of range: " + w.wilson95Low());
        ctx.assertTrue(w.wilson95High() > 0.75D && w.wilson95High() < 0.84D, "Wilson upper bound out of range: " + w.wilson95High());
        WilsonInterval empty = St05A02A03ProbeCore.wilson95(0, 0);
        ctx.assertTrue(empty.pointEstimate() == null, "Empty Wilson interval must report null estimate");
        ctx.succeed();
    }
}
