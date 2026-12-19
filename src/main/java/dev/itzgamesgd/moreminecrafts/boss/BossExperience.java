package dev.itzgamesgd.moreminecrafts.boss;

/**
 * Experience dropped per player kill of each boss (owner 2026-12-19). The ladder follows boss progression and sits above
 * the elite tiers (low 5, mid 15, high 30): Tomb Guardian 50, Piglin Forgemaster 100, Prismarine Sea Dragon 100,
 * Rift-Weaver 250, Soul-Lantern Ferryman 500 (the Ender Dragon's repeat-kill value, matching its final-boss position).
 * The locked Deep Sea Poseidon keeps the vanilla monster default of 5 and the Immortal Gladiator drops no experience.
 */
public final class BossExperience {
    private BossExperience() {}

    public static final int TOMB_GUARDIAN = 50;
    public static final int PIGLIN_FORGEMASTER = 100;
    public static final int SEA_DRAGON = 100;
    public static final int RIFT_WEAVER = 250;
    public static final int FERRYMAN = 500;
}
