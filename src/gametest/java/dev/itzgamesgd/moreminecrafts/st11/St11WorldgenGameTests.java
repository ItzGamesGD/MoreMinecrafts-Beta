package dev.itzgamesgd.moreminecrafts.st11;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import dev.itzgamesgd.moreminecrafts.st11.worldgen.St11Layout;
import dev.itzgamesgd.moreminecrafts.st11.worldgen.St11LavaPiece;
import dev.itzgamesgd.moreminecrafts.st11.worldgen.St11LavaStructure;
import dev.itzgamesgd.moreminecrafts.st11.worldgen.St11SiteEvaluator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.BuiltinStructureSets;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.TerrainAdjustment;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;

/**
 * ST-11 worldgen registration (owner decisions 2026-12-19): the eight structures, the structure set and the tag load
 * with the committed values; the tiles hold the manifest's builds; one transform for every tile; supports on exactly six
 * builds; pieces survive a save and load.
 */
public final class St11WorldgenGameTests {
    /** Committed structure set values (PROVISIONAL numbers, see docs/STRUCTURE_AUTHORITY_INDEX.md ST-11 implementation note). */
    record ExpectedSet(String id, int spacing, int separation, int salt, Map<String, Integer> weights) {}

    /** Fortress/bastion exclusion: the smallest chunk_count that removes the measured overlaps (PROVISIONAL, PR #394). */
    static final int EXCLUSION_CHUNKS = 9;

    /** Per-build acceptance r (PROVISIONAL, PR #394); builds not listed accept every chunk (1.0). */
    static final Map<String, Double> ACCEPTANCE = Map.of("st11_barter_exchange", 0.5, "st11_scriptorium_abbey", 0.5);

    static final List<ExpectedSet> SETS = List.of(new ExpectedSet("st11_lava_sea", 19, 7, 110311, weights(
            "st11_basalt_hamlet", 2700, "st11_penal_galley", 7, "st11_ossuary", 2300, "st11_chainhold", 11250,
            "st11_beacon_harbor", 6500, "st11_forgeworks", 2500, "st11_barter_exchange", 25, "st11_scriptorium_abbey", 25)));

    private static Map<String, Integer> weights(Object... kv) {
        Map<String, Integer> out = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) out.put((String) kv[i], (Integer) kv[i + 1]);
        return out;
    }

    private static Identifier id(String path) { return Identifier.fromNamespaceAndPath("moreminecrafts", path); }

    @GameTest(maxTicks = 200)
    public void structuresSetAndTagLoadWithCommittedValues(GameTestHelper ctx) {
        var access = ctx.getLevel().registryAccess();
        var structures = access.lookupOrThrow(Registries.STRUCTURE);
        for (St11Layout.Def def : St11Layout.DEFS) {
            Structure s = structures.getValue(id(def.id()));
            ctx.assertTrue(s instanceof St11LavaStructure l && l.finalId().equals(def.id()), def.id() + " is not an st11 lava structure: " + s);
            ctx.assertTrue(s.biomes().unwrapKey().equals(Optional.of(BiomeTags.IS_NETHER)), def.id() + " biomes " + s.biomes());
            ctx.assertTrue(s.spawnOverrides().isEmpty(), def.id() + " has spawn overrides " + s.spawnOverrides());
            ctx.assertTrue(s.terrainAdaptation() == TerrainAdjustment.NONE, def.id() + " terrain adaptation " + s.terrainAdaptation());
            ctx.assertTrue(s.step() == GenerationStep.Decoration.TOP_LAYER_MODIFICATION, def.id() + " step " + s.step());
            double acc = ((St11LavaStructure) s).acceptance();
            ctx.assertTrue(acc == ACCEPTANCE.getOrDefault(def.id(), 1.0), def.id() + " acceptance " + acc);
        }
        var tag = structures.get(TagKey.create(Registries.STRUCTURE, id("st11_lava_sea"))).orElseThrow();
        ctx.assertTrue(tag.size() == 8, "tag #moreminecrafts:st11_lava_sea holds " + tag.size());
        for (St11Layout.Def def : St11Layout.DEFS) {
            ctx.assertTrue(tag.stream().anyMatch(h -> h.is(id(def.id()))), "tag misses " + def.id());
        }
        var sets = access.lookupOrThrow(Registries.STRUCTURE_SET);
        var ops = RegistryOps.create(JsonOps.INSTANCE, access);
        int inSets = 0;
        for (ExpectedSet e : SETS) {
            StructureSet set = sets.getValue(id(e.id()));
            ctx.assertTrue(set != null, "structure set " + e.id() + " missing");
            Map<String, Integer> got = new LinkedHashMap<>();
            for (StructureSet.StructureSelectionEntry entry : set.structures()) {
                got.put(entry.structure().unwrapKey().orElseThrow().identifier().getPath(), entry.weight());
            }
            ctx.assertTrue(got.equals(e.weights()), e.id() + " weights " + got + " != " + e.weights());
            inSets += got.size();
            RandomSpreadStructurePlacement p = (RandomSpreadStructurePlacement) set.placement();
            ctx.assertTrue(p.spacing() == e.spacing() && p.separation() == e.separation() && p.spreadType() == RandomSpreadType.LINEAR,
                    e.id() + " placement " + p.spacing() + "/" + p.separation() + " " + p.spreadType());
            JsonObject json = StructurePlacement.CODEC.encodeStart(ops, p).getOrThrow().getAsJsonObject();
            ctx.assertTrue(json.get("salt").getAsInt() == e.salt(), e.id() + " salt " + json.get("salt"));
            JsonObject zone = json.getAsJsonObject("exclusion_zone");
            ctx.assertTrue(zone != null && zone.get("chunk_count").getAsInt() == EXCLUSION_CHUNKS
                    && zone.get("other_set").getAsString().equals(BuiltinStructureSets.NETHER_COMPLEXES.identifier().toString()),
                    e.id() + " exclusion zone " + zone);
        }
        ctx.assertTrue(inSets == 8, "the sets hold " + inSets + " structures");
        ctx.succeed();
    }

    /** Tiles put back together = the manifest's build: cells, bounds, chests and tables, guards (kind, place, persistent). */
    @GameTest(maxTicks = 400)
    public void tilesHoldTheManifestBuilds(GameTestHelper ctx) {
        JsonObject manifest = St11WorldgenCheck.manifest(ctx.getLevel().getServer());
        ctx.assertTrue(manifest.get("note").getAsString().contains("worldgen registered"), "manifest note " + manifest.get("note"));
        for (St11Layout.Def def : St11Layout.DEFS) {
            JsonObject entry = St11WorldgenCheck.entry(manifest, def.id());
            ctx.assertTrue(entry.get("template").getAsString().equals("moreminecrafts:st11/" + def.id() + "/tile_"), def.id() + " template " + entry.get("template"));
            ctx.assertTrue(entry.getAsJsonObject("tiles").get("count").getAsInt() == def.tiles().size(), def.id() + " tile count");
            JsonArray b = entry.getAsJsonArray("authored_bounds");
            ctx.assertTrue(St11WorldgenCheck.pos(b.get(0).getAsJsonArray()).equals(def.authoredMin())
                    && St11WorldgenCheck.pos(b.get(1).getAsJsonArray()).equals(def.authoredMax()), def.id() + " bounds differ from the manifest");
            ctx.assertTrue(St11WorldgenCheck.pos(entry.getAsJsonObject("markers").getAsJsonArray("entrance")).equals(def.entrance()),
                    def.id() + " entrance differs from the manifest marker");
            St11WorldgenCheck.Build build = St11WorldgenCheck.build(ctx.getLevel().getStructureTemplateManager(), def);
            ctx.assertTrue(build.nonAir() == entry.get("solid_blocks").getAsLong(), def.id() + " non-air " + build.nonAir() + " != " + entry.get("solid_blocks"));
            BoundingBox bounds = BoundingBox.encapsulatingPositions(build.cells().stream().map(St11WorldgenCheck.Cell::authored).toList()).orElseThrow();
            ctx.assertTrue(bounds.equals(BoundingBox.fromCorners(def.authoredMin(), def.authoredMax())), def.id() + " cell bounds " + bounds);
            Map<BlockPos, String> chests = new HashMap<>();
            for (St11WorldgenCheck.Cell c : build.cells()) if (c.lootTable() != null) chests.put(c.authored(), c.lootTable());
            ctx.assertTrue(chests.equals(St11WorldgenCheck.manifestChests(entry)), def.id() + " chests " + chests);
            Map<BlockPos, String> guards = new HashMap<>();
            for (St11WorldgenCheck.Guard g : build.guards()) {
                ctx.assertTrue(g.persistent(), def.id() + " guard not persistent " + g);
                ctx.assertTrue(guards.put(g.authored(), g.type()) == null, def.id() + " two guards at " + g.authored());
            }
            ctx.assertTrue(guards.equals(St11WorldgenCheck.manifestGuards(entry)), def.id() + " guards " + guards);
        }
        ctx.succeed();
    }

    @GameTest(maxTicks = 400)
    public void runtimeHeightGridEqualsTheManifest(GameTestHelper ctx) {
        JsonObject manifest = St11WorldgenCheck.manifest(ctx.getLevel().getServer());
        for (St11Layout.Def def : St11Layout.DEFS) {
            JsonObject entry = St11WorldgenCheck.entry(manifest, def.id());
            St11SiteEvaluator.Shape shape = St11Layout.shape(def, ctx.getLevel().getStructureTemplateManager());
            JsonArray origin = entry.getAsJsonObject("height_grid").getAsJsonArray("origin_xz");
            ctx.assertTrue(shape.x0() == origin.get(0).getAsInt() && shape.z0() == origin.get(1).getAsInt(), def.id() + " grid origin");
            int[][] expected = St11WorldgenCheck.manifestHeightGrid(entry);
            ctx.assertTrue(Arrays.deepEquals(shape.needCopy(), expected), def.id() + " height grid " + Arrays.deepToString(shape.needCopy()));
            // entrance cells: the 9 cells in front of the marker that the template does not fill itself
            St11WorldgenCheck.Build build = St11WorldgenCheck.build(ctx.getLevel().getStructureTemplateManager(), def);
            java.util.Set<BlockPos> templateCells = new java.util.HashSet<>();
            for (St11WorldgenCheck.Cell c : build.cells())
                if (!c.state().is(net.minecraft.world.level.block.Blocks.STRUCTURE_BLOCK)) templateCells.add(c.authored());
            java.util.List<BlockPos> want = St11Layout.entranceCells(def).stream().filter(p -> !templateCells.contains(p)).toList();
            int[] got = shape.entranceCopy();
            java.util.List<BlockPos> gotCells = new java.util.ArrayList<>();
            for (int i = 0; i < got.length; i += 3) gotCells.add(new BlockPos(got[i], got[i + 1], got[i + 2]));
            ctx.assertTrue(gotCells.equals(want), def.id() + " entrance cells " + gotCells + " != " + want);
            ctx.assertTrue(!gotCells.isEmpty(), def.id() + " has no entrance cell left to check");
        }
        ctx.succeed();
    }

    /**
     * Fire proofing (owner decision 2026-12-19, PR #394 item 3), from the templates alone, so no seed is involved: no
     * template block that lava can set alight ({@code ignitedByLava}) has a position within 1 block horizontally and 0-3
     * blocks below it that can hold world lava (y <= 0 authored and not a template cell, or a template lava block). Every
     * look-alike the generator put in (manifest fire_proofing) is itself not flammable by lava.
     */
    @GameTest(maxTicks = 400)
    public void noLavaFlammableBlockWithinLavaReach(GameTestHelper ctx) {
        JsonObject manifest = St11WorldgenCheck.manifest(ctx.getLevel().getServer());
        StringBuilder report = new StringBuilder();
        int total = 0;
        for (St11Layout.Def def : St11Layout.DEFS) {
            St11WorldgenCheck.Build build = St11WorldgenCheck.build(ctx.getLevel().getStructureTemplateManager(), def);
            Map<BlockPos, BlockState> cells = new HashMap<>();
            for (St11WorldgenCheck.Cell c : build.cells()) cells.put(c.authored(), c.state());
            Map<String, Integer> exposed = new java.util.TreeMap<>();
            for (var e : cells.entrySet()) {
                BlockPos p = e.getKey();
                if (p.getY() > 3 || e.getValue().isAir() || !e.getValue().ignitedByLava()) continue;
                boolean near = false;
                for (int dx = -1; dx <= 1 && !near; dx++) for (int dz = -1; dz <= 1 && !near; dz++) for (int dy = 0; dy <= 3 && !near; dy++) {
                    BlockPos q = p.offset(dx, -dy, dz);
                    BlockState t = cells.get(q);
                    near = (q.getY() <= 0 && t == null) || (t != null && t.getFluidState().is(net.minecraft.tags.FluidTags.LAVA));
                }
                if (near) exposed.merge(BuiltInRegistries.BLOCK.getKey(e.getValue().getBlock()).toString(), 1, Integer::sum);
            }
            // decoration with a look-alike (wool, carpet, barrel, bookshelves, shelves) next to open air at any height,
            // where world lava above the lava sea can stand (owner decision 2026-12-19, PR #394)
            for (var e : cells.entrySet()) {
                String name = BuiltInRegistries.BLOCK.getKey(e.getValue().getBlock()).getPath();
                if (!(name.endsWith("_wool") || name.endsWith("_carpet") || name.endsWith("bookshelf") || name.endsWith("_shelf") || name.equals("barrel"))) continue;
                BlockPos p = e.getKey();
                boolean open = false;
                for (int dx = -1; dx <= 1 && !open; dx++) for (int dz = -1; dz <= 1 && !open; dz++) for (int dy = 0; dy <= 3 && !open; dy++)
                    open = !cells.containsKey(p.offset(dx, -dy, dz));
                if (open) exposed.merge("open_air:" + name, 1, Integer::sum);
            }
            int n = exposed.values().stream().mapToInt(Integer::intValue).sum();
            total += n;
            report.append(def.letter()).append(' ').append(n).append(exposed).append("; ");
            JsonObject fp = St11WorldgenCheck.entry(manifest, def.id()).getAsJsonObject("fire_proofing");
            for (var r : fp.getAsJsonArray("replaced")) {
                String to = r.getAsJsonArray().get(2).getAsString();
                BlockState st = parseState(ctx, to);
                ctx.assertTrue(!st.ignitedByLava(), def.id() + " look-alike " + to + " is flammable by lava");
                JsonArray pos = r.getAsJsonArray().get(0).getAsJsonArray();
                BlockState placed = cells.get(St11WorldgenCheck.pos(pos));
                ctx.assertTrue(placed != null && placed.equals(st), def.id() + " template at " + pos + " is " + placed + ", manifest says " + to);
            }
            for (var f : fp.getAsJsonArray("filled_below")) {
                BlockState placed = cells.get(St11WorldgenCheck.pos(f.getAsJsonArray()));
                ctx.assertTrue(placed != null && placed.is(net.minecraft.world.level.block.Blocks.BLACKSTONE) && !placed.ignitedByLava(),
                        def.id() + " filled cell " + f + " is " + placed);
            }
        }
        ctx.assertTrue(total == 0, "template blocks flammable by lava within lava's reach: " + report);
        ctx.succeed();
    }

    private static BlockState parseState(GameTestHelper ctx, String text) {
        try {
            return net.minecraft.commands.arguments.blocks.BlockStateParser.parseForBlock(
                    ctx.getLevel().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.BLOCK), text, false).blockState();
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            throw new AssertionError("bad block state " + text, e);
        }
    }

    /** Every rotation: the tile boxes' union is the completion box (supports lower it to level min y + 5 on six builds). */
    @GameTest(maxTicks = 400)
    public void allTilesShareOneTransform(GameTestHelper ctx) {
        BlockPos ground = new BlockPos(16 * 3000 + 8, St11Layout.LAVA_Y, 16 * 3000 + 8);
        int minY = ctx.getLevel().getMinY();
        int floor = minY + St11Layout.SUPPORT_FLOOR_ABOVE_MIN_Y;
        List<String> extended = new ArrayList<>();
        for (St11Layout.Def def : St11Layout.DEFS) {
            if (def.extendSupports()) extended.add(String.valueOf(def.letter()));
            for (Rotation rotation : Rotation.values()) {
                StructurePiecesBuilder builder = new StructurePiecesBuilder();
                St11LavaStructure.addPieces(builder, ctx.getLevel().getStructureTemplateManager(), def, ground, rotation, minY);
                List<BoundingBox> boxes = new ArrayList<>();
                int supported = 0;
                for (StructurePiece piece : builder.build().pieces()) {
                    boxes.add(piece.getBoundingBox());
                    if (((St11LavaPiece) piece).supportMinY() != St11LavaPiece.NO_SUPPORT) supported++;
                }
                BoundingBox union = BoundingBox.encapsulatingBoxes(boxes).orElseThrow();
                BoundingBox expected = St11Layout.completionBox(def, ground, rotation, floor);
                ctx.assertTrue(boxes.size() == def.tiles().size(), def.id() + " " + rotation + " pieces " + boxes.size());
                ctx.assertTrue(union.equals(expected), def.id() + " " + rotation + " union " + union + " != " + expected);
                ctx.assertTrue(def.extendSupports() == (supported > 0), def.id() + " supported tiles " + supported);
                ctx.assertTrue(!def.extendSupports() || union.minY() == floor, def.id() + " support floor " + union.minY());
            }
        }
        ctx.assertTrue(String.join("", extended).equals("DAECHI"), "supports extended on " + extended + ", expected D A E C H I");
        ctx.succeed();
    }

    @GameTest(maxTicks = 400)
    public void piecesSurviveSaveAndLoad(GameTestHelper ctx) {
        var level = ctx.getLevel();
        StructurePieceSerializationContext sctx = StructurePieceSerializationContext.fromLevel(level);
        BlockPos ground = new BlockPos(-16 * 2000 + 8, St11Layout.LAVA_Y, 16 * 1500 + 8);
        for (St11Layout.Def def : St11Layout.DEFS) {
            for (Rotation rotation : Rotation.values()) {
                StructurePiecesBuilder builder = new StructurePiecesBuilder();
                St11LavaStructure.addPieces(builder, level.getStructureTemplateManager(), def, ground, rotation, level.getMinY());
                for (StructurePiece p : builder.build().pieces()) {
                    St11LavaPiece piece = (St11LavaPiece) p;
                    CompoundTag tag = piece.createTag(sctx);
                    St11LavaPiece back = new St11LavaPiece(sctx, tag);
                    ctx.assertTrue(back.getBoundingBox().equals(piece.getBoundingBox()), def.id() + " tile " + piece.tileIndex() + " " + rotation
                            + " box " + back.getBoundingBox() + " != " + piece.getBoundingBox());
                    ctx.assertTrue(back.getRotation() == rotation && back.ground().equals(ground) && back.finalId().equals(def.id())
                            && back.tileIndex() == piece.tileIndex() && back.supportMinY() == piece.supportMinY(), def.id() + " fields after load");
                }
            }
        }
        ctx.succeed();
    }
}
