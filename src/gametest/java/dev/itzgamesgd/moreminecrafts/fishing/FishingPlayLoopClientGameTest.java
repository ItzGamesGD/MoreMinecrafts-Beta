package dev.itzgamesgd.moreminecrafts.fishing;

import com.google.gson.JsonParser;
import dev.itzgamesgd.moreminecrafts.client.FishingRodScreen;
import dev.itzgamesgd.moreminecrafts.client.MoreMinecraftsClient;
import dev.itzgamesgd.moreminecrafts.registry.ModDataComponents;
import dev.itzgamesgd.moreminecrafts.registry.ModItems;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Item registration and the complete fishing play loop through real client input: the rod's left-click menu,
 * equipment placement (including a refused wrong-family placement), casting, the bite and minigame HUD, a
 * green-zone capture, a red-zone miss, and a reopened menu. Server state is read back after each step.
 */
@SuppressWarnings("UnstableApiUsage")
public final class FishingPlayLoopClientGameTest implements FabricClientGameTest {
    private static final int SDL_MOUSE_BUTTON_LEFT = 1;
    private static final int SDL_MOUSE_BUTTON_RIGHT = 3;
    private static final int REEL = FishingEquipmentFamily.REEL.ordinal();
    private static final int CRANKBAIT = FishingEquipmentFamily.CRANKBAIT.ordinal();
    private static final int MINNOW = FishingEquipmentFamily.MINNOW.ordinal();
    /** Survival inventory indices where the fixture places the three tier-3 modules. */
    private static final int REEL_INVENTORY_SLOT = 9;
    private static final int CRANKBAIT_INVENTORY_SLOT = 10;
    private static final int MINNOW_INVENTORY_SLOT = 11;
    /** Standing position on the pool platform, set by the fixture and reused after the loop. */
    private static volatile BlockPos platformFeet;

    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestDedicatedServerContext server = context.worldBuilder().createServer();
             TestDedicatedServerConnection connection = server.connect()) {
            context.waitFor(client -> client.player != null && client.level != null
                    && client.getConnection() != null && client.getConnection().getConnection().isConnected());

            checkItemRegistration(context);

            prepareServerFixture(server);
            context.waitFor(client -> client.player.getInventory().getItem(REEL_INVENTORY_SLOT).is(
                    ModItems.equipmentItem(FishingEquipmentFamily.REEL, 3)));
            context.runOnClient(client -> {
                client.player.setYRot(90f);
                client.player.setXRot(-90f);
            });
            context.waitTicks(2);

            // 1. Left-click the sky while holding the rod opens the fishing equipment screen.
            openEquipmentScreen(context, server);
            context.takeScreenshot("fishing-play-loop-equipment-screen-open");

            // 2. Wrong-family placement is refused; the carried item stays on the cursor until its own slot.
            clickMenuSlot(context, playerSlotIndex(context, REEL_INVENTORY_SLOT));
            clickMenuSlot(context, CRANKBAIT);
            assertCarriedAndSlot(context, "reel refused by crankbait slot", ModItems.equipmentItem(FishingEquipmentFamily.REEL, 3), CRANKBAIT, false);
            clickMenuSlot(context, REEL);
            assertCarriedAndSlot(context, "reel placed in reel slot", ModItems.equipmentItem(FishingEquipmentFamily.REEL, 3), REEL, true);

            // 3. Remaining modules go to their own family slots through the real screen.
            placeFromInventory(context, CRANKBAIT_INVENTORY_SLOT, CRANKBAIT, FishingEquipmentFamily.CRANKBAIT);
            placeFromInventory(context, MINNOW_INVENTORY_SLOT, MINNOW, FishingEquipmentFamily.MINNOW);
            context.waitTicks(4);
            context.takeScreenshot("fishing-play-loop-all-three-equipped");

            assertServerEquipment(server, "all three tier-3 modules are stored on the rod");

            // 4. Close the screen and cast into the pool.
            closeScreen(context);
            context.runOnClient(client -> {
                client.player.setYRot(90f);
                client.player.setXRot(10f);
            });
            context.getInput().pressMouse(SDL_MOUSE_BUTTON_RIGHT);
            context.waitTicks(100);
            assertHookInWater(server, "the cast hook landed in the pool");

            // 5. Green-zone press captures a fish through the minigame HUD.
            startMinigame(context, server);
            context.waitFor(client -> !MoreMinecraftsClient.fishingChallengeActive());
            assertFishCount(server, 1, "green-zone press delivered one fish");
            context.takeScreenshot("fishing-play-loop-after-green-capture");

            // 6. Red-zone press misses: no second fish and the challenge ends.
            context.getInput().pressMouse(SDL_MOUSE_BUTTON_RIGHT);
            context.waitTicks(100);
            assertHookInWater(server, "second cast landed in the pool");
            startMinigameAtZone(context, server, FishingTiming.Zone.RED);
            context.waitFor(client -> !MoreMinecraftsClient.fishingChallengeActive());
            assertFishCount(server, 1, "red-zone press delivered nothing");

            // 7. The equipment screen reopens with the same modules after the loop.
            context.waitTicks(20);
            // Stand the player back on the platform and look at the sky, the same state the first opening used.
            returnToPlatform(server);
            context.waitFor(client -> client.player.getY() == platformFeet.getY());
            context.runOnClient(client -> client.player.setXRot(-90f));
            context.waitTicks(2);
            openEquipmentScreen(context, server);
            assertAllThreeSlotsShow(context);
            context.takeScreenshot("fishing-play-loop-equipment-reopened");
            closeScreen(context);

            System.out.println("FISHING_PLAY_LOOP_OK");
        }
    }

    // ------------------------------------------------------------------ registration (craft results)

    private static void checkItemRegistration(ClientGameTestContext context) {
        List<String> failures = context.computeOnClient(client -> {
            List<String> problems = new ArrayList<>();
            if (!BuiltInRegistries.ITEM.containsKey(Identifier.parse("minecraft:fishing_rod")))
                problems.add("minecraft:fishing_rod is not registered");
            for (FishingEquipmentFamily family : FishingEquipmentFamily.values()) {
                for (int tier = 1; tier <= 3; tier++) {
                    String path = family.name().toLowerCase() + "_" + tier;
                    if (!BuiltInRegistries.ITEM.containsKey(Identifier.parse("moreminecrafts:" + path)))
                        problems.add("moreminecrafts:" + path + " is not registered");
                    String result = recipeResult(path);
                    if (!("moreminecrafts:" + path).equals(result))
                        problems.add("recipe " + path + " crafts " + result);
                }
            }
            return problems;
        });
        if (!failures.isEmpty()) throw new AssertionError("Fishing item registration failed: " + failures);
        System.out.println("FISHING_ITEM_REGISTRATION_OK equipment=9 rod=1");
    }

    private static String recipeResult(String path) {
        try (InputStream stream = FishingPlayLoopClientGameTest.class.getResourceAsStream(
                "/data/moreminecrafts/recipe/" + path + ".json")) {
            if (stream == null) return "missing recipe json";
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8))
                    .getAsJsonObject().getAsJsonObject("result").get("id").getAsString();
        } catch (java.io.IOException exception) {
            return "unreadable recipe json: " + exception.getMessage();
        }
    }

    // ------------------------------------------------------------------ server fixture

    private static void prepareServerFixture(TestDedicatedServerContext server) {
        server.runOnServer(minecraftServer -> {
            ServerPlayer player = minecraftServer.getPlayerList().getPlayers().getFirst();
            player.setGameMode(GameType.SURVIVAL);
            player.getInventory().clearContent();
            player.getInventory().setItem(0, new ItemStack(Items.FISHING_ROD));
            player.getInventory().setItem(REEL_INVENTORY_SLOT, new ItemStack(ModItems.equipmentItem(FishingEquipmentFamily.REEL, 3)));
            player.getInventory().setItem(CRANKBAIT_INVENTORY_SLOT, new ItemStack(ModItems.equipmentItem(FishingEquipmentFamily.CRANKBAIT, 3)));
            player.getInventory().setItem(MINNOW_INVENTORY_SLOT, new ItemStack(ModItems.equipmentItem(FishingEquipmentFamily.MINNOW, 3)));
            BlockPos platform = buildPool(player.level(), player.blockPosition());
            platformFeet = platform;
            player.teleportTo(player.level(), platform.getX() + 0.5D, platform.getY(), platform.getZ() + 0.5D,
                    java.util.Set.<Relative>of(), player.getYRot(), player.getXRot(), true);
            player.inventoryMenu.broadcastChanges();
        });
    }

    /**
     * A 21x21 walled pool west of the player, built above the world floor. Eligibility needs 384 connected surface
     * cells and 64 columns at least 8 deep (WaterBodyValidator), and the world floor is at minY, so the floor sits at
     * minY, the surface at minY + 8, and the player stands on a stone platform level with the surface.
     * Returns the player's standing position.
     */
    private static BlockPos buildPool(Level level, BlockPos base) {
        BlockState stone = Blocks.STONE.defaultBlockState();
        BlockState water = Blocks.WATER.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();
        int floorY = level.getMinY();
        int surfaceY = floorY + 8;
        for (int x = -23; x <= -2; x++) {
            for (int z = -11; z <= 11; z++) {
                boolean wall = x == -23 || z == -11 || z == 11;
                for (int y = floorY; y <= surfaceY; y++) {
                    BlockPos pos = new BlockPos(base.getX() + x, y, base.getZ() + z);
                    if (wall || y == floorY) level.setBlock(pos, stone, 3);
                    else level.setBlock(pos, water, 3);
                }
                for (int y = surfaceY + 1; y <= surfaceY + 4; y++)
                    level.setBlock(new BlockPos(base.getX() + x, y, base.getZ() + z), air, 3);
            }
        }
        for (int x = -1; x <= 0; x++)
            for (int z = -1; z <= 1; z++)
                level.setBlock(new BlockPos(base.getX() + x, surfaceY, base.getZ() + z), stone, 3);
        // Clear everything overhead so a level look at the sky, and any upward look, meets only air for many blocks.
        int top = Math.min(level.getMaxY(), surfaceY + 60);
        for (int y = surfaceY + 1; y <= top; y++)
            for (int x = -24; x <= 3; x++)
                for (int z = -12; z <= 12; z++)
                    level.setBlock(new BlockPos(base.getX() + x, y, base.getZ() + z), air, 3);
        return new BlockPos(base.getX(), surfaceY + 1, base.getZ());
    }

    // ------------------------------------------------------------------ equipment screen

    private static void openEquipmentScreen(ClientGameTestContext context, TestDedicatedServerContext server) {
        context.runOnClient(client -> {
            if (client.gui.screen() != null) throw new AssertionError("A screen was open before the left-click: " + client.gui.screen());
            if (client.hitResult == null || client.hitResult.getType() != net.minecraft.world.phys.HitResult.Type.MISS)
                throw new AssertionError("The crosshair is not on empty sky: " + client.hitResult);
        });
        context.getInput().pressMouse(SDL_MOUSE_BUTTON_LEFT);
        // Record client and server state for the eight ticks after the click, so a failure shows what changed.
        StringBuilder trace = new StringBuilder();
        for (int tick = 0; tick < 8; tick++) {
            context.waitTick();
            String client = context.computeOnClient(c -> "screen=" + (c.gui.screen() == null ? "null" : c.gui.screen().getClass().getSimpleName())
                    + " hit=" + (c.hitResult == null ? "null" : c.hitResult.getType()) + " y=" + c.player.getY()
                    + " pitch=" + c.player.getXRot() + " hand=" + c.player.getMainHandItem().getItem());
            AtomicReference<String> serverState = new AtomicReference<>("");
            server.runOnServer(minecraftServer -> {
                ServerPlayer player = minecraftServer.getPlayerList().getPlayers().getFirst();
                serverState.set("menu=" + player.containerMenu.getClass().getSimpleName() + " y=" + player.getY()
                        + " hand=" + player.getMainHandItem().getItem());
            });
            trace.append("tick ").append(tick).append(" client[").append(client).append("] server[")
                    .append(serverState.get()).append("]\n");
        }
        System.out.println("FISHING_OPEN_TRACE\n" + trace);
        try {
            context.waitForScreen(FishingRodScreen.class);
        } catch (AssertionError timeout) {
            throw new AssertionError("The left-click did not open the fishing screen:\n" + trace, timeout);
        }
        context.waitTicks(2);
    }

    private static void returnToPlatform(TestDedicatedServerContext server) {
        server.runOnServer(minecraftServer -> {
            ServerPlayer player = minecraftServer.getPlayerList().getPlayers().getFirst();
            BlockPos feet = platformFeet;
            player.teleportTo(player.level(), feet.getX() + 0.5D, feet.getY(), feet.getZ() + 0.5D,
                    java.util.Set.<Relative>of(), player.getYRot(), -90f, true);
        });
    }

    private static void closeScreen(ClientGameTestContext context) {
        // onClose() sends the container-close packet, so the server's open menu is released; setScreen(null) alone leaves it open.
        context.runOnClient(client -> {
            if (client.gui.screen() != null) client.gui.screen().onClose();
            else client.gui.setScreen(null);
        });
        context.waitForScreen(null);
        context.waitTicks(2);
    }

    private static void placeFromInventory(ClientGameTestContext context, int inventorySlot, int equipmentSlot,
                                           FishingEquipmentFamily family) {
        clickMenuSlot(context, playerSlotIndex(context, inventorySlot));
        clickMenuSlot(context, equipmentSlot);
        assertCarriedAndSlot(context, family + " placed in its slot", ModItems.equipmentItem(family, 3), equipmentSlot, true);
    }

    /** Menu index of the survival inventory slot {@code inventorySlot} on the open fishing screen. */
    private static int playerSlotIndex(ClientGameTestContext context, int inventorySlot) {
        return context.computeOnClient(client -> {
            AbstractContainerMenu menu = client.player.containerMenu;
            for (int i = 0; i < menu.slots.size(); i++) {
                Slot slot = menu.getSlot(i);
                if (slot.container == client.player.getInventory() && slot.getContainerSlot() == inventorySlot) return i;
            }
            throw new AssertionError("Inventory slot " + inventorySlot + " is not on the fishing screen");
        });
    }

    private static void clickMenuSlot(ClientGameTestContext context, int menuIndex) {
        double[] point = context.computeOnClient(client -> {
            FishingRodScreen screen = (FishingRodScreen) client.gui.screen();
            if (screen == null) throw new AssertionError("The fishing screen closed during a click");
            Slot slot = screen.getMenu().getSlot(menuIndex);
            double scale = client.getWindow().getGuiScale();
            return new double[]{(field(screen, "leftPos") + slot.x + 8) * scale, (field(screen, "topPos") + slot.y + 8) * scale};
        });
        context.getInput().setCursorPos(point[0], point[1]);
        context.getInput().pressMouse(SDL_MOUSE_BUTTON_LEFT);
        context.waitTicks(3);
    }

    private static void assertCarriedAndSlot(ClientGameTestContext context, String label, Item expected, int equipmentSlot,
                                             boolean slotHoldsItem) {
        String problem = context.computeOnClient(client -> {
            AbstractContainerMenu menu = client.player.containerMenu;
            boolean slotState = menu.getSlot(equipmentSlot).getItem().is(expected);
            if (slotState != slotHoldsItem) return label + ": slot " + equipmentSlot + " holds " + menu.getSlot(equipmentSlot).getItem();
            if (slotHoldsItem && !menu.getCarried().isEmpty())
                return label + ": cursor still carries " + menu.getCarried();
            if (!slotHoldsItem && !menu.getCarried().is(expected))
                return label + ": cursor lost the item, carrying " + menu.getCarried();
            return "";
        });
        if (!problem.isEmpty()) throw new AssertionError(problem);
    }

    private static void assertAllThreeSlotsShow(ClientGameTestContext context) {
        String problem = context.computeOnClient(client -> {
            AbstractContainerMenu menu = client.player.containerMenu;
            Item[] expected = {ModItems.equipmentItem(FishingEquipmentFamily.REEL, 3),
                    ModItems.equipmentItem(FishingEquipmentFamily.CRANKBAIT, 3),
                    ModItems.equipmentItem(FishingEquipmentFamily.MINNOW, 3)};
            for (int i = 0; i < 3; i++)
                if (!menu.getSlot(i).getItem().is(expected[i])) return "slot " + i + " shows " + menu.getSlot(i).getItem();
            return "";
        });
        if (!problem.isEmpty()) throw new AssertionError("Reopened fishing screen: " + problem);
    }

    // ------------------------------------------------------------------ server readback

    private static void assertServerEquipment(TestDedicatedServerContext server, String label) {
        AtomicReference<String> problem = new AtomicReference<>("");
        server.runOnServer(minecraftServer -> {
            ServerPlayer player = minecraftServer.getPlayerList().getPlayers().getFirst();
            ItemStack rod = player.getInventory().getItem(0);
            RodEquipment equipment = rod.getOrDefault(ModDataComponents.ROD_EQUIPMENT, RodEquipment.EMPTY);
            if (equipment.tier(FishingEquipmentFamily.REEL) != 3 || equipment.tier(FishingEquipmentFamily.CRANKBAIT) != 3
                    || equipment.tier(FishingEquipmentFamily.MINNOW) != 3)
                problem.set(label + ": rod holds " + equipment);
        });
        if (!problem.get().isEmpty()) throw new AssertionError(problem.get());
    }

    private static void assertHookInWater(TestDedicatedServerContext server, String label) {
        AtomicReference<String> problem = new AtomicReference<>("");
        server.runOnServer(minecraftServer -> {
            ServerPlayer player = minecraftServer.getPlayerList().getPlayers().getFirst();
            FishingHook hook = player.fishing;
            if (hook == null) problem.set(label + ": no hook was cast");
            else if (!overWater(player, hook)) problem.set(label + ": the hook is not over water at " + hook.blockPosition());
        });
        if (!problem.get().isEmpty()) throw new AssertionError(problem.get());
    }

    /** A floating hook sits on the surface, so its own flag is unreliable; check the fluid at and below its block. */
    private static boolean overWater(ServerPlayer player, FishingHook hook) {
        var level = player.level();
        return level.getFluidState(hook.blockPosition()).is(net.minecraft.tags.FluidTags.WATER)
                || level.getFluidState(hook.blockPosition().below()).is(net.minecraft.tags.FluidTags.WATER);
    }

    private static void assertFishCount(TestDedicatedServerContext server, int expected, String label) {
        AtomicReference<Integer> count = new AtomicReference<>(-1);
        server.runOnServer(minecraftServer -> {
            ServerPlayer player = minecraftServer.getPlayerList().getPlayers().getFirst();
            int fish = 0;
            for (int i = 0; i < player.getInventory().getContainerSize(); i++)
                if (player.getInventory().getItem(i).getItem() instanceof FishItem) fish += player.getInventory().getItem(i).getCount();
            count.set(fish);
        });
        if (count.get() != expected) throw new AssertionError(label + ": expected " + expected + " fish, found " + count.get());
    }

    // ------------------------------------------------------------------ minigame

    private static void startMinigame(ClientGameTestContext context, TestDedicatedServerContext server) {
        startMinigameAtZone(context, server, FishingTiming.Zone.LIGHT_GREEN);
    }

    /** Bites the hook on the server, starts the HUD over the wire, then presses at the first tick in {@code zone}. */
    private static void startMinigameAtZone(ClientGameTestContext context, TestDedicatedServerContext server,
                                            FishingTiming.Zone zone) {
        AtomicReference<String> problem = new AtomicReference<>("");
        AtomicReference<String> beforeRetrieve = new AtomicReference<>("");
        server.runOnServer(minecraftServer -> {
            ServerPlayer player = minecraftServer.getPlayerList().getPlayers().getFirst();
            FishingHook hook = player.fishing;
            if (hook == null) {
                problem.set("no hook to bite");
                return;
            }
            try {
                Field biting = FishingHook.class.getDeclaredField("biting");
                biting.setAccessible(true);
                biting.setBoolean(hook, true);
            } catch (ReflectiveOperationException exception) {
                problem.set("could not set the bite: " + exception);
            }
            beforeRetrieve.set("eligibleBeforeRetrieve=" + WaterBodyValidator.isEligible(player.level(), hook.blockPosition())
                    + " hook=" + hook.blockPosition());
        });
        if (!problem.get().isEmpty()) throw new AssertionError(problem.get());
        context.getInput().pressMouse(SDL_MOUSE_BUTTON_RIGHT);
        try {
            context.waitFor(client -> MoreMinecraftsClient.fishingChallengeActive());
        } catch (AssertionError timeout) {
            throw new AssertionError("The bite did not start the minigame: " + beforeRetrieve.get()
                    + " after: " + diagnose(server), timeout);
        }
        context.waitFor(client -> zoneOf(client) == zone);
        context.getInput().pressMouse(SDL_MOUSE_BUTTON_RIGHT);
    }

    /** Server-side state that decides whether a retrieve starts the minigame. */
    private static String diagnose(TestDedicatedServerContext server) {
        AtomicReference<String> report = new AtomicReference<>("");
        server.runOnServer(minecraftServer -> {
            ServerPlayer player = minecraftServer.getPlayerList().getPlayers().getFirst();
            FishingHook hook = player.fishing;
            if (hook == null) {
                report.set("no hook on the server");
                return;
            }
            boolean biting = false;
            try {
                Field field = FishingHook.class.getDeclaredField("biting");
                field.setAccessible(true);
                biting = field.getBoolean(hook);
            } catch (ReflectiveOperationException ignored) {
                // Reported as false; the field is part of the vanilla hook.
            }
            boolean eligible = WaterBodyValidator.isEligible(player.level(), hook.blockPosition());
            report.set("hook=" + hook.blockPosition() + " inWater=" + hook.isInWater() + " biting=" + biting
                    + " waterEligible=" + eligible + " mainHand=" + player.getMainHandItem().getItem());
        });
        return report.get();
    }

    private static FishingTiming.Zone zoneOf(Minecraft client) {
        long start = staticLong("fishingChallengeStart");
        if (start < 0) return null;
        int difficulty = staticInt("fishingDifficulty");
        int technique = staticInt("fishingTechniqueLevel");
        double position = FishingTiming.position(client.level.getGameTime() - start, difficulty);
        return FishingTiming.zone(position, technique);
    }

    // ------------------------------------------------------------------ reflection helpers

    private static int field(AbstractContainerScreen<?> screen, String name) {
        try {
            Field field = AbstractContainerScreen.class.getDeclaredField(name);
            field.setAccessible(true);
            return field.getInt(screen);
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError("Could not read fishing screen position " + name, exception);
        }
    }

    private static long staticLong(String name) {
        try {
            Field field = MoreMinecraftsClient.class.getDeclaredField(name);
            field.setAccessible(true);
            return field.getLong(null);
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError("Could not read client minigame state " + name, exception);
        }
    }

    private static int staticInt(String name) {
        try {
            Field field = MoreMinecraftsClient.class.getDeclaredField(name);
            field.setAccessible(true);
            return field.getInt(null);
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError("Could not read client minigame state " + name, exception);
        }
    }
}
