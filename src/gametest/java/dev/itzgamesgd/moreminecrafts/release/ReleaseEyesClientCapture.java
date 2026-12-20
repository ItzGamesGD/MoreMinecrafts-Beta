package dev.itzgamesgd.moreminecrafts.release;

import dev.itzgamesgd.moreminecrafts.mob.CustomMobCatalog;
import dev.itzgamesgd.moreminecrafts.registry.ModDataComponents;
import dev.itzgamesgd.moreminecrafts.registry.ModItems;
import dev.itzgamesgd.moreminecrafts.skeleton.SkeletonKingState;
import dev.itzgamesgd.moreminecrafts.zombie.ZombieVariant;
import dev.itzgamesgd.moreminecrafts.zombie.ZombieVariantState;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.item.MissingItemModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Release validation 2026-12-20, EYES items: real-client screenshots of what only a person can judge (tooltips,
 * particles, textures, mob appearance, boss bar). Opt-in: {@code -Dmoreminecrafts.release.eyes=true}. Every screenshot
 * is named {@code release-eyes-<matrix id>-<what>} and announced with a {@code RELEASE_EYES_SHOT <id> <file>} line, so
 * the workflow can build an id-to-file index and a contact sheet. Nothing here judges the result.
 */
public final class ReleaseEyesClientCapture implements FabricClientGameTest {
    private static final int Y = 100;

    @Override
    public void runTest(ClientGameTestContext context) {
        if (!Boolean.getBoolean("moreminecrafts.release.eyes")) return;
        Properties properties = new Properties();
        properties.setProperty("online-mode", "false");
        properties.setProperty("difficulty", "normal");
        properties.setProperty("spawn-monsters", "false");
        try (TestDedicatedServerContext server = context.worldBuilder().createServer(properties);
             TestDedicatedServerConnection connection = server.connect()) {
            context.waitFor(c -> c.player != null && c.level != null);
            server.runOnServer(s -> {
                ServerLevel level = s.overworld();
                s.getCommands().performPrefixedCommand(s.createCommandSourceStack(), "time set 6000");
                s.getCommands().performPrefixedCommand(s.createCommandSourceStack(), "gamerule advance_time false");
                s.getCommands().performPrefixedCommand(s.createCommandSourceStack(), "gamerule spawn_mobs false");
                stage(level, 0, 0, 30);
                ServerPlayer p = player(s);
                p.setGameMode(GameType.CREATIVE);
                p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 20 * 900, 0, false, false));
            });
            connection.waitForClientboundPackets();
            context.waitTicks(40);

            tooltips(context, server, connection);
            materials(context, server, connection);
            flameCleave(context, server, connection);
            customMobs(context, server, connection);
            zombieVariants(context, server, connection);
            skeletonKing(context, server, connection);
            System.out.println("RELEASE_EYES_CAPTURE_COMPLETE");
        }
    }

    // ------------------------------------------------------------------ scenes

    /** LV-S3-03, LV-4B3-09 and the +20 milestone line: enhancement tooltips as the client draws them. */
    private static void tooltips(ClientGameTestContext context, TestDedicatedServerContext server, TestDedicatedServerConnection connection) {
        record Hover(int slot, String id, String what) {}
        List<Hover> hovers = List.of(
                new Hover(0, "LV-S3-03", "iron-sword-plus1"),
                new Hover(1, "LV-4B3-09", "elytra-plus5"),
                new Hover(2, "LV-4A-02", "diamond-sword-plus20"),
                new Hover(3, "LV-4B2-01", "bow-plus10"),
                new Hover(4, "LV-4B3-01", "diamond-chestplate-plus10"),
                new Hover(5, "LV-6-02", "material-items"));
        server.runOnServer(s -> {
            ServerPlayer p = player(s);
            // The survival inventory screen; in creative mode InventoryScreen hands over to the creative screen.
            p.setGameMode(GameType.SURVIVAL);
            p.teleportTo(s.overworld(), 0.5, Y, 0.5, Set.of(), 0.0F, 0.0F, true);
            p.getInventory().clearContent();
            p.getInventory().setItem(0, enhanced(Items.IRON_SWORD, 1));
            p.getInventory().setItem(1, enhanced(Items.ELYTRA, 5));
            p.getInventory().setItem(2, enhanced(Items.DIAMOND_SWORD, 20));
            p.getInventory().setItem(3, enhanced(Items.BOW, 10));
            p.getInventory().setItem(4, enhanced(Items.DIAMOND_CHESTPLATE, 10));
            int slot = 5;
            for (String id : List.of("raw_titanium", "titanium_ingot", "mythril", "etherium", "etherium_shard", "adamantium_ingot", "enhancement_stone")) {
                Item item = item(id);
                if (item != Items.AIR) p.getInventory().setItem(slot == 5 ? 5 : 9 + slot - 6, new ItemStack(item, 3));
                slot++;
            }
            p.getInventory().setItem(35, new ItemStack(ModItems.FLAME_SWORD));
            p.getInventory().setItem(34, new ItemStack(ModItems.WIND_SWORD));
            // Summon items whose item definitions were added on 2026-12-20; their icons appear in the same shot.
            p.getInventory().setItem(15, new ItemStack(ModItems.FORGEMASTER_SUMMON_EMBER));
            p.getInventory().setItem(16, new ItemStack(ModItems.POSEIDON_SUMMON_CONCH));
        });
        connection.waitForClientboundPackets();
        context.waitTicks(5);
        context.runOnClient(c -> { c.options.guiScale().set(3); });
        context.waitTick();
        context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
        context.waitForScreen(InventoryScreen.class);
        context.waitTicks(4);
        context.runOnClient(c -> {
            for (String id : List.of("forgemaster_summon_ember", "poseidon_summon_conch")) {
                var model = c.getModelManager().getItemModel(Identifier.fromNamespaceAndPath("moreminecrafts", id));
                if (model == null || model instanceof MissingItemModel) {
                    throw new AssertionError(id + " has no item definition: its icon renders as the missing model");
                }
            }
        });
        for (Hover hover : hovers) {
            double[] at = context.computeOnClient(c -> {
                AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) c.gui.screen();
                int left = intField(screen, "leftPos"), top = intField(screen, "topPos");
                var slot = c.player.inventoryMenu.getSlot(36 + hover.slot());
                double scale = c.getWindow().getGuiScale();
                return new double[] {(left + slot.x + 8) * scale, (top + slot.y + 8) * scale};
            });
            context.getInput().setCursorPos(at[0], at[1]);
            context.waitTicks(3);
            shot(context, hover.id(), "tooltip-" + hover.what());
        }
        context.getInput().setCursorPos(2, 2);
        context.waitTick();
        shot(context, "LV-6-02", "inventory-material-icons");
        context.setScreen(() -> null);
        context.waitTicks(2);
    }

    /** LV-6T-01, LV-6-02: every ore, debris and storage block placed in a row, seen in daylight. */
    private static void materials(ClientGameTestContext context, TestDedicatedServerContext server, TestDedicatedServerConnection connection) {
        List<String> blocks = List.of("titanium_ore", "deepslate_titanium_ore", "mythril_ore", "deepslate_mythril_ore", "etherium_ore",
                "deepslate_etherium_ore", "adamantium_debris", "titanium_block", "mythril_block", "etherium_block", "adamantium_block");
        server.runOnServer(s -> {
            ServerLevel level = s.overworld();
            int x = -11;
            for (String id : blocks) {
                Block block = BuiltInRegistries.BLOCK.getOptional(Identifier.fromNamespaceAndPath("moreminecrafts", id)).orElse(Blocks.AIR);
                if (block == Blocks.AIR) System.out.println("RELEASE_EYES_MISSING_BLOCK " + id);
                level.setBlockAndUpdate(new BlockPos(x, Y, 6), block.defaultBlockState());
                level.setBlockAndUpdate(new BlockPos(x, Y + 1, 6), Blocks.AIR.defaultBlockState());
                x += 2;
            }
            look(s, new Vec3(-1.0, Y + 2.2, 1.0), new Vec3(-1.0, Y + 0.5, 6.5));
        });
        connection.waitForClientboundPackets();
        hideHud(context, true);
        context.waitTicks(30);
        shot(context, "LV-6T-01", "material-blocks-row");
        server.runOnServer(s -> look(s, new Vec3(4.0, Y + 1.6, 3.5), new Vec3(-2.0, Y + 0.5, 6.5)));
        connection.waitForClientboundPackets();
        context.waitTicks(10);
        shot(context, "LV-6T-01", "material-blocks-angle");
        hideHud(context, false);
    }

    /** LV-5A-17: Flame Cleave particles in first person, frames every 2 ticks after a right-click cast. */
    private static void flameCleave(ClientGameTestContext context, TestDedicatedServerContext server, TestDedicatedServerConnection connection) {
        server.runOnServer(s -> {
            ServerLevel level = s.overworld();
            clearMobs(level);
            ServerPlayer p = player(s);
            p.setGameMode(GameType.SURVIVAL);
            p.teleportTo(level, 0.5, Y, -6.5, Set.of(), 0.0F, 10.0F, true);
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.FLAME_SWORD));
            for (int i = -1; i <= 1; i++) {
                Mob cow = EntityTypes.COW.create(level, EntitySpawnReason.COMMAND);
                cow.snapTo(0.5 + i * 1.5, Y, -3.5, 180.0F, 0.0F);
                cow.setNoAi(true);
                level.addFreshEntity(cow);
            }
        });
        connection.waitForClientboundPackets();
        context.waitTicks(20);
        shot(context, "LV-5A-17", "flame-cleave-before");
        server.runOnServer(s -> {
            ServerPlayer p = player(s);
            p.getMainHandItem().use(s.overworld(), p, InteractionHand.MAIN_HAND);
        });
        for (int i = 0; i < 8; i++) {
            context.waitTicks(2);
            shot(context, "LV-5A-17", "flame-cleave-frame-%02d".formatted(i));
        }
        server.runOnServer(s -> {
            clearMobs(s.overworld());
            player(s).setGameMode(GameType.CREATIVE);
        });
        context.waitTicks(10);
    }

    /** LV-OCT7-13: every custom vanilla-model mob in a grid, NoAI, from two angles. */
    private static void customMobs(ClientGameTestContext context, TestDedicatedServerContext server, TestDedicatedServerConnection connection) {
        List<EntityType<?>> types = new ArrayList<>();
        for (Field field : CustomMobCatalog.class.getDeclaredFields()) {
            if (!Modifier.isStatic(field.getModifiers()) || !EntityType.class.isAssignableFrom(field.getType())) continue;
            try {
                types.add((EntityType<?>) field.get(null));
            } catch (IllegalAccessException error) {
                throw new AssertionError(error);
            }
        }
        System.out.println("RELEASE_EYES_CUSTOM_MOBS " + types.size());
        // Undead burn in daylight and the flames hide their models; night (the player keeps Night Vision) avoids that.
        server.runOnServer(s -> s.getCommands().performPrefixedCommand(s.createCommandSourceStack(), "time set 18000"));
        int perRow = 8;
        for (int page = 0; page * perRow * 2 < types.size(); page++) {
            int from = page * perRow * 2;
            List<EntityType<?>> slice = types.subList(from, Math.min(types.size(), from + perRow * 2));
            server.runOnServer(s -> {
                ServerLevel level = s.overworld();
                clearMobs(level);
                for (int i = 0; i < slice.size(); i++) {
                    Entity e = slice.get(i).create(level, EntitySpawnReason.COMMAND);
                    if (e == null) continue;
                    double x = -10.5 + (i % perRow) * 3.0, z = i < perRow ? 4.5 : 9.5;
                    e.snapTo(x, Y + (e.getType().getHeight() < 1.0F ? 0.5 : 0.0), z, 180.0F, 0.0F);
                    if (e instanceof Mob mob) { mob.setNoAi(true); mob.setPersistenceRequired(); mob.setYHeadRot(180.0F); mob.yBodyRot = 180.0F; }
                    e.setNoGravity(true);
                    level.addFreshEntity(e);
                    System.out.println("RELEASE_EYES_MOB " + BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()));
                }
                look(s, new Vec3(0.0, Y + 3.0, -4.5), new Vec3(0.0, Y + 0.8, 7.0));
            });
            connection.waitForClientboundPackets();
            hideHud(context, true);
            context.waitTicks(30);
            shot(context, "LV-OCT7-13", "custom-mobs-p%02d-front".formatted(page));
            server.runOnServer(s -> look(s, new Vec3(12.0, Y + 2.5, 0.0), new Vec3(0.0, Y + 0.8, 7.0)));
            connection.waitForClientboundPackets();
            context.waitTicks(10);
            shot(context, "LV-OCT7-13", "custom-mobs-p%02d-side".formatted(page));
        }
        hideHud(context, false);
    }

    /** LV-8A-02 (TNT helmet), LV-8B-02/03 (2.0 scale, pickaxe): Bomb, Leap and Mining Giant side by side. */
    private static void zombieVariants(ClientGameTestContext context, TestDedicatedServerContext server, TestDedicatedServerConnection connection) {
        server.runOnServer(s -> {
            ServerLevel level = s.overworld();
            clearMobs(level);
            double x = -3.5;
            for (ZombieVariant variant : List.of(ZombieVariant.NORMAL, ZombieVariant.BOMB, ZombieVariant.LEAP, ZombieVariant.MINING_GIANT)) {
                Zombie zombie = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
                zombie.snapTo(x, Y, 6.5, 180.0F, 0.0F);
                ((ZombieVariantState) zombie).moreminecrafts$setVariant(variant);
                zombie.setNoAi(true);
                zombie.setPersistenceRequired();
                zombie.setYHeadRot(180.0F);
                zombie.yBodyRot = 180.0F;
                level.addFreshEntity(zombie);
                x += 2.5;
            }
            look(s, new Vec3(0.3, Y + 2.0, 0.0), new Vec3(0.3, Y + 1.2, 6.5));
        });
        connection.waitForClientboundPackets();
        hideHud(context, true);
        context.waitTicks(30);
        shot(context, "LV-8A-02", "zombie-normal-bomb-leap-giant");
        shot(context, "LV-8B-02", "zombie-normal-bomb-leap-giant");
        hideHud(context, false);
    }

    /** LV-9A-02 (scale, gold helmet, name), LV-9A-07 (boss bar): the Skeleton King with the HUD shown. */
    private static void skeletonKing(ClientGameTestContext context, TestDedicatedServerContext server, TestDedicatedServerConnection connection) {
        server.runOnServer(s -> {
            ServerLevel level = s.overworld();
            clearMobs(level);
            Skeleton plain = EntityTypes.SKELETON.create(level, EntitySpawnReason.COMMAND);
            plain.snapTo(-1.5, Y, 6.5, 180.0F, 0.0F);
            plain.setNoAi(true);
            level.addFreshEntity(plain);
            Skeleton king = EntityTypes.SKELETON.create(level, EntitySpawnReason.COMMAND);
            king.snapTo(1.5, Y, 6.5, 180.0F, 0.0F);
            ((SkeletonKingState) king).moreminecrafts$makeSkeletonKing();
            king.setPersistenceRequired();
            level.addFreshEntity(king);
            look(s, new Vec3(0.0, Y + 1.8, 1.0), new Vec3(0.0, Y + 1.3, 6.5));
            // look() leaves the player a spectator, and the boss bar is never shown to spectators.
            ServerPlayer p = player(s);
            p.setGameMode(GameType.CREATIVE);
            p.getAbilities().flying = true;
            p.onUpdateAbilities();
        });
        connection.waitForClientboundPackets();
        context.waitTicks(40);
        shot(context, "LV-9A-02", "skeleton-king-beside-skeleton");
        shot(context, "LV-9A-07", "skeleton-king-boss-bar");
    }

    // ------------------------------------------------------------------ helpers

    private static void shot(ClientGameTestContext context, String id, String what) {
        context.runOnClient(c -> c.gui.toastManager().clear());
        String name = "release-eyes-" + id + "-" + what;
        context.takeScreenshot(name);
        System.out.println("RELEASE_EYES_SHOT " + id + " " + name + ".png");
    }

    private static void hideHud(ClientGameTestContext context, boolean hidden) {
        context.runOnClient(c -> { if (c.gui.hud.isHidden() != hidden) c.gui.hud.toggle(); });
    }

    private static ServerPlayer player(MinecraftServer s) {
        return s.getPlayerList().getPlayers().getFirst();
    }

    private static void look(MinecraftServer s, Vec3 eye, Vec3 at) {
        ServerPlayer p = player(s);
        Vec3 d = at.subtract(eye);
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) Math.toDegrees(-Math.atan2(d.y, Math.hypot(d.x, d.z)));
        p.setGameMode(GameType.SPECTATOR);
        p.teleportTo(s.overworld(), eye.x, eye.y - 1.62, eye.z, Set.of(), yaw, pitch, true);
    }

    private static void clearMobs(ServerLevel level) {
        for (Entity e : level.getEntitiesOfClass(Entity.class, AABB.ofSize(new Vec3(0, Y, 0), 80, 40, 80), e -> !(e instanceof ServerPlayer))) e.discard();
    }

    private static void stage(ServerLevel level, int cx, int cz, int r) {
        for (int x = cx - r; x <= cx + r; x++) {
            for (int z = cz - r; z <= cz + r; z++) {
                level.setBlockAndUpdate(new BlockPos(x, Y - 1, z), ((x + z) & 1) == 0 ? Blocks.SMOOTH_STONE.defaultBlockState() : Blocks.STONE.defaultBlockState());
                for (int y = Y; y <= Y + 12; y++) level.setBlockAndUpdate(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState());
            }
        }
    }

    private static ItemStack enhanced(Item item, int level) {
        ItemStack stack = new ItemStack(item);
        stack.set(ModDataComponents.ENHANCEMENT_LEVEL, level);
        return stack;
    }

    private static Item item(String id) {
        return BuiltInRegistries.ITEM.getOptional(Identifier.fromNamespaceAndPath("moreminecrafts", id)).orElse(Items.AIR);
    }

    private static int intField(Object instance, String name) {
        for (Class<?> type = instance.getClass(); type != null; type = type.getSuperclass()) {
            try {
                Field field = type.getDeclaredField(name);
                field.setAccessible(true);
                return field.getInt(instance);
            } catch (NoSuchFieldException ignored) {
                // Search the parent type.
            } catch (ReflectiveOperationException error) {
                throw new AssertionError(error);
            }
        }
        throw new AssertionError("No field " + name);
    }
}
