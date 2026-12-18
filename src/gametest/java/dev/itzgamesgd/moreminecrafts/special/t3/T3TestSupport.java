package dev.itzgamesgd.moreminecrafts.special.t3;

import dev.itzgamesgd.moreminecrafts.k5probe.mixin.T3TestAttackStrengthAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Arena and actors shared by the T3 weapon GameTests. */
final class T3TestSupport {
    private T3TestSupport() {}

    /** Stone floor at y 0 over the 8×8 test area; actors stand at y 1. */
    static void floor(GameTestHelper ctx) {
        for (int x = 0; x < 8; x++) for (int z = 0; z < 8; z++) ctx.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
    }

    /** A mock player at relative (x, 1, z) looking along {@code yaw} (0 = +z, -90 = +x), holding {@code weapon}. */
    static ServerPlayer player(GameTestHelper ctx, Item weapon, double x, double z, float yaw) {
        ServerPlayer p = ctx.makeMockServerPlayerInLevel();
        T3Ability.resetAll(p);
        p.snapTo(ctx.absoluteVec(new Vec3(x, 1.0, z)), yaw, 0.0F);
        p.setYHeadRot(yaw);
        p.setOnGround(true);
        if (weapon != null) p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(weapon));
        return p;
    }

    /** Ticks waited by {@link #whenEntityTickingAround} before failing. */
    static final int ENTITY_TICKING_WAIT_TICKS = 80;

    /**
     * The harness only force-loads the chunks the 8-wide test box touches, and the mock player's connection never
     * ticks, so an entity that leaves the box (a far-flying projectile) can land in a chunk that is loaded but not
     * entity-ticking and freeze there forever. This puts a FORCED ticket of radius 3 (entity-ticking 3x3 chunks) on
     * {@code center}'s chunk, loads the neighbourhood those chunks need, then runs {@code body} once all nine tick
     * entities. Call {@link #releaseEntityTicking} with the same position when the test is done.
     */
    static void whenEntityTickingAround(GameTestHelper ctx, BlockPos center, Runnable body) {
        ServerLevel level = ctx.getLevel();
        ChunkPos chunk = new ChunkPos(center.getX() >> 4, center.getZ() >> 4);
        level.getChunkSource().addTicketWithRadius(TicketType.FORCED, chunk, 3);
        // An entity-ticking chunk needs every chunk within two of it fully loaded; load them now rather than waiting.
        for (int x = chunk.x() - 3; x <= chunk.x() + 3; x++)
            for (int z = chunk.z() - 3; z <= chunk.z() + 3; z++) level.getChunk(x, z);
        awaitEntityTicking(ctx, chunk, body, 0);
    }

    static void releaseEntityTicking(GameTestHelper ctx, BlockPos center) {
        ctx.getLevel().getChunkSource().removeTicketWithRadius(TicketType.FORCED, new ChunkPos(center.getX() >> 4, center.getZ() >> 4), 3);
    }

    private static void awaitEntityTicking(GameTestHelper ctx, ChunkPos chunk, Runnable body, int waited) {
        ServerLevel level = ctx.getLevel();
        ChunkPos notReady = null;
        for (int x = chunk.x() - 1; x <= chunk.x() + 1 && notReady == null; x++)
            for (int z = chunk.z() - 1; z <= chunk.z() + 1 && notReady == null; z++) {
                ChunkPos c = new ChunkPos(x, z);
                if (!level.isPositionEntityTicking(c.getMiddleBlockPosition(70))) notReady = c;
            }
        if (notReady == null) {
            body.run();
            return;
        }
        ctx.assertTrue(waited < ENTITY_TICKING_WAIT_TICKS,
                "chunk " + notReady + " did not reach entity ticking within " + ENTITY_TICKING_WAIT_TICKS + " ticks");
        int next = waited + 1;
        ctx.runAfterDelay(1, () -> awaitEntityTicking(ctx, chunk, body, next));
    }

    /** A still target with no AI at relative (x, 1, z). */
    static <M extends Mob> M dummy(GameTestHelper ctx, EntityType<M> type, double x, double z) {
        M m = ctx.spawn(type, new Vec3(x, 1.0, z));
        m.setNoAi(true);
        return m;
    }

    /** Physics on (so knockback moves it) but held in place by deep Slowness; it cannot walk anywhere itself. */
    static void pinnedButMovable(Mob m) {
        m.setNoAi(false);
        m.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOWNESS, 400, 10));
    }

    /** A fully recharged swing (the mock player's attack timer never ticks on its own). */
    static void fullSwing(ServerPlayer p) {
        ((T3TestAttackStrengthAccessor) p).moreminecrafts$setAttackStrengthTicker(1000);
    }

    /** A falling, fully recharged swing: vanilla's jump-critical conditions. */
    static void jumpCrit(ServerPlayer p) {
        fullSwing(p);
        p.fallDistance = 1.0;
        p.setOnGround(false);
        p.setSprinting(false);
    }

    /** Pretend the player last hit a mob {@code ticksAgo} ticks ago. */
    static void lastMobHit(ServerPlayer p, long ticksAgo) {
        T3AttackContext.setLastMobHit(p, p.level().getGameTime() - ticksAgo);
    }

    static float lost(Mob m, float before) {
        return before - m.getHealth();
    }
}
