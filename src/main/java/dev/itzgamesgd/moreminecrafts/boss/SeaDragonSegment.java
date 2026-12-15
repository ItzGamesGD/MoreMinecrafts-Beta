package dev.itzgamesgd.moreminecrafts.boss;

import dev.itzgamesgd.moreminecrafts.mob.bone.BoneMobs;
import org.jetbrains.annotations.Nullable;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * One never-saved, invisible hitbox along the sea dragon's body (see {@link SeaDragonBody}). Players can hit it with
 * melee and projectiles; every hit goes to the dragon with the same damage (owner 2026-12-15: all segments equal). It
 * has no collision and is not pushed. It removes itself when its dragon is gone or stops moving it.
 */
public final class SeaDragonSegment extends Entity {
    @Nullable
    private PrismarineSeaDragon dragon;
    private int index;
    private int sinceMoved;

    public SeaDragonSegment(EntityType<?> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    @Nullable
    static SeaDragonSegment create(ServerLevel level, PrismarineSeaDragon dragon, int index) {
        SeaDragonSegment s = BoneMobs.SEA_DRAGON_SEGMENT.create(level, EntitySpawnReason.TRIGGERED);
        if (s == null) return null;
        s.dragon = dragon;
        s.index = index;
        return s;
    }

    @Nullable
    public PrismarineSeaDragon dragon() {
        return dragon;
    }

    public int index() {
        return index;
    }

    void follow(double x, double y, double z) {
        setPos(x, y, z);
        sinceMoved = 0;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) return;
        if (dragon == null || !dragon.isAlive() || dragon.isRemoved() || ++sinceMoved > SeaDragonBody.Tuning.ORPHAN_TICKS) discard();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (dragon == null || !dragon.isAlive() || isRemoved()) return false;
        if (source.getEntity() == dragon || source.getDirectEntity() == dragon) return false;
        return dragon.hurtServer(level, source, damage);
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    public boolean canBeCollidedWith(@Nullable Entity other) { return false; }

    @Override
    public boolean isPushable() { return false; }

    @Override
    public PushReaction getPistonPushReaction() { return PushReaction.IMMOVEABLE; }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    protected void readAdditionalSaveData(ValueInput input) {}

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {}

    @Override
    public boolean shouldBeSaved() { return false; }
}
