package dev.itzgamesgd.moreminecrafts.mob.elite;

import java.util.List;
import java.util.Optional;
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
 * supply filter (owner 2026-12-14: the Diving-Bell Automaton's sea enchanted book is an elite kill reward at a fixed 30%).
 */
public final class EliteRewards {
    private EliteRewards() {}

    /** Owner 2026-12-14: fixed 30% per kill. */
    public static final float AUTOMATON_BOOK_CHANCE = 0.30F;
    /** Sea enchantments the book may carry (one, at a random level up to its maximum). */
    public static final List<String> SEA_ENCHANTMENTS = List.of("depth_strider", "respiration", "aqua_affinity",
            "impaling", "riptide", "loyalty", "channeling");

    static void drop(EliteMob mob, ServerLevel level) {
        if ("abyssal_diving_bell_automaton".equals(mob.def().id()))
            rollAutomatonBook(level.registryAccess(), mob.getRandom()).ifPresent(book -> mob.spawnAtLocation(level, book));
    }

    /** One kill's roll of the automaton's sea enchanted book. */
    public static Optional<ItemStack> rollAutomatonBook(HolderLookup.Provider registries, RandomSource random) {
        if (random.nextFloat() >= AUTOMATON_BOOK_CHANCE) return Optional.empty();
        String id = SEA_ENCHANTMENTS.get(random.nextInt(SEA_ENCHANTMENTS.size()));
        Optional<Holder.Reference<Enchantment>> holder = registries.lookupOrThrow(Registries.ENCHANTMENT)
                .get(ResourceKey.create(Registries.ENCHANTMENT, Identifier.withDefaultNamespace(id)));
        if (holder.isEmpty()) return Optional.empty();
        int max = holder.get().value().getMaxLevel();
        int lvl = 1 + random.nextInt(Math.max(1, max));
        ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
        EnchantmentHelper.updateEnchantments(book, e -> e.set(holder.get(), lvl));
        return Optional.of(book);
    }
}
