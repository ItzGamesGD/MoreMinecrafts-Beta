package dev.itzgamesgd.moreminecrafts.mixin;

import dev.itzgamesgd.moreminecrafts.special.t3.T3AttackContext;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Captures the swing's strength and jump-critical state for T3 passives before vanilla resets the attack timer. */
@Mixin(Player.class)
abstract class T3PlayerAttackMixin {
    @Shadow public abstract float getAttackStrengthScale(float a);

    @Shadow private boolean canCriticalAttack(Entity entity) { throw new AssertionError(); }

    @Inject(method = "attack", at = @At("HEAD"), cancellable = true)
    private void moreminecrafts$t3SwingStart(Entity entity, CallbackInfo ci) {
        Player self = (Player) (Object) this;
        if (self.level().isClientSide()) return;
        if (self instanceof net.minecraft.server.level.ServerPlayer sp
                && sp.getMainHandItem().getItem() instanceof dev.itzgamesgd.moreminecrafts.special.t3.PoseidonSpearItem
                && dev.itzgamesgd.moreminecrafts.special.t3.PoseidonSpearItem.isThrown(sp)) {
            ci.cancel();
            return;
        }
        boolean full = this.getAttackStrengthScale(0.5F) > 0.9F;
        T3AttackContext.begin(self, full, full && this.canCriticalAttack(entity), entity);
    }

    @Inject(method = "attack", at = @At("RETURN"))
    private void moreminecrafts$t3SwingEnd(Entity entity, CallbackInfo ci) {
        Player self = (Player) (Object) this;
        if (!self.level().isClientSide()) T3AttackContext.end(self, entity);
    }
}
