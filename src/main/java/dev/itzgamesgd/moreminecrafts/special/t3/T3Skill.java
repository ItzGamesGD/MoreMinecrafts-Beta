package dev.itzgamesgd.moreminecrafts.special.t3;

import java.util.Locale;

/** The input slots of a T3 Special weapon (design §1.2: left-click passive, right-click, F, plus Moonlit's Shift+Jump). */
public enum T3Skill {
    /** Left-click / melee-hit passive. */
    PASSIVE,
    /** Plain right-click active. */
    RIGHT,
    /** Right-click held and released (bow-style charge). */
    CHARGE,
    /** F key (vanilla swap-hands key, intercepted on the server). */
    F,
    /** Weapon-specific extra input (e.g. Moonlit Afterglow's Shift+Jump). */
    SPECIAL;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
