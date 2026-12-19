package dev.itzgamesgd.moreminecrafts.st11;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.itzgamesgd.moreminecrafts.st11.worldgen.St11Layout;
import dev.itzgamesgd.moreminecrafts.st11.worldgen.St11LavaPiece;
import dev.itzgamesgd.moreminecrafts.st11.worldgen.St11LavaStructure;
import dev.itzgamesgd.moreminecrafts.st11.worldgen.St11SiteEvaluator;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.phys.AABB;

/**
 * ST-11 natural placement checks (probe and client capture): locate starts through the vanilla path, generate their
 * chunks, and compare them with the tiles, the site rule and the manifest.
 */
public final class St11NaturalCheck {
    private St11NaturalCheck() {}

    /** A natural start. {@code method}: how it was found (vanilla locate, or the set's placement grid when locate gave none). */
    public record Found(String id, ChunkPos chunk, BlockPos ground, Rotation rotation, int pieces, BoundingBox box, BlockPos origin, String method) {}

    static long key(ChunkPos c) { return ((long) c.x() << 32) ^ (c.z() & 0xFFFFFFFFL); }

    static Found found(String id, StructureStart start, BlockPos origin, String method) {
        St11LavaPiece first = St11WorldgenCheck.firstPiece(start);
        return new Found(id, start.getChunkPos(), first.ground(), first.getRotation(), start.getPieces().size(), piecesBox(start), origin, method);
    }

    /** The box of the pieces (the start box is widened by St11LavaStructure.adjustBoundingBox for the repair pass). */
    static BoundingBox piecesBox(StructureStart start) {
        return BoundingBox.encapsulatingBoxes(start.getPieces().stream().map(p -> p.getBoundingBox()).toList()).orElseThrow();
    }

    /**
     * Up to {@code max} distinct starts of one build: {@code findNearestMapStructure} from each origin (radius in
     * placement cells), each result checked against the chunk's real start.
     */
    public static List<Found> locate(ServerLevel level, St11Layout.Def def, List<BlockPos> origins, int max, int radius, Set<Long> seen) {
        Holder<Structure> holder = St11WorldgenCheck.structure(level, def.id());
        List<Found> out = new ArrayList<>();
        for (BlockPos origin : origins) {
            if (out.size() >= max) break;
            BlockPos at = level.findNearestMapStructure(HolderSet.direct(holder), origin, radius, false);
            if (at == null) continue;
            ChunkPos cp = ChunkPos.containing(at);
            StructureStart start = level.getChunk(cp.x(), cp.z(), ChunkStatus.STRUCTURE_STARTS).getStartForStructure(holder.value());
            if (start == null || !start.isValid() || !seen.add(key(cp))) continue;
            out.add(found(def.id(), start, origin, "locate"));
        }
        return out;
    }

    /** Fallback: walk the set's placement chunks outward from {@code origin} and read the real starts (no world edits). */
    public static List<Found> scanGrid(ServerLevel level, St11Layout.Def def, RandomSpreadStructurePlacement placement, BlockPos origin,
            int rings, int max, Set<Long> seen) {
        Holder<Structure> holder = St11WorldgenCheck.structure(level, def.id());
        List<Found> out = new ArrayList<>();
        int s = placement.spacing();
        int gx = Math.floorDiv(origin.getX() >> 4, s), gz = Math.floorDiv(origin.getZ() >> 4, s);
        for (int r = 0; r <= rings && out.size() < max; r++) {
            for (int i = -r; i <= r && out.size() < max; i++) for (int j = -r; j <= r && out.size() < max; j++) {
                if (Math.max(Math.abs(i), Math.abs(j)) != r) continue;
                ChunkPos cp = placement.getPotentialStructureChunk(level.getSeed(), (gx + i) * s, (gz + j) * s);
                StructureStart start = level.getChunk(cp.x(), cp.z(), ChunkStatus.STRUCTURE_STARTS).getStartForStructure(holder.value());
                if (start == null || !start.isValid() || !seen.add(key(cp))) continue;
                out.add(found(def.id(), start, origin, "placement grid scan (locate found none)"));
            }
        }
        return out;
    }

    public static void generateFull(ServerLevel level, BoundingBox box) {
        for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++)
            for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) level.getChunk(cx, cz, ChunkStatus.FULL);
    }

    /** Checks 1-5, 7, 8 (blocks, site rule on the original terrain, ceiling, entrance, supports, overlaps, fire risk). */
    public static Map<String, Object> verify(ServerLevel level, Found f, St11WorldgenCheck.Build build, JsonObject entry) {
        Map<String, Object> r = new LinkedHashMap<>();
        St11Layout.Def def = build.def();
        Rotation rot = f.rotation();
        BoundingBox expectedBox = St11Layout.completionBox(def, f.ground(), rot, level.getMinY() + St11Layout.SUPPORT_FLOOR_ABOVE_MIN_Y);
        r.put("box_matches_layout", f.box().equals(expectedBox));
        r.put("ground_y", f.ground().getY());
        long t0 = System.nanoTime();
        generateFull(level, f.box());
        r.put("full_chunk_seconds", (System.nanoTime() - t0) / 1e9);

        // 1. cells
        int nonAirMismatch = 0, airMismatch = 0;
        Map<String, Integer> airReplacedBy = new LinkedHashMap<>();
        Map<String, Integer> nonAirReplacedBy = new LinkedHashMap<>();
        List<String> samples = new ArrayList<>();
        Set<BlockPos> templateNonAir = new HashSet<>();
        Set<BlockPos> templateAll = new HashSet<>();
        for (St11WorldgenCheck.Cell c : build.cells()) {
            BlockPos w = St11Layout.worldPos(c.authored(), f.ground(), rot);
            templateAll.add(w);
            if (!c.state().isAir()) templateNonAir.add(w);
            BlockState expected = c.state().rotate(rot);
            BlockState actual = level.getBlockState(w);
            if (actual.equals(expected)) continue;
            String name = BuiltInRegistries.BLOCK.getKey(actual.getBlock()).toString();
            if (expected.isAir()) {
                airMismatch++;
                airReplacedBy.merge(name, 1, Integer::sum);
            } else {
                nonAirMismatch++;
                nonAirReplacedBy.merge(BuiltInRegistries.BLOCK.getKey(expected.getBlock()) + " -> " + name, 1, Integer::sum);
                if (samples.size() < 12) samples.add(c.authored().toShortString() + " -> " + w.toShortString() + " expected " + expected + " actual " + actual);
            }
        }
        r.put("cells_checked", build.cells().size());
        r.put("non_air_mismatch", nonAirMismatch);
        r.put("non_air_replaced", nonAirReplacedBy);
        r.put("air_mismatch", airMismatch);
        r.put("air_replaced_by", airReplacedBy);
        r.put("mismatch_samples", samples);

        // 2-3. site rule on the original (pre-generation) terrain, and the ceiling in the generated world
        St11SiteEvaluator.Shape shape = St11Layout.shape(def, level.getStructureTemplateManager());
        var gen = level.getChunkSource().getGenerator();
        var rs = level.getChunkSource().randomState();
        St11SiteEvaluator.Evaluation e = St11SiteEvaluator.evaluate(shape, rot.ordinal(), f.ground().getX(), f.ground().getZ(),
                (x, z) -> St11LavaStructure.column(gen.getBaseColumn(x, z, level, rs)));
        r.put("original_open_lava_share", e.occupied() == 0 ? 0 : Math.round(e.openLava() * 10000.0 / e.occupied()) / 10000.0);
        r.put("original_rule_pass", e.pass());
        r.put("original_ceiling_ok", e.ceilingOk());
        r.put("original_entrance_open", St11SiteEvaluator.entranceOpen(shape, rot.ordinal(), f.ground().getX(), f.ground().getZ(),
                (x, z) -> St11LavaStructure.column(gen.getBaseColumn(x, z, level, rs))));
        // 3. The owner rule (decision 5.2) is about the terrain: every occupied cell must have 2 air blocks between the
        // build's top and the cave ceiling on the terrain the site was chosen on (original_ceiling_ok, asserted).
        // After generation, blocks that are not the build right above its top (land of a land cell, basalt columns,
        // fungi, a fortress) are counted per cell and listed by block (reported, not asserted).
        int ceilingFail = 0, aboveTop = 0;
        List<String> ceilingSamples = new ArrayList<>();
        Map<String, Integer> aboveTopBy = new LinkedHashMap<>();
        int[][] need = shape.needCopy();
        for (int v = 0; v < need.length; v++) for (int u = 0; u < need[v].length; u++) {
            if (need[v][u] < 0) continue;
            int ax = shape.x0() + u * 8 + 4, az = shape.z0() + v * 8 + 4;
            BlockPos top = St11Layout.worldPos(new BlockPos(ax, need[v][u], az), f.ground(), rot);
            boolean blockedCell = false;
            for (int dy = 1; dy <= St11SiteEvaluator.CEILING_CLEARANCE; dy++) {
                BlockState st = level.getBlockState(top.above(dy));
                if (!st.isAir() && !templateNonAir.contains(top.above(dy))) {
                    aboveTop++;
                    blockedCell = true;
                    aboveTopBy.merge(BuiltInRegistries.BLOCK.getKey(st.getBlock()).toString(), 1, Integer::sum);
                    if (ceilingSamples.size() < 8) ceilingSamples.add(top.above(dy).toShortString() + " " + st);
                }
            }
            if (blockedCell) ceilingFail++;
        }
        r.put("cells_with_non_build_blocks_above_top", ceilingFail);
        r.put("above_top_non_build_blocks", aboveTop);
        r.put("above_top_non_build_by_block", aboveTopBy);
        r.put("above_top_samples", ceilingSamples);

        // 4. entrance: 3 blocks outward (+z authored) from the marker, feet level to two above; terrain only
        JsonArray m = entry.getAsJsonObject("markers").getAsJsonArray("entrance");
        BlockPos entrance = St11WorldgenCheck.pos(m);
        int blocked = 0;
        Map<String, Integer> blockedBy = new LinkedHashMap<>();
        // cause per blocking cell: original_terrain = solid in the noise terrain (getBaseColumn: what the site rule can
        // see); fortress = inside a piece of a fortress or bastion; later_feature = anything else placed afterwards
        Map<String, Integer> blockedCause = new LinkedHashMap<>();
        List<String> blockedSamples = new ArrayList<>();
        for (int d = 1; d <= 3; d++) for (int h = 0; h <= 2; h++) {
            BlockPos w = St11Layout.worldPos(entrance.offset(0, h, d), f.ground(), rot);
            BlockState s = level.getBlockState(w);
            if (s.isAir() || s.getFluidState().is(FluidTags.LAVA) || templateNonAir.contains(w)) continue;
            blocked++;
            String name = BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString();
            blockedBy.merge(name, 1, Integer::sum);
            BlockState base = gen.getBaseColumn(w.getX(), w.getZ(), level, rs).getBlock(w.getY());
            String cause = !(base.isAir() || base.getFluidState().is(FluidTags.LAVA)) ? "original_terrain"
                    : inComplexPiece(level, w) ? "fortress" : "later_feature";
            blockedCause.merge(cause, 1, Integer::sum);
            if (blockedSamples.size() < 9) blockedSamples.add(w.toShortString() + " " + name + " " + cause);
        }
        r.put("entrance_marker", entrance.toShortString());
        r.put("entrance_terrain_blocks", blocked);
        r.put("entrance_blocked", blocked > 0);
        r.put("entrance_blocked_by", blockedBy);
        r.put("entrance_blocked_cause", blockedCause);
        r.put("entrance_blocked_samples", blockedSamples);

        // 5. supports
        r.putAll(supports(level, f, build));

        // 7. overlaps
        r.put("st11_overlaps", overlaps(level, f));
        r.put("nether_complex_overlaps", complexOverlaps(level, f.box()));

        // 8. fire risk
        r.putAll(fireRisk(level, f, templateNonAir));
        return r;
    }

    /** Supports: six builds continue every bottom full block to the lava floor; G and B add nothing below. */
    static Map<String, Object> supports(ServerLevel level, Found f, St11WorldgenCheck.Build build) {
        Map<String, Object> r = new LinkedHashMap<>();
        St11Layout.Def def = build.def();
        int floor = level.getMinY() + St11Layout.SUPPORT_FLOOR_ABOVE_MIN_Y;
        int bottom = def.authoredMin().getY();
        int columns = 0, grounded = 0, atLimit = 0, floating = 0, sameBelow = 0;
        long blocksAdded = 0;
        List<String> floatingSamples = new ArrayList<>();
        for (St11WorldgenCheck.Cell c : build.cells()) {
            if (c.authored().getY() != bottom || c.state().isAir()) continue;
            BlockPos top = St11Layout.worldPos(c.authored(), f.ground(), f.rotation());
            BlockState placed = c.state().rotate(f.rotation());
            boolean full = c.state().getFluidState().isEmpty()
                    && c.state().isCollisionShapeFullBlock(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
            if (!def.extendSupports()) {
                if (level.getBlockState(top.below()).equals(placed)) sameBelow++;
                continue;
            }
            if (!full) continue;
            columns++;
            int y = top.getY() - 1;
            while (y >= floor && level.getBlockState(new BlockPos(top.getX(), y, top.getZ())).equals(placed)) { y--; blocksAdded++; }
            BlockState below = level.getBlockState(new BlockPos(top.getX(), y, top.getZ()));
            boolean open = below.isAir() || below.getFluidState().is(FluidTags.LAVA);
            if (!open) grounded++;
            else if (y < floor) atLimit++;
            else {
                floating++;
                if (floatingSamples.size() < 8) floatingSamples.add(top.getX() + "," + y + "," + top.getZ() + " " + below);
            }
        }
        r.put("supports_extended", def.extendSupports());
        if (def.extendSupports()) {
            r.put("support_columns", columns);
            r.put("support_columns_on_floor", grounded);
            r.put("support_columns_stopped_at_limit", atLimit);
            r.put("support_columns_floating", floating);
            r.put("support_blocks_added", blocksAdded);
            r.put("support_floating_samples", floatingSamples);
        } else {
            r.put("bottom_cells_with_same_block_below", sameBelow);
            r.put("box_min_y", f.box().minY());
            r.put("box_min_y_is_authored_bottom", f.box().minY() == f.ground().getY() + bottom);
        }
        return r;
    }

    /** Other ST-11 starts whose boxes intersect this one (references in this start's chunks). */
    static List<String> overlaps(ServerLevel level, Found f) {
        Set<String> out = new LinkedHashSet<>();
        for (St11Layout.Def d : St11Layout.DEFS) {
            Structure s = St11WorldgenCheck.structure(level, d.id()).value();
            Set<Long> starts = new LinkedHashSet<>();
            for (int cx = f.box().minX() >> 4; cx <= f.box().maxX() >> 4; cx++)
                for (int cz = f.box().minZ() >> 4; cz <= f.box().maxZ() >> 4; cz++) {
                    ChunkAccess chunk = level.getChunk(cx, cz, ChunkStatus.FULL);
                    starts.addAll(chunk.getReferencesForStructure(s));
                }
            for (long k : starts) {
                ChunkPos cp = new ChunkPos(ChunkPos.getX(k), ChunkPos.getZ(k));
                if (cp.equals(f.chunk())) continue;
                StructureStart st = level.getChunk(cp.x(), cp.z(), ChunkStatus.STRUCTURE_STARTS).getStartForStructure(s);
                if (st != null && st.isValid() && piecesBox(st).intersects(f.box())) out.add(d.id() + "@" + cp.x() + "," + cp.z() + " " + piecesBox(st));
            }
        }
        return new ArrayList<>(out);
    }

    /** Fortress and bastion starts whose boxes intersect (report only). */
    /** True when {@code pos} lies inside a piece of a fortress or bastion referenced by its chunk. */
    static boolean inComplexPiece(ServerLevel level, BlockPos pos) {
        var reg = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        ChunkAccess chunk = level.getChunk(pos.getX() >> 4, pos.getZ() >> 4, ChunkStatus.FULL);
        for (var key : List.of(BuiltinStructures.FORTRESS, BuiltinStructures.BASTION_REMNANT)) {
            Structure s = reg.getOrThrow(key).value();
            for (long k : chunk.getReferencesForStructure(s)) {
                StructureStart st = level.getChunk(ChunkPos.getX(k), ChunkPos.getZ(k), ChunkStatus.STRUCTURE_STARTS).getStartForStructure(s);
                if (st == null || !st.isValid()) continue;
                for (var piece : st.getPieces()) if (piece.getBoundingBox().isInside(pos)) return true;
            }
        }
        return false;
    }

    static List<String> complexOverlaps(ServerLevel level, BoundingBox box) {
        List<String> out = new ArrayList<>();
        var reg = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        for (var key : List.of(BuiltinStructures.FORTRESS, BuiltinStructures.BASTION_REMNANT)) {
            Structure s = reg.getOrThrow(key).value();
            Set<Long> starts = new LinkedHashSet<>();
            for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++)
                for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) starts.addAll(level.getChunk(cx, cz, ChunkStatus.FULL).getReferencesForStructure(s));
            for (long k : starts) {
                ChunkPos cp = new ChunkPos(ChunkPos.getX(k), ChunkPos.getZ(k));
                StructureStart st = level.getChunk(cp.x(), cp.z(), ChunkStatus.STRUCTURE_STARTS).getStartForStructure(s);
                if (st != null && st.isValid() && st.getBoundingBox().intersects(box)) out.add(key.identifier().getPath() + "@" + cp.x() + "," + cp.z());
            }
        }
        return out;
    }

    /**
     * Fire risk (report only): structure blocks that lava can set alight ({@code ignitedByLava}) with world lava within
     * 1 block horizontally and 0-3 blocks below them (lava's random tick reaches up to 3 blocks up).
     */
    static Map<String, Object> fireRisk(ServerLevel level, Found f, Set<BlockPos> templateNonAir) {
        int flammable = 0, exposed = 0;
        Map<String, Integer> kinds = new LinkedHashMap<>();
        for (BlockPos p : templateNonAir) {
            BlockState s = level.getBlockState(p);
            if (!s.ignitedByLava()) continue;
            flammable++;
            boolean near = false;
            for (int dx = -1; dx <= 1 && !near; dx++) for (int dz = -1; dz <= 1 && !near; dz++) for (int dy = 0; dy <= 3 && !near; dy++) {
                BlockPos q = p.offset(dx, -dy, dz);
                if (templateNonAir.contains(q)) continue;
                if (level.getFluidState(q).is(FluidTags.LAVA)) near = true;
            }
            if (near) {
                exposed++;
                kinds.merge(BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString(), 1, Integer::sum);
            }
        }
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("flammable_blocks", flammable);
        r.put("flammable_near_world_lava", exposed);
        r.put("flammable_near_world_lava_by_block", kinds);
        return r;
    }

    static double boxDistance(BoundingBox b, BlockPos p) {
        int dx = Math.max(0, Math.max(b.minX() - p.getX(), p.getX() - b.maxX()));
        int dy = Math.max(0, Math.max(b.minY() - p.getY(), p.getY() - b.maxY()));
        int dz = Math.max(0, Math.max(b.minZ() - p.getZ(), p.getZ() - b.maxZ()));
        return Math.sqrt(dx * (double) dx + dy * (double) dy + dz * (double) dz);
    }

    /** Pieces boxes of the other ST-11 starts referenced in the chunks within {@code margin} blocks of this start. */
    static List<BoundingBox> neighbourPieces(ServerLevel level, Found f, int margin) {
        List<BoundingBox> out = new ArrayList<>();
        BoundingBox wide = f.box().inflatedBy(margin, 0, margin);
        for (St11Layout.Def d : St11Layout.DEFS) {
            Structure s = St11WorldgenCheck.structure(level, d.id()).value();
            Set<Long> starts = new LinkedHashSet<>();
            for (int cx = wide.minX() >> 4; cx <= wide.maxX() >> 4; cx++)
                for (int cz = wide.minZ() >> 4; cz <= wide.maxZ() >> 4; cz++)
                    starts.addAll(level.getChunk(cx, cz, ChunkStatus.STRUCTURE_REFERENCES).getReferencesForStructure(s));
            for (long k : starts) {
                ChunkPos cp = new ChunkPos(ChunkPos.getX(k), ChunkPos.getZ(k));
                if (cp.equals(f.chunk())) continue;
                StructureStart st = level.getChunk(cp.x(), cp.z(), ChunkStatus.STRUCTURE_STARTS).getStartForStructure(s);
                if (st != null && st.isValid() && piecesBox(st).intersects(wide)) out.add(piecesBox(st));
            }
        }
        return out;
    }

    /** Check 6, after entities are loaded: chests and tables, guards (kind, count, no duplicates). */
    public static Map<String, Object> contents(ServerLevel level, Found f, JsonObject entry) {
        Map<String, Object> r = new LinkedHashMap<>();
        Map<BlockPos, String> expectedChests = new HashMap<>();
        for (var e : St11WorldgenCheck.manifestChests(entry).entrySet()) expectedChests.put(St11Layout.worldPos(e.getKey(), f.ground(), f.rotation()), e.getValue());
        int chestsOk = 0;
        List<String> chestProblems = new ArrayList<>();
        for (var e : expectedChests.entrySet()) {
            BlockEntity be = level.getBlockEntity(e.getKey());
            String table = be instanceof RandomizableContainerBlockEntity c && c.getLootTable() != null ? c.getLootTable().identifier().toString() : null;
            if (e.getValue().equals(table)) chestsOk++;
            else chestProblems.add(e.getKey().toShortString() + " expected " + e.getValue() + " got " + table);
        }
        r.put("chests_expected", expectedChests.size());
        r.put("chests_ok", chestsOk);
        r.put("chest_problems", chestProblems);
        Map<String, Integer> expectedGuards = new LinkedHashMap<>();
        for (String type : St11WorldgenCheck.manifestGuards(entry).values()) expectedGuards.merge(type, 1, Integer::sum);
        Map<String, Integer> guards = new LinkedHashMap<>();
        Set<java.util.UUID> ids = new HashSet<>();
        int duplicates = 0;
        BoundingBox b = f.box();
        AABB area = new AABB(b.minX(), b.minY(), b.minZ(), b.maxX() + 1, b.maxY() + 1, b.maxZ() + 1);
        // the build's guards are persistent (PersistenceRequired); natural spawns of the same kind (striders on the
        // lava sea) are not, and are listed separately
        Map<String, Integer> natural = new LinkedHashMap<>();
        // other ST-11 builds near this one (pieces within 48 blocks): their guards can walk into this box, so a guard
        // counts for the build whose pieces are nearest to it
        List<BoundingBox> others = neighbourPieces(level, f, 48);
        Map<String, Integer> neighbours = new LinkedHashMap<>();
        List<String> guardSamples = new ArrayList<>();
        for (Entity e : level.getEntitiesOfClass(Entity.class, area, e -> expectedGuards.containsKey(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString()))) {
            String type = BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString();
            if (e instanceof net.minecraft.world.entity.Mob mob && !mob.isPersistenceRequired()) {
                natural.merge(type, 1, Integer::sum);
                continue;
            }
            BlockPos at = e.blockPosition();
            double own = boxDistance(b, at);
            boolean theirs = others.stream().anyMatch(o -> boxDistance(o, at) < own);
            guardSamples.add(type + " " + at.toShortString() + (theirs ? " nearer a neighbour" : ""));
            if (theirs) {
                neighbours.merge(type, 1, Integer::sum);
                continue;
            }
            if (!ids.add(e.getUUID())) duplicates++;
            guards.merge(type, 1, Integer::sum);
        }
        r.put("neighbour_st11_pieces_within_48", others.stream().map(BoundingBox::toString).toList());
        r.put("guards_nearer_a_neighbour", neighbours);
        r.put("guard_samples", guardSamples);
        r.put("guards_expected", expectedGuards);
        r.put("guards_found", guards);
        r.put("non_persistent_same_kind", natural);
        r.put("guards_match", guards.equals(expectedGuards));
        r.put("guard_duplicates", duplicates);
        return r;
    }
}
