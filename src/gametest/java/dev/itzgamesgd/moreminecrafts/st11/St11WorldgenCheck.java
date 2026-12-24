package dev.itzgamesgd.moreminecrafts.st11;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.itzgamesgd.moreminecrafts.st11.worldgen.St11Layout;
import dev.itzgamesgd.moreminecrafts.st11.worldgen.St11LavaPiece;
import dev.itzgamesgd.moreminecrafts.st11.worldgen.St11LavaStructure;
import java.io.Reader;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

/** ST-11 worldgen helpers shared by the GameTests, the probes and the client capture. */
public final class St11WorldgenCheck {
    private St11WorldgenCheck() {}

    public static final String NS = "moreminecrafts-gametest";

    public static JsonObject manifest(MinecraftServer server) {
        try (Reader r = server.getResourceManager().openAsReader(Identifier.fromNamespaceAndPath(NS, "st11_final/manifest.json"))) {
            return JsonParser.parseReader(r).getAsJsonObject();
        } catch (java.io.IOException e) {
            throw new AssertionError("st11_final/manifest.json missing", e);
        }
    }

    public static JsonObject entry(JsonObject manifest, String id) {
        for (JsonElement e : manifest.getAsJsonArray("candidates")) {
            if (e.getAsJsonObject().get("id").getAsString().equals(id)) return e.getAsJsonObject();
        }
        throw new AssertionError("manifest has no " + id);
    }

    public static BlockPos pos(JsonArray a) {
        return new BlockPos(a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt());
    }

    /** One template cell in the authored frame; {@code lootTable} is set for containers that carry one. */
    public record Cell(BlockPos authored, BlockState state, String lootTable) {}

    /** One template entity: authored block position, type id, persistence flag. */
    public record Guard(BlockPos authored, String type, boolean persistent) {}

    public record Build(St11Layout.Def def, List<Cell> cells, List<Guard> guards) {
        public long nonAir() { return cells.stream().filter(c -> !c.state().isAir()).count(); }
    }

    /** Every tile of a build put back together in the authored frame (blocks, explicit air, block-entity loot, guards). */
    public static Build build(StructureTemplateManager templates, St11Layout.Def def) {
        List<Cell> cells = new ArrayList<>();
        List<Guard> guards = new ArrayList<>();
        for (St11Layout.Tile tile : def.tiles()) {
            StructureTemplate template = templates.get(tile.template())
                    .orElseThrow(() -> new AssertionError("missing ST-11 template " + tile.template()));
            if (!template.getSize().equals(tile.size())) {
                throw new AssertionError(tile.template() + " size " + template.getSize() + " != " + tile.size());
            }
            CompoundTag tag = template.save(new CompoundTag());
            List<String> loot = new ArrayList<>();
            ListTag blocks = tag.getListOrEmpty("blocks");
            for (int i = 0; i < blocks.size(); i++) loot.add(blocks.getCompoundOrEmpty(i).getCompoundOrEmpty("nbt").getStringOr("LootTable", null));
            int[] index = {0};
            St11Layout.forEachBlock(template, (pos, state) -> cells.add(new Cell(pos.offset(tile.authoredMin()), state, loot.get(index[0]++))));
            ListTag entities = tag.getListOrEmpty("entities");
            for (int i = 0; i < entities.size(); i++) {
                CompoundTag e = entities.getCompoundOrEmpty(i);
                ListTag bp = e.getListOrEmpty("blockPos");
                CompoundTag nbt = e.getCompoundOrEmpty("nbt");
                guards.add(new Guard(new BlockPos(bp.getIntOr(0, 0), bp.getIntOr(1, 0), bp.getIntOr(2, 0)).offset(tile.authoredMin()),
                        nbt.getStringOr("id", ""), nbt.getByteOr("PersistenceRequired", (byte) 0) == 1));
            }
        }
        return new Build(def, cells, guards);
    }

    public static Holder<Structure> structure(ServerLevel level, String id) {
        return level.registryAccess().lookupOrThrow(Registries.STRUCTURE).get(Identifier.fromNamespaceAndPath("moreminecrafts", id)).orElseThrow();
    }

    public static St11LavaStructure lavaStructure(ServerLevel level, String id) {
        return (St11LavaStructure) structure(level, id).value();
    }

    /** Expected chest tables at authored positions, from the manifest. */
    public static Map<BlockPos, String> manifestChests(JsonObject entry) {
        Map<BlockPos, String> out = new LinkedHashMap<>();
        for (JsonElement c : entry.getAsJsonArray("chests")) {
            out.put(pos(c.getAsJsonObject().getAsJsonArray("pos")), c.getAsJsonObject().get("table").getAsString());
        }
        return out;
    }

    /** Expected guards (authored block position -> entity id), from the manifest. */
    public static Map<BlockPos, String> manifestGuards(JsonObject entry) {
        Map<BlockPos, String> out = new LinkedHashMap<>();
        for (JsonElement g : entry.getAsJsonArray("guards")) {
            out.put(pos(g.getAsJsonObject().getAsJsonArray("block_pos")), g.getAsJsonObject().get("entity").getAsString());
        }
        return out;
    }

    public static int[][] manifestHeightGrid(JsonObject entry) {
        JsonArray rows = entry.getAsJsonObject("height_grid").getAsJsonArray("rows_z");
        int[][] out = new int[rows.size()][];
        for (int v = 0; v < rows.size(); v++) {
            JsonArray row = rows.get(v).getAsJsonArray();
            out[v] = new int[row.size()];
            for (int u = 0; u < row.size(); u++) out[v][u] = row.get(u).getAsInt();
        }
        return out;
    }

    public static St11LavaPiece firstPiece(net.minecraft.world.level.levelgen.structure.StructureStart start) {
        return (St11LavaPiece) start.getPieces().getFirst();
    }
}
