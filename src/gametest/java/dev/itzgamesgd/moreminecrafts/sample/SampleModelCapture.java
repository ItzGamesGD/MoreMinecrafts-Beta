package dev.itzgamesgd.moreminecrafts.sample;

import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/**
 * Front / three-quarter / back screenshots of every sample model in a lit room (opt-in via
 * {@code -Dmoreminecrafts.sample.capture=true}). Validation only: no gameplay is exercised.
 */
public final class SampleModelCapture implements FabricClientGameTest {
    private static final int Y = 100;
    private static final int SPACING = 24;
    private static final int CEILING = 9;
    private static final float[] ANGLES = {0, 40, 180};
    private static final String[] ANGLE_NAMES = {"front", "three-quarter", "back"};

    private record Shot(String name, int index, double x, double z, double camY, float mobYaw) {}

    @Override
    public void runTest(ClientGameTestContext context) {
        if (!Boolean.getBoolean("moreminecrafts.sample.capture")) return;
        List<SampleModelCatalog.Entry> entries = SampleModelRegistry.ENTRIES;
        if (entries.isEmpty() || SampleModelRegistry.TYPES.size() != entries.size()) {
            throw new AssertionError("sample catalog missing or not registered: " + entries.size());
        }
        Properties properties = new Properties();
        properties.setProperty("online-mode", "false");
        properties.setProperty("difficulty", "peaceful");
        try (TestDedicatedServerContext server = context.worldBuilder().createServer(properties);
             TestDedicatedServerConnection connection = server.connect()) {
            context.waitFor(c -> c.player != null && c.level != null);
            server.runOnServer(s -> buildRoomAndMobs(s.overworld(), entries));
            context.runOnClient(c -> { if (!c.gui.hud.isHidden()) c.gui.hud.toggle(); });

            List<Shot> shots = new ArrayList<>();
            for (int i = 0; i < entries.size(); i++) {
                var e = entries.get(i);
                double dist = Math.max(3.5, 0.95 * e.height() + 0.6 * e.width() + 1.0);
                double camY = Y + e.height() * 0.5 - 1.62;
                for (int a = 0; a < ANGLES.length; a++) {
                    shots.add(new Shot(e.key().substring("sample_".length()) + "-" + ANGLE_NAMES[a], i,
                            i * SPACING + 0.5, 0.5 + dist, camY, ANGLES[a]));
                }
            }
            int index = 0;
            for (Shot shot : shots) {
                server.runOnServer(s -> {
                    ServerLevel level = s.overworld();
                    for (Mob mob : level.getEntitiesOfClass(Mob.class, new AABB(-12, Y - 2, -14, entries.size() * SPACING + 12, Y + 12, 20))) {
                        float yaw = Math.abs(mob.getX() - shot.x()) < 0.1 ? shot.mobYaw() : 0;
                        mob.setYRot(yaw);
                        mob.setYBodyRot(yaw);
                        mob.setYHeadRot(yaw);
                    }
                    s.getPlayerList().getPlayers().getFirst().teleportTo(level, shot.x(), shot.camY(), shot.z(), Set.of(), 180, 0, true);
                });
                connection.waitForClientboundPackets();
                context.waitTicks(30);
                var expected = SampleModelRegistry.TYPES.get(shot.index());
                context.runOnClient(c -> {
                    c.gui.toastManager().clear();
                    boolean found = false;
                    for (var entity : c.level.entitiesForRendering()) {
                        if (entity.getType() == expected) found = true;
                    }
                    if (!found) throw new AssertionError("Client did not receive " + shot.name());
                });
                context.waitTicks(2);
                System.out.println("SAMPLE_MODEL_SCREENSHOT " + context.takeScreenshot("sample-%02d-%s".formatted(index++, shot.name())));
            }
            System.out.println("SAMPLE_MODEL_CAPTURE_COMPLETE " + index);
        }
    }

    private static void buildRoomAndMobs(ServerLevel level, List<SampleModelCatalog.Entry> entries) {
        int maxX = entries.size() * SPACING;
        for (int x = -12; x <= maxX; x++) {
            for (int z = -10; z <= 24; z++) {
                level.setBlockAndUpdate(new BlockPos(x, Y - 1, z), Blocks.SMOOTH_QUARTZ.defaultBlockState());
                for (int y = Y; y <= Y + CEILING - 1; y++) {
                    boolean wall = x == -12 || x == maxX || z == -10 || z == 24;
                    level.setBlockAndUpdate(new BlockPos(x, y, z), wall ? Blocks.SMOOTH_QUARTZ.defaultBlockState() : Blocks.AIR.defaultBlockState());
                }
                level.setBlockAndUpdate(new BlockPos(x, Y + CEILING, z), Blocks.SEA_LANTERN.defaultBlockState());
            }
        }
        for (int i = 0; i < entries.size(); i++) {
            Mob mob = SampleModelRegistry.TYPES.get(i).create(level, EntitySpawnReason.COMMAND);
            if (mob == null) throw new AssertionError("cannot create " + entries.get(i).key());
            mob.setPos(i * SPACING + 0.5, Y, 0.5);
            level.addFreshEntity(mob);
        }
        var player = level.getServer().getPlayerList().getPlayers().getFirst();
        player.setGameMode(GameType.SPECTATOR);
        player.teleportTo(level, 0.5, Y, 8.0, Set.of(), 180, 0, true);
    }
}
