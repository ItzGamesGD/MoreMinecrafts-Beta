package dev.itzgamesgd.moreminecrafts.st11.worldgen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * ST-11 site rule, pure logic (no Minecraft types, so it is unit-tested without a world). Owner decisions 2026-12-19:
 * 5.2 every occupied 8x8 cell needs at least 2 air blocks above the structure's top in that cell, and at least 70% of
 * the occupied cells must be open lava; 5.5 all four rotations, the one that fits is chosen. Owner decision 2026-12-19
 * (PR #394 item 2): the entrance must not open into terrain, so every cell in front of the entrance (1-3 blocks out
 * from the entrance marker, feet level to two above, cells the template itself fills excluded) must be air or lava in
 * the original terrain; this only makes the 5.2 rule stricter.
 *
 * <p>Rotations are indexed like {@code Rotation.values()}: 0 NONE, 1 CLOCKWISE_90 ((x, z) -> (-z, x)), 2 CLOCKWISE_180
 * ((x, z) -> (-x, -z)), 3 COUNTERCLOCKWISE_90 ((x, z) -> (z, -x)); this is {@code StructureTemplate.transform} about
 * authored (0, 0, 0).
 *
 * <p>Search (implementation detail, not an owner decision): the ground point starts at the start chunk's centre
 * (min block + 8) and moves in steps of {@link #OFFSET_STEP} blocks on x and z. A placement is only considered when
 * its rotated authored footprint stays within {@link #REFERENCE_CHUNKS} chunks of the start chunk, so every chunk the
 * structure touches lies inside vanilla's structure reference range (26.3 {@code ChunkGenerator.createReferences}
 * scans starts within 8 chunks). Offsets are tried ring by ring (squared distance), the first ring with any passing
 * (offset, rotation) wins, and inside it the highest lava share wins; ties keep the first one found (ring order by dx,
 * then dz, then the caller's rotation order). Nothing depends on anything but the inputs, so the same seed and chunk
 * give the same site whichever thread asks and whether or not a cache is used.
 */
public final class St11SiteEvaluator {
    private St11SiteEvaluator() {}

    public static final int LAVA_Y = 31;
    public static final int CELL = 8;
    /** Air blocks required between the structure's top block and the ceiling, in every occupied cell. */
    public static final int CEILING_CLEARANCE = 2;
    /** Open-lava share of the occupied cells: at least 7/10 (integer comparison, so 69.9% fails and 70% passes). */
    public static final int LAVA_NUM = 7, LAVA_DEN = 10;
    public static final int OFFSET_STEP = 8;
    /** Chunks the footprint may reach from the start chunk (vanilla references reach 8; one chunk kept spare). */
    public static final int REFERENCE_CHUNKS = 7;
    /** Coarse pre-check: 3x3 samples, 16 blocks apart, around the chunk centre; no open lava in any -> no site. */
    public static final int COARSE_STEP = 16;

    /** Lowest y described by {@link Column#openMask()}; bit i is y = OPEN_MASK_BASE + i. */
    public static final int OPEN_MASK_BASE = LAVA_Y + 1;

    /**
     * What the world column at (x, z) holds: open lava (y 31 lava, y 32 air), the first non-air y above y 32, and which
     * of the 32 blocks from y {@link #OPEN_MASK_BASE} up are air or lava ({@code openMask}, bit i = y base + i).
     */
    public record Column(boolean openLava, int ceilingY, int openMask) {
        /** A column whose mask follows from the other two values: open from y 32 up to the ceiling over open lava. */
        public Column(boolean openLava, int ceilingY) {
            this(openLava, ceilingY, openLava ? maskBelow(ceilingY) : 0);
        }

        /** True when y is air or lava in this column (above the masked range: below the ceiling over open lava). */
        public boolean openAt(int y) {
            int i = y - OPEN_MASK_BASE;
            if (i < 0) return openLava;
            if (i >= 32) return openLava && y < ceilingY;
            return (openMask >>> i & 1) != 0;
        }

        private static int maskBelow(int ceilingY) {
            int n = Math.max(0, Math.min(32, ceilingY - OPEN_MASK_BASE));
            return n == 32 ? -1 : (1 << n) - 1;
        }
    }

    @FunctionalInterface
    public interface ColumnSampler {
        Column sample(int x, int z);

        /** The column if it is already known without sampling, else null (only memoizing samplers know any). */
        default Column peek(int x, int z) { return null; }
    }

    /**
     * A structure's footprint: the authored 8x8 height grid (cell value = highest authored non-air y in the cell, at
     * least 0; -1 = no block) starting at authored (x0, z0), and the authored x/z bounds of the whole build.
     */
    public record Shape(String id, int x0, int z0, int[][] need, int minX, int maxX, int minZ, int maxZ, int[] entrance) {
        public Shape {
            need = copy(need);
            entrance = entrance.clone();
            if (entrance.length % 3 != 0) throw new IllegalArgumentException("entrance cells are (x, y, z) triples");
        }

        /** A shape without entrance cells. */
        public Shape(String id, int x0, int z0, int[][] need, int minX, int maxX, int minZ, int maxZ) {
            this(id, x0, z0, need, minX, maxX, minZ, maxZ, new int[0]);
        }

        /** Authored (x, y, z) cells in front of the entrance that must be open in the original terrain, as triples. */
        public int[] entranceCopy() { return entrance.clone(); }

        public int occupied() {
            int n = 0;
            for (int[] row : need) for (int v : row) if (v >= 0) n++;
            return n;
        }

        public int[][] needCopy() { return copy(need); }

        private static int[][] copy(int[][] in) {
            int[][] out = new int[in.length][];
            for (int i = 0; i < in.length; i++) out[i] = in[i].clone();
            return out;
        }
    }

    /** A chosen site: world ground point (y = {@link #LAVA_Y}), rotation index, offset from the chunk centre, lava cells. */
    public record Site(int groundX, int groundZ, int rotation, int dx, int dz, int occupied, int openLava) {
        public double lavaShare() { return openLava / (double) occupied; }
    }

    /** {@code entranceOk} is only looked at when the cells already pass (false otherwise). */
    public record Evaluation(boolean pass, boolean ceilingOk, int occupied, int openLava, boolean entranceOk) {}

    public static int rotX(int rotation, int x, int z) {
        return switch (rotation) {
            case 1 -> -z;
            case 2 -> -x;
            case 3 -> z;
            default -> x;
        };
    }

    public static int rotZ(int rotation, int x, int z) {
        return switch (rotation) {
            case 1 -> x;
            case 2 -> -z;
            case 3 -> -x;
            default -> z;
        };
    }

    /** Rotated authored x/z bounds {minX, maxX, minZ, maxZ}. */
    public static int[] rotatedBounds(Shape s, int rotation) {
        int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, minZ = Integer.MAX_VALUE, maxZ = Integer.MIN_VALUE;
        for (int x : new int[] {s.minX(), s.maxX()}) for (int z : new int[] {s.minZ(), s.maxZ()}) {
            int rx = rotX(rotation, x, z), rz = rotZ(rotation, x, z);
            minX = Math.min(minX, rx); maxX = Math.max(maxX, rx);
            minZ = Math.min(minZ, rz); maxZ = Math.max(maxZ, rz);
        }
        return new int[] {minX, maxX, minZ, maxZ};
    }

    /** True when the rotated footprint placed at (groundX, groundZ) stays within {@link #REFERENCE_CHUNKS} of the start chunk. */
    public static boolean withinReference(Shape s, int rotation, int chunkX, int chunkZ, int groundX, int groundZ) {
        int[] b = rotatedBounds(s, rotation);
        return (groundX + b[0]) >> 4 >= chunkX - REFERENCE_CHUNKS && (groundX + b[1]) >> 4 <= chunkX + REFERENCE_CHUNKS
                && (groundZ + b[2]) >> 4 >= chunkZ - REFERENCE_CHUNKS && (groundZ + b[3]) >> 4 <= chunkZ + REFERENCE_CHUNKS;
    }

    /**
     * Evaluates one placement: every occupied cell's centre column, rotated about authored (0, 0, 0). Stops early.
     * Cells whose column the sampler already knows ({@link ColumnSampler#peek}) are checked first, so a placement that
     * known columns already rule out samples nothing new. The order never changes the outcome: a placement passes when
     * every cell's ceiling is high enough and enough cells are open lava, whichever cell is looked at first. On a
     * failure {@code openLava} counts only the cells looked at; on a pass it counts all of them.
     */
    public static Evaluation evaluate(Shape s, int rotation, int groundX, int groundZ, ColumnSampler sampler) {
        int occupied = s.occupied();
        int maxDry = occupied - minLava(occupied);
        int lava = 0, dry = 0;
        int[][] need = s.need();
        for (int pass = 0; pass < 2; pass++) {
            for (int v = 0; v < need.length; v++) {
                for (int u = 0; u < need[v].length; u++) {
                    int h = need[v][u];
                    if (h < 0) continue;
                    int ax = s.x0() + u * CELL + CELL / 2, az = s.z0() + v * CELL + CELL / 2;
                    int x = groundX + rotX(rotation, ax, az), z = groundZ + rotZ(rotation, ax, az);
                    Column c = sampler.peek(x, z);
                    if (pass == 0) {
                        if (c == null) continue;           // unknown: sampled in the second pass
                    } else {
                        if (c != null) continue;           // already counted in the first pass
                        c = sampler.sample(x, z);
                    }
                    if (c.ceilingY() - 1 < LAVA_Y + h + CEILING_CLEARANCE) return new Evaluation(false, false, occupied, lava, false);
                    if (c.openLava()) lava++;
                    else if (++dry > maxDry) return new Evaluation(false, true, occupied, lava, false);
                }
            }
        }
        if (lava * LAVA_DEN < occupied * LAVA_NUM) return new Evaluation(false, true, occupied, lava, false);
        boolean entrance = entranceOpen(s, rotation, groundX, groundZ, sampler);
        return new Evaluation(entrance, true, occupied, lava, entrance);
    }

    /** True when every entrance cell of the placement is air or lava in the original terrain. */
    public static boolean entranceOpen(Shape s, int rotation, int groundX, int groundZ, ColumnSampler sampler) {
        int[] e = s.entrance();
        for (int i = 0; i < e.length; i += 3) {
            int x = groundX + rotX(rotation, e[i], e[i + 2]), z = groundZ + rotZ(rotation, e[i], e[i + 2]);
            if (!sampler.sample(x, z).openAt(LAVA_Y + e[i + 1])) return false;
        }
        return true;
    }

    /** Smallest open-lava cell count that passes for {@code occupied} cells. */
    public static int minLava(int occupied) {
        return (occupied * LAVA_NUM + LAVA_DEN - 1) / LAVA_DEN;
    }

    /** Offsets (dx, dz) to try, ring by ring; only those inside the reference range for at least one rotation. */
    public static List<List<int[]>> offsetRings(Shape s, int chunkX, int chunkZ) {
        int cx = (chunkX << 4) + 8, cz = (chunkZ << 4) + 8;
        int reach = (REFERENCE_CHUNKS + 1) * 16;
        Map<Integer, List<int[]>> rings = new HashMap<>();
        for (int dx = -reach; dx <= reach; dx += OFFSET_STEP) {
            for (int dz = -reach; dz <= reach; dz += OFFSET_STEP) {
                boolean any = false;
                for (int r = 0; r < 4 && !any; r++) any = withinReference(s, r, chunkX, chunkZ, cx + dx, cz + dz);
                if (any) rings.computeIfAbsent(dx * dx + dz * dz, k -> new ArrayList<>()).add(new int[] {dx, dz});
            }
        }
        List<Integer> keys = new ArrayList<>(rings.keySet());
        keys.sort(Comparator.naturalOrder());
        List<List<int[]>> out = new ArrayList<>(keys.size());
        for (int k : keys) out.add(rings.get(k));
        return out;
    }

    /** Coarse pre-check: any open lava among the 3x3 samples around the chunk centre. */
    public static boolean coarseLava(int chunkX, int chunkZ, ColumnSampler sampler) {
        int cx = (chunkX << 4) + 8, cz = (chunkZ << 4) + 8;
        for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) {
            if (sampler.sample(cx + i * COARSE_STEP, cz + j * COARSE_STEP).openLava()) return true;
        }
        return false;
    }

    /**
     * Finds the site for one structure in one start chunk. {@code rotationOrder} is a permutation of 0..3 (the caller
     * shuffles it with the structure's world-gen random). The sampler is wrapped in a cache local to this call.
     */
    public static Optional<Site> find(Shape s, int chunkX, int chunkZ, int[] rotationOrder, ColumnSampler sampler) {
        ColumnSampler cached = cached(sampler);
        if (!coarseLava(chunkX, chunkZ, cached)) return Optional.empty();
        int cx = (chunkX << 4) + 8, cz = (chunkZ << 4) + 8;
        for (List<int[]> ring : offsetRings(s, chunkX, chunkZ)) {
            Site best = null;
            for (int[] off : ring) {
                for (int rotation : rotationOrder) {
                    int gx = cx + off[0], gz = cz + off[1];
                    if (!withinReference(s, rotation, chunkX, chunkZ, gx, gz)) continue;
                    Evaluation e = evaluate(s, rotation, gx, gz, cached);
                    if (!e.pass()) continue;
                    if (best == null || (long) e.openLava() * best.occupied() > (long) best.openLava() * e.occupied()) {
                        best = new Site(gx, gz, rotation, off[0], off[1], e.occupied(), e.openLava());
                    }
                }
            }
            if (best != null) return Optional.of(best);
        }
        return Optional.empty();
    }

    /** A per-call memo of column samples (the sampler is pure, so caching never changes a result). */
    public static ColumnSampler cached(ColumnSampler sampler) {
        Map<Long, Column> memo = new HashMap<>();
        return new ColumnSampler() {
            @Override
            public Column sample(int x, int z) {
                long key = key(x, z);
                Column c = memo.get(key);
                if (c == null) {
                    c = sampler.sample(x, z);
                    memo.put(key, c);
                }
                return c;
            }

            @Override
            public Column peek(int x, int z) {
                Column c = memo.get(key(x, z));
                if (c != null) return c;
                c = sampler.peek(x, z);
                if (c != null) memo.put(key(x, z), c);
                return c;
            }
        };
    }

    /**
     * A memo that outlives one call and may be shared between threads (the structures of one start chunk, and
     * neighbouring start chunks, look at the same columns). Bounded: cleared when it grows past {@code maxEntries}.
     * Only for a pure sampler (one world's columns); it never changes a result, only how often a column is sampled.
     */
    public static final class SharedColumnCache {
        private final ConcurrentHashMap<Long, Column> map = new ConcurrentHashMap<>();
        private final int maxEntries;

        public SharedColumnCache(int maxEntries) { this.maxEntries = maxEntries; }

        public ColumnSampler over(ColumnSampler sampler) {
            return new ColumnSampler() {
                @Override
                public Column sample(int x, int z) {
                    long key = key(x, z);
                    Column c = map.get(key);
                    if (c == null) {
                        c = sampler.sample(x, z);
                        if (map.size() >= maxEntries) map.clear();
                        map.put(key, c);
                    }
                    return c;
                }

                @Override
                public Column peek(int x, int z) { return map.get(key(x, z)); }
            };
        }

        public void clear() { map.clear(); }

        public int size() { return map.size(); }
    }

    static long key(int x, int z) { return ((long) x << 32) ^ (z & 0xFFFFFFFFL); }
}
