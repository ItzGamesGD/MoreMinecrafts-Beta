package dev.itzgamesgd.moreminecrafts.vfx;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * Named visual cues of the mob and boss skills (owner 2026-12-14: gameplay is implemented complete first, the final VFX is
 * made afterwards from the finished behaviour). Skill code only says WHAT happens and WHERE ({@link #play}); this class
 * decides how it looks. Today every cue is a test-only placeholder made of vanilla particles. When the final VFX exists
 * (custom particle types, model-based effect entities), it is plugged in per cue with {@link #replace}; no skill code is
 * touched. Newer skills use {@link #play} (size-aware placeholder here); the bosses made before 2026-12-14 use
 * {@link #emit}, which keeps their exact old particles as the placeholder.
 *
 * <p>Rules for cue users, so replacing the visuals never changes gameplay:
 * <ul>
 *   <li>{@code size} is the hit radius or length the skill really uses on the server. A telegraph cue must be drawn at
 *       exactly that size, and the VFX has to keep following it.</li>
 *   <li>{@code progress} is 0..1 through the cue's own duration (e.g. how far a telegraph has filled); cues that are a
 *       single burst pass 1.</li>
 *   <li>Cues carry no gameplay: damage, timing and hit tests stay in the skill.</li>
 * </ul>
 */
public final class VfxCues {
    private VfxCues() {}

    /** One cue per visual moment. Names say who and what; add new ones next to their skill. */
    public enum Cue {
        // Abyssal Diving-Bell Automaton
        AUTOMATON_VALVE_TELEGRAPH, AUTOMATON_VALVE_RELEASE,
        // Soul-Lantern Ferryman
        FERRYMAN_WAVE_RING_TELEGRAPH, FERRYMAN_WAVE_RING,
        FERRYMAN_SCYTHE, FERRYMAN_SKULL_CIRCLE, FERRYMAN_SKULL_SPAWN, FERRYMAN_SKULL_TRAIL, FERRYMAN_SKULL_BURST,
        FERRYMAN_MINION_CIRCLE, FERRYMAN_MINION_SUMMONED, FERRYMAN_SPIRAL_CIRCLES, FERRYMAN_LASER_WARNING, FERRYMAN_LASER_BEAM,
        FERRYMAN_CORE_OMEN, FERRYMAN_CORE_OMEN_FILL, FERRYMAN_CORE_FALL, FERRYMAN_CORE_IMPACT, FERRYMAN_FIRE_WEAKNESS,
        // Hydrothermal Prismarine Sea Dragon (line cues: see playLine)
        DRAGON_PILLAR_TELEGRAPH, DRAGON_PILLAR, DRAGON_BREATH_AIM, DRAGON_BREATH, DRAGON_ORB_FORM, DRAGON_ORB_TRAIL,
        DRAGON_ORB_DEFLECT, DRAGON_ORB_SPIKE, DRAGON_LUNGE_AIM, DRAGON_LUNGE_TRAIL, DRAGON_BITE, DRAGON_ROAR_TELEGRAPH,
        DRAGON_ROAR,
        // Crying Obsidian Rift-Weaver
        RIFT_GAUGE_STAGE, RIFT_ARM_STRIKE_IMPACT, RIFT_ARM_LASER_AIM, RIFT_ARM_LASER_FIRE, RIFT_ARM_LASER_BEAM,
        RIFT_EYE_CHARGE, RIFT_EYE_AIM, RIFT_EYE_LASER, RIFT_TELEPORT_OUT, RIFT_TELEPORT_IN, RIFT_BLAST_TELEGRAPH, RIFT_BLAST,
        RIFT_RITUAL_WAVEFRONT, RIFT_RITUAL_SUMMON,
        RIFT_BLINK, RIFT_GRAVITY_CAST, RIFT_GRAVITY_LIFT_START, RIFT_GRAVITY_HOLD, RIFT_WATER_WEAKNESS,
        // Deep Sea Poseidon (locked) and its trident
        POSEIDON_STRIKE, POSEIDON_PULL_SPIN, POSEIDON_PULL_STREAM, POSEIDON_PULL_VICTIM, POSEIDON_CHARGE_TELEGRAPH,
        POSEIDON_CHARGE_TRAIL, POSEIDON_TRIDENT_CATCH, POSEIDON_TRIDENT_TRAIL,
        // Piglin Forgemaster
        FORGEMASTER_LEAP_LANDING, FORGEMASTER_STRIKE, FORGEMASTER_SLASH, FORGEMASTER_QUAKE_LINE, FORGEMASTER_QUAKE_TELEGRAPH,
        FORGEMASTER_QUAKE_PILLAR, FORGEMASTER_FURNACE_BREATH, FORGEMASTER_OVERHEAT,
        // Tomb Guardian and its statues
        TOMB_AWAKENING, TOMB_ATTACK_WARNING, TOMB_SAND_BURST, TOMB_STATUE_CIRCLE, TOMB_STATUE_CIRCLE_GLYPHS, TOMB_STATUE_RISE,
        TOMB_WAVE_RING, TOMB_WAVE_DEBRIS,
        // Immortal Gladiator
        GLADIATOR_CHARGE_LINE, GLADIATOR_AURA
    }

    /**
     * Final-VFX hook: a replacement registered for a cue draws instead of the placeholder (return true), or adds to it
     * (return false). {@code at} is the cue position, {@code size}/{@code progress} come from {@link #play}, and
     * {@code spread} is the placeholder's particle spread (zero for {@link #play}).
     */
    @FunctionalInterface
    public interface Replacement {
        boolean play(ServerLevel level, Cue cue, Vec3 at, double size, double progress, Vec3 spread);
    }

    private static final java.util.Map<Cue, Replacement> REPLACEMENTS = new java.util.EnumMap<>(Cue.class);

    /** Registers the final visual for {@code cue} (called once at mod start by the VFX code). */
    public static void replace(Cue cue, Replacement replacement) {
        REPLACEMENTS.put(cue, replacement);
    }

    private static boolean replaced(ServerLevel level, Cue cue, Vec3 at, double size, double progress, Vec3 spread) {
        Replacement r = REPLACEMENTS.get(cue);
        return r != null && r.play(level, cue, at, size, progress, spread);
    }

    /**
     * Cue whose placeholder is given at the call site (older skills, migrated 2026-12-14 without changing their look).
     * Draws exactly what the old {@code sendParticles} call drew unless a replacement takes over.
     */
    public static void emit(ServerLevel level, Cue cue, ParticleOptions placeholder, double x, double y, double z,
                            int count, double dx, double dy, double dz, double speed) {
        if (replaced(level, cue, new Vec3(x, y, z), 0.0, 1.0, new Vec3(dx, dy, dz))) return;
        level.sendParticles(placeholder, x, y, z, count, dx, dy, dz, speed);
    }

    /** As {@link #emit}, for the force-visible particle form. */
    public static void emit(ServerLevel level, Cue cue, ParticleOptions placeholder, boolean overrideLimiter, boolean alwaysShow,
                            double x, double y, double z, int count, double dx, double dy, double dz, double speed) {
        if (replaced(level, cue, new Vec3(x, y, z), 0.0, 1.0, new Vec3(dx, dy, dz))) return;
        level.sendParticles(placeholder, overrideLimiter, alwaysShow, x, y, z, count, dx, dy, dz, speed);
    }

    private static final ParticleOptions SOUL_CYAN = new DustParticleOptions(0x30E8D8, 1.3F);
    private static final ParticleOptions SOUL_PALE = new DustParticleOptions(0x80FFF0, 0.9F);

    /** Plays {@code cue} at {@code at}. {@code size} is the server-side radius/length, {@code progress} runs 0..1. */
    public static void play(ServerLevel level, Cue cue, Vec3 at, double size, double progress) {
        if (replaced(level, cue, at, size, progress, Vec3.ZERO)) return;
        render(level, cue, at, size, progress);
    }

    /**
     * Line-shaped cue (beam, pillar, aim line, spike) from {@code from} to {@code to}; {@code radius} is the server hit
     * radius around the segment. A replacement receives {@code to - from} as its {@code spread}.
     */
    public static void playLine(ServerLevel level, Cue cue, Vec3 from, Vec3 to, double radius, double progress) {
        if (replaced(level, cue, from, radius, progress, to.subtract(from))) return;
        Vec3 d = to.subtract(from);
        double len = d.length();
        ParticleOptions particle = switch (cue) {
            case DRAGON_PILLAR -> TIDE_BRIGHT;
            case DRAGON_BREATH -> TIDE_BRIGHT;
            case DRAGON_ORB_SPIKE -> TIDE_BRIGHT;
            default -> TIDE_PALE; // aim lines
        };
        int points = Math.max(2, (int) Math.ceil(len * 2.0));
        for (int i = 0; i <= points; i++) {
            Vec3 p = from.add(d.scale((double) i / points));
            double spread = cue == Cue.DRAGON_PILLAR || cue == Cue.DRAGON_BREATH ? radius * 0.5 : 0.0;
            level.sendParticles(particle, p.x, p.y, p.z, 1, spread, spread, spread, 0.0);
        }
        if (cue == Cue.DRAGON_PILLAR) {
            level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, from.x, from.y + len * 0.5, from.z, (int) (len * 3), radius * 0.5, len * 0.5, radius * 0.5, 0.0);
        }
        if (cue == Cue.DRAGON_PILLAR || cue == Cue.DRAGON_BREATH) {
            level.sendParticles(ParticleTypes.BUBBLE, to.x, to.y, to.z, 6, radius * 0.5, radius * 0.5, radius * 0.5, 0.05);
        }
    }

    private static final ParticleOptions TIDE_BRIGHT = new DustParticleOptions(0x40F0E0, 1.4F);
    private static final ParticleOptions TIDE_PALE = new DustParticleOptions(0xA0FFF4, 0.8F);

    // ------------------------------------------------------------------ placeholder renderer (replace with final VFX)

    private static void render(ServerLevel level, Cue cue, Vec3 at, double size, double progress) {
        switch (cue) {
            case AUTOMATON_VALVE_TELEGRAPH -> {
                ring(level, ParticleTypes.BUBBLE, at, size * Math.max(0.15, progress), 20);
                level.sendParticles(ParticleTypes.BUBBLE_POP, at.x, at.y + 1.6, at.z, 3, 0.4, 0.3, 0.4, 0.0);
            }
            case AUTOMATON_VALVE_RELEASE -> {
                ring(level, ParticleTypes.BUBBLE, at, size, 32);
                level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, at.x, at.y + 1.0, at.z, 24, size * 0.4, 0.5, size * 0.4, 0.0);
                level.sendParticles(ParticleTypes.CLOUD, at.x, at.y + 1.2, at.z, 14, size * 0.3, 0.4, size * 0.3, 0.02);
            }
            case FERRYMAN_WAVE_RING_TELEGRAPH -> ring(level, SOUL_PALE, at, size * Math.max(0.1, progress), 24);
            case FERRYMAN_WAVE_RING -> ring(level, SOUL_CYAN, at, size, Math.max(16, (int) (size * 8)));
            case DRAGON_PILLAR_TELEGRAPH -> {
                ring(level, TIDE_PALE, at, size, 18);
                level.sendParticles(ParticleTypes.BUBBLE, at.x, at.y + 0.3, at.z, 2 + (int) (progress * 8), size * 0.5, 0.1, size * 0.5, 0.02);
            }
            case DRAGON_ORB_FORM -> sphere(level, TIDE_BRIGHT, at, size * Math.max(0.2, progress), 10);
            case DRAGON_ORB_TRAIL -> level.sendParticles(ParticleTypes.BUBBLE, at.x, at.y, at.z, 2, size * 0.3, size * 0.3, size * 0.3, 0.0);
            case DRAGON_ORB_DEFLECT -> level.sendParticles(ParticleTypes.SPLASH, at.x, at.y, at.z, 12, size, size, size, 0.1);
            case DRAGON_LUNGE_TRAIL -> level.sendParticles(ParticleTypes.BUBBLE, at.x, at.y, at.z, 6, size * 0.5, size * 0.5, size * 0.5, 0.05);
            case DRAGON_BITE -> sphere(level, TIDE_BRIGHT, at, size, 12);
            case DRAGON_ROAR_TELEGRAPH -> sphere(level, TIDE_PALE, at, size * Math.max(0.1, progress), 16);
            case DRAGON_ROAR -> {
                sphere(level, TIDE_BRIGHT, at, size, 40);
                level.sendParticles(ParticleTypes.BUBBLE, at.x, at.y, at.z, 30, size * 0.5, size * 0.5, size * 0.5, 0.2);
            }
            default -> { } // cues drawn through emit() carry their own placeholder
        }
    }

    private static void sphere(ServerLevel level, ParticleOptions particle, Vec3 centre, double radius, int points) {
        double golden = Math.PI * (3.0 - Math.sqrt(5.0));
        for (int i = 0; i < points; i++) {
            double y = 1.0 - 2.0 * (i + 0.5) / points, r = Math.sqrt(1.0 - y * y), a = i * golden;
            level.sendParticles(particle, centre.x + Math.cos(a) * r * radius, centre.y + y * radius, centre.z + Math.sin(a) * r * radius,
                    1, 0.0, 0.0, 0.0, 0.0);
        }
    }

    private static void ring(ServerLevel level, ParticleOptions particle, Vec3 centre, double radius, int points) {
        for (int i = 0; i < points; i++) {
            double a = i * Math.PI * 2.0 / points;
            level.sendParticles(particle, centre.x + Math.cos(a) * radius, centre.y + 0.15, centre.z + Math.sin(a) * radius,
                    1, 0.0, 0.0, 0.0, 0.0);
        }
    }
}
