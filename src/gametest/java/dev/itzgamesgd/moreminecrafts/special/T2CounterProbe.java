package dev.itzgamesgd.moreminecrafts.special;

import java.util.UUID;

/** Test-only window on the package-private T2 hit counters (used by the T3 Thunder God's Axe separation test). */
public final class T2CounterProbe {
    private T2CounterProbe() {}

    public static int lightningProgress(UUID player) {
        return ElementalHitProgress.progress(player, ElementalHitProgress.Weapon.LIGHTNING);
    }
}
