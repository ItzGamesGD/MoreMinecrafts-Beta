package dev.itzgamesgd.moreminecrafts.mob.elite;

import java.util.List;
import java.util.Optional;
import dev.itzgamesgd.moreminecrafts.progression.BookOptionRules;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/**
 * Elite kill rewards dropped in code rather than through the loot table, so they are not thinned by the T1 loot-book
 * supply filter (owner 2026-12-14: the Diving-Bell Automaton's enchanted book is an elite kill reward at a fixed 30%, a Book
 * Option book of any option at a random level).
 *
 * <p>Owner 2026-12-16: elites are split into three tiers. Low tier (trident guard, crimson nether golem, diving-bell
 * automaton) gets nothing extra. Mid tier (crab juggernaut, pyre executioner, magma wyrm guard) gives 15 experience and a
 * Book Option book 20% of kills. High tier (basalt rift marauder, basalt colossus golem, magma core siege golem) gives 30
 * experience and a Book Option book 40% of kills; its gold ingots and ancient debris are in its loot table.
 */
public final class EliteRewards {
    private EliteRewards() {}

    /** Owner 2026-12-14: fixed 30% per kill. */
    public static final float AUTOMATON_BOOK_CHANCE = 0.30F;

    /** Owner 2026-12-16 elite tiers. */
    public enum Tier {
        LOW(5, 0.0F), MID(15, 0.20F), HIGH(30, 0.40F);

        /** Experience per kill (low keeps the vanilla monster default of 5). */
        public final int experience;
        /** Chance per kill of a Book Option book; 0 for none. */
        public final float bookChance;

        Tier(int experience, float bookChance) {
            this.experience = experience;
            this.bookChance = bookChance;
        }
    }

    public static final java.util.Set<String> MID_TIER = java.util.Set.of(
            "abyssal_crab_juggernaut", "crimson_pyre_executioner", "magma_wyrm_guard");
    public static final java.util.Set<String> HIGH_TIER = java.util.Set.of(
            "basalt_rift_marauder", "basalt_colossus_golem", "magma_core_siege_golem");

    /** Tier of an elite by its path id; every other elite (and the regular roster mobs) is low. */
    public static Tier tier(String id) {
        if (HIGH_TIER.contains(id)) return Tier.HIGH;
        if (MID_TIER.contains(id)) return Tier.MID;
        return Tier.LOW;
    }
    /** Owner 2026-12-14: any Book Option (equal chance each), in a fixed order so a seed always gives the same book. */
    public static final List<String> BOOK_OPTIONS = BookOptionRules.MAXIMUMS.keySet().stream().sorted().toList();

    static void drop(EliteMob mob, ServerLevel level) {
        String id = mob.def().id();
        if ("abyssal_diving_bell_automaton".equals(id))
            rollAutomatonBook(level.registryAccess(), mob.getRandom()).ifPresent(book -> mob.spawnAtLocation(level, book));
        Tier tier = tier(id);
        if (tier.bookChance > 0.0F)
            rollBook(level.registryAccess(), mob.getRandom(), tier.bookChance).ifPresent(book -> mob.spawnAtLocation(level, book));
    }

    /**
     * Book level for an option whose maximum is {@code max}: level L has weight 2^(max-L), so each level is twice as
     * common as the one above it (owner delegated the distribution, 2026-12-14).
     */
    public static int rollLevel(int max, RandomSource random) {
        int total = (1 << max) - 1;
        int r = random.nextInt(total);
        for (int level = 1; level <= max; level++) {
            int weight = 1 << (max - level);
            if (r < weight) return level;
            r -= weight;
        }
        return max;
    }

    /** One kill's roll of the automaton's Book Option book. */
    public static Optional<ItemStack> rollAutomatonBook(HolderLookup.Provider registries, RandomSource random) {
        return rollBook(registries, random, AUTOMATON_BOOK_CHANCE);
    }

    /** One kill's roll of a Book Option book at {@code chance}: any option with equal chance, level weighted 2^(max-L). */
    public static Optional<ItemStack> rollBook(HolderLookup.Provider registries, RandomSource random, float chance) {
        if (random.nextFloat() >= chance) return Optional.empty();
        String id = BOOK_OPTIONS.get(random.nextInt(BOOK_OPTIONS.size()));
        Optional<Holder.Reference<Enchantment>> holder = registries.lookupOrThrow(Registries.ENCHANTMENT)
                .get(ResourceKey.create(Registries.ENCHANTMENT, Identifier.parse(id)));
        if (holder.isEmpty()) return Optional.empty();
        int lvl = rollLevel(BookOptionRules.MAXIMUMS.get(id), random);
        ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
        EnchantmentHelper.updateEnchantments(book, e -> e.set(holder.get(), lvl));
        return Optional.of(book);
    }
}
