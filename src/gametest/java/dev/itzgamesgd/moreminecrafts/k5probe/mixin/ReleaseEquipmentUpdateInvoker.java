package dev.itzgamesgd.moreminecrafts.k5probe.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Test seam (release validation 2026-12-20): runs vanilla's own per-tick equipment diff, which removes the old
 * stack's attribute modifiers and adds the new stack's, on a mock player whose connection never ticks it.
 */
@Mixin(LivingEntity.class)
public interface ReleaseEquipmentUpdateInvoker {
    @Invoker("detectEquipmentUpdates")
    void moreminecrafts$detectEquipmentUpdates();
}
