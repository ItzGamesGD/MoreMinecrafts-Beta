package dev.itzgamesgd.moreminecrafts.boss;

import com.google.gson.GsonBuilder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.phys.Vec3;

/**
 * Opt-in real-client visual capture of the two 33x33 U-01 boss arena templates
 * ({@code -Dmoreminecrafts.boss.arena.capture=true}). Places each template in a clean
 * thematic stage (lava sea for Nether Forgemaster Arena; open water/clear stage for
 * Deep Ocean Poseidon Temple) and captures isometric, top-down, and close-up altar shots.
 */
public final class BossArenaClientCapture implements FabricClientGameTest {
    private static final BlockPos NETHER_ORIGIN = new BlockPos(0, 70, 0);
    private static final BlockPos OCEAN_ORIGIN = new BlockPos(120, 70, 0);

    private record Shot(String name, BlockPos origin, double dx, double dy, double dz, double tx, double ty, double tz) {}

    private static final List<Shot> SHOTS = List.of(
            // Nether Forgemaster Arena (33x28x33, floor at y+10, center at +16.5)
            new Shot("nether-arena-iso", NETHER_ORIGIN, -14.0, 32.0, 44.0, 16.5, 11.5, 16.5),
            new Shot("nether-arena-top", NETHER_ORIGIN, 16.5, 44.0, 19.5, 16.5, 11.0, 16.5),
            new Shot("nether-arena-altar", NETHER_ORIGIN, 8.5, 17.5, 24.5, 16.5, 12.5, 16.5),
            // Deep Ocean Poseidon Temple (33x24x33, floor at y+2, center at +16.5)
            new Shot("ocean-temple-iso", OCEAN_ORIGIN, -14.0, 26.0, 44.0, 16.5, 5.0, 16.5),
            new Shot("ocean-temple-top", OCEAN_ORIGIN, 16.5, 38.0, 19.5, 16.5, 3.0, 16.5),
            new Shot("ocean-temple-altar", OCEAN_ORIGIN, 8.5, 11.5, 24.5, 16.5, 5.5, 16.5)
    );

    @Override
    public void runTest(ClientGameTestContext context) {
        if (!Boolean.getBoolean("moreminecrafts.boss.arena.capture")) return;
        Path out = Path.of(System.getProperty("moreminecrafts.boss.arena.out", "build/boss-arena-capture")).toAbsolutePath();
        Map<String, Object> manifest = new LinkedHashMap<>();
        List<Map<String, Object>> captures = new ArrayList<>();
        manifest.put("captures", captures);

        try {
            Files.createDirectories(out);
            Properties props = new Properties();
            props.setProperty("online-mode", "false");
            props.setProperty("spawn-protection", "0");
            props.setProperty("view-distance", "10");
            props.setProperty("simulation-distance", "6");
            props.setProperty("max-tick-time", "-1");
            props.setProperty("spawn-monsters", "false");
            props.setProperty("spawn-animals", "false");

            context.runOnClient(c -> c.options.renderDistance().set(10));

            try (TestDedicatedServerContext server = context.worldBuilder().createServer(props);
                 TestDedicatedServerConnection connection = server.connect()) {
                context.waitFor(c -> c.player != null && c.level != null);
                context.runOnClient(c -> {
                    if (!c.gui.hud.isHidden()) c.gui.hud.toggle();
                    c.gui.toastManager().clear();
                    c.options.fov().set(70);
                });

                server.runOnServer(s -> {
                    ServerLevel level = s.overworld();
                    s.getCommands().performPrefixedCommand(s.createCommandSourceStack(), "time set 6000");
                    s.getCommands().performPrefixedCommand(s.createCommandSourceStack(), "weather clear");

                    var player = s.getPlayerList().getPlayers().getFirst();
                    player.setGameMode(GameType.SPECTATOR);
                    player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 72000, 0, false, false, false));

                    // Stage 1: Lava sea backdrop under Nether Forgemaster Arena
                    for (int x = -14; x < 47; x++) {
                        for (int z = -14; z < 47; z++) {
                            level.setBlock(NETHER_ORIGIN.offset(x, -1, z), Blocks.BLACKSTONE.defaultBlockState(), Block.UPDATE_CLIENTS);
                            for (int y = 0; y <= 2; y++) {
                                level.setBlock(NETHER_ORIGIN.offset(x, y, z), Blocks.LAVA.defaultBlockState(), Block.UPDATE_CLIENTS);
                            }
                            for (int y = 3; y <= 34; y++) {
                                level.setBlock(NETHER_ORIGIN.offset(x, y, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                            }
                        }
                    }
                    var netherTemplate = level.getStructureTemplateManager()
                            .get(BossArenaTemplatesGameTests.NETHER_ARENA_ID).orElseThrow();
                    netherTemplate.placeInWorld(level, NETHER_ORIGIN, NETHER_ORIGIN,
                            new StructurePlaceSettings(), level.getRandom(), Block.UPDATE_CLIENTS);

                    // Stage 2: Dark ocean floor backdrop around Deep Ocean Poseidon Temple
                    // Keep the surrounding backdrop open-air above sea floor so the underwater glass/prismarine
                    // architecture is photographed clearly without water-surface distortion, while the temple's
                    // own interior water column remains authentic.
                    for (int x = -14; x < 47; x++) {
                        for (int z = -14; z < 47; z++) {
                            level.setBlock(OCEAN_ORIGIN.offset(x, -1, z), Blocks.GRAVEL.defaultBlockState(), Block.UPDATE_CLIENTS);
                            level.setBlock(OCEAN_ORIGIN.offset(x, 0, z), Blocks.DEEPSLATE.defaultBlockState(), Block.UPDATE_CLIENTS);
                            for (int y = 1; y <= 34; y++) {
                                level.setBlock(OCEAN_ORIGIN.offset(x, y, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                            }
                        }
                    }
                    var oceanTemplate = level.getStructureTemplateManager()
                            .get(BossArenaTemplatesGameTests.OCEAN_TEMPLE_ID).orElseThrow();
                    oceanTemplate.placeInWorld(level, OCEAN_ORIGIN, OCEAN_ORIGIN,
                            new StructurePlaceSettings(), level.getRandom(), Block.UPDATE_CLIENTS);

                    s.tickRateManager().setFrozen(true);
                });

                connection.waitForClientboundPackets();
                context.waitTicks(20);

                for (Shot shot : SHOTS) {
                    captures.add(captureShot(context, server, connection, out, shot));
                }
            }

            manifest.put("status", "PASS");
            Files.writeString(out.resolve("manifest.json"), new GsonBuilder().setPrettyPrinting().create().toJson(manifest));
            System.out.println("BOSS_ARENA_CAPTURE_COMPLETE " + captures.size());
        } catch (Exception e) {
            throw new AssertionError(e);
        }
    }

    private static Map<String, Object> captureShot(
            ClientGameTestContext context,
            TestDedicatedServerContext server,
            TestDedicatedServerConnection connection,
            Path out,
            Shot shot) throws Exception {
        double x = shot.origin().getX() + shot.dx();
        double y = shot.origin().getY() + shot.dy();
        double z = shot.origin().getZ() + shot.dz();
        double tx = shot.origin().getX() + shot.tx();
        double ty = shot.origin().getY() + shot.ty();
        double tz = shot.origin().getZ() + shot.tz();

        float yaw = (float) Math.toDegrees(Math.atan2(-(tx - x), tz - z));
        float pitch = (float) -Math.toDegrees(Math.atan2(ty - (y + 1.62), Math.hypot(tx - x, tz - z)));

        server.runOnServer(s -> {
            s.tickRateManager().setFrozen(false);
            int cx = ((int) Math.floor(x)) >> 4;
            int cz = ((int) Math.floor(z)) >> 4;
            for (int dx = -4; dx <= 4; dx++) {
                for (int dz = -4; dz <= 4; dz++) {
                    s.overworld().getChunk(cx + dx, cz + dz, ChunkStatus.FULL);
                }
            }
            s.getPlayerList().getPlayers().getFirst().teleportTo(s.overworld(), x, y, z, Set.of(), yaw, pitch, true);
        });

        context.waitFor(c -> c.player.position().distanceTo(new Vec3(x, y, z)) < 0.6, 200);
        connection.waitForClientboundPackets();
        context.waitTicks(20);
        int renderTicks = connection.waitForChunksRender(false, 1200);

        server.runOnServer(s -> s.tickRateManager().setFrozen(true));
        context.runOnClient(c -> c.gui.toastManager().clear());
        context.waitTicks(5);

        Path screenshot = context.takeScreenshot(shot.name());
        Files.copy(screenshot, out.resolve(shot.name() + ".png"), StandardCopyOption.REPLACE_EXISTING);

        Map<String, Object> row = new LinkedHashMap<>();
        row.put("name", shot.name());
        row.put("file", shot.name() + ".png");
        row.put("render_wait_ticks", renderTicks);
        return row;
    }
}
