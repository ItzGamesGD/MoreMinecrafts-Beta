package dev.itzgamesgd.moreminecrafts.worldgen;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Measurement only (no design behaviour): how much server time a large block transformation costs,
 * e.g. turning an End-island-sized surface into another material over ~3 s. It logs numbers and always
 * passes as long as the blocks really changed. Lighting runs on its own worker and the client mesh rebuild
 * is not on the server, so these numbers are the server-tick share only.
 */
public final class BlockChangeCostGameTests {
    private static final int SIDE = 8;

    private static int columnHeight(GameTestHelper ctx, BlockPos base) {
        ServerLevel level = ctx.getLevel();
        return Math.max(16, Math.min(160, level.getMaxY() - base.getY() - 4));
    }

    private static long fill(ServerLevel level, BlockPos base, int height, BlockState state, int flags) {
        long t0 = System.nanoTime();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int y = 0; y < height; y++)
            for (int x = 0; x < SIDE; x++)
                for (int z = 0; z < SIDE; z++) level.setBlock(p.set(base.getX() + x, base.getY() + y, base.getZ() + z), state, flags);
        return System.nanoTime() - t0;
    }

    private static void log(String what, int blocks, long nanos) {
        System.out.printf("[block-change-cost] %s: %d blocks in %.2f ms = %.0f ns/block -> %.0f blocks per 50 ms tick%n",
                what, blocks, nanos / 1e6, (double) nanos / blocks, blocks * 50e6 / Math.max(1, nanos));
    }

    @GameTest(maxTicks = 200)
    public void measureBulkBlockChangeCost(GameTestHelper ctx) {
        ServerLevel level = ctx.getLevel();
        BlockPos base = ctx.absolutePos(new BlockPos(0, 20, 0));
        int height = columnHeight(ctx, base);
        int blocks = SIDE * SIDE * height;
        // Warm-up so class loading and chunk section creation are not counted.
        fill(level, base, height, Blocks.END_STONE.defaultBlockState(), Block.UPDATE_ALL);
        long all = fill(level, base, height, Blocks.OBSIDIAN.defaultBlockState(), Block.UPDATE_ALL);
        log("end_stone->obsidian UPDATE_ALL", blocks, all);
        int quiet = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
        long q = fill(level, base, height, Blocks.CRYING_OBSIDIAN.defaultBlockState(), quiet);
        log("obsidian->crying_obsidian CLIENTS|KNOWN_SHAPE|SUPPRESS_DROPS", blocks, q);
        long back = fill(level, base, height, Blocks.END_STONE.defaultBlockState(), quiet);
        log("crying_obsidian->end_stone quiet flags", blocks, back);
        // Spread over 60 ticks (3 s) with the quiet flags, one layer slice per tick: record the worst single tick.
        long[] worst = {0};
        int perTick = (blocks + 59) / 60;
        for (int t = 0; t < 60; t++) {
            final int from = t * perTick;
            ctx.runAfterDelay(1 + t, () -> {
                long t0 = System.nanoTime();
                BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
                for (int i = from; i < Math.min(blocks, from + perTick); i++) {
                    int y = i / (SIDE * SIDE), r = i % (SIDE * SIDE);
                    level.setBlock(p.set(base.getX() + r / SIDE, base.getY() + y, base.getZ() + r % SIDE), Blocks.OBSIDIAN.defaultBlockState(), quiet);
                }
                worst[0] = Math.max(worst[0], System.nanoTime() - t0);
            });
        }
        ctx.runAfterDelay(65, () -> {
            System.out.printf("[block-change-cost] spread over 60 ticks: %d blocks/tick, worst tick %.2f ms%n", perTick, worst[0] / 1e6);
            ctx.assertTrue(level.getBlockState(base.above(height - 1)).is(Blocks.OBSIDIAN), "the spread pass reached the top layer");
            long clear = fill(level, base, height, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            log("cleanup obsidian->air UPDATE_ALL", blocks, clear);
            ctx.succeed();
        });
    }
}
