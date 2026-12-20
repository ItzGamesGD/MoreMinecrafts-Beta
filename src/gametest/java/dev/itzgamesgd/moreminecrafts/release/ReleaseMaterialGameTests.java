package dev.itzgamesgd.moreminecrafts.release;

import dev.itzgamesgd.moreminecrafts.MoreMinecrafts;
import dev.itzgamesgd.moreminecrafts.registry.ModBlocks;
import dev.itzgamesgd.moreminecrafts.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;

/**
 * Release validation 2026-12-20 (Stage 6 backlog, matrix ids LV-6-*): survival harvesting through the real
 * {@code ServerPlayerGameMode.destroyBlock} path, production loot tables, smelting/blasting and storage recipes for
 * the four current mineral families (Tungsten was removed on 2026-11-13, CONTENT_AUTHORITY_INDEX.md).
 */
public final class ReleaseMaterialGameTests {
    private static final BlockPos AT = new BlockPos(2, 2, 2);

    private record Harvest(List<ItemStack> drops, int xp) {}

    private static ServerPlayer miner(GameTestHelper ctx, ItemStack tool) {
        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, tool);
        return player;
    }

    private static ItemStack enchanted(GameTestHelper ctx, Item item, ResourceKey<Enchantment> key, int level) {
        ItemStack tool = new ItemStack(item);
        var holder = ctx.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
        EnchantmentHelper.updateEnchantments(tool, enchantments -> enchantments.set(holder, level));
        return tool;
    }

    private static void clearLoose(GameTestHelper ctx) {
        AABB box = new AABB(ctx.absolutePos(AT)).inflate(4);
        ctx.getLevel().getEntitiesOfClass(ItemEntity.class, box).forEach(e -> e.discard());
        ctx.getLevel().getEntitiesOfClass(ExperienceOrb.class, box).forEach(e -> e.discard());
    }

    /** Places {@code block}, breaks it as a survival player holding {@code tool}, and collects drops and XP. */
    private static Harvest harvest(GameTestHelper ctx, Block block, ItemStack tool) {
        clearLoose(ctx);
        BlockPos pos = ctx.absolutePos(AT);
        ctx.getLevel().setBlock(pos, block.defaultBlockState(), 3);
        ServerPlayer player = miner(ctx, tool);
        ctx.assertTrue(player.gameMode.destroyBlock(pos), BuiltInRegistries.BLOCK.getKey(block) + " is broken by the survival player");
        AABB box = new AABB(pos).inflate(4);
        List<ItemStack> drops = new ArrayList<>();
        for (ItemEntity e : ctx.getLevel().getEntitiesOfClass(ItemEntity.class, box)) drops.add(e.getItem().copy());
        int xp = 0;
        for (ExperienceOrb orb : ctx.getLevel().getEntitiesOfClass(ExperienceOrb.class, box)) xp += orb.getValue();
        clearLoose(ctx);
        player.discard();
        return new Harvest(drops, xp);
    }

    private static int count(List<ItemStack> drops, Item item) {
        int n = 0;
        for (ItemStack s : drops) if (s.is(item)) n += s.getCount();
        return n;
    }

    private static String id(Block block) {
        return BuiltInRegistries.BLOCK.getKey(block).toString();
    }

    /** Matrix ids: LV-6-01. REWRITE: four families: every current ore, material and storage block is registered. */
    @GameTest
    public void fourMineralFamiliesAreRegisteredAndTungstenIsGone(GameTestHelper ctx) {
        for (String path : List.of("titanium_ore", "deepslate_titanium_ore", "mythril_ore", "deepslate_mythril_ore",
                "etherium_ore", "deepslate_etherium_ore", "adamantium_debris", "titanium_block", "mythril_block",
                "etherium_block", "adamantium_block")) {
            ctx.assertTrue(BuiltInRegistries.BLOCK.containsKey(Identifier.fromNamespaceAndPath("moreminecrafts", path)), path + " block is registered");
            ctx.assertTrue(BuiltInRegistries.ITEM.containsKey(Identifier.fromNamespaceAndPath("moreminecrafts", path)), path + " block item is registered");
        }
        for (String path : List.of("raw_titanium", "titanium_ingot", "mythril", "etherium", "etherium_shard", "adamantium_ingot")) {
            ctx.assertTrue(BuiltInRegistries.ITEM.containsKey(Identifier.fromNamespaceAndPath("moreminecrafts", path)), path + " material is registered");
        }
        for (String path : List.of("tungsten_ore", "deepslate_tungsten_ore", "raw_tungsten", "tungsten_ingot", "tungsten_block")) {
            ctx.assertTrue(!BuiltInRegistries.ITEM.containsKey(Identifier.fromNamespaceAndPath("moreminecrafts", path)), path + " stays removed (2026-11-13)");
        }
        ctx.succeed();
    }

    /** Matrix ids: LV-6-11, LV-6-12, LV-6-30, LV-7-25. pickaxe and tier gates through the real survival break path (no drop below tier or with a wrong tool). */
    @GameTest(maxTicks = 200)
    public void harvestNeedsAPickaxeOfTheDocumentedTier(GameTestHelper ctx) {
        record Gate(Block block, Item insufficient, Item sufficient, Item drop) {}
        List<Gate> gates = List.of(
                new Gate(ModBlocks.TITANIUM_ORE, Items.STONE_PICKAXE, Items.IRON_PICKAXE, ModItems.RAW_TITANIUM),
                new Gate(ModBlocks.DEEPSLATE_TITANIUM_ORE, Items.STONE_PICKAXE, Items.IRON_PICKAXE, ModItems.RAW_TITANIUM),
                new Gate(ModBlocks.MYTHRIL_ORE, Items.IRON_PICKAXE, Items.DIAMOND_PICKAXE, ModItems.MYTHRIL),
                new Gate(ModBlocks.DEEPSLATE_MYTHRIL_ORE, Items.IRON_PICKAXE, Items.DIAMOND_PICKAXE, ModItems.MYTHRIL),
                new Gate(ModBlocks.ETHERIUM_ORE, Items.IRON_PICKAXE, Items.DIAMOND_PICKAXE, ModItems.ETHERIUM),
                new Gate(ModBlocks.DEEPSLATE_ETHERIUM_ORE, Items.IRON_PICKAXE, Items.DIAMOND_PICKAXE, ModItems.ETHERIUM),
                new Gate(ModBlocks.ADAMANTIUM_DEBRIS, Items.IRON_PICKAXE, Items.DIAMOND_PICKAXE, ModBlocks.ADAMANTIUM_DEBRIS.asItem()));
        for (Gate g : gates) {
            ctx.assertTrue(harvest(ctx, g.block(), new ItemStack(Items.DIAMOND_SHOVEL)).drops().isEmpty(), id(g.block()) + ": a shovel drops nothing");
            ctx.assertTrue(harvest(ctx, g.block(), ItemStack.EMPTY).drops().isEmpty(), id(g.block()) + ": bare hand drops nothing");
            ctx.assertTrue(harvest(ctx, g.block(), new ItemStack(g.insufficient())).drops().isEmpty(),
                    id(g.block()) + ": " + BuiltInRegistries.ITEM.getKey(g.insufficient()) + " is below the tier and drops nothing");
            Harvest ok = harvest(ctx, g.block(), new ItemStack(g.sufficient()));
            ctx.assertTrue(ok.drops().size() == 1 && count(ok.drops(), g.drop()) == 1,
                    id(g.block()) + ": " + BuiltInRegistries.ITEM.getKey(g.sufficient()) + " drops exactly one " + BuiltInRegistries.ITEM.getKey(g.drop())
                            + " (got " + ok.drops() + ")");
        }
        ctx.succeed();
    }

    /** Matrix ids: LV-6-13. Silk Touch returns each ore/debris block itself (stone and deepslate variants) and awards no XP. */
    @GameTest(maxTicks = 200)
    public void silkTouchReturnsTheOreBlockItself(GameTestHelper ctx) {
        ItemStack silk = enchanted(ctx, Items.NETHERITE_PICKAXE, Enchantments.SILK_TOUCH, 1);
        for (Block ore : List.of(ModBlocks.TITANIUM_ORE, ModBlocks.DEEPSLATE_TITANIUM_ORE, ModBlocks.MYTHRIL_ORE,
                ModBlocks.DEEPSLATE_MYTHRIL_ORE, ModBlocks.ETHERIUM_ORE, ModBlocks.DEEPSLATE_ETHERIUM_ORE, ModBlocks.ADAMANTIUM_DEBRIS)) {
            Harvest h = harvest(ctx, ore, silk.copy());
            ctx.assertTrue(h.drops().size() == 1 && count(h.drops(), ore.asItem()) == 1, id(ore) + ": Silk Touch drops the block (got " + h.drops() + ")");
            ctx.assertTrue(h.xp() == 0, id(ore) + ": Silk Touch awards no XP");
        }
        ctx.succeed();
    }

    /**
     * Matrix ids: LV-6-14, LV-6-15.
     * Fortune III raises the mean drop of Titanium and Mythril above the base drop and never lowers it;
     * Adamantium Debris stays exactly one. Etherium's thinned Fortune is the existing EtheriumFortuneGameTests (T2 §18.1).
     */
    @GameTest
    public void fortuneMultipliesTitaniumAndMythrilButNotAdamantium(GameTestHelper ctx) {
        BlockPos pos = ctx.absolutePos(AT);
        ItemStack plain = new ItemStack(Items.NETHERITE_PICKAXE);
        ItemStack fortune = enchanted(ctx, Items.NETHERITE_PICKAXE, Enchantments.FORTUNE, 3);
        int samples = 4_000;
        record Case(Block block, Item drop) {}
        for (Case c : List.of(new Case(ModBlocks.TITANIUM_ORE, ModItems.RAW_TITANIUM), new Case(ModBlocks.DEEPSLATE_TITANIUM_ORE, ModItems.RAW_TITANIUM),
                new Case(ModBlocks.MYTHRIL_ORE, ModItems.MYTHRIL), new Case(ModBlocks.DEEPSLATE_MYTHRIL_ORE, ModItems.MYTHRIL))) {
            long base = 0, boosted = 0;
            int min = Integer.MAX_VALUE, baseMax = 0;
            for (int i = 0; i < samples; i++) {
                int b = count(Block.getDrops(c.block().defaultBlockState(), ctx.getLevel(), pos, null, null, plain), c.drop());
                int f = count(Block.getDrops(c.block().defaultBlockState(), ctx.getLevel(), pos, null, null, fortune), c.drop());
                base += b; boosted += f; min = Math.min(min, f); baseMax = Math.max(baseMax, b);
            }
            double baseMean = (double) base / samples, fortuneMean = (double) boosted / samples;
            MoreMinecrafts.LOGGER.info("RELEASE_FORTUNE block={} samples={} base_mean={} fortune3_mean={}", id(c.block()), samples, baseMean, fortuneMean);
            ctx.assertTrue(baseMean == 1.0 && baseMax == 1, id(c.block()) + ": without Fortune the drop is exactly one");
            ctx.assertTrue(min >= 1 && fortuneMean > 1.8, id(c.block()) + ": Fortune III multiplies the drop (mean " + fortuneMean + ")");
        }
        for (int i = 0; i < samples; i++) {
            var drops = Block.getDrops(ModBlocks.ADAMANTIUM_DEBRIS.defaultBlockState(), ctx.getLevel(), pos, null, null, fortune);
            ctx.assertTrue(drops.size() == 1 && count(drops, ModBlocks.ADAMANTIUM_DEBRIS.asItem()) == 1, "Fortune III never multiplies Adamantium Debris");
        }
        ctx.succeed();
    }

    /** Matrix ids: LV-6-16, LV-6-17, LV-6-18, LV-6-19, LV-6-20. base drops, no duplicates, and diamond-like 3-7 XP for Mythril and Etherium (none for raw/debris). */
    @GameTest(maxTicks = 400)
    public void dropsAreSingleAndMythrilEtheriumGiveDiamondLikeXp(GameTestHelper ctx) {
        ItemStack pick = new ItemStack(Items.NETHERITE_PICKAXE);
        for (int i = 0; i < 12; i++) {
            for (Block ore : List.of(ModBlocks.MYTHRIL_ORE, ModBlocks.DEEPSLATE_MYTHRIL_ORE, ModBlocks.ETHERIUM_ORE, ModBlocks.DEEPSLATE_ETHERIUM_ORE)) {
                Harvest h = harvest(ctx, ore, pick.copy());
                ctx.assertTrue(h.xp() >= 3 && h.xp() <= 7, id(ore) + ": XP " + h.xp() + " is in diamond's 3-7 range");
                ctx.assertTrue(h.drops().size() == 1 && h.drops().getFirst().getCount() == 1, id(ore) + ": exactly one drop stack of one");
            }
            for (Block ore : List.of(ModBlocks.TITANIUM_ORE, ModBlocks.DEEPSLATE_TITANIUM_ORE, ModBlocks.ADAMANTIUM_DEBRIS)) {
                Harvest h = harvest(ctx, ore, pick.copy());
                ctx.assertTrue(h.drops().size() == 1 && h.drops().getFirst().getCount() == 1, id(ore) + ": exactly one drop stack of one");
                ctx.assertTrue(h.xp() == 0, id(ore) + ": raw/debris drops give their XP on smelting, not on breaking");
            }
        }
        ctx.succeed();
    }

    private static ItemStack cook(GameTestHelper ctx, RecipeType<? extends net.minecraft.world.item.crafting.AbstractCookingRecipe> type, Item input) {
        SingleRecipeInput in = new SingleRecipeInput(new ItemStack(input));
        return ctx.getLevel().recipeAccess().getRecipeFor(type, in, ctx.getLevel())
                .map(holder -> holder.value().assemble(in)).orElse(ItemStack.EMPTY);
    }

    /** Matrix ids: LV-6-21, LV-6-23, LV-6-24. furnace and blast furnace processing; Mythril has no smelting step; Etherium smelts into Etherium Shard (T2 §18). */
    @GameTest
    public void smeltingAndBlastingFollowTheMaterialChains(GameTestHelper ctx) {
        for (var type : List.of(RecipeType.SMELTING, RecipeType.BLASTING)) {
            String t = type == RecipeType.SMELTING ? "furnace" : "blast furnace";
            ItemStack titanium = cook(ctx, type, ModItems.RAW_TITANIUM);
            ctx.assertTrue(titanium.is(ModItems.TITANIUM_INGOT) && titanium.getCount() == 1, t + ": raw titanium -> 1 titanium ingot");
            ItemStack adamantium = cook(ctx, type, ModBlocks.ADAMANTIUM_DEBRIS.asItem());
            ctx.assertTrue(adamantium.is(ModItems.ADAMANTIUM_INGOT) && adamantium.getCount() == 1, t + ": adamantium debris -> 1 adamantium ingot");
            ItemStack shard = cook(ctx, type, ModItems.ETHERIUM);
            ctx.assertTrue(shard.is(ModItems.ETHERIUM_SHARD) && shard.getCount() == 1, t + ": etherium -> 1 etherium shard");
            ctx.assertTrue(cook(ctx, type, ModItems.MYTHRIL).isEmpty(), t + ": mythril has no smelting step");
            for (Block ore : List.of(ModBlocks.MYTHRIL_ORE, ModBlocks.DEEPSLATE_MYTHRIL_ORE)) {
                ctx.assertTrue(cook(ctx, type, ore.asItem()).isEmpty() || cook(ctx, type, ore.asItem()).is(ModItems.MYTHRIL),
                        t + ": silk-touched " + id(ore) + " never smelts into anything but mythril");
            }
        }
        ctx.succeed();
    }

    private static ItemStack craft(GameTestHelper ctx, int width, int height, List<ItemStack> grid) {
        CraftingInput input = CraftingInput.of(width, height, grid);
        return ctx.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, ctx.getLevel())
                .map(holder -> holder.value().assemble(input)).orElse(ItemStack.EMPTY);
    }

    /** Matrix ids: LV-6-25, LV-6-26. REWRITE: four families: 9 materials -> 1 storage block, 1 block -> exactly 9 materials, 8 is not enough. */
    @GameTest
    public void storageBlocksPackNineAndUnpackNine(GameTestHelper ctx) {
        record Pair(Item material, Block block) {}
        for (Pair p : List.of(new Pair(ModItems.TITANIUM_INGOT, ModBlocks.TITANIUM_BLOCK), new Pair(ModItems.MYTHRIL, ModBlocks.MYTHRIL_BLOCK),
                new Pair(ModItems.ETHERIUM, ModBlocks.ETHERIUM_BLOCK), new Pair(ModItems.ADAMANTIUM_INGOT, ModBlocks.ADAMANTIUM_BLOCK))) {
            List<ItemStack> nine = new ArrayList<>();
            for (int i = 0; i < 9; i++) nine.add(new ItemStack(p.material()));
            ItemStack packed = craft(ctx, 3, 3, nine);
            ctx.assertTrue(packed.is(p.block().asItem()) && packed.getCount() == 1, id(p.block()) + ": nine materials craft one block");
            List<ItemStack> eight = new ArrayList<>(nine);
            eight.set(4, ItemStack.EMPTY);
            ctx.assertTrue(craft(ctx, 3, 3, eight).isEmpty(), id(p.block()) + ": eight materials craft nothing");
            ItemStack unpacked = craft(ctx, 1, 1, List.of(new ItemStack(p.block())));
            ctx.assertTrue(unpacked.is(p.material()) && unpacked.getCount() == 9, id(p.block()) + ": one block unpacks to exactly nine");
        }
        ctx.succeed();
    }
}
