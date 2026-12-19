package dev.itzgamesgd.moreminecrafts.st11;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import dev.itzgamesgd.moreminecrafts.st11.worldgen.St11Layout;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;

/**
 * ST-11 natural placement probe (gated by {@code -Dmm.st11.worldgen_probe.out}; tools/st11-nether-lava/run_worldgen_probe.sh):
 * a dedicated server with normal world generation. For each of the eight builds, starts are found in the Nether through
 * the vanilla locate path (two per build, one for A), their chunks generated FULL and compared with the tiles, the
 * site rule, the manifest and each other. Guards are counted a few ticks later, once the forced chunks have loaded
 * their entities. Writes result.json and exits the JVM.
 */
public final class St11NaturalProbe implements ModInitializer {
    static final List<BlockPos> ORIGINS = List.of(new BlockPos(0, 64, 0), new BlockPos(2500, 64, 0), new BlockPos(0, 64, 2500),
            new BlockPos(-2500, 64, 0), new BlockPos(0, 64, -2500), new BlockPos(2500, 64, 2500), new BlockPos(-2500, 64, -2500));
    static final int ENTITY_WAIT_TICKS = 5;

    private int ticks = -1;
    private final Map<String, Object> result = new LinkedHashMap<>();
    private final List<Map<String, Object>> starts = new ArrayList<>();
    private final List<St11NaturalCheck.Found> found = new ArrayList<>();
    private long t0;

    @Override
    public void onInitialize() {
        String out = System.getProperty("mm.st11.worldgen_probe.out");
        if (out == null) return;
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            t0 = System.nanoTime();
            try {
                locateAndVerify(server);
                ticks = 0;
            } catch (Throwable t) {
                finish(server, out, t);
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (ticks < 0) return;
            if (++ticks < ENTITY_WAIT_TICKS) return;
            ticks = -1;
            Throwable error = null;
            try {
                ServerLevel nether = server.getLevel(Level.NETHER);
                JsonObject manifest = St11WorldgenCheck.manifest(server);
                for (int i = 0; i < found.size(); i++) {
                    St11NaturalCheck.Found f = found.get(i);
                    starts.get(i).putAll(St11NaturalCheck.contents(nether, f, St11WorldgenCheck.entry(manifest, f.id())));
                }
                // save every generated chunk (block entities included) so that a save failure shows up in the
                // log as "Failed to save chunk"; run_worldgen_probe.sh counts those lines
                long t = System.nanoTime();
                result.put("chunks_saved", server.saveAllChunks(false, true, true));
                result.put("save_seconds", (System.nanoTime() - t) / 1e9);
            } catch (Throwable t) {
                error = t;
            }
            finish(server, out, error);
        });
    }

    private void locateAndVerify(MinecraftServer server) {
        ServerLevel nether = server.getLevel(Level.NETHER);
        result.put("seed", nether.getSeed());
        result.put("head_sha", System.getenv("GITHUB_SHA"));
        var set = nether.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET).getValue(Identifier.fromNamespaceAndPath("moreminecrafts", "st11_lava_sea"));
        RandomSpreadStructurePlacement placement = (RandomSpreadStructurePlacement) set.placement();
        result.put("spacing", placement.spacing());
        result.put("separation", placement.separation());
        JsonObject manifest = St11WorldgenCheck.manifest(server);
        int max = Integer.getInteger("mm.st11.worldgen_probe.max", 2);
        int radius = Integer.getInteger("mm.st11.worldgen_probe.radius", 64);
        Set<Long> seen = new HashSet<>();
        Map<String, Object> perStructure = new LinkedHashMap<>();
        for (St11Layout.Def def : St11Layout.DEFS) {
            int want = def.letter() == 'A' ? Math.max(1, max - 1) : max;
            long t = System.nanoTime();
            List<St11NaturalCheck.Found> list = new ArrayList<>(St11NaturalCheck.locate(nether, def, ORIGINS, want, radius, seen));
            if (list.isEmpty()) list.addAll(St11NaturalCheck.scanGrid(nether, def, placement, BlockPos.ZERO, 40, 1, seen));
            perStructure.put(def.id(), Map.of("found", list.size(), "wanted", want, "locate_seconds", (System.nanoTime() - t) / 1e9));
            St11WorldgenCheck.Build build = St11WorldgenCheck.build(nether.getStructureTemplateManager(), def);
            JsonObject entry = St11WorldgenCheck.entry(manifest, def.id());
            for (St11NaturalCheck.Found f : list) {
                Map<String, Object> s = new LinkedHashMap<>();
                s.put("id", def.id());
                s.put("letter", String.valueOf(def.letter()));
                s.put("method", f.method());
                s.put("chunk", f.chunk().x() + "," + f.chunk().z());
                s.put("locate_origin", f.origin().toShortString());
                s.put("ground", f.ground().toShortString());
                s.put("rotation", f.rotation().name());
                s.put("pieces", f.pieces());
                s.put("tiles", def.tiles().size());
                s.put("start_box", f.box().toString());
                s.put("biome", nether.getBiome(f.ground()).getRegisteredName());
                s.putAll(St11NaturalCheck.verify(nether, f, build, entry));
                starts.add(s);
                found.add(f);
                // keep the chunks loaded for the entity count a few ticks later
                for (int cx = f.box().minX() >> 4; cx <= f.box().maxX() >> 4; cx++)
                    for (int cz = f.box().minZ() >> 4; cz <= f.box().maxZ() >> 4; cz++) nether.setChunkForced(cx, cz, true);
            }
        }
        result.put("per_structure", perStructure);
        result.put("starts", starts);
    }

    private void finish(MinecraftServer server, String out, Throwable error) {
        result.put("status", error == null ? "PASS" : "FAIL");
        result.put("total_seconds", (System.nanoTime() - t0) / 1e9);
        if (error != null) {
            result.put("error", error.toString());
            result.put("stack", Arrays.toString(error.getStackTrace()));
        }
        try {
            Path dir = Path.of(out);
            Files.createDirectories(dir);
            Files.writeString(dir.resolve("result.json"), new GsonBuilder().setPrettyPrinting().create().toJson(result));
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        Runtime.getRuntime().halt(error == null ? 0 : 1);
    }
}
