package dev.itzgamesgd.moreminecrafts.endpalace;

import com.google.gson.GsonBuilder;
import dev.itzgamesgd.moreminecrafts.endpalace.worldgen.St06SkyPalaceLayout;
import dev.itzgamesgd.moreminecrafts.endpalace.worldgen.St06Worldgen;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;

/**
 * ST-06 natural placement probe on a dedicated server with normal world generation (gated by {@code -Dmm.st06.probe.out}).
 * Finds Obsidian Sky Palace starts in the End through the vanilla locate path, generates their chunks and compares every
 * template cell with the world. Writes {@code result.json} and exits the JVM.
 */
public final class St06NaturalProbe implements ModInitializer {
    static final List<BlockPos> ORIGINS = List.of(new BlockPos(1600, 64, 0), new BlockPos(0, 64, 1600), new BlockPos(-1600, 64, 0),
            new BlockPos(0, 64, -1600), new BlockPos(2400, 64, 2400));

    @Override
    public void onInitialize() {
        String out = System.getProperty("mm.st06.probe.out");
        if (out == null) return;
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            Map<String, Object> result = new LinkedHashMap<>();
            long t0 = System.nanoTime();
            Throwable error = null;
            try {
                ServerLevel end = server.getLevel(Level.END);
                result.put("seed", end.getSeed());
                result.put("head_sha", System.getenv("GITHUB_SHA"));
                var set = end.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET)
                        .get(St06Worldgen.STRUCTURE_ID).orElseThrow().value();
                var spread = (RandomSpreadStructurePlacement) set.placement();
                result.put("spacing", spread.spacing());
                result.put("separation", spread.separation());
                List<St06PlacementCheck.Cell> cells = St06PlacementCheck.authoredCells(end.getStructureTemplateManager());
                result.put("template_cells", cells.size());
                List<Map<String, Object>> starts = new ArrayList<>();
                int max = Integer.getInteger("mm.st06.probe.max", 3);
                for (St06PlacementCheck.Found f : St06PlacementCheck.locate(end, ORIGINS, max)) {
                    Map<String, Object> s = new LinkedHashMap<>();
                    s.put("chunk", f.chunk().x() + "," + f.chunk().z());
                    s.put("locate_origin", f.origin().toShortString());
                    s.put("ground", Map.of("x", f.ground().getX(), "y", f.ground().getY(), "z", f.ground().getZ()));
                    s.put("rotation", f.rotation().name());
                    s.put("pieces", f.pieces());
                    s.put("start_box", f.box().toString());
                    s.put("box_matches_layout", f.box().equals(St06SkyPalaceLayout.completionBox(f.ground(), f.rotation())));
                    s.put("distance_from_origin", Math.round(Math.hypot(f.ground().getX(), f.ground().getZ())));
                    s.putAll(St06PlacementCheck.verify(end, f, cells));
                    starts.add(s);
                }
                result.put("starts", starts);
            } catch (Throwable t) {
                error = t;
            }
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
        });
    }
}
