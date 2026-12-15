package dev.itzgamesgd.moreminecrafts.progression;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Research material ids are either an item id ({@code minecraft:oak_log}) or an item tag written
 * {@code #minecraft:logs}. Every purchase and screen path matches stacks through here, so a tag cost
 * is paid with any item in the tag instead of never matching.
 */
public final class ResearchMaterials {
    private static final Map<String, ItemStack> ICONS = new ConcurrentHashMap<>();
    private static volatile Set<String> catalogTags;

    private ResearchMaterials() {}

    public static boolean isTag(String materialId) {
        return materialId.startsWith("#");
    }

    public static TagKey<Item> tag(String materialId) {
        return TagKey.create(Registries.ITEM, Identifier.parse(materialId.substring(1)));
    }

    public static boolean matches(String materialId, ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (isTag(materialId)) return stack.is(tag(materialId));
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals(materialId);
    }

    /**
     * Counts the stacks by item id, and adds one entry per tag cost in the research catalog
     * (keyed {@code #namespace:path}) so the pure validation rules can look tags up by id too.
     */
    public static Map<String, Integer> totals(Iterable<ItemStack> stacks) {
        Map<String, Integer> totals = new HashMap<>();
        Set<String> tags = catalogTags();
        for (ItemStack stack : stacks) {
            if (stack.isEmpty()) continue;
            totals.merge(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), stack.getCount(), Integer::sum);
            for (String tag : tags) if (stack.is(tag(tag))) totals.merge(tag, stack.getCount(), Integer::sum);
        }
        return totals;
    }

    /** The item shown for a material: the item itself, or the first registered item in the tag. */
    public static ItemStack icon(String materialId) {
        ItemStack cached = ICONS.get(materialId);
        if (cached != null) return cached.copy();
        ItemStack found = ItemStack.EMPTY;
        if (!isTag(materialId)) {
            found = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(materialId)));
        } else {
            TagKey<Item> tag = tag(materialId);
            for (Item item : BuiltInRegistries.ITEM) {
                ItemStack candidate = new ItemStack(item);
                if (!candidate.isEmpty() && candidate.is(tag)) { found = candidate; break; }
            }
        }
        // Tags bind only once a world is loaded, so an empty answer is not remembered.
        if (!found.isEmpty()) ICONS.put(materialId, found.copy());
        return found;
    }

    /** Translation key for a tag material, in the vanilla {@code tag.item.<namespace>.<path>} form. */
    public static String tagTranslationKey(String materialId) {
        Identifier id = Identifier.parse(materialId.substring(1));
        return "tag.item." + id.getNamespace() + "." + id.getPath().replace('/', '.');
    }

    private static Set<String> catalogTags() {
        Set<String> tags = catalogTags;
        if (tags != null) return tags;
        Set<String> found = new LinkedHashSet<>();
        for (ResearchDefinition definition : ResearchCatalog.allCatalogEntries())
            for (ResearchDefinition.LevelCost cost : definition.costs())
                for (ResearchDefinition.MaterialCost material : cost.materials())
                    if (isTag(material.itemId())) found.add(material.itemId());
        tags = Set.copyOf(found);
        catalogTags = tags;
        return tags;
    }
}
