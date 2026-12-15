package dev.itzgamesgd.moreminecrafts.boss;

import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/**
 * Owner 2026-12-14: the Rift-Weaver summoning ritual on a small stand-in for the End's exit podium (the ritual logic is
 * the same in any dimension; the item only allows the End). Remake radius 3 keeps every changed block inside the test.
 */
public final class RiftWeaverRitualGameTests {
    private static final int R = 3;
    /** The test world has terrain above the structure; the scan starts just over the 3-high pillar. */
    private static final int SCAN_UP = 4;
    private static final BlockPos C = new BlockPos(4, 2, 4);
    private static final BlockPos PILLAR = new BlockPos(6, 2, 6);
    /** A remade surface block that the test swaps during the fight, as a player would. */
    private static final BlockPos SWAPPED = new BlockPos(5, 1, 6);

    /** End stone floor at y=1, bedrock centre and rim sockets with an open portal ring at y=2, a 3-high obsidian pillar. */
    private static void podium(GameTestHelper ctx) {
        for (int x = 0; x < 8; x++) for (int z = 0; z < 8; z++) ctx.setBlock(new BlockPos(x, 1, z), Blocks.END_STONE);
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++)
            if (dx * dx + dz * dz <= 6 && (dx != 0 || dz != 0)) ctx.setBlock(C.offset(dx, 0, dz), Blocks.END_PORTAL);
        ctx.setBlock(C, Blocks.BEDROCK);
        for (int[] d : new int[][]{{3, 0}, {-3, 0}, {0, 3}, {0, -3}}) ctx.setBlock(C.offset(d[0], 0, d[1]), Blocks.BEDROCK);
        for (int y = 0; y < 3; y++) ctx.setBlock(PILLAR.above(y), Blocks.OBSIDIAN);
    }

    private static List<RiftArenaDisplay> displays(GameTestHelper ctx, int role) {
        return ctx.getLevel().getEntitiesOfClass(RiftArenaDisplay.class, new AABB(ctx.absolutePos(C)).inflate(9.0),
                d -> d.isAlive() && d.role() == role);
    }

    /** The blocks from the scan start down to {@code floor}, for a failure message. */
    private static String column(GameTestHelper ctx, BlockPos floor) {
        StringBuilder b = new StringBuilder();
        for (int y = C.getY() + SCAN_UP; y >= floor.getY(); y--) {
            var st = ctx.getLevel().getBlockState(ctx.absolutePos(new BlockPos(floor.getX(), y, floor.getZ())));
            b.append(y).append('=').append(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(st.getBlock()).getPath()).append(' ');
        }
        RiftArenaData d = RiftWeaverRitual.data(ctx.getLevel());
        return b + "centre " + d.center() + " vs " + ctx.absolutePos(C) + ", remade " + d.endStone.size();
    }

    /** Distinct blocks in the portal ring, for a failure message. */
    private static String ringBlocks(GameTestHelper ctx) {
        java.util.Set<String> seen = new java.util.TreeSet<>();
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++)
            if (dx * dx + dz * dz <= 6 && (dx != 0 || dz != 0))
                seen.add(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(
                        ctx.getLevel().getBlockState(ctx.absolutePos(C.offset(dx, 0, dz))).getBlock()).getPath());
        return String.join(",", seen);
    }

    private static int portalBlocks(GameTestHelper ctx) {
        int n = 0;
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++)
            if (ctx.getLevel().getBlockState(ctx.absolutePos(C.offset(dx, 0, dz))).is(Blocks.END_PORTAL)) n++;
        return n;
    }

    @GameTest(maxTicks = 260)
    public void fourEyesRemakeTheIslandSummonTheBossAndItsDeathRestoresEverything(GameTestHelper ctx) {
        podium(ctx);
        ServerLevel level = ctx.getLevel();
        int portal0 = portalBlocks(ctx);
        CryingObsidianRiftWeaver[] boss = new CryingObsidianRiftWeaver[1];
        ctx.runAfterDelay(2, () -> {
            ctx.assertTrue(RiftWeaverRitual.placeEye(level, ctx.absolutePos(C.offset(5, 0, 0)), R) == RiftWeaverRitual.Result.NOT_HERE,
                    "an eye off the portal rim is refused");
            var first = RiftWeaverRitual.placeEye(level, ctx.absolutePos(C.offset(3, 0, 0)), R);
            ctx.assertTrue(first == RiftWeaverRitual.Result.PLACED, "eye 1: " + first + ", phase " + RiftWeaverRitual.data(level).phase()
                    + ", eyes " + RiftWeaverRitual.data(level).eyes());
            ctx.assertTrue(RiftWeaverRitual.placeEye(level, ctx.absolutePos(C.offset(3, 0, 0)), R) == RiftWeaverRitual.Result.OCCUPIED,
                    "a socket takes one eye");
            ctx.assertTrue(RiftWeaverRitual.placeEye(level, ctx.absolutePos(C.offset(-3, 0, 0)), R) == RiftWeaverRitual.Result.PLACED, "eye 2");
            ctx.assertTrue(RiftWeaverRitual.placeEye(level, ctx.absolutePos(C.offset(0, 0, 3)), R) == RiftWeaverRitual.Result.PLACED, "eye 3");
            ctx.assertTrue(displays(ctx, RiftArenaDisplay.ROLE_EYE).size() == 3, "three placed eyes are shown");
            ctx.assertTrue(portalBlocks(ctx) == portal0 && portal0 > 0, "the portal stays open with three eyes");
            ctx.assertTrue(RiftWeaverRitual.placeEye(level, ctx.absolutePos(C.offset(0, 0, -3)), R, SCAN_UP) == RiftWeaverRitual.Result.STARTED,
                    "the fourth eye starts the ritual");
            ctx.assertTrue(portalBlocks(ctx) == 0, "the return portal disappears");
            ctx.assertTrue(displays(ctx, RiftArenaDisplay.ROLE_EYE).isEmpty(), "all four eyes are used up");
            ctx.assertTrue(displays(ctx, RiftArenaDisplay.ROLE_RING).size()
                    == RiftWeaverRitual.Tuning.RING_RADIUS.length * RiftWeaverRitual.Tuning.RING_SEGMENTS, "the rings appear");
            ctx.assertTrue(RiftWeaverRitual.data(level).phase() == RiftArenaData.TRANSFORMING, "transforming");
        });
        int fight = 2 + RiftWeaverRitual.Tuning.REMAKE_START + R + 12;
        ctx.runAfterDelay(fight, () -> {
            ctx.assertTrue(RiftWeaverRitual.data(level).phase() == RiftArenaData.FIGHT, "the remake finished and the fight began");
            var floor = level.getBlockState(ctx.absolutePos(new BlockPos(2, 1, 3)));
            ctx.assertTrue(floor.is(Blocks.OBSIDIAN) || floor.is(Blocks.CRYING_OBSIDIAN), "the island surface is remade: " + floor
                    + " (column above: " + column(ctx, new BlockPos(2, 1, 3)) + ")");
            ctx.assertTrue(level.getBlockState(ctx.absolutePos(PILLAR.above(1))).is(Blocks.CRYING_OBSIDIAN), "the pillar is remade");
            ctx.assertTrue(level.getBlockState(ctx.absolutePos(new BlockPos(0, 1, 0))).is(Blocks.END_STONE),
                    "a column outside the remake radius is untouched");
            ctx.assertTrue(displays(ctx, RiftArenaDisplay.ROLE_BEAM).isEmpty(), "the lasers end when the boss appears");
            List<CryingObsidianRiftWeaver> found = level.getEntitiesOfClass(CryingObsidianRiftWeaver.class,
                    new AABB(ctx.absolutePos(C)).inflate(12.0), CryingObsidianRiftWeaver::isAlive);
            ctx.assertTrue(found.size() == 1, "the Rift-Weaver appears over the altar, found " + found.size());
            var remade = level.getBlockState(ctx.absolutePos(SWAPPED));
            ctx.assertTrue(remade.is(RiftWeaverRitual.surfaceReplacement(ctx.absolutePos(SWAPPED)).getBlock()),
                    "the swap target is remade: " + remade);
            // A player swaps one remade block for the other kind during the fight.
            ctx.setBlock(SWAPPED, remade.is(Blocks.OBSIDIAN) ? Blocks.CRYING_OBSIDIAN : Blocks.OBSIDIAN);
            boss[0] = found.get(0);
            boss[0].kill(level);
        });
        ctx.runAfterDelay(fight + 5, () -> {
            ctx.assertTrue(RiftWeaverRitual.data(level).phase() == RiftArenaData.IDLE, "restored and idle again");
            ctx.assertTrue(level.getBlockState(ctx.absolutePos(new BlockPos(2, 1, 3))).is(Blocks.END_STONE), "the surface is end stone again");
            ctx.assertTrue(level.getBlockState(ctx.absolutePos(PILLAR.above(1))).is(Blocks.OBSIDIAN), "the pillar is obsidian again");
            var swapped = level.getBlockState(ctx.absolutePos(SWAPPED));
            ctx.assertTrue(!swapped.is(Blocks.END_STONE)
                            && !swapped.is(RiftWeaverRitual.surfaceReplacement(ctx.absolutePos(SWAPPED)).getBlock()),
                    "the block a player swapped during the fight is left as the player put it: " + swapped);
            ctx.assertTrue(portalBlocks(ctx) == portal0, "the return portal opens again: " + portalBlocks(ctx) + "/" + portal0
                    + " (" + ringBlocks(ctx) + ")");
            ctx.assertTrue(displays(ctx, RiftArenaDisplay.ROLE_RING).isEmpty() && displays(ctx, RiftArenaDisplay.ROLE_DECOR).isEmpty(),
                    "the rings are gone");
            ctx.succeed();
        });
    }
}
