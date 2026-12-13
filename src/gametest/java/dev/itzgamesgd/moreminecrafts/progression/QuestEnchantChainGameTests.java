package dev.itzgamesgd.moreminecrafts.progression;

import dev.itzgamesgd.moreminecrafts.enchantment.EnchantmentRuntime;
import dev.itzgamesgd.moreminecrafts.enchantment.ModEnchantments;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * Real block-break gates for {@code xpq.min.vein_500} (extra ore broken by Vein Mining) and
 * {@code xpq.min.lumberjack_200} (extra logs felled by Lumberjack). The origin block never counts.
 */
public final class QuestEnchantChainGameTests {
    private static XpQuestCatalogData.Spec spec(String id) {
        return XpQuestCatalogData.catalog().quests().stream()
                .filter(q -> q.id().equals(id)).findFirst().orElseThrow();
    }

    private static int counter(ServerPlayer player, String key) {
        return QuestRules.counter(KnowledgeRuntime.state(player), key);
    }

    private static ItemStack enchanted(GameTestHelper ctx, net.minecraft.world.item.Item item, ResourceKey<Enchantment> key) {
        ItemStack stack = new ItemStack(item);
        stack.enchant(ctx.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key), 1);
        return stack;
    }

    private static ServerPlayer miner(GameTestHelper ctx, ItemStack tool) {
        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, tool);
        return player;
    }

    private static void column(GameTestHelper ctx, Block block, int x, int z, int height) {
        for (int y = 1; y <= height; y++) ctx.setBlock(new BlockPos(x, y, z), block);
    }

    @GameTest
    public void veinMiningCountsOnlyTheExtraOreItBreaks(GameTestHelper ctx) {
        XpQuestTracking.register(spec("xpq.min.vein_500"));
        ServerPlayer plain = miner(ctx, new ItemStack(Items.DIAMOND_PICKAXE));
        column(ctx, Blocks.IRON_ORE, 1, 1, 4);
        ctx.assertTrue(plain.gameMode.destroyBlock(ctx.absolutePos(new BlockPos(1, 1, 1))), "a plain pickaxe breaks one ore");
        ctx.assertTrue(counter(plain, EnchantmentRuntime.VEIN_EXTRA_BLOCKS) == 0, "no Vein Mining, no extra blocks");

        ServerPlayer player = miner(ctx, enchanted(ctx, Items.DIAMOND_PICKAXE, ModEnchantments.VEIN_MINING));
        column(ctx, Blocks.IRON_ORE, 3, 3, 4);
        ctx.assertTrue(player.gameMode.destroyBlock(ctx.absolutePos(new BlockPos(3, 1, 3))), "the enchanted pickaxe breaks the origin");
        ctx.assertTrue(counter(player, EnchantmentRuntime.VEIN_EXTRA_BLOCKS) == 3,
                "the three connected ores broken by the chain count, got " + counter(player, EnchantmentRuntime.VEIN_EXTRA_BLOCKS));
        ctx.succeed();
    }

    @GameTest
    public void lumberjackCountsOnlyTheExtraLogsItFells(GameTestHelper ctx) {
        XpQuestTracking.register(spec("xpq.min.lumberjack_200"));
        ServerPlayer player = miner(ctx, enchanted(ctx, Items.DIAMOND_AXE, ModEnchantments.LUMBERJACK));
        column(ctx, Blocks.OAK_LOG, 2, 2, 4);
        ctx.assertTrue(player.gameMode.destroyBlock(ctx.absolutePos(new BlockPos(2, 1, 2))), "the enchanted axe breaks the origin log");
        ctx.assertTrue(counter(player, EnchantmentRuntime.LUMBERJACK_EXTRA_LOGS) == 3,
                "the three logs above count, got " + counter(player, EnchantmentRuntime.LUMBERJACK_EXTRA_LOGS));
        ctx.assertTrue(counter(player, EnchantmentRuntime.VEIN_EXTRA_BLOCKS) == 0, "felling never counts as vein mining");
        ctx.succeed();
    }
}
