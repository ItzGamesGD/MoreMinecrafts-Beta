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
 * (custom particle types, model-based effect entities), only {@link #render} changes; no skill code is touched.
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
        FERRYMAN_WAVE_RING_TELEGRAPH, FERRYMAN_WAVE_RING
    }

    private static final ParticleOptions SOUL_CYAN = new DustParticleOptions(0x30E8D8, 1.3F);
    private static final ParticleOptions SOUL_PALE = new DustParticleOptions(0x80FFF0, 0.9F);

    /** Plays {@code cue} at {@code at}. {@code size} is the server-side radius/length, {@code progress} runs 0..1. */
    public static void play(ServerLevel level, Cue cue, Vec3 at, double size, double progress) {
        render(level, cue, at, size, progress);
    }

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
