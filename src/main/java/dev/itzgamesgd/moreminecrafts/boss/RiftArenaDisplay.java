package dev.itzgamesgd.moreminecrafts.boss;

import com.mojang.math.Transformation;
import dev.itzgamesgd.moreminecrafts.mixin.DisplayAccessor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Brightness;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Never-saved item display used by the Rift-Weaver summoning ritual ({@link RiftWeaverRitual}): the placed rift eyes,
 * the planetary rings, the laser beams and the far decorative islands and crystals. Purely visual; the ritual keeps its
 * real state in {@link RiftArenaData} and spawns these again after a restart, so a chunk save can never leave one behind.
 * A block item drawn by an item display is a unit cube centred on the entity, which the ritual's transforms rely on.
 */
public final class RiftArenaDisplay extends Display.ItemDisplay {
    public static final int ROLE_EYE = 1, ROLE_RING = 2, ROLE_BEAM = 3, ROLE_DECOR = 4;

    private int role;
    /** Socket direction (eye), ring index (ring) or any other id the ritual uses to find this display again. */
    private int index;

    public RiftArenaDisplay(EntityType<?> type, Level level) {
        super(type, level);
    }

    static RiftArenaDisplay spawn(ServerLevel level, Vec3 at, Item item, int role, int index, Transformation transform) {
        RiftArenaDisplay display = dev.itzgamesgd.moreminecrafts.mob.bone.BoneMobs.RIFT_ARENA_DISPLAY.create(level, EntitySpawnReason.TRIGGERED);
        if (display == null) return null;
        display.role = role;
        display.index = index;
        display.setPos(at.x, at.y, at.z);
        display.getSlot(0).set(new ItemStack(item));
        display.accessor().moreminecrafts$setBrightnessOverride(Brightness.FULL_BRIGHT);
        // The rings and the far islands are drawn well away from the entity, so they must stay visible from afar.
        display.accessor().moreminecrafts$setViewRange(6.0F);
        display.accessor().moreminecrafts$setTransformation(transform);
        level.addFreshEntity(display);
        return display;
    }

    /** Moves the display to a new transform, interpolated by the client over {@code ticks}. */
    void moveTo(Transformation transform, int ticks) {
        accessor().moreminecrafts$setTransformationInterpolationDelay(0);
        accessor().moreminecrafts$setTransformationInterpolationDuration(Math.max(0, ticks));
        accessor().moreminecrafts$setTransformation(transform);
    }

    public int role() { return role; }

    public int index() { return index; }

    private DisplayAccessor accessor() { return (DisplayAccessor) (Object) this; }

    @Override
    public boolean shouldBeSaved() { return false; }
}
