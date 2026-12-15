package dev.itzgamesgd.moreminecrafts.k5probe.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Test seam: lets T3 GameTests give a mock player a fully recharged swing (its attack timer never ticks). */
@Mixin(LivingEntity.class)
public interface T3TestAttackStrengthAccessor {
    @Accessor("attackStrengthTicker")
    void moreminecrafts$setAttackStrengthTicker(int ticks);
}
