package dev.itzgamesgd.moreminecrafts.sample;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;

/** Inert model-preview entity: vanilla default attributes, no AI, never saved. Validation only. */
public final class SampleModelMob extends Mob {
    public SampleModelMob(EntityType<? extends Mob> type, Level level) {
        super(type, level);
        setNoAi(true);
        setInvulnerable(true);
        setPersistenceRequired();
    }
}
