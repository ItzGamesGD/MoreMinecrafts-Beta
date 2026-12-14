package dev.itzgamesgd.moreminecrafts.mixin;

import dev.itzgamesgd.moreminecrafts.boss.RiftWeaverRitual;
import net.minecraft.world.level.dimension.end.EnderDragonFight;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * While the Rift-Weaver ritual or fight holds the End's central island (return portal removed, island remade), the
 * vanilla dragon respawn is not started: it would rebuild the portal and the pillars under the running fight.
 * {@code require = 0}: if the method is renamed the guard is simply absent, never a startup failure.
 */
@Mixin(EnderDragonFight.class)
abstract class RiftWeaverDragonRespawnMixin {
    @Inject(method = "tryRespawn", at = @At("HEAD"), cancellable = true, require = 0)
    private void moreminecrafts$holdRespawnDuringRift(CallbackInfo callback) {
        if (RiftWeaverRitual.endArenaActive) callback.cancel();
    }
}
