package dev.itzgamesgd.moreminecrafts.accessory;

import java.util.List;

/**
 * Numbers for the three high-tier elite accessories, kept in one place so the owner can retune them.
 *
 * <p>Owner 2026-12-18: each high-tier elite drops its own material on 30% of kills, and four of that material craft its
 * accessory. Strength is T1-level (stone-only enhancement to +5). The per-level numbers below are provisional
 * (proposed by Claude, not yet tuned by the owner) and are recorded in docs/design/MOB_EXPANSION_PHASE1_2_2026-12-08.md.
 */
public final class EliteAccessoryRules {
    private EliteAccessoryRules() {}

    /** Material drop chance per kill and the number of materials one accessory needs. */
    public static final float MATERIAL_DROP_CHANCE = 0.30F;
    public static final int MATERIALS_PER_ACCESSORY = 4;

    /** Basalt Carapace Crest: chance per hit taken to halve that hit. */
    public static final String CREST_CHANCE_STAT = "carapace_chance_percent";
    public static final List<Double> CREST_CHANCE_PERCENT = List.of(15d, 17d, 19d, 21d, 23d, 25d);
    public static final double CREST_REDUCTION_PERCENT = 50;

    /** Piston Gauntlet: extra knockback strength on a fully charged melee hit. */
    public static final String PISTON_KNOCKBACK_STAT = "extra_knockback_strength";
    public static final List<Double> PISTON_KNOCKBACK = List.of(0.4d, 0.48d, 0.56d, 0.64d, 0.72d, 0.8d);

    /** Rift Horn: extra damage (percent of the hit) and burning on a fully charged melee hit. */
    public static final String RIFT_FIRE_STAT = "fire_damage_percent";
    public static final List<Double> RIFT_FIRE_DAMAGE_PERCENT = List.of(6d, 7d, 8d, 9d, 10d, 11d);
    public static final float RIFT_IGNITE_SECONDS = 3F;
}
