package dev.itzgamesgd.moreminecrafts.mob.elite;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.phys.Vec3;

/**
 * Reference tuning and action scripts for the sea/nether elite roster (docs/design/SEA_NETHER_ELITE_SKILLS_2026-11-30.md).
 * Everything numeric lives here so it can be rebalanced in one place. Defense is intentionally not modelled yet.
 * Damage is applied through the vanilla mob-attack damage source. Projectile skills are hitscan with a particle trail.
 */
public final class EliteDefs {
    private EliteDefs() {}

    @FunctionalInterface
    interface Fx { void apply(EliteMob m, LivingEntity t); }

    private static final Fx NONE = (m, t) -> {};
    private static final Map<String, EliteDef> DEFS = new HashMap<>();
    /**
     * Shared skill gap in ticks (owner 2026-12-14, Diving-Bell Automaton): when one skill starts, every other skill of the
     * same mob is held for at least the skill's duration plus this gap, so a basic attack fits between two skills
     * (skill -> basic -> skill rhythm). The gap length is a temporary test value.
     */
    private static final Map<String, Integer> SKILL_GAP = new HashMap<>();

    static int skillGap(String id) { return SKILL_GAP.getOrDefault(id, 0); }

    static EliteDef get(String id) {
        EliteDef d = DEFS.get(id);
        if (d == null) throw new IllegalStateException("No elite definition for " + id);
        return d;
    }

    public static AttributeSupplier.Builder attributes(String id) { return EliteMob.attributes(get(id)); }

    // ------------------------------------------------------------------ effects
    private static Fx fire(float seconds) { return (m, t) -> EliteKit.fire(t, seconds); }
    private static Fx knock(double strength, double lift) { return (m, t) -> EliteKit.knock(m, t, strength, lift); }
    private static Fx slow(int ticks, int amp) { return (m, t) -> EliteKit.effect(t, MobEffects.SLOWNESS, ticks, amp); }
    private static Fx poison(int ticks) { return (m, t) -> EliteKit.effect(t, MobEffects.POISON, ticks, 0); }
    private static Fx all(Fx... fx) { return (m, t) -> { for (Fx f : fx) f.apply(m, t); }; }

    // ------------------------------------------------------------------ script builders
    /** Basic/skill melee in a front cone: turns to the target, damages once at {@code hit}. */
    private static EliteDef.Script cone(int hit, float dmg, double reach, double half, Fx fx) {
        return (m, t, tick) -> {
            if (tick < hit) EliteKit.face(m, t);
            if (tick == hit) EliteKit.cone(m, reach, half, e -> { if (EliteKit.hurt(m, e, dmg)) fx.apply(m, e); });
        };
    }

    /** Two quick hits (piston punches). */
    private static EliteDef.Script twoHits(int hit1, int hit2, float dmg, double reach, double half, Fx fx) {
        return (m, t, tick) -> {
            if (tick < hit2) EliteKit.face(m, t);
            if (tick == hit1 || tick == hit2) EliteKit.cone(m, reach, half, e -> { if (EliteKit.hurt(m, e, dmg)) fx.apply(m, e); });
        };
    }

    /** Swings at whatever is behind the mob (tail): turns its back to the target first. */
    private static EliteDef.Script tail(int hit, float dmg, double reach, Fx fx) {
        return (m, t, tick) -> {
            if (tick < 4) EliteKit.face(m, t);
            if (tick == 4) m.setYRot(m.getYRot() + 180.0F);
            if (tick >= 4) { m.yBodyRot = m.getYRot(); m.yHeadRot = m.getYRot(); }
            if (tick == hit) EliteKit.behind(m, reach, e -> { if (EliteKit.hurt(m, e, dmg)) fx.apply(m, e); });
        };
    }

    /** Damage around the mob after a wind-up. */
    private static EliteDef.Script around(int hit, float dmg, double radius, ParticleOptions p, Fx fx) {
        return (m, t, tick) -> {
            if (tick < hit) { EliteKit.face(m, t); if (tick % 4 == 0) EliteKit.ring(m, p, m.position(), radius * Math.min(1.0, (tick + 1.0) / hit)); }
            if (tick == hit) {
                EliteKit.ring(m, p, m.position(), radius);
                EliteKit.radius(m, m.position(), radius, e -> { if (EliteKit.hurt(m, e, dmg)) fx.apply(m, e); });
            }
        };
    }

    /** Telegraph, then a straight dash that hurts each victim once. */
    private static EliteDef.Script dash(int telegraph, int dashTicks, double speed, float dmg, ParticleOptions tele, Fx fx) {
        return (m, t, tick) -> {
            if (tick < telegraph) {
                EliteKit.face(m, t);
                m.getNavigation().stop();
                m.setDeltaMovement(0, m.getDeltaMovement().y, 0);
                if (tick % 2 == 0) EliteKit.burst(m, tele, m.position(), 4, 0.6);
                if (tick == telegraph - 1) m.anchor = t.position().subtract(m.position()).multiply(1, 0, 1).normalize();
                return;
            }
            if (m.anchor.equals(Vec3.ZERO)) m.anchor = m.getLookAngle().multiply(1, 0, 1).normalize();
            if (tick - telegraph < dashTicks) {
                m.setDeltaMovement(m.anchor.x * speed, m.getDeltaMovement().y, m.anchor.z * speed);
                m.syncVelocity = true;
                EliteKit.burst(m, tele, m.position(), 3, 0.4);
                for (LivingEntity e : EliteKit.victimsIn(m, m.getBoundingBox().inflate(0.7, 0.2, 0.7)))
                    if (m.hitSet.add(e.getUUID()) && EliteKit.hurt(m, e, dmg)) fx.apply(m, e);
            }
        };
    }

    /** Single hitscan shot. */
    private static EliteDef.Script bolt(int fireTick, float dmg, double range, ParticleOptions trail, Fx fx) {
        return (m, t, tick) -> {
            if (tick < fireTick) EliteKit.face(m, t);
            if (tick == fireTick) {
                LivingEntity hit = EliteKit.ray(m, t, range, trail);
                if (hit != null && EliteKit.hurt(m, hit, dmg)) fx.apply(m, hit);
            }
        };
    }

    /** Several hitscan shots at the given ticks, optionally fanned by the given yaw offsets (degrees). */
    private static EliteDef.Script volley(int firstTick, int interval, int shots, double[] yawOffsets, float dmg, double range, ParticleOptions trail, Fx fx) {
        return (m, t, tick) -> {
            if (tick < firstTick + interval * (shots - 1)) EliteKit.face(m, t);
            int n = tick - firstTick;
            if (n < 0 || n % interval != 0 || n / interval >= shots) return;
            Vec3 base = t.getEyePosition().subtract(m.getEyePosition()).normalize();
            for (double yaw : yawOffsets) {
                LivingEntity hit = EliteKit.rayDir(m, base.yRot((float) Math.toRadians(yaw)), range, trail);
                if (hit != null && EliteKit.hurt(m, hit, dmg)) fx.apply(m, hit);
            }
        };
    }

    /** Damage reduction for a number of ticks (movement is allowed unless {@code root}). */
    private static EliteDef.Script guard(float fraction, int ticks, boolean root, ParticleOptions p) {
        return (m, t, tick) -> {
            if (tick == 0) m.shield(fraction, ticks);
            if (root) { m.getNavigation().stop(); m.setDeltaMovement(0, m.getDeltaMovement().y, 0); }
            if (tick % 5 == 0) EliteKit.burst(m, p, m.position().add(0, m.getBbHeight() * 0.5, 0), 6, m.getBbWidth() * 0.4);
        };
    }

    private static EliteDef.Action act(int id, String name, int cooldown, double min, double max, int duration, EliteDef.Script s) {
        return new EliteDef.Action(id, name, cooldown, min, max, duration, s);
    }

    private static void def(String id, double hp, double speed, double kb, double follow, double reach, boolean ranged, EliteDef.Action... actions) {
        DEFS.put(id, new EliteDef(id, hp, speed, kb, follow, reach, ranged, actions));
    }

    static {
        ParticleOptions bubble = ParticleTypes.BUBBLE, flame = ParticleTypes.FLAME, smoke = ParticleTypes.LARGE_SMOKE;

        // ---------------------------------------------------------------- sea elites
        def("abyssal_trident_guard", 75, 0.28, 0.5, 32, 3.2, false,
                act(1, "trident stab", 0, 0, 0, 16, cone(8, 7, 3.2, 40, NONE)),
                act(2, "trident sweep", 0, 0, 0, 18, cone(10, 6, 3.2, 80, knock(0.4, 0.05))),
                act(3, "torrent charge", 200, 4, 14, 36, dash(20, 10, 0.7, 8, bubble, slow(30, 0))),
                act(4, "trident throw", 240, 5, 18, 22, bolt(12, 7, 18, bubble, NONE)),
                act(5, "bubble shield", 280, 0, 12, 60, guard(0.30F, 60, false, bubble)));

        def("abyssal_crab_juggernaut", 95, 0.23, 0.8, 32, 3.5, false,
                act(1, "claw smash", 0, 0, 0, 22, cone(12, 9, 3.6, 50, knock(0.8, 0.1))),
                act(2, "claw sweep", 0, 0, 0, 20, cone(10, 8, 3.6, 90, knock(0.4, 0.05))),
                act(3, "hydraulic claw crush", 240, 0, 5, 28, cone(14, 10, 3.5, 60, slow(30, 1))),
                act(4, "shell hunker", 280, 0, 10, 60, guard(0.50F, 60, true, bubble)),
                act(5, "seabed charge", 220, 4, 12, 26, dash(10, 8, 0.75, 8, bubble, knock(0.6, 0.1))));

        def("deep_ocean_matriarch", 90, 0.28, 0.65, 32, 3.4, false,
                act(1, "tail lash", 0, 0, 0, 18, cone(10, 7, 3.6, 60, knock(0.5, 0.05))),
                act(2, "head strike", 0, 0, 0, 16, cone(8, 8, 3.4, 25, NONE)),
                act(3, "glow venom barrage", 220, 3, 14, 30, volley(14, 1, 1, new double[]{-18, 0, 18}, 5, 14, ParticleTypes.SPLASH, poison(60))),
                act(4, "venom cloud", 280, 3, 12, 60, (m, t, tick) -> {
                    if (tick == 0) m.anchor = t.position();
                    if (tick < 10) EliteKit.face(m, t);
                    EliteKit.burst(m, ParticleTypes.SPLASH, m.anchor, 4, 1.4);
                    if (tick >= 10 && tick % 20 == 10)
                        EliteKit.radius(m, m.anchor, 2.0, e -> { EliteKit.hurt(m, e, 1); EliteKit.effect(e, MobEffects.POISON, 40, 0); });
                }),
                act(5, "tail spin", 240, 0, 4, 24, around(12, 6, 3.0, bubble, knock(0.7, 0.1))));

        // ---------------------------------------------------------------- nether elites
        def("basalt_colossus_golem", 120, 0.22, 0.85, 32, 3.4, false,
                act(1, "magma fist", 0, 0, 0, 20, cone(10, 11, 3.4, 50, knock(0.2, 0.5))),
                act(2, "double slam", 0, 0, 0, 26, around(14, 9, 2.5, smoke, knock(0.7, 0.15))),
                act(3, "crust eruption", 260, 3, 14, 34, (m, t, tick) -> {
                    if (tick == 0) m.anchor = t.position();
                    if (tick < 10) EliteKit.face(m, t);
                    if (tick % 3 == 0 && tick < 24) EliteKit.ring(m, ParticleTypes.LAVA, m.anchor, 4.0 * (tick + 3.0) / 27.0);
                    if (tick == 24) {
                        EliteKit.burst(m, ParticleTypes.EXPLOSION, m.anchor, 3, 2.0);
                        EliteKit.radius(m, m.anchor, 4.0, e -> { if (EliteKit.hurt(m, e, 12)) EliteKit.fire(e, 3); });
                    }
                }),
                act(4, "boulder throw", 200, 5, 18, 24, bolt(14, 8, 18, smoke, NONE)),
                act(5, "basalt carapace", 280, 0, 16, 100, guard(0.40F, 100, false, smoke)));

        def("crimson_pyre_executioner", 100, 0.28, 0.65, 32, 3.2, false,
                act(1, "lava cleave", 0, 0, 0, 16, cone(8, 10, 3.2, 70, fire(2))),
                act(2, "cleaver chop", 0, 0, 0, 26, cone(16, 12, 3.2, 50, knock(0.5, 0.1))),
                act(3, "lava chain pull", 220, 3, 9, 40, (m, t, tick) -> {
                    if (tick < 10) EliteKit.face(m, t);
                    if (tick == 10) m.mark = EliteKit.ray(m, t, 9, flame);
                    if (m.mark != null && m.mark.isAlive() && tick >= 10 && tick < 30
                            && m.mark.distanceTo(m) > 1.8) {
                        Vec3 step = m.position().subtract(m.mark.position()).multiply(1, 0, 1).normalize().scale(0.1);
                        m.mark.teleportTo(m.mark.getX() + step.x, m.mark.getY(), m.mark.getZ() + step.z);
                        EliteKit.burst(m, flame, m.mark.position(), 2, 0.3);
                    }
                    if (tick == 32 && m.mark != null && m.mark.isAlive() && m.mark.distanceTo(m) < 4.0) EliteKit.hurt(m, m.mark, 8);
                }),
                act(4, "flame spin slash", 240, 0, 4, 22, around(10, 7, 3.0, flame, fire(2))),
                act(5, "pyre brand", 280, 3, 14, 64, (m, t, tick) -> {
                    if (tick == 0) m.mark = t;
                    if (tick < 12) EliteKit.face(m, t);
                    if (m.mark != null && m.mark.isAlive()) m.anchor = m.mark.position();
                    if (tick % 4 == 0) EliteKit.burst(m, flame, m.anchor.add(0, 1.2, 0), 3, 0.3);
                    if (tick == 60) {
                        EliteKit.burst(m, ParticleTypes.EXPLOSION, m.anchor, 2, 1.0);
                        EliteKit.radius(m, m.anchor, 2.0, e -> { if (EliteKit.hurt(m, e, 6)) EliteKit.fire(e, 2); });
                    }
                }));

        def("magma_wyrm_guard", 110, 0.29, 0.75, 32, 3.5, false,
                act(1, "fire bite", 0, 0, 0, 16, cone(8, 9, 3.5, 50, fire(2))),
                act(2, "tail lash", 0, 0, 0, 20, tail(10, 8, 4.0, knock(0.6, 0.1))),
                act(3, "magma breath", 240, 2, 8, 52, (m, t, tick) -> {
                    if (tick < 20) EliteKit.face(m, t);
                    if (tick >= 20 && tick < 50) {
                        Vec3 look = m.getLookAngle().multiply(1, 0, 1).normalize();
                        for (int i = 1; i <= 6; i++) EliteKit.burst(m, flame, m.position().add(look.scale(i)).add(0, 1.3, 0), 2, 0.4);
                        if ((tick - 20) % 10 == 0) EliteKit.line(m, 6.0, 1.2, e -> { if (EliteKit.hurt(m, e, 3.5F)) EliteKit.fire(e, 2); });
                    }
                }),
                act(4, "dive leap", 240, 4, 14, 50, (m, t, tick) -> {
                    if (tick < 8) { EliteKit.face(m, t); m.getNavigation().stop(); }
                    if (tick == 8) {
                        Vec3 d = t.position().subtract(m.position()).multiply(1, 0, 1).normalize();
                        m.setDeltaMovement(d.x * 0.9, 0.7, d.z * 0.9);
                        m.syncVelocity = true;
                        m.scratch = 1;
                    }
                    if (m.scratch == 1 && tick > 12 && (m.onGround() || tick >= 46)) {
                        m.scratch = 2;
                        EliteKit.ring(m, flame, m.position(), 3.0);
                        EliteKit.radius(m, m.position(), 3.0, e -> { if (EliteKit.hurt(m, e, 9)) EliteKit.knock(m, e, 0.8, 0.2); });
                    }
                }),
                act(5, "wing gust", 200, 0, 5, 24, around(12, 5, 4.0, smoke, knock(1.0, 0.3))));

        def("magma_core_siege_golem", 130, 0.21, 0.9, 32, 3.4, false,
                act(1, "piston barrage", 0, 0, 0, 22, twoHits(8, 14, 5.5F, 3.4, 50, knock(0.9, 0.05))),
                act(2, "arm sweep", 0, 0, 0, 22, cone(12, 10, 3.6, 90, knock(0.6, 0.05))),
                act(3, "furnace spread", 280, 3, 14, 36, volley(20, 1, 1, new double[]{-20, 0, 20}, 6, 14, flame, fire(2))),
                act(4, "chimney steam", 240, 0, 5, 56, (m, t, tick) -> {
                    if (tick < 10) EliteKit.face(m, t);
                    if (tick >= 10) EliteKit.burst(m, ParticleTypes.CLOUD, m.position().add(0, 2.5, 0), 6, 1.5);
                    if (tick >= 10 && (tick - 10) % 20 == 0)
                        EliteKit.radius(m, m.position(), 4.0, e -> { if (EliteKit.hurt(m, e, 1)) EliteKit.effect(e, MobEffects.SLOWNESS, 60, 0); });
                }),
                act(5, "furnace volley", 280, 4, 14, 54, volley(14, 10, 4, new double[]{0}, 4, 14, flame, fire(1))));

        // ---------------------------------------------------------------- regular mobs (basic attacks and at most one skill)
        def("coral_crested_harpooner", 26, 0.26, 0.0, 24, 3.0, true,
                act(1, "crossbow shot", 0, 0, 0, 60, bolt(16, 5, 20, bubble, NONE)),
                // Owner 2026-12-14: no skills, attack motions only. Close range alternates a forward thrust and a
                // horizontal sweep; both keep the former melee swipe's damage.
                act(2, "harpoon thrust", 0, 0, 0, 16, cone(8, 4, 3.0, 30, NONE)),
                act(3, "harpoon sweep", 0, 0, 0, 18, cone(10, 4, 3.0, 90, NONE)));

        def("ember_blaze_hound", 28, 0.33, 0.0, 28, 2.6, false,
                act(1, "bite", 0, 0, 0, 12, cone(6, 5, 2.6, 50, fire(1.5F))),
                act(2, "snap", 0, 0, 0, 14, cone(7, 5, 2.6, 70, fire(1.5F))),
                act(3, "ember pounce", 100, 3, 9, 24, dash(6, 8, 0.72, 6, flame, fire(2.0F))));

        def("piglin_bastion_executioner", 75, 0.25, 0.55, 28, 3.0, false,
                act(1, "heavy hammer slam", 0, 0, 0, 32, (m, t, tick) -> {
                    if (tick < 18) EliteKit.face(m, t);
                    if (tick == 12) EliteKit.burst(m, smoke, m.position().add(0, 1.8, 0), 5, 0.35);
                    if (tick == 20) {
                        Vec3 front = m.position().add(m.getLookAngle().multiply(1, 0, 1).normalize().scale(1.8));
                        EliteKit.ring(m, flame, front, 2.4);
                        EliteKit.cone(m, 3.2, 65, e -> {
                            if (EliteKit.hurt(m, e, 13)) EliteKit.knock(m, e, 0.9, 0.2);
                        });
                    }
                }));

        // ---------------------------------------------------------------- phase 1 & 2 elites
        def("crimson_nether_golem", 85, 0.21, 0.85, 28, 3.2, false,
                act(1, "stem slam", 0, 0, 0, 22, cone(12, 8, 3.2, 55, knock(0.5, 0.1))),
                act(2, "double sweep", 0, 0, 0, 24, cone(12, 7, 3.4, 90, knock(0.4, 0.05))),
                act(3, "mycelium ground slam", 220, 0, 5, 28, around(14, 8, 3.5, ParticleTypes.CRIMSON_SPORE, slow(40, 0))),
                act(4, "crimson root bind", 240, 3, 12, 30, (m, t, tick) -> {
                    if (tick == 0) m.anchor = t.position();
                    if (tick < 12) EliteKit.face(m, t);
                    if (tick % 3 == 0 && tick < 18) EliteKit.ring(m, ParticleTypes.CRIMSON_SPORE, m.anchor, 2.5);
                    if (tick == 18) {
                        EliteKit.burst(m, ParticleTypes.CRIMSON_SPORE, m.anchor.add(0, 0.6, 0), 16, 1.2);
                        EliteKit.radius(m, m.anchor, 2.5, e -> {
                            if (EliteKit.hurt(m, e, 7)) EliteKit.effect(e, MobEffects.SLOWNESS, 50, 1);
                        });
                    }
                }),
                act(5, "bark hardening", 260, 0, 14, 80, guard(0.40F, 80, false, ParticleTypes.CRIMSON_SPORE)));

        def("abyssal_diving_bell_automaton", 95, 0.25, 0.75, 32, 3.4, false,
                act(1, "anchor swing", 0, 0, 0, 20, cone(10, 8, 3.5, 80, knock(0.45, 0.05))),
                act(2, "anchor slam", 0, 0, 0, 24, cone(13, 10, 3.4, 45, knock(0.6, 0.1))),
                act(3, "anchor chain pull", 220, 4, 14, 34, (m, t, tick) -> {
                    if (tick < 14) {
                        EliteKit.face(m, t);
                        if (tick % 3 == 0) EliteKit.burst(m, bubble, m.position().add(0, 1.6, 0), 5, 0.5);
                    }
                    if (tick == 14) {
                        // Wide hitbox, fast cast after clear windup: checks front wide corridor.
                        EliteKit.line(m, 12.0, 2.0, e -> {
                            if (m.mark == null) m.mark = e;
                        });
                        if (m.mark == null) m.mark = EliteKit.ray(m, t, 12.0, bubble);
                    }
                    if (m.mark != null && m.mark.isAlive() && tick >= 14 && tick < 24 && m.mark.distanceTo(m) > 2.0) {
                        Vec3 step = m.position().subtract(m.mark.position()).multiply(1, 0, 1).normalize().scale(0.32);
                        m.mark.teleportTo(m.mark.getX() + step.x, m.mark.getY(), m.mark.getZ() + step.z);
                        EliteKit.burst(m, bubble, m.mark.position().add(0, 0.8, 0), 4, 0.3);
                    }
                    if (tick == 25 && m.mark != null && m.mark.isAlive() && m.mark.distanceTo(m) < 4.5) {
                        EliteKit.hurt(m, m.mark, 9);
                    }
                }),
                act(4, "bubble propulsion charge", 220, 4, 15, 34, (m, t, tick) -> {
                    if (tick < 12) {
                        EliteKit.face(m, t);
                        m.getNavigation().stop();
                        Vec3 back = m.position().subtract(m.getLookAngle().multiply(1, 0, 1).normalize().scale(1.2));
                        if (tick % 2 == 0) EliteKit.burst(m, bubble, back.add(0, 1.2, 0), 8, 0.5);
                        if (tick == 11) m.anchor = t.position().subtract(m.position()).multiply(1, 0, 1).normalize();
                        return;
                    }
                    if (m.anchor.equals(Vec3.ZERO)) m.anchor = m.getLookAngle().multiply(1, 0, 1).normalize();
                    if (tick - 12 < 14) {
                        m.setDeltaMovement(m.anchor.x * 0.82, m.getDeltaMovement().y, m.anchor.z * 0.82);
                        m.syncVelocity = true;
                        Vec3 back = m.position().subtract(m.anchor.scale(1.1));
                        EliteKit.burst(m, bubble, back.add(0, 1.1, 0), 8, 0.45);
                        for (LivingEntity e : EliteKit.victimsIn(m, m.getBoundingBox().inflate(0.8, 0.25, 0.8))) {
                            if (m.hitSet.add(e.getUUID()) && EliteKit.hurt(m, e, 9)) EliteKit.knock(m, e, 0.75, 0.15);
                        }
                    }
                }),
                // Owner 2026-12-14: third skill "잠수벨 과압 밸브 방출" — telegraph, then a 360-degree high-pressure bubble
                // burst that knocks back. Damage, radius, knockback, telegraph and cooldown are temporary test values.
                act(5, "pressure valve release", 260, 0, 5, 36, (m, t, tick) -> {
                    if (tick < 20) {
                        EliteKit.face(m, t);
                        m.getNavigation().stop();
                        m.setDeltaMovement(0, m.getDeltaMovement().y, 0);
                        if (tick % 2 == 0) EliteKit.burst(m, ParticleTypes.CLOUD, m.position().add(0, 1.9, 0), 4, 0.35);
                        if (tick % 4 == 0) EliteKit.ring(m, bubble, m.position(), 4.5 * (tick + 4.0) / 24.0);
                    }
                    if (tick == 20) {
                        EliteKit.burst(m, ParticleTypes.BUBBLE_POP, m.position().add(0, 1.0, 0), 40, 2.4);
                        EliteKit.burst(m, ParticleTypes.CLOUD, m.position().add(0, 1.2, 0), 24, 2.0);
                        EliteKit.ring(m, bubble, m.position(), 4.5);
                        EliteKit.radius(m, m.position(), 4.5, e -> {
                            if (EliteKit.hurt(m, e, 7)) EliteKit.knock(m, e, 1.2, 0.35);
                        });
                    }
                }));
        SKILL_GAP.put("abyssal_diving_bell_automaton", 40);

        def("basalt_rift_marauder", 115, 0.27, 0.75, 32, 3.4, false,
                act(1, "left jab", 0, 0, 0, 14, cone(6, 7, 3.0, 45, NONE)),
                act(2, "magma fist sweep", 0, 0, 0, 20, cone(10, 10, 3.5, 80, all(fire(2), knock(0.5, 0.08)))),
                act(3, "horn gore", 0, 0, 0, 18, cone(9, 9, 3.2, 35, knock(0.65, 0.15))),
                act(4, "overheat slam", 220, 0, 6, 36, (m, t, tick) -> {
                    if (tick < 20) {
                        EliteKit.face(m, t);
                        if (tick % 2 == 0) EliteKit.burst(m, ParticleTypes.LAVA, m.position().add(0, 1.6, 0), 4, 0.55);
                        if (tick % 4 == 0) EliteKit.ring(m, flame, m.position(), 3.8 * (tick + 4.0) / 24.0);
                    }
                    if (tick == 22) {
                        EliteKit.burst(m, ParticleTypes.EXPLOSION, m.position().add(0, 0.5, 0), 3, 1.4);
                        EliteKit.burst(m, flame, m.position().add(0, 0.6, 0), 28, 2.2);
                        EliteKit.ring(m, ParticleTypes.LAVA, m.position(), 4.2);
                        EliteKit.radius(m, m.position(), 4.2, e -> {
                            if (EliteKit.hurt(m, e, 13)) { EliteKit.fire(e, 3); EliteKit.knock(m, e, 0.8, 0.2); }
                        });
                    }
                }),
                act(5, "magma rift charge", 240, 4, 14, 38, (m, t, tick) -> {
                    if (tick < 12) {
                        EliteKit.face(m, t);
                        m.getNavigation().stop();
                        if (tick % 2 == 0) EliteKit.burst(m, flame, m.position().add(0, 1.2, 0), 4, 0.4);
                        if (tick == 11) m.anchor = t.position().subtract(m.position()).multiply(1, 0, 1).normalize();
                        return;
                    }
                    if (m.anchor.equals(Vec3.ZERO)) m.anchor = m.getLookAngle().multiply(1, 0, 1).normalize();
                    if (tick < 22) {
                        m.setDeltaMovement(m.anchor.x * 0.78, m.getDeltaMovement().y, m.anchor.z * 0.78);
                        m.syncVelocity = true;
                        EliteKit.burst(m, flame, m.position().add(0, 0.5, 0), 3, 0.35);
                        for (LivingEntity e : EliteKit.victimsIn(m, m.getBoundingBox().inflate(0.7, 0.2, 0.7))) {
                            if (m.hitSet.add(e.getUUID()) && EliteKit.hurt(m, e, 8)) EliteKit.knock(m, e, 0.6, 0.15);
                        }
                    }
                    if (tick == 24) {
                        for (int i = 1; i <= 6; i++) {
                            Vec3 p = m.position().add(m.anchor.scale(i));
                            EliteKit.burst(m, ParticleTypes.LAVA, p.add(0, 0.4, 0), 4, 0.35);
                            EliteKit.burst(m, flame, p.add(0, 0.8, 0), 5, 0.4);
                        }
                        EliteKit.line(m, 6.5, 1.5, e -> {
                            if (EliteKit.hurt(m, e, 11)) EliteKit.fire(e, 3);
                        });
                    }
                }),
                act(6, "crustal heatwave", 260, 0, 12, 44, (m, t, tick) -> {
                    if (tick < 16) {
                        EliteKit.face(m, t);
                        m.getNavigation().stop();
                        if (tick % 3 == 0) EliteKit.ring(m, ParticleTypes.LAVA, m.position(), 5.5);
                    }
                    if (tick == 18 || tick == 28 || tick == 38) {
                        double r = tick == 18 ? 2.8 : (tick == 28 ? 4.4 : 6.0);
                        EliteKit.ring(m, flame, m.position(), r);
                        for (int i = 0; i < 6; i++) {
                            double a = (Math.PI * 2.0 * i) / 6.0 + tick * 0.2;
                            Vec3 p = m.position().add(Math.cos(a) * r, 0.5, Math.sin(a) * r);
                            EliteKit.burst(m, ParticleTypes.LAVA, p, 5, 0.3);
                            EliteKit.burst(m, flame, p.add(0, 1.0, 0), 6, 0.35);
                        }
                        EliteKit.radius(m, m.position(), r + 0.8, e -> {
                            double d = e.position().subtract(m.position()).multiply(1, 0, 1).length();
                            if (Math.abs(d - r) <= 1.4 && EliteKit.hurt(m, e, 10)) EliteKit.fire(e, 2.5F);
                        });
                    }
                }));
    }
}
