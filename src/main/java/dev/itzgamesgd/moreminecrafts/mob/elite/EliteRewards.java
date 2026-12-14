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
 */
public final class EliteRewards {
    private EliteRewards() {}

    /** Owner 2026-12-14: fixed 30% per kill. */
    public static final float AUTOMATON_BOOK_CHANCE = 0.30F;
    /** Owner 2026-12-14: any Book Option (equal chance each), in a fixed order so a seed always gives the same book. */
    public static final List<String> BOOK_OPTIONS = BookOptionRules.MAXIMUMS.keySet().stream().sorted().toList();

    static void drop(EliteMob mob, ServerLevel level) {
        if ("abyssal_diving_bell_automaton".equals(mob.def().id()))
            rollAutomatonBook(level.registryAccess(), mob.getRandom()).ifPresent(book -> mob.spawnAtLocation(level, book));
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
        if (random.nextFloat() >= AUTOMATON_BOOK_CHANCE) return Optional.empty();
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
