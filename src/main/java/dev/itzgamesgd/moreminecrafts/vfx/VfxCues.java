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
        GLADIATOR_CHARGE_LINE, GLADIATOR_AURA,
        // T3 Flame Axe (화염 도끼, design §2.3)
        T3_FLAME_AXE_GROUND_SPLIT, T3_FLAME_AXE_CHARGE, T3_FLAME_AXE_WAVE_FRONT, T3_FLAME_AXE_WAVE_EMBERS,
        T3_FLAME_AXE_PILLAR_TELEGRAPH, T3_FLAME_AXE_PILLAR,
        // T3 Thunder God's Axe (뇌신의 도끼, design §2.4)
        T3_THUNDER_CHAIN, T3_THUNDER_CHARGE, T3_THUNDER_STRIKE_FRONT, T3_THUNDER_STRIKE_BOLT,
        T3_THUNDER_BURST_CAST, T3_THUNDER_BURST_BOLT,
        // T3 Holy Sword Solaris (성검 · 솔라리스, design §2.5)
        T3_SOLARIS_LIGHT_PILLAR, T3_SOLARIS_ONE_POINT_TELEGRAPH, T3_SOLARIS_ONE_POINT_SWORD, T3_SOLARIS_ONE_POINT_IMPACT,
        T3_SOLARIS_SUN, T3_SOLARIS_SANCTUARY, T3_SOLARIS_METEOR, T3_SOLARIS_METEOR_IMPACT,
        // T3 Thanatos Mace (타나토스의 철퇴, design §2.1)
        T3_THANATOS_SOUL_RIFT, T3_THANATOS_MORTAL_MARK, T3_THANATOS_MORTAL_SWORD, T3_THANATOS_MORTAL_IMPACT,
        T3_THANATOS_OPPRESSION, T3_THANATOS_EMPOWER, T3_THANATOS_JUDGMENT_CHARGE, T3_THANATOS_JUDGMENT_IMPACT,
        T3_THANATOS_SENTENCE_FIELD, T3_THANATOS_SENTENCE_MACE, T3_THANATOS_SENTENCE_IMPACT,
        // T3 Moonlit Afterglow (월야잔광, design §2.6)
        T3_MOONLIT_AFTERGLOW_SLASH, T3_MOONLIT_STEP, T3_MOONLIT_DESCENT_RISE, T3_MOONLIT_DESCENT_DIVE,
        T3_MOONLIT_DESCENT_LANDING, T3_MOONLIT_DESCENT_SLASH, T3_MOONLIT_BOOMERANG, T3_MOONLIT_BOOMERANG_HIT,
        T3_MOONLIT_BOOMERANG_ABSORB,
        // T3 Poseidon Spear (포세이돈의 창, design §2.2)
        T3_POSEIDON_PRESSURE_BURST, T3_POSEIDON_MIGHT_AURA, T3_POSEIDON_CHARGE, T3_POSEIDON_SPEAR_TRAIL,
        T3_POSEIDON_SPEAR_HIT, T3_POSEIDON_SPEAR_RETURN, T3_POSEIDON_FLIGHT_STREAM, T3_POSEIDON_FLIGHT_VAULT,
        T3_POSEIDON_DOMAIN_ARM, T3_POSEIDON_DOMAIN_DRAGON_SPIRAL, T3_POSEIDON_DOMAIN_WATER_PILLARS,
        T3_POSEIDON_DOMAIN_MEGA_PILLAR, T3_POSEIDON_DOMAIN_FIELD, T3_POSEIDON_DOMAIN_DASH,
        T3_POSEIDON_VOLLEY_TRAIL, T3_POSEIDON_VOLLEY_HIT,
        // T3 Frozen Sword (빙결검, design §2.7)
        T3_FROST_HIT, T3_FROST_SPIKE, T3_FROST_WALL, T3_FROST_WALL_BLOCK,
        T3_FROST_DOMAIN_CAST, T3_FROST_DOMAIN_FIELD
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
            case DRAGON_PILLAR -> ParticleTypes.BUBBLE_COLUMN_UP;
            case DRAGON_BREATH -> TIDE_BRIGHT;
            case DRAGON_ORB_SPIKE -> TIDE_BRIGHT;
            case T3_FLAME_AXE_WAVE_FRONT, T3_FLAME_AXE_PILLAR -> ParticleTypes.FLAME;
            case T3_THUNDER_CHAIN, T3_THUNDER_STRIKE_BOLT, T3_THUNDER_BURST_BOLT -> STORM_YELLOW;
            case T3_SOLARIS_ONE_POINT_SWORD -> SOLAR_GOLD;
            case T3_SOLARIS_METEOR -> ParticleTypes.LAVA;
            case T3_THANATOS_MORTAL_SWORD, T3_THANATOS_SENTENCE_MACE -> ParticleTypes.SOUL_FIRE_FLAME;
            case T3_MOONLIT_AFTERGLOW_SLASH, T3_MOONLIT_DESCENT_SLASH, T3_MOONLIT_BOOMERANG -> MOON_SILVER;
            case T3_MOONLIT_STEP, T3_MOONLIT_DESCENT_DIVE -> ParticleTypes.END_ROD;
            case T3_POSEIDON_SPEAR_TRAIL, T3_POSEIDON_SPEAR_RETURN, T3_POSEIDON_DOMAIN_DASH -> POSEIDON_AQUA;
            case T3_POSEIDON_DOMAIN_MEGA_PILLAR -> POSEIDON_DEEP;
            case T3_POSEIDON_VOLLEY_TRAIL -> POSEIDON_FOAM;
            case T3_FROST_SPIKE, T3_FROST_WALL -> FROST_ICE;
            default -> TIDE_PALE; // aim lines
        };
        if (cue.name().startsWith("T3_")) {
            t3Line(level, cue, particle, from, d, len, radius, progress);
            return;
        }
        int points = Math.max(2, (int) Math.ceil(len * 2.0));
        for (int i = 0; i <= points; i++) {
            Vec3 p = from.add(d.scale((double) i / points));
            double spread = cue == Cue.DRAGON_PILLAR || cue == Cue.DRAGON_BREATH ? radius * 0.5 : 0.0;
            level.sendParticles(particle, p.x, p.y, p.z, 1, spread, spread, spread, 0.0);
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
            default -> {
                if (cue.name().startsWith("T3_")) t3(level, cue, at, size, progress);
                // other cues drawn through emit() carry their own placeholder
            }
        }
    }

    // ------------------------------------------------------------------ T3 weapon placeholders (test-only shapes)

    private static final ParticleOptions SOLAR_GOLD = new DustParticleOptions(0xFFD54A, 1.4F);
    private static final ParticleOptions SOLAR_PALE = new DustParticleOptions(0xFFF4C0, 1.0F);
    private static final ParticleOptions EMBER_RED = new DustParticleOptions(0xFF5A1E, 1.2F);
    // Thunder God's Axe palette: electric yellow + white (owner 2026-12-16, design §1.5). Lemon yellow, not
    // Solaris's warm gold, and no blue so it does not read as Moonlit Afterglow.
    private static final ParticleOptions STORM_YELLOW = new DustParticleOptions(0xFFF23A, 1.1F);
    private static final ParticleOptions STORM_WHITE = new DustParticleOptions(0xFFFFFF, 0.9F);
    private static final ParticleOptions SOUL_TEAL = new DustParticleOptions(0x3FD9D0, 1.2F);
    private static final ParticleOptions SOUL_DARK = new DustParticleOptions(0x2A2440, 1.4F);
    private static final ParticleOptions MOON_SILVER = new DustParticleOptions(0xDDE8FF, 1.1F);
    private static final ParticleOptions MOON_BLUE = new DustParticleOptions(0x8FA8FF, 1.3F);
    // Batch 3 temporary palettes (palettes undecided — kept distinct from batch 1/2):
    // Poseidon Spear: deep ocean blue + bright aqua + seafoam white (brighter & bluer than Thanatos teal 0x3FD9D0).
    private static final ParticleOptions POSEIDON_DEEP = new DustParticleOptions(0x0066CC, 1.4F);
    private static final ParticleOptions POSEIDON_AQUA = new DustParticleOptions(0x1CC8FF, 1.2F);
    private static final ParticleOptions POSEIDON_FOAM = new DustParticleOptions(0xE8FAFF, 1.0F);
    // Frozen Sword: pale glacial ice sky-blue + snow white (kept distinct from Moonlit silver-indigo).
    private static final ParticleOptions FROST_ICE = new DustParticleOptions(0x8EEAFF, 1.2F);
    private static final ParticleOptions FROST_PALE = new DustParticleOptions(0xC8F6FF, 1.0F);

    private static void t3(ServerLevel level, Cue cue, Vec3 at, double size, double progress) {
        switch (cue) {
            case T3_FLAME_AXE_GROUND_SPLIT -> {
                ring(level, EMBER_RED, at, size, Math.max(16, (int) (size * 8)));
                for (int i = 0; i < 6; i++) { // lava cracks radiating out
                    double a = i * Math.PI / 3.0 + 0.3;
                    for (double r = 0.5; r <= size; r += 0.5)
                        level.sendParticles(ParticleTypes.LAVA, at.x + Math.cos(a) * r, at.y + 0.1, at.z + Math.sin(a) * r, 1, 0.05, 0.0, 0.05, 0.0);
                }
                level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.3, at.z, 1, 0.0, 0.0, 0.0, 0.0);
            }
            case T3_FLAME_AXE_CHARGE -> level.sendParticles(ParticleTypes.FLAME, at.x, at.y + 1.0, at.z,
                    1 + (int) (progress * 5), 0.4, 0.5, 0.4, 0.01);
            case T3_FLAME_AXE_WAVE_EMBERS -> level.sendParticles(ParticleTypes.SMALL_FLAME, at.x, at.y + 0.1, at.z,
                    3, size * 0.6, 0.05, size * 0.6, 0.005);
            case T3_FLAME_AXE_PILLAR_TELEGRAPH -> {
                ring(level, EMBER_RED, at, size * Math.max(0.2, progress), 14);
                level.sendParticles(ParticleTypes.SMOKE, at.x, at.y + 0.1, at.z, 2, size * 0.4, 0.0, size * 0.4, 0.01);
            }
            case T3_THUNDER_CHARGE -> {
                level.sendParticles(STORM_YELLOW, at.x, at.y + 1.0, at.z, 1 + (int) (progress * 6), 0.5, 0.6, 0.5, 0.0);
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + 1.0, at.z,
                        1 + (int) (progress * 3), 0.5, 0.6, 0.5, 0.05);
            }
            case T3_THUNDER_STRIKE_FRONT -> {
                ring(level, STORM_YELLOW, at, size, Math.max(12, (int) (size * 4)));
                ring(level, STORM_WHITE, at, size * 0.8, Math.max(8, (int) (size * 2)));
            }
            case T3_THUNDER_BURST_CAST -> {
                ring(level, STORM_YELLOW, at, size, 48);
                ring(level, STORM_WHITE, at, size * 0.85, 24);
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + 1.0, at.z, 35, 0.7, 0.8, 0.7, 0.12);
                level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.5, at.z, 2, 0.3, 0.3, 0.3, 0.0);
            }
            case T3_SOLARIS_LIGHT_PILLAR -> {
                ring(level, SOLAR_GOLD, at, size, 18);
                for (double y = 0; y < 4.0; y += 0.25)
                    level.sendParticles(ParticleTypes.END_ROD, at.x, at.y + y, at.z, 1, 0.15, 0.0, 0.15, 0.0);
            }
            case T3_SOLARIS_ONE_POINT_TELEGRAPH -> {
                level.sendParticles(ParticleTypes.WAX_ON, at.x, at.y, at.z, 4 + (int) (progress * 10), 0.7, 0.2, 0.7, 0.02);
                ring(level, SOLAR_PALE, at.add(0, -5, 0), size, 12);
            }
            case T3_SOLARIS_ONE_POINT_IMPACT -> {
                sphere(level, SOLAR_GOLD, at, size, 20);
                level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 16, 0.4, 0.6, 0.4, 0.15);
            }
            case T3_SOLARIS_SUN -> {
                double r = 0.4 + progress * 2.6;
                sphere(level, SOLAR_GOLD, at, r, 24);
                level.sendParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 5, r * 0.5, r * 0.5, r * 0.5, 0.01);
            }
            case T3_SOLARIS_SANCTUARY -> {
                ring(level, SOLAR_GOLD, at, size, Math.max(24, (int) (size * 3)));
                ring(level, SOLAR_PALE, at, size * 0.5, 24);
            }
            case T3_SOLARIS_METEOR_IMPACT -> {
                level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 3, 0.4, 0.2, 0.4, 0.0);
                ring(level, SOLAR_GOLD, at, size, 16);
            }
            case T3_THANATOS_SOUL_RIFT -> {
                level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y, at.z, 6, size * 0.4, 0.3, size * 0.4, 0.01);
                level.sendParticles(ParticleTypes.SCULK_SOUL, at.x, at.y, at.z, 3, size * 0.3, 0.3, size * 0.3, 0.02);
            }
            case T3_THANATOS_MORTAL_MARK -> {
                ring(level, SOUL_TEAL, at, 0.35 + size * 0.3, 8);
                level.sendParticles(ParticleTypes.SOUL, at.x, at.y, at.z, 1 + (int) (progress * 3), 0.1, 0.1, 0.1, 0.0);
            }
            case T3_THANATOS_MORTAL_IMPACT -> {
                level.sendParticles(ParticleTypes.SQUID_INK, at.x, at.y, at.z, 18, 0.3, 0.4, 0.3, 0.04);
                level.sendParticles(ParticleTypes.SOUL, at.x, at.y, at.z, 8, 0.3, 0.4, 0.3, 0.05);
            }
            case T3_THANATOS_OPPRESSION -> {
                ring(level, SOUL_DARK, at, size, Math.max(20, (int) (size * 6)));
                level.sendParticles(ParticleTypes.TRIAL_OMEN, at.x, at.y + 3.0, at.z, 35, size * 0.5, 1.0, size * 0.5, 0.04);
            }
            case T3_THANATOS_EMPOWER -> level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y + 1.0, at.z, 20, 0.4, 0.6, 0.4, 0.03);
            case T3_THANATOS_JUDGMENT_CHARGE -> {
                ring(level, SOUL_TEAL, at, size * (1.0 - progress * 0.7), 12);
                level.sendParticles(ParticleTypes.TRIAL_OMEN, at.x, at.y + 1.0, at.z, 4, 0.8, 0.6, 0.8, 0.02);
            }
            case T3_THANATOS_JUDGMENT_IMPACT -> {
                ring(level, SOUL_DARK, at, size, Math.max(32, (int) (size * 6)));
                ring(level, SOUL_TEAL, at, size * 0.5, 24);
                level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
                level.sendParticles(ParticleTypes.SOUL, at.x, at.y + 0.2, at.z, 40, size * 0.5, 0.1, size * 0.5, 0.02);
            }
            case T3_THANATOS_SENTENCE_FIELD -> {
                ring(level, SOUL_DARK, at, size, Math.max(20, (int) (size * 6)));
                level.sendParticles(ParticleTypes.SOUL, at.x, at.y + 0.1, at.z, 4, size * 0.5, 0.05, size * 0.5, 0.01);
            }
            case T3_THANATOS_SENTENCE_IMPACT -> {
                level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
                ring(level, SOUL_TEAL, at, size, Math.max(24, (int) (size * 6)));
                level.sendParticles(ParticleTypes.SCULK_SOUL, at.x, at.y + 0.5, at.z, 30, size * 0.4, 0.4, size * 0.4, 0.05);
            }
            case T3_MOONLIT_DESCENT_RISE -> {
                ring(level, MOON_BLUE, at, size, 14);
                level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 3, 0.3, 0.2, 0.3, 0.02);
            }
            case T3_MOONLIT_DESCENT_LANDING -> {
                ring(level, MOON_BLUE, at, size, Math.max(24, (int) (size * 5)));
                level.sendParticles(ParticleTypes.CLOUD, at.x, at.y + 0.2, at.z, 12, 1.0, 0.1, 1.0, 0.05);
            }
            case T3_MOONLIT_BOOMERANG_HIT -> level.sendParticles(ParticleTypes.SWEEP_ATTACK, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
            case T3_MOONLIT_BOOMERANG_ABSORB -> sphere(level, MOON_SILVER, at, size, 10);
            // Poseidon Spear (§2.2) placeholders
            case T3_POSEIDON_PRESSURE_BURST -> {
                ring(level, POSEIDON_DEEP, at, size, Math.max(20, (int) (size * 8)));
                sphere(level, POSEIDON_AQUA, at, size * 0.55, 18);
                level.sendParticles(ParticleTypes.SPLASH, at.x, at.y, at.z, 24, size * 0.4, 0.4, size * 0.4, 0.12);
                level.sendParticles(ParticleTypes.BUBBLE_POP, at.x, at.y, at.z, 10, size * 0.3, 0.3, size * 0.3, 0.04);
            }
            case T3_POSEIDON_MIGHT_AURA -> {
                ring(level, POSEIDON_AQUA, at, size, 10);
                level.sendParticles(ParticleTypes.SPLASH, at.x, at.y + 0.4, at.z, 4, 0.35, 0.2, 0.35, 0.02);
            }
            case T3_POSEIDON_CHARGE -> {
                level.sendParticles(POSEIDON_AQUA, at.x, at.y + 1.0, at.z, 2 + (int) (progress * 5), 0.4, 0.5, 0.4, 0.0);
                level.sendParticles(ParticleTypes.SPLASH, at.x, at.y + 1.0, at.z, 2 + (int) (progress * 4), 0.3, 0.3, 0.3, 0.05);
            }
            case T3_POSEIDON_SPEAR_HIT -> {
                sphere(level, POSEIDON_FOAM, at, Math.max(0.5, size), 12);
                level.sendParticles(ParticleTypes.SPLASH, at.x, at.y, at.z, 16, 0.3, 0.3, 0.3, 0.08);
            }
            case T3_POSEIDON_FLIGHT_STREAM -> {
                ring(level, POSEIDON_AQUA, at.add(0, 0.8, 0), size * 0.7, 10);
                level.sendParticles(POSEIDON_FOAM, at.x, at.y + 0.8, at.z, 6, 0.3, 0.3, 0.3, 0.02);
                level.sendParticles(ParticleTypes.SPLASH, at.x, at.y + 0.8, at.z, 8, 0.35, 0.25, 0.35, 0.08);
            }
            case T3_POSEIDON_FLIGHT_VAULT -> {
                ring(level, POSEIDON_FOAM, at, size, 18);
                level.sendParticles(ParticleTypes.SPLASH, at.x, at.y + 0.2, at.z, 24, 0.6, 0.3, 0.6, 0.15);
            }
            case T3_POSEIDON_DOMAIN_ARM -> {
                ring(level, POSEIDON_DEEP, at, size, 16);
                ring(level, POSEIDON_FOAM, at.add(0, 0.5, 0), size * 0.7, 12);
            }
            case T3_POSEIDON_DOMAIN_DRAGON_SPIRAL -> {
                double angle = progress * Math.PI * 4.0;
                double y = 0.5 + progress * 14.0;
                for (int tail = 0; tail < 6; tail++) {
                    double a = angle - tail * 0.22;
                    double ty = Math.max(0.2, y - tail * 0.7);
                    Vec3 p = new Vec3(at.x + Math.cos(a) * size, at.y + ty, at.z + Math.sin(a) * size);
                    level.sendParticles(tail == 0 ? POSEIDON_FOAM : POSEIDON_AQUA, p.x, p.y, p.z, 4, 0.35, 0.35, 0.35, 0.0);
                    level.sendParticles(ParticleTypes.SPLASH, p.x, p.y, p.z, 3, 0.3, 0.3, 0.3, 0.05);
                }
            }
            case T3_POSEIDON_DOMAIN_WATER_PILLARS -> {
                double h = 1.0 + progress * 10.0;
                for (int i = 0; i < 6; i++) {
                    double a = i * Math.PI / 3.0 + progress * 0.6;
                    double px = at.x + Math.cos(a) * size;
                    double pz = at.z + Math.sin(a) * size;
                    for (double y = 0.5; y <= h; y += 1.5) {
                        level.sendParticles(POSEIDON_DEEP, px, at.y + y, pz, 2, 0.25, 0.25, 0.25, 0.0);
                        level.sendParticles(ParticleTypes.SPLASH, px, at.y + y, pz, 2, 0.2, 0.2, 0.2, 0.04);
                    }
                }
            }
            case T3_POSEIDON_DOMAIN_FIELD -> {
                ring(level, POSEIDON_DEEP, at, size, Math.max(32, (int) (size * 4)));
                ring(level, POSEIDON_AQUA, at, size * 0.6, 20);
                level.sendParticles(ParticleTypes.SPLASH, at.x, at.y + 0.15, at.z, 12, size * 0.45, 0.05, size * 0.45, 0.02);
            }
            case T3_POSEIDON_VOLLEY_HIT -> {
                sphere(level, POSEIDON_AQUA, at, size, 12);
                level.sendParticles(ParticleTypes.SPLASH, at.x, at.y, at.z, 10, 0.25, 0.25, 0.25, 0.08);
            }
            // Frozen Sword (§2.7) placeholders
            case T3_FROST_HIT -> {
                level.sendParticles(FROST_ICE, at.x, at.y, at.z, 8, Math.max(0.25, size * 0.4), 0.3, Math.max(0.25, size * 0.4), 0.0);
                level.sendParticles(ParticleTypes.SNOWFLAKE, at.x, at.y, at.z, 6 + (int) (progress * 6), 0.3, 0.3, 0.3, 0.03);
            }
            case T3_FROST_WALL_BLOCK -> {
                sphere(level, FROST_PALE, at, size, 12);
                level.sendParticles(ParticleTypes.SNOWFLAKE, at.x, at.y, at.z, 14, 0.25, 0.25, 0.25, 0.06);
            }
            case T3_FROST_DOMAIN_CAST -> {
                ring(level, FROST_ICE, at, size, Math.max(36, (int) (size * 4)));
                ring(level, FROST_PALE, at.add(0, 1.0, 0), size * 0.65, 28);
                level.sendParticles(ParticleTypes.SNOWFLAKE, at.x, at.y + 1.5, at.z, 50, size * 0.5, 1.5, size * 0.5, 0.05);
            }
            case T3_FROST_DOMAIN_FIELD -> {
                ring(level, FROST_ICE, at, size, Math.max(28, (int) (size * 3)));
                level.sendParticles(ParticleTypes.SNOWFLAKE, at.x, at.y + 1.2, at.z, 24, size * 0.5, 1.2, size * 0.5, 0.02);
            }
            default -> { }
        }
    }

    private static void t3Line(ServerLevel level, Cue cue, ParticleOptions particle, Vec3 from, Vec3 d, double len,
                               double radius, double progress) {
        int points = Math.max(2, (int) Math.ceil(len * 2.0));
        double spread = cue == Cue.T3_FLAME_AXE_PILLAR || cue == Cue.T3_POSEIDON_DOMAIN_MEGA_PILLAR ? radius * 0.5
                : cue == Cue.T3_FLAME_AXE_WAVE_FRONT ? 0.2 : 0.05;
        for (int i = 0; i <= points; i++) {
            Vec3 p = from.add(d.scale((double) i / points));
            level.sendParticles(particle, p.x, p.y, p.z, 1, spread, spread, spread, 0.0);
            if (cue == Cue.T3_FLAME_AXE_WAVE_FRONT)
                level.sendParticles(ParticleTypes.FLAME, p.x, p.y + 0.8, p.z, 1, 0.1, 0.4, 0.1, 0.02);
            if (cue == Cue.T3_POSEIDON_DOMAIN_MEGA_PILLAR)
                level.sendParticles(POSEIDON_FOAM, p.x, p.y, p.z, 2, radius * 0.35, 0.2, radius * 0.35, 0.0);
            if (cue == Cue.T3_FROST_WALL) {
                for (double y = 0.3; y <= radius; y += 0.9) {
                    level.sendParticles(FROST_PALE, p.x, p.y + y, p.z, 1, 0.08, 0.08, 0.08, 0.0);
                    level.sendParticles(ParticleTypes.SNOWFLAKE, p.x, p.y + y, p.z, 1, 0.1, 0.1, 0.1, 0.01);
                }
            }
            if (cue == Cue.T3_FROST_SPIKE) {
                level.sendParticles(ParticleTypes.SNOWFLAKE, p.x, p.y, p.z, 2, 0.2, 0.15, 0.2, 0.02);
            }
        }
        if (cue == Cue.T3_THANATOS_SENTENCE_MACE) { // the giant mace head at the falling end
            Vec3 end = from.add(d);
            sphere(level, SOUL_DARK, end, radius, 24);
        }
        if (cue == Cue.T3_THUNDER_STRIKE_BOLT || cue == Cue.T3_THUNDER_BURST_BOLT) {
            Vec3 end = from.add(d);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, end.x, end.y + 0.5, end.z, 12, 0.3, 0.35, 0.3, 0.08);
        }
        if (cue == Cue.T3_POSEIDON_DOMAIN_MEGA_PILLAR) {
            ring(level, POSEIDON_AQUA, from, radius * 1.4, 24);
            level.sendParticles(ParticleTypes.SPLASH, from.x, from.y + 2.0, from.z, 40, radius * 0.6, 2.0, radius * 0.6, 0.2);
        }
        if (cue == Cue.T3_FROST_SPIKE) {
            ring(level, FROST_PALE, from, radius * 0.7, 10);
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
