package dev.itzgamesgd.moreminecrafts.boss;

import dev.itzgamesgd.moreminecrafts.mob.bone.BoneMobs;
import dev.itzgamesgd.moreminecrafts.registry.ModItems;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/** Server-side checks of the owner-approved Phase 3/4 boss rules (2026-12-09). Stats are provisional and not asserted. */
public final class Phase34BossGameTests {
    private static List<RiftWeaverArm> arms(GameTestHelper ctx, CryingObsidianRiftWeaver boss) {
        // Only this boss's arms: tests run side by side, so another test's arms can be within range.
        return ctx.getLevel().getEntitiesOfClass(RiftWeaverArm.class, boss.getBoundingBox().inflate(12.0),
                arm -> arm.ownerEntity() == boss);
    }

    @GameTest(maxTicks = 40)
    public void riftWeaverArmGaugeStagesCutMeleeTo85_70_55(GameTestHelper ctx) {
        ServerLevel level = ctx.getLevel();
        CryingObsidianRiftWeaver boss = ctx.spawn(BoneMobs.CRYING_OBSIDIAN_RIFT_WEAVER, new BlockPos(3, 1, 3));
        boss.setScripted(true);
        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        ctx.runAfterDelay(3, () -> {
            List<RiftWeaverArm> found = arms(ctx, boss);
            ctx.assertTrue(found.size() == 2, "the boss must keep exactly two detached arms, found " + found.size());
            ctx.assertTrue(boss.meleeMultiplier() == 1.0F, "untouched gauge: full melee damage");
            float perStage = CryingObsidianRiftWeaver.Tuning.GAUGE_PER_STAGE;
            float bossHealth = boss.getHealth();
            // Either arm lowers the same gauge.
            found.get(0).hurtServer(level, level.damageSources().playerAttack(player), perStage);
            ctx.assertTrue(boss.gaugeStage() == 1 && boss.meleeMultiplier() == 0.85F, "stage 1 -> 85%, got " + boss.meleeMultiplier());
            found.get(1).hurtServer(level, level.damageSources().playerAttack(player), perStage);
            ctx.assertTrue(boss.gaugeStage() == 2 && boss.meleeMultiplier() == 0.70F, "stage 2 -> 70%, got " + boss.meleeMultiplier());
            found.get(0).hurtServer(level, level.damageSources().playerAttack(player), perStage * 5);
            ctx.assertTrue(boss.gaugeStage() == 3 && boss.meleeMultiplier() == 0.55F, "stage 3 -> 55% and no further, got " + boss.meleeMultiplier());
            ctx.assertTrue(boss.getHealth() == bossHealth, "arm hits feed the gauge, not the boss's health");
            ctx.succeed();
        });
    }

    @GameTest(maxTicks = 60)
    public void riftWeaverGaugeDropsTwiceAsFastDuringALaser(GameTestHelper ctx) {
        ServerLevel level = ctx.getLevel();
        CryingObsidianRiftWeaver boss = ctx.spawn(BoneMobs.CRYING_OBSIDIAN_RIFT_WEAVER, new BlockPos(3, 1, 3));
        boss.setScripted(true);
        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        ctx.runAfterDelay(3, () -> {
            ctx.assertTrue(boss.forceSkill("skill_eye_laser", boss.position().add(0, 0, 5)), "eye laser must start");
            RiftWeaverArm arm = arms(ctx, boss).get(0);
            arm.hurtServer(level, level.damageSources().playerAttack(player), CryingObsidianRiftWeaver.Tuning.GAUGE_PER_STAGE / 2.0F);
            ctx.assertTrue(boss.gaugeStage() == 1, "half a stage of damage during a laser counts double: one full stage");
            ctx.succeed();
        });
    }

    @GameTest(maxTicks = 80)
    public void riftWeaverGravityWarpLiftsAtMostFiveAndSkipsEndermen(GameTestHelper ctx) {
        CryingObsidianRiftWeaver boss = ctx.spawn(BoneMobs.CRYING_OBSIDIAN_RIFT_WEAVER, new BlockPos(3, 1, 3));
        boss.setScripted(true);
        for (int i = 0; i < 7; i++) {
            Mob z = ctx.spawn(EntityTypes.ZOMBIE, new BlockPos(i % 7, 1, i < 4 ? 0 : 6));
            z.setNoAi(true);
        }
        Mob enderman = ctx.spawn(EntityTypes.ENDERMAN, new BlockPos(6, 1, 3));
        enderman.setNoAi(true);
        ctx.runAfterDelay(3, () -> ctx.assertTrue(boss.forceSkill("skill_gravity_warp", boss.position().add(0, 0, 3)),
                "gravity warp must start"));
        ctx.runAfterDelay(20, () -> {
            List<LivingEntity> held = boss.warpTargets();
            ctx.assertTrue(!held.isEmpty() && held.size() <= CryingObsidianRiftWeaver.Tuning.GRAVITY_MAX_TARGETS,
                    "1..5 targets expected, got " + held.size());
            ctx.assertTrue(held.stream().noneMatch(e -> e.getType() == EntityTypes.ENDERMAN), "endermen are excluded");
            ctx.assertTrue(held.stream().noneMatch(e -> e instanceof RiftWeaverArm), "own arms are excluded");
        });
        ctx.runAfterDelay(45, () -> {
            for (LivingEntity e : boss.warpTargets()) {
                ctx.assertTrue(e.getHealth() < e.getMaxHealth(), "held targets take damage over time: " + e.getHealth());
            }
            ctx.succeed();
        });
    }

    @GameTest(maxTicks = 60)
    public void ferrymanSkullsHaveSevenHealthAndCanBeShotDown(GameTestHelper ctx) {
        ServerLevel level = ctx.getLevel();
        SoulLanternFerryman boss = ctx.spawn(BoneMobs.SOUL_LANTERN_FERRYMAN, new BlockPos(3, 1, 3));
        boss.setScripted(true);
        ServerPlayer player = ctx.makeMockServerPlayerInLevel();
        ctx.runAfterDelay(2, () -> ctx.assertTrue(boss.forceSkill("skill_skull_volley", boss.position().add(0, 0, 4)), "volley must start"));
        ctx.runAfterDelay(14, () -> {
            List<FerrymanSkull> skulls = level.getEntitiesOfClass(FerrymanSkull.class, new AABB(boss.blockPosition()).inflate(8.0));
            ctx.assertTrue(!skulls.isEmpty(), "skulls appear on the circle");
            FerrymanSkull skull = skulls.get(0);
            ctx.assertTrue(skull.getMaxHealth() == 7.0F, "each skull has 7 health, got " + skull.getMaxHealth());
            skull.hurtServer(level, level.damageSources().playerAttack(player), 7.0F);
            ctx.assertTrue(skull.isDeadOrDying(), "7 damage shoots a skull down");
            ctx.succeed();
        });
    }

    @GameTest(maxTicks = 80)
    public void ferrymanSoulWaveRingSpreadsThenContractsAndHitsGroundTargets(GameTestHelper ctx) {
        // Owner 2026-12-14: sixth skill. Radii, timings and damage are test values and are not asserted.
        ctx.assertTrue(SoulLanternFerryman.SKILLS.size() == 6 && SoulLanternFerryman.SKILLS.contains("skill_soul_wave_ring"), "six skills incl. the soul wave ring");
        int omen = SoulLanternFerryman.Tuning.WAVE_OMEN_TICKS, spread = SoulLanternFerryman.Tuning.WAVE_SPREAD_TICKS;
        int hold = SoulLanternFerryman.Tuning.WAVE_HOLD_TICKS, contract = SoulLanternFerryman.Tuning.WAVE_CONTRACT_TICKS;
        double max = SoulLanternFerryman.Tuning.WAVE_MAX_RADIUS;
        ctx.assertTrue(SoulLanternFerryman.waveRadius(omen - 1) < 0, "no ring during the omen");
        ctx.assertTrue(SoulLanternFerryman.waveRadius(omen) < SoulLanternFerryman.waveRadius(omen + spread / 2), "the ring spreads outward");
        ctx.assertTrue(SoulLanternFerryman.waveRadius(omen + spread) == max, "the ring reaches the edge");
        int contracting = omen + spread + hold;
        ctx.assertTrue(SoulLanternFerryman.waveRadius(contracting + contract / 2) < SoulLanternFerryman.waveRadius(contracting), "the ring contracts inward");
        ctx.assertTrue(SoulLanternFerryman.waveRadius(contracting + contract - 1) < 1.0, "the ring closes on the centre");
        for (int x = 0; x < 8; x++)
            for (int z = 0; z < 8; z++) ctx.setBlock(new BlockPos(x, 0, z), Blocks.STONE); // one shared floor
        SoulLanternFerryman boss = ctx.spawn(BoneMobs.SOUL_LANTERN_FERRYMAN, new BlockPos(2, 1, 2));
        boss.setScripted(true);
        Mob victim = ctx.spawn(EntityTypes.COW, new BlockPos(5, 1, 2)); // does not burn in daylight
        victim.setNoAi(true);
        ctx.runAfterDelay(2, () -> ctx.assertTrue(boss.forceSkill("skill_soul_wave_ring", victim.position()), "the soul wave ring must start"));
        ctx.runAfterDelay(2 + omen + spread, () -> {
            ctx.assertTrue(victim.getLastHurtByMob() == boss, "a target standing on the floor in the ring's path is hit (victim "
                    + victim.position() + " health " + victim.getHealth() + "/" + victim.getMaxHealth() + ", boss " + boss.position()
                    + " skill '" + boss.currentSkillName() + "')");
            ctx.succeed();
        });
    }

    @GameTest(maxTicks = 30)
    public void ferrymanTakesMoreDamageFromFire(GameTestHelper ctx) {
        ServerLevel level = ctx.getLevel();
        SoulLanternFerryman plain = ctx.spawn(BoneMobs.SOUL_LANTERN_FERRYMAN, new BlockPos(1, 1, 1));
        SoulLanternFerryman burnt = ctx.spawn(BoneMobs.SOUL_LANTERN_FERRYMAN, new BlockPos(5, 1, 5));
        plain.setScripted(true);
        burnt.setScripted(true);
        ctx.runAfterDelay(2, () -> {
            float before = plain.getHealth();
            plain.hurtServer(level, level.damageSources().generic(), 4.0F);
            burnt.hurtServer(level, level.damageSources().onFire(), 4.0F);
            float plainLoss = before - plain.getHealth();
            float fireLoss = before - burnt.getHealth();
            ctx.assertTrue(fireLoss > plainLoss, "fire weakness: fire " + fireLoss + " vs plain " + plainLoss);
            ctx.succeed();
        });
    }

    @GameTest(maxTicks = 60)
    public void seaDragonFloatsInWaterAsABoss(GameTestHelper ctx) {
        for (int x = 0; x < 8; x++)
            for (int z = 0; z < 8; z++)
                for (int y = 1; y < 7; y++) ctx.setBlock(new BlockPos(x, y, z), Blocks.WATER);
        PrismarineSeaDragon dragon = ctx.spawn(BoneMobs.HYDROTHERMAL_PRISMARINE_SEA_DRAGON, new BlockPos(3, 1, 3));
        ctx.runAfterDelay(20, () -> {
            ctx.assertTrue(dragon.isAlive(), "dragon survives in water");
            ctx.assertTrue(dragon.submerged() && dragon.isNoGravity(), "free-swimming: no gravity while submerged");
            ctx.assertTrue(dragon.skillNames().equals(PrismarineSeaDragon.SKILLS), "the five owner-confirmed skills (2026-12-14) are registered");
            ctx.succeed();
        });
    }

    @GameTest
    public void temporaryRiftRewardItemsAreRegistered(GameTestHelper ctx) {
        ctx.assertTrue(ModItems.RIFT_CORE != null && ModItems.VOID_RIFT_GAUNTLET != null, "temporary reward items exist");
        ctx.assertTrue(ModItems.RIFT_EYE != null && new net.minecraft.world.item.ItemStack(ModItems.RIFT_EYE).getMaxStackSize() == 64, "rift eye catalyst exists and stacks");
        ctx.assertTrue(new net.minecraft.world.item.ItemStack(ModItems.VOID_RIFT_GAUNTLET).getMaxStackSize() == 1, "gauntlet does not stack");
        ctx.succeed();
    }

    @GameTest(maxTicks = 200)
    public void piglinForgemasterLootTableRollsAuthorityDrops(GameTestHelper ctx) {
        ServerLevel level = ctx.getLevel();
        var key = PiglinForgemasterEntities.PIGLIN_FORGEMASTER.getDefaultLootTable().orElseThrow();
        ctx.assertTrue(key.identifier().toString().equals("moreminecrafts:entities/piglin_forgemaster"),
                "forgemaster default loot table key: " + key.identifier());
        var table = level.getServer().reloadableRegistries().getLootTable(key);
        PiglinForgemaster boss = ctx.spawn(PiglinForgemasterEntities.PIGLIN_FORGEMASTER, new BlockPos(3, 1, 3));
        boss.setScripted(true);
        var params = new net.minecraft.world.level.storage.loot.LootParams.Builder(level)
                .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.THIS_ENTITY, boss)
                .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, boss.position())
                .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.DAMAGE_SOURCE, level.damageSources().generic())
                .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.ENTITY);

        int trials = 200;
        int burningHearts = 0, debris = 0;
        boolean core1 = false, core2 = false, gold1 = false, gold2 = false;
        for (int i = 0; i < trials; i++) {
            int heart = 0, heartstone = 0, core = 0, gold = 0, anc = 0, magma = 0;
            for (var stack : table.getRandomItems(params, 1000L + i * 0x9E3779B97F4A7C15L)) {
                if (stack.is(ModItems.BURNING_HEART)) heart += stack.getCount();
                else if (stack.is(ModItems.LAVA_HEARTSTONE)) heartstone += stack.getCount();
                else if (stack.is(ModItems.BLAZING_RELIC_CORE)) core += stack.getCount();
                else if (stack.is(net.minecraft.world.item.Items.GOLD_BLOCK)) gold += stack.getCount();
                else if (stack.is(net.minecraft.world.item.Items.ANCIENT_DEBRIS)) anc += stack.getCount();
                else if (stack.is(net.minecraft.world.item.Items.MAGMA_CREAM)) magma += stack.getCount();
                else ctx.fail("unexpected forgemaster drop: " + stack);
            }
            ctx.assertTrue(heart == 0 || heart == 1, "burning_heart 0..1, got " + heart);
            ctx.assertTrue(heartstone == 1, "lava_heartstone always 1, got " + heartstone);
            ctx.assertTrue(core >= 1 && core <= 2, "blazing_relic_core 1..2, got " + core);
            ctx.assertTrue(gold >= 1 && gold <= 2, "gold_block 1..2, got " + gold);
            ctx.assertTrue(anc == 0 || anc == 1, "ancient_debris 0..1, got " + anc);
            ctx.assertTrue(magma >= 2 && magma <= 4, "magma_cream 2..4, got " + magma);
            burningHearts += heart;
            debris += anc;
            if (core == 1) core1 = true;
            if (core == 2) core2 = true;
            if (gold == 1) gold1 = true;
            if (gold == 2) gold2 = true;
        }
        ctx.assertTrue(burningHearts > 0 && burningHearts < trials, "burning_heart is probabilistic (50%), got " + burningHearts + "/" + trials);
        ctx.assertTrue(debris > 0 && debris < trials, "ancient_debris is probabilistic (15%), got " + debris + "/" + trials);
        ctx.assertTrue(core1 && core2, "blazing_relic_core rolls both 1 and 2");
        ctx.assertTrue(gold1 && gold2, "gold_block rolls both 1 and 2");
        boss.discard();
        ctx.succeed();
    }

    @GameTest(maxTicks = 200)
    public void seaDragonLootTableRollsDecidedAndProvisionalDrops(GameTestHelper ctx) {
        ServerLevel level = ctx.getLevel();
        var key = BoneMobs.HYDROTHERMAL_PRISMARINE_SEA_DRAGON.getDefaultLootTable().orElseThrow();
        ctx.assertTrue(key.identifier().toString().equals("moreminecrafts:entities/hydrothermal_prismarine_sea_dragon"),
                "sea dragon default loot table key: " + key.identifier());
        ctx.assertTrue(BoneMobs.SEA_DRAGON_SEGMENT.getDefaultLootTable().isEmpty(), "sea_dragon_segment keeps noLootTable");
        ctx.assertTrue(BoneMobs.SEA_DRAGON_ORB.getDefaultLootTable().isEmpty(), "sea_dragon_orb keeps noLootTable");

        var table = level.getServer().reloadableRegistries().getLootTable(key);
        PrismarineSeaDragon dragon = ctx.spawn(BoneMobs.HYDROTHERMAL_PRISMARINE_SEA_DRAGON, new BlockPos(3, 1, 3));
        dragon.setScripted(true);
        var params = new net.minecraft.world.level.storage.loot.LootParams.Builder(level)
                .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.THIS_ENTITY, dragon)
                .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, dragon.position())
                .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.DAMAGE_SOURCE, level.damageSources().generic())
                .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.ENTITY);

        int trials = 200;
        int hearts = 0;
        boolean shell1 = false, shell2 = false;
        for (int i = 0; i < trials; i++) {
            int heart = 0, shells = 0;
            for (var stack : table.getRandomItems(params, 2000L + i * 0x9E3779B97F4A7C15L)) {
                if (stack.is(ModItems.HEART_OF_CURRENTS)) heart += stack.getCount();
                else if (stack.is(net.minecraft.world.item.Items.NAUTILUS_SHELL)) shells += stack.getCount();
                else ctx.fail("unexpected sea dragon drop: " + stack);
            }
            ctx.assertTrue(heart == 0 || heart == 1, "heart_of_currents 0..1, got " + heart);
            ctx.assertTrue(shells >= 1 && shells <= 2, "nautilus_shell 1..2, got " + shells);
            hearts += heart;
            if (shells == 1) shell1 = true;
            if (shells == 2) shell2 = true;
        }
        ctx.assertTrue(hearts > 0 && hearts < trials, "heart_of_currents is probabilistic (50%), got " + hearts + "/" + trials);
        ctx.assertTrue(shell1 && shell2, "nautilus_shell rolls both 1 and 2");
        dragon.discard();
        ctx.succeed();
    }
}
