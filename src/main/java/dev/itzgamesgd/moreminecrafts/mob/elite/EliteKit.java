package dev.itzgamesgd.moreminecrafts.mob.elite;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Skill/attack primitives shared by the sea and nether elite mobs. All values come from {@link EliteDefs}. */
final class EliteKit {
    private EliteKit() {}

    /** Hostile-to-mob victims: players and other non-monster living entities (never other monsters). */
    static boolean isVictim(EliteMob m, LivingEntity e) {
        return e != m && e.isAlive() && !(e instanceof Monster) && !e.isSpectator()
                && !(e instanceof Player p && (p.isCreative() || p.isSpectator()));
    }

    static List<LivingEntity> victimsIn(EliteMob m, AABB box) {
        return m.level().getEntitiesOfClass(LivingEntity.class, box, e -> isVictim(m, e));
    }

    static boolean hurt(EliteMob m, LivingEntity t, float amount) {
        if (!(m.level() instanceof ServerLevel level)) return false;
        return t.hurtServer(level, level.damageSources().mobAttack(m), amount);
    }

    /** Pushes the target away from the mob; strength follows vanilla knockback (resisted by knockback resistance). */
    static void knock(EliteMob m, LivingEntity t, double strength, double lift) {
        Vec3 away = t.position().subtract(m.position()).multiply(1, 0, 1);
        if (away.lengthSqr() < 1.0E-4) away = m.getLookAngle().multiply(1, 0, 1);
        away = away.normalize();
        double resist = 1.0 - t.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE);
        t.setDeltaMovement(t.getDeltaMovement().add(away.x * strength * resist, lift, away.z * strength * resist));
        t.syncVelocity = true;
    }

    static void effect(LivingEntity t, Holder<MobEffect> effect, int ticks, int amplifier) {
        t.addEffect(new MobEffectInstance(effect, ticks, amplifier));
    }

    static void fire(LivingEntity t, float seconds) {
        t.igniteForSeconds(seconds);
    }

    static void face(EliteMob m, LivingEntity t) {
        Vec3 d = t.position().subtract(m.position());
        float yaw = (float) (Math.toDegrees(Math.atan2(d.z, d.x)) - 90.0);
        m.setYRot(yaw);
        m.yBodyRot = yaw;
        m.yHeadRot = yaw;
    }

    /** Victims inside a horizontal cone in front of the mob (half angle in degrees, 180 = everything in front). */
    static void cone(EliteMob m, double reach, double halfAngleDeg, Consumer<LivingEntity> onHit) {
        Vec3 look = m.getLookAngle().multiply(1, 0, 1).normalize();
        AABB box = m.getBoundingBox().inflate(reach, 1.0, reach);
        for (LivingEntity e : victimsIn(m, box)) {
            Vec3 to = e.position().subtract(m.position()).multiply(1, 0, 1);
            double dist = to.length() - (e.getBbWidth() + m.getBbWidth()) / 2.0;
            if (dist > reach) continue;
            if (to.lengthSqr() > 1.0E-4 && look.dot(to.normalize()) < Math.cos(Math.toRadians(halfAngleDeg))) continue;
            onHit.accept(e);
        }
    }

    static void behind(EliteMob m, double reach, Consumer<LivingEntity> onHit) {
        Vec3 look = m.getLookAngle().multiply(1, 0, 1).normalize();
        AABB box = m.getBoundingBox().inflate(reach, 1.0, reach);
        for (LivingEntity e : victimsIn(m, box)) {
            Vec3 to = e.position().subtract(m.position()).multiply(1, 0, 1);
            if (to.length() - (e.getBbWidth() + m.getBbWidth()) / 2.0 > reach) continue;
            if (to.lengthSqr() > 1.0E-4 && look.dot(to.normalize()) > 0.0) continue;
            onHit.accept(e);
        }
    }

    static void radius(EliteMob m, Vec3 center, double r, Consumer<LivingEntity> onHit) {
        AABB box = new AABB(center, center).inflate(r, 2.0, r);
        for (LivingEntity e : victimsIn(m, box)) {
            if (e.position().subtract(center).multiply(1, 0, 1).length() <= r + e.getBbWidth() / 2.0) onHit.accept(e);
        }
    }

    static void line(EliteMob m, double length, double halfWidth, Consumer<LivingEntity> onHit) {
        Vec3 dir = m.getLookAngle().multiply(1, 0, 1).normalize();
        Vec3 from = m.position();
        for (LivingEntity e : victimsIn(m, m.getBoundingBox().inflate(length, 1.5, length))) {
            Vec3 to = e.position().subtract(from).multiply(1, 0, 1);
            double along = to.dot(dir);
            if (along < 0 || along > length) continue;
            if (to.subtract(dir.scale(along)).length() <= halfWidth + e.getBbWidth() / 2.0) onHit.accept(e);
        }
    }

    /** First victim along a straight ray from the mob's eyes toward the target (hitscan "projectile"). */
    static LivingEntity ray(EliteMob m, LivingEntity aim, double range, ParticleOptions trail) {
        return rayDir(m, aim.getEyePosition().subtract(m.getEyePosition()).normalize(), range, trail);
    }

    static LivingEntity rayDir(EliteMob m, Vec3 dir, double range, ParticleOptions trail) {
        Vec3 eye = m.getEyePosition();
        LivingEntity hit = null;
        double end = range;
        for (double d = 0.5; d <= range; d += 0.5) {
            Vec3 p = eye.add(dir.scale(d));
            if (m.level() instanceof ServerLevel level) {
                if (trail != null) level.sendParticles(trail, p.x, p.y, p.z, 1, 0.02, 0.02, 0.02, 0.0);
                if (!level.getBlockState(net.minecraft.core.BlockPos.containing(p)).getCollisionShape(level, net.minecraft.core.BlockPos.containing(p)).isEmpty()) {
                    end = d;
                    break;
                }
            }
            for (LivingEntity e : victimsIn(m, new AABB(p, p).inflate(0.6))) { hit = e; break; }
            if (hit != null) break;
        }
        return hit;
    }

    static void burst(EliteMob m, ParticleOptions p, Vec3 at, int count, double spread) {
        if (m.level() instanceof ServerLevel level) level.sendParticles(p, at.x, at.y + 0.1, at.z, count, spread, 0.2, spread, 0.02);
    }

    static void ring(EliteMob m, ParticleOptions p, Vec3 at, double r) {
        if (!(m.level() instanceof ServerLevel level)) return;
        for (int i = 0; i < 24; i++) {
            double a = i * Math.PI / 12.0;
            level.sendParticles(p, at.x + Math.cos(a) * r, at.y + 0.1, at.z + Math.sin(a) * r, 1, 0, 0, 0, 0.0);
        }
    }
}
