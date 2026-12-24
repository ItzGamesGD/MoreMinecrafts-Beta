package dev.itzgamesgd.moreminecrafts.st11.worldgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.itzgamesgd.moreminecrafts.st11.worldgen.St11SiteEvaluator.Column;
import dev.itzgamesgd.moreminecrafts.st11.worldgen.St11SiteEvaluator.ColumnSampler;
import dev.itzgamesgd.moreminecrafts.st11.worldgen.St11SiteEvaluator.Shape;
import dev.itzgamesgd.moreminecrafts.st11.worldgen.St11SiteEvaluator.Site;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

/** ST-11 site rule (owner decisions 2026-12-19, 5.2 and 5.5) on synthetic column grids, no world needed. */
class St11SiteEvaluatorTest {
    private static final int OPEN_CEILING = 127;

    /** A 10 x 10 cell footprint (80 x 80 blocks, authored x/z -40..39), every cell 5 blocks tall: 100 occupied cells. */
    private static Shape square(int height) {
        int[][] need = new int[10][10];
        for (int[] row : need) java.util.Arrays.fill(row, height);
        return new Shape("square", -40, -40, need, -40, 39, -40, 39);
    }

    /** Cell centre (authored, rotation NONE) -> world column at ground (gx, gz). */
    private static long key(int x, int z) { return ((long) x << 32) ^ (z & 0xFFFFFFFFL); }

    /** Columns at ground (0, 0), rotation NONE: the first {@code dry} cells in row order are land, ceiling as given. */
    private static ColumnSampler grid(Shape s, int dry, int ceilingForFirstCell) {
        Set<Long> dryCells = new HashSet<>();
        int n = 0;
        for (int v = 0; v < s.need().length; v++) for (int u = 0; u < s.need()[v].length; u++) {
            if (n++ < dry) dryCells.add(key(s.x0() + u * 8 + 4, s.z0() + v * 8 + 4));
        }
        long first = key(s.x0() + 4, s.z0() + 4);
        return (x, z) -> new Column(!dryCells.contains(key(x, z)), key(x, z) == first ? ceilingForFirstCell : OPEN_CEILING);
    }

    @Test
    void seventyPercentLavaPassesSixtyNineFails() {
        Shape s = square(5);
        assertEquals(100, s.occupied());
        assertTrue(St11SiteEvaluator.evaluate(s, 0, 0, 0, grid(s, 30, OPEN_CEILING)).pass(), "70/100 open lava passes");
        assertFalse(St11SiteEvaluator.evaluate(s, 0, 0, 0, grid(s, 31, OPEN_CEILING)).pass(), "69/100 open lava fails");
        assertEquals(70, St11SiteEvaluator.minLava(100));
        assertEquals(7, St11SiteEvaluator.minLava(10));
        assertEquals(43, St11SiteEvaluator.minLava(61), "70% of 61 cells is 42.7, so 43 are needed");
    }

    @Test
    void ceilingNeedsTwoAirBlocksAboveTheTop() {
        Shape s = square(5);
        int top = St11SiteEvaluator.LAVA_Y + 5;
        // two air blocks above the top: ceiling (first non-air) at top + 3 passes, top + 2 (one air block) fails
        assertTrue(St11SiteEvaluator.evaluate(s, 0, 0, 0, grid(s, 0, top + 3)).pass(), "2 air blocks pass");
        var e = St11SiteEvaluator.evaluate(s, 0, 0, 0, grid(s, 0, top + 2));
        assertFalse(e.pass(), "1 air block fails");
        assertFalse(e.ceilingOk());
    }

    @Test
    void oneLowCeilingCellFailsEvenWithAllLava() {
        int[][] need = new int[3][3];
        for (int[] row : need) java.util.Arrays.fill(row, 2);
        need[2][2] = 40;   // one tall cell
        Shape s = new Shape("tower", -12, -12, need, -12, 11, -12, 11);
        long tall = key(-12 + 2 * 8 + 4, -12 + 2 * 8 + 4);
        ColumnSampler sampler = (x, z) -> new Column(true, key(x, z) == tall ? St11SiteEvaluator.LAVA_Y + 40 + 2 : OPEN_CEILING);
        assertFalse(St11SiteEvaluator.evaluate(s, 0, 0, 0, sampler).pass());
        ColumnSampler higher = (x, z) -> new Column(true, key(x, z) == tall ? St11SiteEvaluator.LAVA_Y + 40 + 3 : OPEN_CEILING);
        assertTrue(St11SiteEvaluator.evaluate(s, 0, 0, 0, higher).pass());
    }

    @Test
    void rotationsMatchStructureTemplateTransform() {
        // StructureTemplate.transform about (0,0,0): CW90 (x,z)->(-z,x), 180 (-x,-z), CCW90 (z,-x)
        int[][] expected = {{3, 5}, {-5, 3}, {-3, -5}, {5, -3}};
        for (int r = 0; r < 4; r++) {
            assertEquals(expected[r][0], St11SiteEvaluator.rotX(r, 3, 5), "x rot " + r);
            assertEquals(expected[r][1], St11SiteEvaluator.rotZ(r, 3, 5), "z rot " + r);
        }
        // a cell is sampled where the rotated structure puts it
        int[][] need = {{-1, -1}, {-1, 4}};   // only cell (u 1, v 1): authored centre (4+? ) -> x0 + 12, z0 + 12
        Shape s = new Shape("corner", 0, 0, need, 0, 15, 0, 15);
        for (int r = 0; r < 4; r++) {
            int wx = 1000 + St11SiteEvaluator.rotX(r, 12, 12), wz = 2000 + St11SiteEvaluator.rotZ(r, 12, 12);
            ColumnSampler only = (x, z) -> new Column(x == wx && z == wz, OPEN_CEILING);
            assertTrue(St11SiteEvaluator.evaluate(s, r, 1000, 2000, only).pass(), "rotation " + r);
        }
    }

    @Test
    void offsetsStayInsideTheReferenceRange() {
        Shape big = new Shape("harbor", -52, -53, new int[][] {{1}}, -52, 52, -53, 96);
        int chunkX = 3, chunkZ = -7;
        for (List<int[]> ring : St11SiteEvaluator.offsetRings(big, chunkX, chunkZ)) for (int[] off : ring) {
            boolean any = false;
            for (int r = 0; r < 4; r++) {
                int gx = chunkX * 16 + 8 + off[0], gz = chunkZ * 16 + 8 + off[1];
                if (!St11SiteEvaluator.withinReference(big, r, chunkX, chunkZ, gx, gz)) continue;
                any = true;
                int[] b = St11SiteEvaluator.rotatedBounds(big, r);
                assertTrue(Math.abs(((gx + b[0]) >> 4) - chunkX) <= 7 && Math.abs(((gx + b[1]) >> 4) - chunkX) <= 7, "x within 7 chunks");
                assertTrue(Math.abs(((gz + b[2]) >> 4) - chunkZ) <= 7 && Math.abs(((gz + b[3]) >> 4) - chunkZ) <= 7, "z within 7 chunks");
                assertTrue(St11SiteEvaluator.REFERENCE_CHUNKS < 8, "vanilla references reach 8 chunks");
            }
            assertTrue(any, "every listed offset fits at least one rotation");
        }
    }

    @Test
    void sameInputsGiveTheSameSiteWithOrWithoutCache() {
        Shape s = square(5);
        // open lava only east of x = 150: the site has to move and pick a rotation
        ColumnSampler world = (x, z) -> new Column(x >= 150 || Math.floorMod(x * 31 + z * 17, 11) == 0, OPEN_CEILING);
        int[] order = {2, 0, 3, 1};
        Optional<Site> a = St11SiteEvaluator.find(s, 10, 4, order, world);
        Optional<Site> b = St11SiteEvaluator.find(s, 10, 4, order.clone(), world);
        AtomicInteger calls = new AtomicInteger();
        ColumnSampler counting = (x, z) -> { calls.incrementAndGet(); return world.sample(x, z); };
        Optional<Site> c = St11SiteEvaluator.find(s, 10, 4, order.clone(), St11SiteEvaluator.cached(counting));
        assertTrue(a.isPresent(), "a site east of x 150 exists");
        assertEquals(a, b);
        assertEquals(a, c);
        assertTrue(a.get().lavaShare() >= 0.7);
        assertTrue(calls.get() > 0);
    }

    @Test
    void noLavaNearTheChunkCentreMeansNoSite() {
        Shape s = square(5);
        ColumnSampler land = (x, z) -> new Column(false, OPEN_CEILING);
        assertTrue(St11SiteEvaluator.find(s, 0, 0, new int[] {0, 1, 2, 3}, land).isEmpty());
    }

    @Test
    void smallestPassingOffsetWinsThenHighestLavaShare() {
        Shape s = square(5);
        ColumnSampler sea = (x, z) -> new Column(true, OPEN_CEILING);
        Site site = St11SiteEvaluator.find(s, 0, 0, new int[] {1, 3, 0, 2}, sea).orElseThrow();
        assertEquals(0, site.dx());
        assertEquals(0, site.dz());
        assertEquals(1, site.rotation(), "all rotations tie at 100%: the first in the shuffled order is kept");
        assertEquals(8, site.groundX());
        assertEquals(8, site.groundZ());
    }

    /** Reference rule: every occupied cell, in row order, no early stop, no memo. */
    private static boolean referencePass(Shape s, int r, int gx, int gz, ColumnSampler world) {
        int lava = 0;
        for (int v = 0; v < s.need().length; v++) for (int u = 0; u < s.need()[v].length; u++) {
            int h = s.need()[v][u];
            if (h < 0) continue;
            int ax = s.x0() + u * 8 + 4, az = s.z0() + v * 8 + 4;
            Column c = world.sample(gx + St11SiteEvaluator.rotX(r, ax, az), gz + St11SiteEvaluator.rotZ(r, ax, az));
            if (c.ceilingY() - 1 < St11SiteEvaluator.LAVA_Y + h + 2) return false;
            if (c.openLava()) lava++;
        }
        return lava * 10 >= s.occupied() * 7;
    }

    @Test
    void knownColumnsFirstAndSharedCacheNeverChangeTheOutcome() {
        java.util.Random rnd = new java.util.Random(20261219L);
        int[][] need = new int[7][9];
        for (int[] row : need) for (int i = 0; i < row.length; i++) row[i] = rnd.nextInt(10) == 0 ? -1 : rnd.nextInt(30);
        Shape s = new Shape("random", -36, -28, need, -36, 35, -28, 27);
        for (int trial = 0; trial < 40; trial++) {
            long salt = rnd.nextLong();
            int dryPercent = 5 + rnd.nextInt(35);
            ColumnSampler world = (x, z) -> {
                long h = (x * 0x9E3779B97F4A7C15L) ^ (z * 0xC2B2AE3D27D4EB4FL) ^ salt;
                h ^= h >>> 29;
                return new Column(Math.floorMod(h, 100) >= dryPercent, 40 + (int) Math.floorMod(h >>> 8, 90));
            };
            // a memo already holding a random part of the area: evaluate checks those cells first
            ColumnSampler memo = St11SiteEvaluator.cached(world);
            for (int i = 0; i < 400; i++) memo.sample(rnd.nextInt(400) - 200, rnd.nextInt(400) - 200);
            for (int r = 0; r < 4; r++) for (int gx = -64; gx <= 64; gx += 16) for (int gz = -64; gz <= 64; gz += 16) {
                boolean expected = referencePass(s, r, gx, gz, world);
                assertEquals(expected, St11SiteEvaluator.evaluate(s, r, gx, gz, world).pass(), "plain " + trial);
                assertEquals(expected, St11SiteEvaluator.evaluate(s, r, gx, gz, memo).pass(), "memo " + trial);
            }
            // a shared cache warmed by other calls gives the same site as no cache
            St11SiteEvaluator.SharedColumnCache shared = new St11SiteEvaluator.SharedColumnCache(500);
            ColumnSampler over = shared.over(world);
            int[] order = {3, 1, 0, 2};
            for (int i = 0; i < 300; i++) over.sample(rnd.nextInt(600) - 300, rnd.nextInt(600) - 300);
            int cx = rnd.nextInt(9) - 4, cz = rnd.nextInt(9) - 4;
            assertEquals(St11SiteEvaluator.find(s, cx, cz, order, world), St11SiteEvaluator.find(s, cx, cz, order, over), "shared " + trial);
            assertTrue(shared.size() <= 500, "shared cache is bounded");
        }
    }

    /** The square shape with entrance cells 1..3 blocks south (+z) of authored (0, 2, 39), feet level to two above. */
    private static Shape squareWithEntrance() {
        Shape s = square(5);
        int[] e = new int[27];
        int i = 0;
        for (int d = 1; d <= 3; d++) for (int h = 0; h <= 2; h++) { e[i++] = 0; e[i++] = 2 + h; e[i++] = 39 + d; }
        return new Shape("square", s.x0(), s.z0(), s.need(), s.minX(), s.maxX(), s.minZ(), s.maxZ(), e);
    }

    @Test
    void entranceIntoTerrainFailsOtherwisePasses() {
        Shape s = squareWithEntrance();
        int blockedY = St11SiteEvaluator.LAVA_Y + 3;            // authored y 3, one block above the entrance floor
        int all = -1, withoutBlocked = ~(1 << (blockedY - St11SiteEvaluator.OPEN_MASK_BASE));
        ColumnSampler open = (x, z) -> new Column(true, OPEN_CEILING, all);
        ColumnSampler oneSolid = (x, z) -> new Column(true, OPEN_CEILING, x == 0 && z == 41 ? withoutBlocked : all);
        ColumnSampler solidElsewhere = (x, z) -> new Column(true, OPEN_CEILING, x == 1 && z == 41 ? withoutBlocked : all);
        var pass = St11SiteEvaluator.evaluate(s, 0, 0, 0, open);
        assertTrue(pass.pass() && pass.entranceOk(), "open entrance passes");
        var fail = St11SiteEvaluator.evaluate(s, 0, 0, 0, oneSolid);
        assertFalse(fail.pass(), "one solid block in front of the entrance fails");
        assertTrue(fail.ceilingOk() && !fail.entranceOk(), "ceiling and lava still fine, only the entrance fails");
        assertTrue(St11SiteEvaluator.evaluate(s, 0, 0, 0, solidElsewhere).pass(), "a solid block beside the entrance strip does not count");
        // the same cell under every rotation: authored (0, 3, 41) -> world (rotX, rotZ)
        for (int r = 0; r < 4; r++) {
            int wx = St11SiteEvaluator.rotX(r, 0, 41), wz = St11SiteEvaluator.rotZ(r, 0, 41);
            ColumnSampler rotated = (x, z) -> new Column(true, OPEN_CEILING, x == wx && z == wz ? withoutBlocked : all);
            assertFalse(St11SiteEvaluator.evaluate(s, r, 0, 0, rotated).pass(), "rotation " + r + " checks the rotated entrance cell");
        }
        // the entrance never rescues a placement the cells already fail, and a shape without entrance cells ignores it
        assertFalse(St11SiteEvaluator.evaluate(s, 0, 0, 0, grid(s, 31, OPEN_CEILING)).entranceOk());
        assertTrue(St11SiteEvaluator.evaluate(square(5), 0, 0, 0, oneSolid).pass());
    }

    @Test
    void columnMaskDefaultsToOpenUpToTheCeilingOverLava() {
        Column c = new Column(true, St11SiteEvaluator.LAVA_Y + 5);    // air y 32..35, ceiling at 36
        assertTrue(c.openAt(St11SiteEvaluator.LAVA_Y + 4));
        assertFalse(c.openAt(St11SiteEvaluator.LAVA_Y + 5));
        Column land = new Column(false, 60);
        assertFalse(land.openAt(St11SiteEvaluator.LAVA_Y + 2));
        assertTrue(new Column(true, 200).openAt(70), "above the masked range: below the ceiling over open lava");
    }
}
