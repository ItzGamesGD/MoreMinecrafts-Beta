package dev.itzgamesgd.moreminecrafts.st11.worldgen;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

/**
 * ST-11 Nether lava-sea structures: the eight final builds (owner adoption 2026-12-16, worldgen decisions 2026-12-19)
 * as 32x32 column tiles written by {@code tools/st11-nether-lava/st11_final.py install} (tile index = xi * columnsZ +
 * zi over the authored x/z frame, full authored height). Authored (0, 0, 0) is the top lava block of the lava sea and
 * is placed at world y {@link #LAVA_Y} (decision 5.3). Every tile of a build shares one transform:
 * world(p) = ground + R(p).
 */
public final class St11Layout {
    private St11Layout() {}

    public static final int LAVA_Y = St11SiteEvaluator.LAVA_Y;
    public static final int TILE = 32;
    /** Support columns stop here at the latest: level min y + 5, above the bedrock floor (decision 5.3). */
    public static final int SUPPORT_FLOOR_ABOVE_MIN_Y = 5;

    /**
     * One final build. {@code extendSupports}: decision 5.3, the six builds whose piers and footings are extended down
     * to the lava floor (D, A, E, C, H, I); G (galley) and B (ossuary) are not. {@code entrance}: the manifest's
     * {@code markers.entrance} (authored; the approach is +z).
     */
    public record Def(String id, char letter, BlockPos authoredMin, BlockPos authoredMax, boolean extendSupports, BlockPos entrance) {
        public int columnsX() { return Math.ceilDiv(authoredMax.getX() - authoredMin.getX() + 1, TILE); }
        public int columnsZ() { return Math.ceilDiv(authoredMax.getZ() - authoredMin.getZ() + 1, TILE); }
        public int height() { return authoredMax.getY() - authoredMin.getY() + 1; }

        public List<Tile> tiles() {
            List<Tile> out = new ArrayList<>();
            int xs = authoredMax.getX() + 1, zs = authoredMax.getZ() + 1;
            int i = 0;
            for (int x0 = authoredMin.getX(); x0 < xs; x0 += TILE) {
                for (int z0 = authoredMin.getZ(); z0 < zs; z0 += TILE) {
                    out.add(new Tile(this, i, Identifier.fromNamespaceAndPath("moreminecrafts", String.format("st11/%s/tile_%02d", id, i)),
                            new BlockPos(x0, authoredMin.getY(), z0), new Vec3i(Math.min(TILE, xs - x0), height(), Math.min(TILE, zs - z0))));
                    i++;
                }
            }
            return List.copyOf(out);
        }

        public Tile tile(int index) { return tiles().get(index); }
    }

    public record Tile(Def def, int index, Identifier template, BlockPos authoredMin, Vec3i size) {
        public BlockPos placementOrigin(BlockPos ground) { return ground.offset(authoredMin); }
        /** Rotation pivot that makes this tile rotate about authored (0, 0, 0), like every other tile. */
        public BlockPos pivot() { return BlockPos.ZERO.subtract(authoredMin); }
    }

    /**
     * Adoption order of the owner decision (ST11_VARIANTS_2026-12-16): D G B A E C H I. Bounds = manifest
     * authored_bounds, entrance = manifest markers.entrance (a GameTest checks both).
     */
    public static final List<Def> DEFS = List.of(
            new Def("st11_basalt_hamlet", 'D', new BlockPos(-45, -12, -60), new BlockPos(45, 68, 50), true, new BlockPos(0, 2, 46)),
            new Def("st11_penal_galley", 'G', new BlockPos(-58, -6, -18), new BlockPos(56, 40, 25), false, new BlockPos(0, 2, 24)),
            new Def("st11_ossuary", 'B', new BlockPos(-28, -10, -69), new BlockPos(31, 45, 95), false, new BlockPos(0, 1, 95)),
            new Def("st11_chainhold", 'A', new BlockPos(-35, -12, -35), new BlockPos(35, 70, 93), true, new BlockPos(0, 2, 92)),
            new Def("st11_beacon_harbor", 'E', new BlockPos(-52, -12, -53), new BlockPos(52, 67, 96), true, new BlockPos(-14, 2, 96)),
            new Def("st11_forgeworks", 'C', new BlockPos(-44, -12, -46), new BlockPos(37, 52, 74), true, new BlockPos(-41, 4, 74)),
            new Def("st11_barter_exchange", 'H', new BlockPos(-29, -12, -27), new BlockPos(29, 37, 30), true, new BlockPos(0, 3, 17)),
            new Def("st11_scriptorium_abbey", 'I', new BlockPos(-29, -12, -34), new BlockPos(21, 47, 22), true, new BlockPos(2, 3, 13)));

    /** Entrance check: cells 1..ENTRANCE_DEPTH blocks out (+z authored) from the marker, feet level to ENTRANCE_HEIGHT above. */
    public static final int ENTRANCE_DEPTH = 3, ENTRANCE_HEIGHT = 2;

    /** The authored cells the entrance check looks at, before excluding the template's own cells. */
    public static List<BlockPos> entranceCells(Def def) {
        List<BlockPos> out = new ArrayList<>();
        for (int d = 1; d <= ENTRANCE_DEPTH; d++)
            for (int h = 0; h <= ENTRANCE_HEIGHT; h++) out.add(def.entrance().offset(0, h, d));
        return out;
    }

    public static Def def(String id) {
        for (Def d : DEFS) if (d.id().equals(id)) return d;
        throw new IllegalArgumentException("unknown ST-11 final build " + id);
    }

    public static boolean known(String id) {
        return DEFS.stream().anyMatch(d -> d.id().equals(id));
    }

    public static Rotation rotation(int index) { return Rotation.values()[index]; }

    public static BlockPos worldPos(BlockPos authored, BlockPos ground, Rotation rotation) {
        return StructureTemplate.transform(authored, Mirror.NONE, rotation, BlockPos.ZERO).offset(ground);
    }

    /** The template box rotated and placed; with supports its floor is lowered to {@code supportMinY}. */
    public static BoundingBox completionBox(Def def, BlockPos ground, Rotation rotation, int supportMinY) {
        BoundingBox box = BoundingBox.fromCorners(worldPos(def.authoredMin(), ground, rotation), worldPos(def.authoredMax(), ground, rotation));
        if (!def.extendSupports()) return box;
        return new BoundingBox(box.minX(), Math.min(box.minY(), supportMinY), box.minZ(), box.maxX(), box.maxY(), box.maxZ());
    }

    // ------------------------------------------------------------------ template-derived data (cached per manager)

    /** One non-air template cell of the bottom layer that is a full block: a support column (local tile x/z). */
    public record Support(int localX, int localZ, BlockState state) {}

    private static final Map<StructureTemplateManager, Map<String, St11SiteEvaluator.Shape>> SHAPES =
            Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<StructureTemplate, List<Support>> SUPPORTS = Collections.synchronizedMap(new WeakHashMap<>());

    /**
     * The 8x8 height grid of a build, computed from its tiles (same definition as the manifest's {@code height_grid}:
     * cell = highest authored non-air y in the cell, at least 0; -1 when the cell has no block). Derived only from the
     * immutable templates, so the cache never changes a result.
     */
    public static St11SiteEvaluator.Shape shape(Def def, StructureTemplateManager templates) {
        Map<String, St11SiteEvaluator.Shape> perManager = SHAPES.computeIfAbsent(templates, k -> new java.util.concurrent.ConcurrentHashMap<>());
        return perManager.computeIfAbsent(def.id(), id -> computeShape(def, templates));
    }

    private static St11SiteEvaluator.Shape computeShape(Def def, StructureTemplateManager templates) {
        int cell = St11SiteEvaluator.CELL;
        int x0 = def.authoredMin().getX(), z0 = def.authoredMin().getZ();
        int nu = Math.ceilDiv(def.authoredMax().getX() - x0 + 1, cell), nv = Math.ceilDiv(def.authoredMax().getZ() - z0 + 1, cell);
        int[][] need = new int[nv][nu];
        for (int[] row : need) java.util.Arrays.fill(row, -1);
        java.util.Set<BlockPos> entranceCells = new java.util.LinkedHashSet<>(entranceCells(def));
        for (Tile tile : def.tiles()) {
            StructureTemplate template = templates.get(tile.template())
                    .orElseThrow(() -> new IllegalStateException("missing ST-11 template " + tile.template()));
            forEachBlock(template, (pos, state) -> {
                int ax = pos.getX() + tile.authoredMin().getX(), ay = pos.getY() + tile.authoredMin().getY(), az = pos.getZ() + tile.authoredMin().getZ();
                // a cell the template fills (a block, or explicit air that carves terrain) is not terrain at the entrance
                if (!state.is(net.minecraft.world.level.block.Blocks.STRUCTURE_BLOCK)) entranceCells.remove(new BlockPos(ax, ay, az));
                if (state.isAir()) return;
                int u = (ax - x0) / cell, v = (az - z0) / cell;
                need[v][u] = Math.max(need[v][u], Math.max(ay, 0));
            });
        }
        int[] entrance = new int[entranceCells.size() * 3];
        int i = 0;
        for (BlockPos p : entranceCells) { entrance[i++] = p.getX(); entrance[i++] = p.getY(); entrance[i++] = p.getZ(); }
        return new St11SiteEvaluator.Shape(def.id(), x0, z0, need, def.authoredMin().getX(), def.authoredMax().getX(),
                def.authoredMin().getZ(), def.authoredMax().getZ(), entrance);
    }

    /** Full-block cells of a tile's bottom layer (template y 0 = the build's authored min y). */
    public static List<Support> supports(StructureTemplate template) {
        List<Support> cached = SUPPORTS.get(template);
        if (cached != null) return cached;
        List<Support> out = new ArrayList<>();
        forEachBlock(template, (pos, state) -> {
            if (pos.getY() == 0 && !state.isAir() && state.getFluidState().isEmpty()
                    && state.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO)) {
                out.add(new Support(pos.getX(), pos.getZ(), state));
            }
        });
        List<Support> result = List.copyOf(out);
        SUPPORTS.put(template, result);
        return result;
    }

    /** A template cell: local position, state as authored, block entity data (null when none). */
    public record TemplateCell(BlockPos local, BlockState state, CompoundTag nbt) {}

    private static final Map<StructureTemplate, List<TemplateCell>> CELLS = Collections.synchronizedMap(new WeakHashMap<>());

    /** Every cell of a tile template (explicit air included, structure blocks left out), cached per template. */
    public static List<TemplateCell> cells(StructureTemplate template) {
        List<TemplateCell> cached = CELLS.get(template);
        if (cached != null) return cached;
        CompoundTag tag = template.save(new CompoundTag());
        ListTag paletteTag = tag.getListOrEmpty("palette");
        if (paletteTag.isEmpty()) paletteTag = tag.getListOrEmpty("palettes").getListOrEmpty(0);
        List<BlockState> palette = new ArrayList<>(paletteTag.size());
        for (int i = 0; i < paletteTag.size(); i++) palette.add(NbtUtils.readBlockState(BuiltInRegistries.BLOCK, paletteTag.getCompoundOrEmpty(i)));
        ListTag blocks = tag.getListOrEmpty("blocks");
        List<TemplateCell> out = new ArrayList<>(blocks.size());
        for (int i = 0; i < blocks.size(); i++) {
            CompoundTag b = blocks.getCompoundOrEmpty(i);
            ListTag p = b.getListOrEmpty("pos");
            BlockState state = palette.get(b.getIntOr("state", 0));
            if (state.is(net.minecraft.world.level.block.Blocks.STRUCTURE_BLOCK)) continue;
            CompoundTag nbt = b.getCompound("nbt").orElse(null);
            out.add(new TemplateCell(new BlockPos(p.getIntOr(0, 0), p.getIntOr(1, 0), p.getIntOr(2, 0)), state, nbt));
        }
        List<TemplateCell> result = List.copyOf(out);
        CELLS.put(template, result);
        return result;
    }

    /** Every block entry of a template's (single) palette, read back through the template's own save format. */
    public static void forEachBlock(StructureTemplate template, java.util.function.BiConsumer<BlockPos, BlockState> action) {
        CompoundTag tag = template.save(new CompoundTag());
        ListTag paletteTag = tag.getListOrEmpty("palette");
        if (paletteTag.isEmpty()) paletteTag = tag.getListOrEmpty("palettes").getListOrEmpty(0);
        List<BlockState> palette = new ArrayList<>(paletteTag.size());
        for (int i = 0; i < paletteTag.size(); i++) palette.add(NbtUtils.readBlockState(BuiltInRegistries.BLOCK, paletteTag.getCompoundOrEmpty(i)));
        ListTag blocks = tag.getListOrEmpty("blocks");
        for (int i = 0; i < blocks.size(); i++) {
            CompoundTag b = blocks.getCompoundOrEmpty(i);
            ListTag p = b.getListOrEmpty("pos");
            action.accept(new BlockPos(p.getIntOr(0, 0), p.getIntOr(1, 0), p.getIntOr(2, 0)), palette.get(b.getIntOr("state", 0)));
        }
    }
}
