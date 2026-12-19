package dev.itzgamesgd.moreminecrafts.boss;

import dev.itzgamesgd.moreminecrafts.mob.bone.BoneMobs;
import java.util.LinkedHashMap;
import java.util.Map;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/**
 * Owner 2026-12-19 boss kill experience: Tomb Guardian 50, Piglin Forgemaster 100, Prismarine Sea Dragon 100, Rift-Weaver
 * 250, Soul-Lantern Ferryman 500; the locked Deep Sea Poseidon keeps 5. An uncredited Tomb Guardian drops no experience,
 * like its loot.
 */
public final class BossExperienceGameTests {
    @GameTest(maxTicks = 40)
    public void bossesGiveTheirKillExperience(GameTestHelper ctx) {
        Map<EntityType<? extends LivingEntity>, Integer> expected = new LinkedHashMap<>();
        expected.put(TombGuardianEntities.TOMB_GUARDIAN, 50);
        expected.put(PiglinForgemasterEntities.PIGLIN_FORGEMASTER, 100);
        expected.put(BoneMobs.HYDROTHERMAL_PRISMARINE_SEA_DRAGON, 100);
        expected.put(BoneMobs.CRYING_OBSIDIAN_RIFT_WEAVER, 250);
        expected.put(BoneMobs.SOUL_LANTERN_FERRYMAN, 500);
        expected.put(BoneMobs.DEEP_SEA_POSEIDON, 5);
        ServerLevel level = ctx.getLevel();
        for (var e : expected.entrySet()) {
            LivingEntity boss = ctx.spawn(e.getKey(), new BlockPos(3, 1, 3));
            int xp = boss.getExperienceReward(level, null);
            boss.discard();
            ctx.assertTrue(xp == e.getValue(), e.getKey() + " experience " + e.getValue() + ", got " + xp);
        }
        ctx.succeed();
    }

    @GameTest(maxTicks = 40)
    public void unboundTombGuardianDropsNoExperience(GameTestHelper ctx) {
        floor(ctx, 2);
        ServerLevel level = ctx.getLevel();
        TombGuardian guardian = ctx.spawn(TombGuardianEntities.TOMB_GUARDIAN, new BlockPos(2, 1, 2));
        guardian.skipAwakening();
        ctx.assertTrue(guardian.shouldDropExperience(), "a living guardian is not suppressed yet");
        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        guardian.hurtServer(level, level.damageSources().playerAttack(player), 1000.0F);
        ctx.assertTrue(guardian.isDeadOrDying(), "the guardian dies");
        ctx.assertTrue(!guardian.shouldDropExperience(), "an unbound guardian drops no experience");
        cleanUp(level, guardian.blockPosition());
        ctx.succeed();
    }

    @GameTest(maxTicks = 40)
    public void boundTombGuardianDropsItsExperience(GameTestHelper ctx) {
        floor(ctx, 4);
        ServerLevel level = ctx.getLevel();
        BlockPos anchor = ctx.absolutePos(new BlockPos(1, 1, 5));
        BlockPos spawn = ctx.absolutePos(new BlockPos(4, 1, 4));
        TombGuardianEncounters.onRoyalChestInteraction(level, anchor, spawn, null);
        TombGuardian guardian = level.getEntities(TombGuardianEntities.TOMB_GUARDIAN,
                g -> g.isAlive() && anchor.equals(g.tombAnchor())).get(0);
        guardian.skipAwakening();
        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        guardian.hurtServer(level, level.damageSources().playerAttack(player), 1000.0F);
        ctx.assertTrue(guardian.isDeadOrDying(), "the guardian dies");
        ctx.assertTrue(guardian.shouldDropExperience(), "the bound guardian keeps its experience drop");
        cleanUp(level, spawn);
        ctx.succeed();
    }

    private static void floor(GameTestHelper ctx, int radius) {
        for (int x = -radius; x <= radius + 8; x++)
            for (int z = -radius; z <= radius + 8; z++)
                ctx.setBlock(new BlockPos(x, 0, z), Blocks.SMOOTH_SANDSTONE);
    }

    private static void cleanUp(ServerLevel level, BlockPos around) {
        AABB box = new AABB(around).inflate(8.0D);
        level.getEntitiesOfClass(ItemEntity.class, box).forEach(Entity::discard);
        level.getEntitiesOfClass(ExperienceOrb.class, box).forEach(Entity::discard);
    }
}
