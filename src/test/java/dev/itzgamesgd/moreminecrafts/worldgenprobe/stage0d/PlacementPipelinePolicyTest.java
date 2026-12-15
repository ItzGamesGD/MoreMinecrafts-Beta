package dev.itzgamesgd.moreminecrafts.worldgenprobe.stage0d;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.itzgamesgd.moreminecrafts.worldgenprobe.stage0d.ChamberCore.Chamber;
import dev.itzgamesgd.moreminecrafts.worldgenprobe.stage0d.ChamberCore.Comp;
import dev.itzgamesgd.moreminecrafts.worldgenprobe.stage0d.ChamberCore.Group;
import dev.itzgamesgd.moreminecrafts.worldgenprobe.stage0d.ChamberCore.Resolution;
import dev.itzgamesgd.moreminecrafts.worldgenprobe.stage0d.ChamberCore.Window;
import dev.itzgamesgd.moreminecrafts.worldgenprobe.stage0d.PlacementPipeline.Policy;
import java.util.List;
import org.junit.jupiter.api.Test;

/** ST-05 natural generation rule set of 2026-12-14: never-chamber groups do not block, and the roll chance is a parameter. LEGACY must behave as before. */
class PlacementPipelinePolicyTest {
    private static final long SEED = 7461L;
    private static final PlacementPipeline.Env NO_ENV = new PlacementPipeline.Env() {
        public List<int[]> structuresNear(int cx, int cz, int r) { return List.of(); }
        public String preflight(Chamber c, PlacementPipeline.Measure m, int cx, int cz, int floorY) { return null; }
    };

    private static Chamber chamber(long id, int x, int z) {
        Chamber c = new Chamber();
        c.id = id; c.ownerRx = 0; c.ownerRz = 0; c.status = "UNSET";
        c.diskSuit = true; c.diskAnyY = true; c.diskPath = 1; c.diskCx = x; c.diskCz = z; c.diskFloorY = -25;
        return c;
    }

    private static Resolution oneChamberNextToGroup(boolean neverChamber) {
        Resolution r = new Resolution();
        Chamber c = chamber(0x1234L, 128, 128);
        r.chambers.put(c.id, c);
        Group g = new Group();
        g.provisionalKey = 1; g.minX = 200; g.maxX = 260; g.minZ = 100; g.maxZ = 160; g.neverChamber = neverChamber;
        r.groups.add(g);
        return r;
    }

    private static final int[] UNIVERSE = {-1024, -1024, 1280, 1280};

    @Test
    void legacyBlocksEveryGroup() {
        var p = PlacementPipeline.run(oneChamberNextToGroup(true), SEED, PlacementPipeline.Measure.DISK32, UNIVERSE, NO_ENV, Policy.LEGACY);
        assertEquals("BLOCKED_BY_UNRESOLVED", p.status.get(0x1234L));
        var q = PlacementPipeline.run(oneChamberNextToGroup(true), SEED, PlacementPipeline.Measure.DISK32, UNIVERSE, NO_ENV);
        assertEquals(p.canonical(), q.canonical(), "the old run() overload must stay LEGACY");
    }

    @Test
    void neverChamberGroupDoesNotBlock() {
        var p = PlacementPipeline.run(oneChamberNextToGroup(true), SEED, PlacementPipeline.Measure.DISK32, UNIVERSE, NO_ENV, new Policy(true, 1.0));
        assertEquals("PLACEMENT_RESERVED", p.status.get(0x1234L));
    }

    @Test
    void groupThatMayStillBeAChamberKeepsBlocking() {
        var p = PlacementPipeline.run(oneChamberNextToGroup(false), SEED, PlacementPipeline.Measure.DISK32, UNIVERSE, NO_ENV, new Policy(true, 1.0));
        assertEquals("BLOCKED_BY_UNRESOLVED", p.status.get(0x1234L));
    }

    @Test
    void lowerRollChanceOnlyRemovesWinners() {
        for (long id = 1; id < 2000; id++) {
            double u = ChamberCore.rollValue(SEED, id);
            assertTrue(u >= 0 && u < 1);
            assertEquals(ChamberCore.rollWin(SEED, id), ChamberCore.rollWin(SEED, id, 0.75));
            if (ChamberCore.rollWin(SEED, id, 0.5)) assertTrue(ChamberCore.rollWin(SEED, id, 0.75));
        }
    }

    @Test
    void componentTouchingTheYBandIsNeverComplete() {
        // 64x64 window, Y band 40 high; an open slab from the band bottom up: the core touches the bottom face -> partial and yEdge
        int n = 64, h = 40;
        boolean[] open = new boolean[n * n * h];
        Window w = new Window(0, -64, 0, n, n, h, open, "TEST");
        for (int x = 16; x < 48; x++) for (int z = 16; z < 48; z++) for (int y = 0; y < 20; y++) open[w.idx(x, z, y)] = true;
        List<Comp> cs = ChamberCore.extract(w, new ChamberCore.Params("T", 8, 6), SEED, 0, 0, new ChamberCore.ExtractStats());
        assertEquals(1, cs.size());
        assertFalse(cs.get(0).complete);
        assertTrue(cs.get(0).yEdge);
        // same slab lifted away from both faces -> complete, not yEdge
        boolean[] open2 = new boolean[n * n * h];
        Window w2 = new Window(0, -64, 0, n, n, h, open2, "TEST");
        for (int x = 16; x < 48; x++) for (int z = 16; z < 48; z++) for (int y = 10; y < 28; y++) open2[w2.idx(x, z, y)] = true;
        List<Comp> cs2 = ChamberCore.extract(w2, new ChamberCore.Params("T", 8, 6), SEED, 0, 0, new ChamberCore.ExtractStats());
        assertEquals(1, cs2.size());
        assertTrue(cs2.get(0).complete);
        assertFalse(cs2.get(0).yEdge);
    }
}
