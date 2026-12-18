package dev.itzgamesgd.moreminecrafts.mixin;

import dev.itzgamesgd.moreminecrafts.client.t3.T3PoseidonFlightState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** Adds the Poseidon spear-flight pose flag to {@link LivingEntityRenderState}. */
@Mixin(LivingEntityRenderState.class)
abstract class T3PoseidonFlightStateMixin implements T3PoseidonFlightState {
    @Unique
    private boolean moreminecrafts$poseidonFlight;

    @Override
    public boolean moreminecrafts$isPoseidonFlight() {
        return moreminecrafts$poseidonFlight;
    }

    @Override
    public void moreminecrafts$setPoseidonFlight(boolean flying) {
        moreminecrafts$poseidonFlight = flying;
    }
}
