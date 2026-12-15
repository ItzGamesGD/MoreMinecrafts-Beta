package dev.itzgamesgd.moreminecrafts.equipment;

import com.mojang.math.Transformation;
import dev.itzgamesgd.moreminecrafts.core.ModIds;
import dev.itzgamesgd.moreminecrafts.enchantment.EnchantmentRuntime;
import dev.itzgamesgd.moreminecrafts.mixin.DisplayAccessor;
import dev.itzgamesgd.moreminecrafts.progression.KnowledgeRuntime;
import dev.itzgamesgd.moreminecrafts.progression.XpQuestTracking;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * Research V4 {@code throwable_pickaxe} (owner-approved design, checkpoint 2026-10-17 section 6, adopted 2026-12-14):
 * a researched player right-clicks with a pickaxe (off hand empty, so a torch, shield or food in the off hand keeps its
 * normal use) to throw it up to 24 blocks. It flies visibly spinning; on a block hit it mines the impact block and, for
 * an ore, the connected vein up to 16 blocks in total, under normal tool eligibility, drop, durability, enchantment,
 * protection and loaded-chunk rules, then returns automatically.
 *
 * <p>The server owns one unique tool: it leaves the hand into {@link EquipmentAttachments#THROWN_PICKAXE} (persistent,
 * so it survives logout and restart) and comes back exactly once: into the inventory, else dropped at the player; on
 * death it drops where the player died; after a logout or restart it is returned on the next join. The spinning
 * display is a cosmetic copy that cannot be picked up; it is removed when the flight ends and any leftover copy is
 * discarded when it loads.
 */
public final class ThrownPickaxeRuntime {
    public static final String RESEARCH_ID = "throwable_pickaxe";
    /** XP quest counter: blocks mined by thrown pickaxes ({@code xpq.grw.throwable_pickaxe}). */
    public static final String BLOCKS_COUNTER = "thrown_pickaxe_blocks";
    public static final double MAX_RANGE = 24.0D;
    public static final int VEIN_LIMIT = 16;
    static final double SPEED_BLOCKS_PER_TICK = 2.0D;
    /** Radians of spin per tick (under half a turn, so client interpolation follows the right direction). */
    private static final float SPIN_PER_TICK = 1.2F;
    static final String DISPLAY_TAG = "moreminecrafts.thrown_pickaxe_display";
    private static final TagKey<Block> ORES = TagKey.create(Registries.BLOCK, ModIds.id("vein_mining_ores"));

    /** One in-memory flight per player; the tool itself is stored durably in the attachment. */
    static final class Flight {
        final UUID owner;
        final ServerLevel level;
        final Vec3 origin;
        final Vec3 impact;
        final BlockPos hit;
        final int outTicks;
        Display.ItemDisplay display;
        int age;
        boolean mined;

        Flight(UUID owner, ServerLevel level, Vec3 origin, Vec3 impact, BlockPos hit, int outTicks) {
            this.owner = owner; this.level = level; this.origin = origin; this.impact = impact; this.hit = hit; this.outTicks = outTicks;
        }
    }

    private static final Map<UUID, Flight> FLIGHTS = new HashMap<>();
    /** Displays of live flights, recorded before they join the world so the load cleanup never removes them. */
    private static final Set<UUID> LIVE_DISPLAYS = new HashSet<>();

    private ThrownPickaxeRuntime() {}

    public static void initialize() {
        UseItemCallback.EVENT.register((player, level, hand) -> {
            if (hand == InteractionHand.MAIN_HAND && player instanceof ServerPlayer serverPlayer && !level.isClientSide()
                    && throwFromHand(serverPlayer)) return InteractionResult.SUCCESS_SERVER;
            return InteractionResult.PASS;
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (FLIGHTS.isEmpty()) return;
            for (UUID id : Set.copyOf(FLIGHTS.keySet())) {
                ServerPlayer player = server.getPlayerList().getPlayer(id);
                Flight flight = FLIGHTS.get(id);
                if (flight == null) continue;
                if (player == null || !player.isAlive()) end(id);   // the durable copy is returned on join or dropped on death
                else tick(player, flight);
            }
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof ServerPlayer player) died(player);
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> restore(handler.player));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> end(handler.player.getUUID()));
        // A display copy left behind by a crash or an unload mid-flight is only cosmetic: discard it when it loads.
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof Display.ItemDisplay display && display.entityTags().contains(DISPLAY_TAG)
                    && !LIVE_DISPLAYS.contains(display.getUUID())) display.discard();
        });
    }

    /** Starts a flight from the player's main hand; false when the throw is not allowed. */
    public static boolean throwFromHand(ServerPlayer player) {
        ItemStack held = player.getMainHandItem();
        if (!held.is(ItemTags.PICKAXES) || FLIGHTS.containsKey(player.getUUID())) return false;
        if (!player.getOffhandItem().isEmpty()) return false;
        if (!KnowledgeRuntime.researched(player, RESEARCH_ID)) return false;
        if (!player.getAttachedOrElse(EquipmentAttachments.THROWN_PICKAXE, ItemStack.EMPTY).isEmpty()) return false;
        ServerLevel level = player.level();
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(MAX_RANGE));
        BlockHitResult hit = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        boolean block = hit.getType() == HitResult.Type.BLOCK;
        Vec3 impact = block ? hit.getLocation() : end;
        double distance = Math.max(1.0D, eye.distanceTo(impact));
        int outTicks = Math.max(1, (int) Math.ceil(distance / SPEED_BLOCKS_PER_TICK));
        ItemStack tool = held.copy();
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setAttached(EquipmentAttachments.THROWN_PICKAXE, tool);
        Flight flight = new Flight(player.getUUID(), level, eye, impact, block ? hit.getBlockPos().immutable() : null, outTicks);
        flight.display = spawnDisplay(level, eye, tool, player.getYRot());
        FLIGHTS.put(player.getUUID(), flight);
        level.playSound(null, player.blockPosition(), SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 1.0F, 1.2F);
        return true;
    }

    /** True while the player has a pickaxe in the air. */
    public static boolean flying(ServerPlayer player) { return FLIGHTS.containsKey(player.getUUID()); }

    /** True while the player's flight shows its spinning display in the world. */
    public static boolean displayShown(ServerPlayer player) {
        Flight flight = FLIGHTS.get(player.getUUID());
        return flight != null && flight.display != null && !flight.display.isRemoved()
                && flight.level.getEntity(flight.display.getUUID()) == flight.display;
    }

    /** Advances the player's flight by one server tick (what the server tick does); false when nothing is in flight. */
    public static boolean advance(ServerPlayer player) {
        Flight flight = FLIGHTS.get(player.getUUID());
        if (flight == null) return false;
        tick(player, flight);
        return true;
    }

    /** Advances one flight by one tick: impact at the end of the outbound leg, landing at the end of the return leg. */
    static void tick(ServerPlayer player, Flight flight) {
        flight.age++;
        if (flight.age < flight.outTicks) {
            move(flight, flight.origin.lerp(flight.impact, flight.age / (double) flight.outTicks));
            return;
        }
        if (flight.age == flight.outTicks && !flight.mined) {
            flight.mined = true;
            move(flight, flight.impact);
            ItemStack tool = player.getAttachedOrElse(EquipmentAttachments.THROWN_PICKAXE, ItemStack.EMPTY);
            if (flight.hit != null && flight.level == player.level()) mineAtImpact(player, flight, tool);
            return;
        }
        if (flight.age < flight.outTicks * 2 && flight.level == player.level()) {
            double back = (flight.age - flight.outTicks) / (double) flight.outTicks;
            move(flight, flight.impact.lerp(player.getEyePosition(), back));
            return;
        }
        end(flight.owner);
        giveBack(player);
    }

    private static Display.ItemDisplay spawnDisplay(ServerLevel level, Vec3 at, ItemStack tool, float yaw) {
        Display.ItemDisplay display = EntityTypes.ITEM_DISPLAY.create(level, EntitySpawnReason.TRIGGERED);
        if (display == null) return null;
        display.setPos(at.x, at.y, at.z);
        display.setYRot(yaw);
        display.getSlot(0).set(tool.copy());
        display.addTag(DISPLAY_TAG);
        DisplayAccessor accessor = (DisplayAccessor) (Object) display;
        accessor.moreminecrafts$setPosRotInterpolationDuration(1);
        accessor.moreminecrafts$setViewRange(1.0F);
        LIVE_DISPLAYS.add(display.getUUID());
        if (!level.addFreshEntity(display)) {
            LIVE_DISPLAYS.remove(display.getUUID());
            return null;
        }
        return display;
    }

    /** Moves the cosmetic display (spinning end over end) and leaves a short trail. */
    private static void move(Flight flight, Vec3 at) {
        flight.level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 2, 0.05D, 0.05D, 0.05D, 0.0D);
        Display.ItemDisplay display = flight.display;
        if (display == null || display.isRemoved()) return;
        display.setPos(at.x, at.y, at.z);
        DisplayAccessor accessor = (DisplayAccessor) (Object) display;
        accessor.moreminecrafts$setTransformationInterpolationDelay(0);
        accessor.moreminecrafts$setTransformationInterpolationDuration(1);
        accessor.moreminecrafts$setTransformation(new Transformation(null,
                new Quaternionf().rotationX(-flight.age * SPIN_PER_TICK), null, null));
    }

    /** Mines the hit block, and its connected vein if it is an ore, with the in-flight tool borrowed into the main hand. */
    private static void mineAtImpact(ServerPlayer player, Flight flight, ItemStack tool) {
        if (tool.isEmpty()) return;
        ItemStack previous = player.getMainHandItem();
        player.setItemInHand(InteractionHand.MAIN_HAND, tool);
        int mined = 0;
        try {
            mined = mineVein(player, flight.level, flight.hit);
        } finally {
            ItemStack after = player.getMainHandItem();
            player.setItemInHand(InteractionHand.MAIN_HAND, previous);
            // Damage, or breaking, follows the normal durability rules of the blocks actually mined.
            player.setAttached(EquipmentAttachments.THROWN_PICKAXE, after.isEmpty() ? ItemStack.EMPTY : after);
        }
        if (mined > 0) XpQuestTracking.addCounter(player, BLOCKS_COUNTER, mined);
    }

    /** Breaks the origin block and, for an ore, connected blocks of the same type, at most {@link #VEIN_LIMIT} in total. */
    static int mineVein(ServerPlayer player, ServerLevel level, BlockPos origin) {
        BlockState target = level.getBlockState(origin);
        boolean vein = target.is(ORES);
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(origin);
        seen.add(origin);
        int mined = 0;
        while (!queue.isEmpty() && mined < VEIN_LIMIT) {
            BlockPos pos = queue.removeFirst();
            if (!canMine(player, level, pos, target, pos.equals(origin))) continue;
            // The throw keeps its own limit: Vein Mining on the tool does not chain past it. A break that a hook or
            // block refused can still report true, so only a block that is really gone counts.
            if (!EnchantmentRuntime.breakWithoutChain(() -> player.gameMode.destroyBlock(pos))) continue;
            if (level.getBlockState(pos).is(target.getBlock())) continue;
            mined++;
            if (!vein) break;
            for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) for (int z = -1; z <= 1; z++) {
                BlockPos next = pos.offset(x, y, z);
                if (seen.add(next)) queue.addLast(next);
            }
        }
        return mined;
    }

    /** Normal tool eligibility, protection and loaded-chunk rules; a vein follows the origin block's type only. */
    static boolean canMine(ServerPlayer player, ServerLevel level, BlockPos pos, BlockState origin, boolean isOrigin) {
        if (!level.hasChunkAt(pos) || !level.getWorldBorder().isWithinBounds(pos) || !level.mayInteract(player, pos)) return false;
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || (!isOrigin && !state.is(origin.getBlock()))) return false;
        if (isOrigin && !state.is(origin.getBlock())) return false;
        if (state.getDestroySpeed(level, pos) < 0.0F || !state.is(BlockTags.MINEABLE_WITH_PICKAXE)) return false;
        ItemStack tool = player.getMainHandItem();
        return !tool.isEmpty() && tool.isCorrectToolForDrops(state);
    }

    /** Ends the in-memory flight and removes its cosmetic display; the stored tool is untouched. */
    private static void end(UUID owner) {
        Flight flight = FLIGHTS.remove(owner);
        if (flight != null && flight.display != null) {
            LIVE_DISPLAYS.remove(flight.display.getUUID());
            flight.display.discard();
        }
    }

    /** Hands the stored tool back exactly once: into the inventory, otherwise dropped at the player's feet. */
    static void giveBack(ServerPlayer player) {
        ItemStack tool = player.getAttachedOrElse(EquipmentAttachments.THROWN_PICKAXE, ItemStack.EMPTY);
        player.setAttached(EquipmentAttachments.THROWN_PICKAXE, ItemStack.EMPTY);
        if (tool.isEmpty()) return;
        if (!player.getInventory().add(tool) && !tool.isEmpty()) player.spawnAtLocation(player.level(), tool);
        player.level().playSound(null, player.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.6F, 1.0F);
    }

    /** Death: the tool drops where the player died instead of returning into an inventory that is being emptied. */
    public static void died(ServerPlayer player) {
        end(player.getUUID());
        ItemStack tool = player.getAttachedOrElse(EquipmentAttachments.THROWN_PICKAXE, ItemStack.EMPTY);
        player.setAttached(EquipmentAttachments.THROWN_PICKAXE, ItemStack.EMPTY);
        if (!tool.isEmpty()) player.spawnAtLocation(player.level(), tool);
    }

    /** A tool still stored from before a logout or restart is returned on the next join. */
    public static void restore(ServerPlayer player) {
        end(player.getUUID());
        giveBack(player);
    }
}
