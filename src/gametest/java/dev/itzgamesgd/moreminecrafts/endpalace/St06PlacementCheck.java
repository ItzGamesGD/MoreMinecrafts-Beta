package dev.itzgamesgd.moreminecrafts.endpalace;

import dev.itzgamesgd.moreminecrafts.endpalace.worldgen.St06SkyPalaceLayout;
import dev.itzgamesgd.moreminecrafts.endpalace.worldgen.St06SkyPalacePiece;
import dev.itzgamesgd.moreminecrafts.endpalace.worldgen.St06Worldgen;
import java.util.ArrayList;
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
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

/** ST-06 validation helpers shared by the GameTests, the natural placement probe and the client capture. */
public final class St06PlacementCheck {
    private St06PlacementCheck() {}

    /** Every block type in the owner export (plus explicit interior air). Anything else would make the totals fail. */
    public static final List<String> BLOCK_IDS = List.of("air", "end_stone", "end_stone_bricks", "purpur_block", "purpur_pillar",
            "purpur_stairs", "purpur_slab", "obsidian", "purple_stained_glass", "iron_chain", "lantern", "end_rod",
            "purple_wall_banner", "black_wall_banner");

    /** Looked up by id (26.3 keeps dyed blocks out of named {@code Blocks} fields); a missing id fails loudly. */
    public static List<Block> blocks() {
        List<Block> out = new ArrayList<>();
        for (String id : BLOCK_IDS) {
            out.add(BuiltInRegistries.BLOCK.getOptional(Identifier.withDefaultNamespace(id))
                    .orElseThrow(() -> new IllegalStateException("26.3 has no block minecraft:" + id)));
        }
        return out;
    }

    public record Cell(BlockPos authored, BlockState state, boolean bannerEntity) {}

    public static List<Cell> authoredCells(StructureTemplateManager templates) {
        List<Cell> cells = new ArrayList<>(St06SkyPalaceLayout.TEMPLATE_CELLS);
        for (St06SkyPalaceLayout.Tile tile : St06SkyPalaceLayout.TILES) {
            StructureTemplate template = templates.get(tile.template())
                    .orElseThrow(() -> new IllegalStateException("missing ST-06 template " + tile.template()));
            if (!template.getSize().equals(tile.size())) {
                throw new IllegalStateException(tile.template() + " size " + template.getSize() + " != " + tile.size());
            }
            for (Block block : blocks()) {
                for (StructureTemplate.StructureBlockInfo info : template.filterBlocks(BlockPos.ZERO, new StructurePlaceSettings(), block)) {
                    boolean banner = info.nbt() != null && "minecraft:banner".equals(info.nbt().getStringOr("id", ""));
                    cells.add(new Cell(info.pos().offset(tile.authoredMin()), info.state(), banner));
                }
            }
        }
        return cells;
    }

    public static Holder<Structure> palace(ServerLevel level) {
        return level.registryAccess().lookupOrThrow(Registries.STRUCTURE).get(St06Worldgen.STRUCTURE_ID).orElseThrow();
    }

    /** A natural start found through the vanilla locate path. */
    public record Found(ChunkPos chunk, BlockPos ground, Rotation rotation, int pieces, BoundingBox box, BlockPos origin) {}

    public static List<Found> locate(ServerLevel level, List<BlockPos> origins, int max) {
        Holder<Structure> palace = palace(level);
        List<Found> out = new ArrayList<>();
        Set<Long> seen = new LinkedHashSet<>();
        for (BlockPos origin : origins) {
            if (out.size() >= max) break;
            BlockPos found = level.findNearestMapStructure(HolderSet.direct(palace), origin, 100, false);
            if (found == null) continue;
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                int cx = (found.getX() >> 4) + dx, cz = (found.getZ() >> 4) + dz;
                StructureStart start = level.getChunk(cx, cz, ChunkStatus.STRUCTURE_STARTS).getStartForStructure(palace.value());
                if (start == null || !start.isValid() || !seen.add(((long) cx << 32) ^ (cz & 0xFFFFFFFFL))) continue;
                St06SkyPalacePiece first = (St06SkyPalacePiece) start.getPieces().getFirst();
                out.add(new Found(new ChunkPos(cx, cz), first.ground(), first.getRotation(), start.getPieces().size(),
                        start.getBoundingBox(), origin));
            }
        }
        return out;
    }

    /** Generates every chunk of the palace (FULL) and compares each template cell with the world. */
    public static Map<String, Object> verify(ServerLevel level, Found found, List<Cell> cells) {
        Map<String, Object> r = new LinkedHashMap<>();
        BoundingBox box = St06SkyPalaceLayout.completionBox(found.ground(), found.rotation());
        long t0 = System.nanoTime();
        for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++)
            for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) level.getChunk(cx, cz, ChunkStatus.FULL);
        r.put("full_chunk_seconds", (System.nanoTime() - t0) / 1e9);
        int checked = 0, nonAirMismatch = 0, airMismatch = 0, banners = 0;
        List<String> samples = new ArrayList<>();
        Map<String, Integer> airReplacedBy = new LinkedHashMap<>();
        for (Cell cell : cells) {
            BlockPos world = St06SkyPalaceLayout.worldPos(cell.authored(), found.ground(), found.rotation());
            BlockState expected = cell.state().rotate(found.rotation());
            BlockState actual = level.getBlockState(world);
            checked++;
            if (!actual.equals(expected)) {
                if (expected.isAir()) {
                    airMismatch++;
                    airReplacedBy.merge(BuiltInRegistries.BLOCK.getKey(actual.getBlock()).toString(), 1, Integer::sum);
                } else nonAirMismatch++;
                if (samples.size() < 12) samples.add(cell.authored().toShortString() + " -> " + world.toShortString() + " expected " + expected + " actual " + actual);
            }
            if (cell.bannerEntity() && level.getBlockEntity(world) instanceof BannerBlockEntity) banners++;
        }
        r.put("cells_checked", checked);
        r.put("non_air_mismatch", nonAirMismatch);
        r.put("air_mismatch", airMismatch);
        r.put("air_replaced_by", airReplacedBy);
        r.put("banner_entities", banners);
        r.put("mismatch_samples", samples);
        r.put("vanilla_end_city_overlap", endCityOverlap(level, box));
        r.put("terrain", terrain(level, found, box));
        return r;
    }

    /** Vanilla End City starts whose box intersects the palace box (coexistence evidence; nothing is suppressed). */
    static List<String> endCityOverlap(ServerLevel level, BoundingBox box) {
        Structure endCity = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(BuiltinStructures.END_CITY).value();
        Set<Long> starts = new LinkedHashSet<>();
        for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++)
            for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
                ChunkAccess chunk = level.getChunk(cx, cz, ChunkStatus.FULL);
                starts.addAll(chunk.getReferencesForStructure(endCity));
            }
        List<String> out = new ArrayList<>();
        for (long key : starts) {
            ChunkPos cp = new ChunkPos(ChunkPos.getX(key), ChunkPos.getZ(key));
            StructureStart s = level.getChunk(cp.x(), cp.z(), ChunkStatus.STRUCTURE_STARTS).getStartForStructure(endCity);
            if (s != null && s.isValid() && s.getBoundingBox().intersects(box)) out.add(cp.x() + "," + cp.z() + " " + s.getBoundingBox());
        }
        return out;
    }

    /** How the island sits on the outer-island terrain: natural end stone just outside the palace footprint ring. */
    static Map<String, Object> terrain(ServerLevel level, Found found, BoundingBox box) {
        Map<String, Object> t = new LinkedHashMap<>();
        t.put("ground", found.ground().toShortString());
        t.put("box", box.toString());
        int ring = 0, landed = 0;
        for (int x = box.minX() - 4; x <= box.maxX() + 4; x += 4) for (int z = box.minZ() - 4; z <= box.maxZ() + 4; z += 4) {
            if (x >= box.minX() && x <= box.maxX() && z >= box.minZ() && z <= box.maxZ()) continue;
            ring++;
            int h = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, x, z);
            if (h > level.getMinY()) landed++;
        }
        t.put("ring_samples", ring);
        t.put("ring_samples_with_terrain", landed);
        return t;
    }
}
