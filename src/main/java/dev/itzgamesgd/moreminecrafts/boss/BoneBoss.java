package dev.itzgamesgd.moreminecrafts.boss;

import dev.itzgamesgd.moreminecrafts.mob.bone.BoneSkillMonster;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Boss bar, persistence and shared target helpers for the Phase 3/4 bosses (Rift-Weaver, Ferryman, sea dragon).
 * No natural spawn and no summon item: the summon rituals and arenas are deferred by the owner, so these bosses appear
 * only through {@code /summon} or {@code /mmmob}.
 */
public abstract class BoneBoss extends BoneSkillMonster {
    private final ServerBossEvent bossBar;

    protected BoneBoss(EntityType<? extends BoneBoss> type, Level level, BossEvent.BossBarColor color) {
        super(type, level);
        setPersistenceRequired();
        bossBar = new ServerBossEvent(UUID.randomUUID(), Component.translatable(type.getDescriptionId()), color,
                BossEvent.BossBarOverlay.PROGRESS);
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        bossBar.setProgress(getHealth() / getMaxHealth());
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        bossBar.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bossBar.removePlayer(player);
    }

    @Override
    public void remove(RemovalReason reason) {
        bossBar.removeAllPlayers();
        super.remove(reason);
    }

    /**
     * Boss stats inherit the Deep Sea Poseidon values until the equipment system is settled (owner 2026-12-09):
     * 140 health, 8 basic damage, 15% less damage taken, 0.75 knockback resistance.
     */
    public static final double INHERITED_HEALTH = DeepSeaPoseidon.Tuning.MAX_HEALTH;
    public static final float INHERITED_BASIC_DAMAGE = DeepSeaPoseidon.Tuning.BASIC_DAMAGE;
    public static final float INHERITED_DAMAGE_TAKEN = DeepSeaPoseidon.Tuning.DAMAGE_TAKEN;
    public static final double INHERITED_KNOCKBACK_RESISTANCE = DeepSeaPoseidon.Tuning.KNOCKBACK_RESISTANCE;
    /** Poseidon's skill tiers: heavy single hit (charge) and single ranged hit (throw). */
    public static final float INHERITED_HEAVY_SKILL = DeepSeaPoseidon.Tuning.CHARGE_DAMAGE;
    public static final float INHERITED_RANGED_SKILL = DeepSeaPoseidon.Tuning.THROW_DAMAGE;

    @Override
    public boolean hurtServer(ServerLevel level, net.minecraft.world.damagesource.DamageSource source, float amount) {
        return super.hurtServer(level, source, amount * INHERITED_DAMAGE_TAKEN);
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    protected int deathTicks() {
        return 50;
    }

    /** Whether {@code e} may be hit by this boss: alive, not this boss's kind, not a creative/spectator player. */
    protected boolean hittable(LivingEntity e) {
        if (e == this || !e.isAlive() || e.getType() == getType()) return false;
        return !(e instanceof ServerPlayer p) || !(p.isCreative() || p.isSpectator());
    }

    /** Hittable living entities whose bounding box comes within {@code r} of {@code at} (sphere test on box centre). */
    protected List<LivingEntity> within(ServerLevel level, Vec3 at, double r) {
        List<LivingEntity> out = new ArrayList<>();
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(r + 2.0), this::hittable)) {
            if (e.getBoundingBox().getCenter().distanceTo(at) <= r + e.getBbWidth() * 0.5) out.add(e);
        }
        return out;
    }

    /** Hittable entities touching the segment {@code from}..{@code to} within {@code radius}. */
    protected List<LivingEntity> along(ServerLevel level, Vec3 from, Vec3 to, double radius) {
        List<LivingEntity> out = new ArrayList<>();
        Vec3 d = to.subtract(from);
        double len = d.length();
        if (len < 1.0E-4) return out;
        Vec3 dir = d.scale(1.0 / len);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(radius + 1.0), this::hittable)) {
            Vec3 c = e.getBoundingBox().getCenter().subtract(from);
            double t = Math.max(0, Math.min(len, c.dot(dir)));
            if (c.subtract(dir.scale(t)).length() <= radius + e.getBbWidth() * 0.5 + e.getBbHeight() * 0.25) out.add(e);
        }
        return out;
    }

    /** End point of a beam from {@code from} along {@code dir}: stops at the first solid block, at most {@code range}. */
    protected Vec3 beamEnd(ServerLevel level, Vec3 from, Vec3 dir, double range) {
        for (double d = 0.5; d <= range; d += 0.5) {
            Vec3 p = from.add(dir.scale(d));
            net.minecraft.core.BlockPos bp = net.minecraft.core.BlockPos.containing(p);
            if (!level.getBlockState(bp).getCollisionShape(level, bp).isEmpty()) return p;
        }
        return from.add(dir.scale(range));
    }

    protected static boolean isEnderman(LivingEntity e) {
        return e.getType() == EntityTypes.ENDERMAN;
    }
}
