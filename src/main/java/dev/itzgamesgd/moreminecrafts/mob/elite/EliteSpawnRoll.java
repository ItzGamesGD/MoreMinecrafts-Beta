package dev.itzgamesgd.moreminecrafts.mob.elite;

/**
 * Pure chunk roll for elite spawns (no Minecraft types, so it can be checked on its own).
 * One chunk in {@link #ODDS} is "rolled"; a rolled chunk may hold one elite, chosen by a second hash.
 */
public final class EliteSpawnRoll {
    /** Owner decision: 1 in 50 chunks, given the shrinking player activity radius. */
    public static final int ODDS = 50;

    private EliteSpawnRoll() {}

    static long mix(long z) {
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    /** True for exactly one chunk in {@link #ODDS} per world seed (stable across restarts). */
    public static boolean chunkRolled(long worldSeed, int chunkX, int chunkZ) {
        long h = mix(worldSeed ^ mix(((long) chunkX << 32) ^ (chunkZ & 0xFFFFFFFFL)));
        return Math.floorMod(h, ODDS) == 0;
    }

    /** Which of {@code species} (count > 0) this rolled chunk holds. */
    public static int speciesIndex(long worldSeed, int chunkX, int chunkZ, int species) {
        long h = mix(worldSeed ^ mix(((long) chunkZ << 32) ^ (chunkX & 0xFFFFFFFFL)) ^ 0x5DEECE66DL);
        return Math.floorMod(h, species);
    }
}
