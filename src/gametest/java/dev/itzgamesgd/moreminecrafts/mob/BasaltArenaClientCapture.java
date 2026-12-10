package dev.itzgamesgd.moreminecrafts.mob;

import dev.itzgamesgd.moreminecrafts.core.ModIds;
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
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/**
 * In-game client capture for the Phase 2 Basalt Rift Arena and Phase 1 & 2 new mobs.
 * Opt-in via {@code -Dmoreminecrafts.basalt_arena.capture=true}.
 */
public final class BasaltArenaClientCapture implements FabricClientGameTest {
    private static final int ORIGIN_X = 0;
    private static final int ORIGIN_Y = 100;
    private static final int ORIGIN_Z = 0;

    private record Shot(String name, double x, double y, double z, float yaw, float pitch) {}

    @Override
    public void runTest(ClientGameTestContext context) {
        if (!Boolean.getBoolean("moreminecrafts.basalt_arena.capture")) return;

        Properties properties = new Properties();
        properties.setProperty("online-mode", "false");
        properties.setProperty("difficulty", "normal");
        properties.setProperty("level-type", "minecraft:flat");
        properties.setProperty("generate-structures", "false");

        try (TestDedicatedServerContext server = context.worldBuilder().createServer(properties);
             TestDedicatedServerConnection connection = server.connect()) {
            context.waitFor(c -> c.player != null && c.level != null);
            server.runOnServer(s -> setupScene(s.overworld(), s.getPlayerList().getPlayers().getFirst()));
            context.runOnClient(c -> {
                if (!c.gui.hud.isHidden()) c.gui.hud.toggle();
            });

            List<Shot> shots = List.of(
                    // 1. Elevated 3/4 aerial overview of the entire Basalt Rift Arena
                    new Shot("basalt-arena-01-overview", 44.0, 126.0, 44.0, 135.0F, 34.0F),
                    // 2. Player-eye approach across the south lava bridge & lantern posts
                    new Shot("basalt-arena-02-entrance", 18.5, 108.5, 40.0, 180.0F, 8.0F),
                    // 3. Interior arena shot facing the central rift medallion, arches, and Basalt Rift Marauder
                    new Shot("basalt-arena-03-interior-marauder", 18.5, 108.0, 27.5, 180.0F, 4.0F),
                    // 4. All 4 Phase 1 & 2 newly implemented mobs lined up on the basalt showcase platform
                    new Shot("basalt-arena-04-mobs-lineup", 18.5, 108.2, -13.5, 180.0F, 6.0F)
            );

            int count = 0;
            for (Shot shot : shots) {
                server.runOnServer(s -> {
                    ServerLevel level = s.overworld();
                    var player = s.getPlayerList().getPlayers().getFirst();
                    player.setGameMode(GameType.SPECTATOR);
                    player.teleportTo(level, shot.x(), shot.y(), shot.z(), Set.of(), shot.yaw(), shot.pitch(), true);
                });
                connection.waitForClientboundPackets();
                context.waitTicks(35);
                context.runOnClient(c -> c.gui.toastManager().clear());
                context.waitTicks(3);
                System.out.println("BASALT_ARENA_SCREENSHOT " + context.takeScreenshot(shot.name()));
                count++;
            }
            System.out.println("BASALT_ARENA_CAPTURE_COMPLETE " + count);
        }
    }

    private static void setupScene(ServerLevel level, net.minecraft.server.level.ServerPlayer player) {
        player.setGameMode(GameType.SPECTATOR);

        // Surround with a dark volcanic basalt/blackstone ground bed so the arena sits in context
        for (int x = -14; x <= 50; x++) {
            for (int z = -30; z <= 50; z++) {
                level.setBlock(new BlockPos(x, ORIGIN_Y + 5, z),
                        ((x + z) & 1) == 0 ? Blocks.BASALT.defaultBlockState() : Blocks.BLACKSTONE.defaultBlockState(), 2);
                for (int y = ORIGIN_Y + 6; y <= ORIGIN_Y + 26; y++) {
                    level.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }

        // Load and place the actual Basalt Rift Arena NBT template
        StructureTemplate template = level.getStructureTemplateManager()
                .get(ModIds.id("basalt_rift_arena/arena"))
                .orElseThrow(() -> new AssertionError("Missing structure template moreminecrafts:basalt_rift_arena/arena"));
        template.placeInWorld(level, new BlockPos(ORIGIN_X, ORIGIN_Y, ORIGIN_Z),
                new BlockPos(ORIGIN_X, ORIGIN_Y, ORIGIN_Z), new StructurePlaceSettings(), level.getRandom(), 2);

        // Spawn Basalt Rift Marauder at the center of the arena
        spawnFrozen(level, NewMobEntities.BASALT_RIFT_MARAUDER, 18.5, ORIGIN_Y + 7.0, 18.5, 0.0F);

        // Build a lit showcase stage north of the arena for all 4 Phase 1 & 2 mobs
        for (int x = 10; x <= 27; x++) {
            for (int z = -24; z <= -12; z++) {
                level.setBlock(new BlockPos(x, ORIGIN_Y + 6, z), Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState(), 2);
            }
        }
        spawnFrozen(level, NewMobEntities.PIGLIN_BASTION_EXECUTIONER, 13.0, ORIGIN_Y + 7.0, -21.0, 0.0F);
        spawnFrozen(level, NewMobEntities.CRIMSON_NETHER_GOLEM, 16.5, ORIGIN_Y + 7.0, -21.0, 0.0F);
        spawnFrozen(level, NewMobEntities.ABYSSAL_DIVING_BELL_AUTOMATON, 20.5, ORIGIN_Y + 7.0, -21.0, 0.0F);
        spawnFrozen(level, NewMobEntities.BASALT_RIFT_MARAUDER, 24.0, ORIGIN_Y + 7.0, -21.0, 0.0F);
    }

    private static void spawnFrozen(ServerLevel level, EntityType<? extends Mob> type,
                                    double x, double y, double z, float yaw) {
        Mob mob = type.create(level, EntitySpawnReason.COMMAND);
        if (mob == null) throw new AssertionError("Failed to create mob: " + type);
        mob.snapTo(x, y, z, yaw, 0.0F);
        mob.setYBodyRot(yaw);
        mob.setYHeadRot(yaw);
        mob.setNoAi(true);
        level.addFreshEntity(mob);
    }
}
