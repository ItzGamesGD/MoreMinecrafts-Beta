package dev.itzgamesgd.moreminecrafts.boss;

import dev.itzgamesgd.moreminecrafts.mob.bone.BoneMobs;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Owner 2026-12-15: per-segment hitboxes on the sea dragon's body, every segment takes the same damage. */
public final class SeaDragonSegmentGameTests {
    /** A closed glass tank (stone floor, glass walls and lid) with water over x 1..length-2, z 1..7, y 1..6. */
    private static void water(GameTestHelper ctx, int length) {
        for (int x = 0; x < length; x++) for (int z = 0; z <= 8; z++) {
            ctx.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
            ctx.setBlock(new BlockPos(x, 7, z), Blocks.GLASS);
            boolean wall = x == 0 || x == length - 1 || z == 0 || z == 8;
            for (int y = 1; y <= 6; y++) ctx.setBlock(new BlockPos(x, y, z), wall ? Blocks.GLASS : Blocks.WATER);
        }
    }

    private static PrismarineSeaDragon dragon(GameTestHelper ctx, BlockPos at) {
        PrismarineSeaDragon d = ctx.spawn(BoneMobs.HYDROTHERMAL_PRISMARINE_SEA_DRAGON, at);
        d.setScripted(true);
        return d;
    }

    @GameTest(maxTicks = 40)
    public void everySegmentPassesTheSameDamageToTheDragon(GameTestHelper ctx) {
        water(ctx, 9);
        ServerLevel level = ctx.getLevel();
        PrismarineSeaDragon direct = dragon(ctx, new BlockPos(2, 1, 2));
        PrismarineSeaDragon viaHead = dragon(ctx, new BlockPos(5, 1, 2));
        PrismarineSeaDragon viaTail = dragon(ctx, new BlockPos(3, 1, 5));
        ctx.runAfterDelay(3, () -> {
            List<SeaDragonSegment> head = viaHead.bodySegments(), tail = viaTail.bodySegments();
            ctx.assertTrue(head.size() == SeaDragonBody.LINKS.length && tail.size() == SeaDragonBody.LINKS.length,
                    "each dragon lays " + SeaDragonBody.LINKS.length + " body hitboxes, found " + head.size() + "/" + tail.size());
            ctx.assertTrue(!BoneMobs.SEA_DRAGON_SEGMENT.canSerialize(), "body hitboxes are never saved");
            for (SeaDragonSegment s : tail) {
                ctx.assertTrue(s.isPickable() && s.dragon() == viaTail, "a hitbox can be targeted and belongs to its dragon");
                ctx.assertTrue(!s.canBeCollidedWith(null) && !s.isPushable(), "a hitbox has no collision and is not pushed");
            }
            float before = direct.getHealth();
            direct.hurtServer(level, level.damageSources().generic(), 10.0F);
            head.get(0).hurtServer(level, level.damageSources().generic(), 10.0F);
            tail.get(tail.size() - 1).hurtServer(level, level.damageSources().generic(), 10.0F);
            float lossDirect = before - direct.getHealth();
            float lossHead = before - viaHead.getHealth();
            float lossTail = before - viaTail.getHealth();
            ctx.assertTrue(lossDirect > 0.0F, "the direct hit lands: " + lossDirect);
            ctx.assertTrue(Math.abs(lossHead - lossDirect) < 1.0E-4F && Math.abs(lossTail - lossDirect) < 1.0E-4F,
                    "neck and tail hits do the same damage as a hit on the head: " + lossHead + " / " + lossTail + " vs " + lossDirect);
            viaTail.discard();
        });
        ctx.runAfterDelay(6, () -> {
            ctx.assertTrue(viaTail.bodySegments().isEmpty() && level.getEntitiesOfClass(SeaDragonSegment.class,
                            new AABB(ctx.absolutePos(new BlockPos(3, 1, 5))).inflate(10.0), s -> s.dragon() == viaTail && s.isAlive()).isEmpty(),
                    "the hitboxes go with their dragon");
            ctx.succeed();
        });
    }

    @GameTest(maxTicks = 120)
    public void theBodyStretchesBehindTheHeadWhileSwimming(GameTestHelper ctx) {
        water(ctx, 25);
        PrismarineSeaDragon d = dragon(ctx, new BlockPos(3, 1, 4));
        Vec3 start = d.position();
        Vec3 goal = Vec3.atCenterOf(ctx.absolutePos(new BlockPos(21, 2, 4)));
        float yaw = (float) Math.toDegrees(Math.atan2(-(goal.x - start.x), goal.z - start.z)); // face the goal
        d.setYRot(yaw);
        d.setYBodyRot(yaw);
        ctx.runAfterDelay(3, () -> {
            ctx.assertTrue(d.bodyStretch() < 0.2F, "resting: the body is coiled");
            Vec3 tail = d.bodySegments().get(SeaDragonBody.LINKS.length - 1).position();
            ctx.assertTrue(horizontal(tail, d.position()) < 2.0, "coiled: the tail stays inside the body's own space, "
                    + horizontal(tail, d.position()));
            d.swimTo(goal);
        });
        ctx.runAfterDelay(45, () -> {
            ctx.assertTrue(d.bodyStretch() > 0.6F, "swimming: the body stretches out, " + d.bodyStretch());
            Vec3 tail = d.bodySegments().get(SeaDragonBody.LINKS.length - 1).position();
            ctx.assertTrue(horizontal(tail, d.position()) > 4.0, "the tail hitbox trails behind the head, "
                    + horizontal(tail, d.position()));
            ctx.assertTrue(tail.distanceTo(start) < d.position().distanceTo(start), "and lies on the side it came from");
            ctx.succeed();
        });
    }

    @GameTest(maxTicks = 40)
    public void killingSeaDragonThroughSegmentDropsLootOnce(GameTestHelper ctx) {
        water(ctx, 9);
        ServerLevel level = ctx.getLevel();
        PrismarineSeaDragon d = dragon(ctx, new BlockPos(4, 1, 4));
        ctx.runAfterDelay(3, () -> {
            List<SeaDragonSegment> segments = d.bodySegments();
            ctx.assertTrue(segments.size() == SeaDragonBody.LINKS.length, "segments spawned before lethal hit");
            SeaDragonSegment tail = segments.get(segments.size() - 1);
            tail.hurtServer(level, level.damageSources().generic(), d.getMaxHealth() * 4.0F);
            ctx.assertTrue(d.isDeadOrDying(), "lethal hit on tail segment kills the sea dragon");
        });
        ctx.runAfterDelay(8, () -> {
            AABB box = new AABB(ctx.absolutePos(new BlockPos(4, 1, 4))).inflate(12.0);
            int shells = 0, hearts = 0;
            for (var item : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, box)) {
                if (item.getItem().is(net.minecraft.world.item.Items.NAUTILUS_SHELL)) shells += item.getItem().getCount();
                if (item.getItem().is(dev.itzgamesgd.moreminecrafts.registry.ModItems.HEART_OF_CURRENTS)) hearts += item.getItem().getCount();
            }
            ctx.assertTrue(shells >= 1 && shells <= 2,
                    "main body drops nautilus_shell once (1..2), segments drop nothing; got " + shells);
            ctx.assertTrue(hearts <= 1, "heart_of_currents drops at most once, got " + hearts);
            ctx.assertTrue(level.getEntitiesOfClass(SeaDragonSegment.class, box, s -> s.dragon() == d && s.isAlive()).isEmpty(),
                    "all segments are cleaned up on death");
            ctx.succeed();
        });
    }

    private static double horizontal(Vec3 a, Vec3 b) {
        return Math.sqrt((a.x - b.x) * (a.x - b.x) + (a.z - b.z) * (a.z - b.z));
    }
}
