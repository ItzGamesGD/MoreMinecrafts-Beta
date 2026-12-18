package dev.itzgamesgd.moreminecrafts.special.t3;

import com.mojang.authlib.GameProfile;
import dev.itzgamesgd.moreminecrafts.registry.ModItems;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** 빙결검 (design §2.7): 만년설의 빙결 스택, 빙하 쇄도/서리 장막, 절대영도 빙하 결계 및 안전한 SavedData 블록 복구. */
public final class T3FrostGameTests {
    private static FrozenSwordItem sword() {
        return (FrozenSwordItem) ModItems.FROZEN_SWORD;
    }

    private static ServerPlayer realPlayer(GameTestHelper ctx, String name, GameType mode, double x, double z) {
        var cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), name), false);
        ServerPlayer p = new ServerPlayer(ctx.getLevel().getServer(), ctx.getLevel(), cookie.gameProfile(), cookie.clientInformation());
        var conn = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(conn);
        ctx.getLevel().getServer().getPlayerList().placeNewPlayer(conn, p, cookie);
        p.connection.handleAcceptPlayerLoad(new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket());
        p.setGameMode(mode);
        p.snapTo(ctx.absoluteVec(new Vec3(x, 1.0, z)), 0.0F, 0.0F);
        p.setOnGround(true);
        return p;
    }

    @GameTest(maxTicks = 40, padding = 32)
    public void frost_passive_hitsAndKillsBuildStacksUpToCap(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        ServerPlayer p = T3TestSupport.player(ctx, ModItems.FROZEN_SWORD, 2.5, 1.5, 0.0F);
        IronGolem golem = T3TestSupport.dummy(ctx, EntityTypes.IRON_GOLEM, 2.5, 3.0);

        ctx.runAfterDelay(2, () -> {
            ctx.assertTrue(FrozenSwordItem.stacks(p) == 0, "starts at 0 stacks");
            T3TestSupport.fullSwing(p);
            p.attack(golem);
            ctx.assertTrue(FrozenSwordItem.stacks(p) == FrozenSwordItem.Tuning.STACK_PER_HIT,
                    "melee hit adds stack: " + FrozenSwordItem.stacks(p));
            golem.discard();

            // Spawn the weak husk only after hit 1 so vanilla sword sweep on golem cannot kill it early.
            // The mock player never ticks, so the sword's attack damage modifier is not applied and a swing deals the
            // bare 1.0 (about 0.94 after the husk's 2 armor): at 1 HP the husk survived and no kill was ever counted.
            Husk weak = T3TestSupport.dummy(ctx, EntityTypes.HUSK, 2.5, 3.0);
            weak.setHealth(0.25F);
            T3TestSupport.fullSwing(p);
            p.attack(weak);
            ctx.assertTrue(weak.isDeadOrDying(), "the weak husk dies to the swing");
            int expected = FrozenSwordItem.Tuning.STACK_PER_HIT * 2 + FrozenSwordItem.Tuning.STACK_PER_KILL;
            ctx.assertTrue(FrozenSwordItem.stacks(p) == expected, "kill adds bonus stacks: " + FrozenSwordItem.stacks(p));

            // Cap check
            FrozenSwordItem.addStacks(p, 50);
            ctx.assertTrue(FrozenSwordItem.stacks(p) == FrozenSwordItem.Tuning.MAX_STACKS, "capped at MAX_STACKS");
            FrozenSwordItem.cleanupPlayer(p.getUUID(), p);
            ctx.succeed();
        });
    }

    @GameTest(maxTicks = 30, padding = 32)
    public void frost_passive_bonusDamageOnlyOnChilledOrSlowedTarget(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        ServerPlayer p = T3TestSupport.player(ctx, ModItems.FROZEN_SWORD, 2.5, 1.5, 0.0F);
        IronGolem fresh = T3TestSupport.dummy(ctx, EntityTypes.IRON_GOLEM, 2.5, 3.0);

        ctx.runAfterDelay(2, () -> {
            float hp0 = fresh.getHealth();
            T3TestSupport.fullSwing(p);
            p.attack(fresh);
            float firstHit = hp0 - fresh.getHealth();
            ctx.assertTrue(FrozenSwordItem.isChilledOrSlowed(fresh), "first hit chills/slows the target");

            fresh.damageCooldownTime = 0;
            float hp1 = fresh.getHealth();
            T3TestSupport.fullSwing(p);
            p.attack(fresh);
            float secondHit = hp1 - fresh.getHealth();

            ctx.assertTrue(Math.abs((secondHit - firstHit) - FrozenSwordItem.Tuning.CHILLED_BONUS_DAMAGE) < 0.05F,
                    "chilled target takes exact bonus damage: first=" + firstHit + ", second=" + secondHit);
            FrozenSwordItem.cleanupPlayer(p.getUUID(), p);
            ctx.succeed();
        });
    }

    @GameTest(maxTicks = 60, padding = 32)
    public void frost_surge_spikesLaunchAndRootMobAndPvpPlayerAndGrantStacks(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        ServerLevel level = ctx.getLevel();
        var rules = level.getGameRules();
        boolean pvpBefore = rules.get(GameRules.PVP);
        rules.set(GameRules.PVP, true, level.getServer());
        String suffix = Long.toString(level.getGameTime() % 100000);
        ServerPlayer caster = realPlayer(ctx, "fsc" + suffix, GameType.SURVIVAL, 3.5, 1.5);
        ServerPlayer rival = realPlayer(ctx, "fsr" + suffix, GameType.SURVIVAL, 3.5, 4.0);
        caster.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.FROZEN_SWORD));
        IronGolem golem = T3TestSupport.dummy(ctx, EntityTypes.IRON_GOLEM, 3.5, 5.2);
        Vec3 rivalOrigin = rival.position();

        ctx.runAfterDelay(2, () -> {
            rules.set(GameRules.PVP, true, level.getServer());
            ctx.assertTrue(sword().forceSkill(caster, caster.getMainHandItem(), T3Skill.RIGHT, null), "right-click surge cast");
        });
        ctx.runAfterDelay(12, () -> {
            ctx.assertTrue(golem.getHealth() < golem.getMaxHealth(), "spikes hit mob");
            ctx.assertTrue(FrozenSwordItem.isRooted(golem), "mob is rooted");
            ctx.assertTrue(FrozenSwordItem.isRooted(rival), "PvP rival player is rooted too");
            ctx.assertTrue(rival.getTicksFrozen() == 0, "no vanilla frost screen overlay on player");
            ctx.assertTrue(FrozenSwordItem.stacks(caster) >= 2, "spikes grant stacks per hit enemy: " + FrozenSwordItem.stacks(caster));
            // Rival tries to walk away while rooted -> server pulls back horizontally
            rival.setPos(rivalOrigin.x + 2.0, rival.getY(), rivalOrigin.z + 2.0);
        });
        ctx.runAfterDelay(15, () -> {
            double drift = Math.hypot(rival.getX() - rivalOrigin.x, rival.getZ() - rivalOrigin.z);
            ctx.assertTrue(drift < 0.25, "rooted PvP player cannot escape horizontally: drift=" + drift);
            rules.set(GameRules.PVP, pvpBefore, level.getServer());
            FrozenSwordItem.cleanupPlayer(caster.getUUID(), caster);
            level.getServer().getPlayerList().remove(caster);
            level.getServer().getPlayerList().remove(rival);
            ctx.succeed();
        });
    }

    @GameTest(maxTicks = 40, padding = 32)
    public void frost_wall_blocksEnemyAndUnownedProjectilesAllowsCasterProjectile(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        ServerPlayer p = T3TestSupport.player(ctx, ModItems.FROZEN_SWORD, 3.5, 2.5, 0.0F);
        Skeleton skel = T3TestSupport.dummy(ctx, EntityTypes.SKELETON, 3.5, 6.5);
        ServerLevel level = p.level();

        Arrow[] arrows = new Arrow[3];
        ctx.runAfterDelay(2, () -> {
            ctx.assertTrue(sword().forceSkill(p, p.getMainHandItem(), T3Skill.RIGHT, null), "wall cast");
            ctx.assertTrue(FrozenSwordItem.hasActiveWall(p), "frost wall active");
            Vec3 wallPos = p.position().add(0.0, 1.2, FrozenSwordItem.Tuning.WALL_FORWARD);

            // 0: enemy skeleton arrow -> MUST be blocked/discarded
            Arrow enemyArrow = EntityTypes.ARROW.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            enemyArrow.setPos(wallPos.x, wallPos.y, wallPos.z);
            enemyArrow.setOwner(skel);
            enemyArrow.setDeltaMovement(0.0, 0.0, -0.5);
            level.addFreshEntity(enemyArrow);
            arrows[0] = enemyArrow;

            // 1: unowned arrow -> MUST be blocked/discarded
            Arrow unowned = EntityTypes.ARROW.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            unowned.setPos(wallPos.x + 0.5, wallPos.y, wallPos.z);
            unowned.setDeltaMovement(0.0, 0.0, -0.5);
            level.addFreshEntity(unowned);
            arrows[1] = unowned;

            // 2: caster's own arrow -> MUST pass through
            Arrow own = EntityTypes.ARROW.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            own.setPos(wallPos.x - 0.5, wallPos.y, wallPos.z);
            own.setOwner(p);
            own.setDeltaMovement(0.0, 0.0, 0.5);
            level.addFreshEntity(own);
            arrows[2] = own;
        });
        ctx.runAfterDelay(6, () -> {
            ctx.assertTrue(arrows[0].isRemoved(), "enemy arrow blocked and discarded");
            ctx.assertTrue(arrows[1].isRemoved(), "unowned arrow blocked and discarded");
            ctx.assertFalse(arrows[2].isRemoved(), "caster's own arrow passed through wall");
            arrows[2].discard();
            T3Scheduler.cancelAll(p);
            FrozenSwordItem.cleanupPlayer(p.getUUID(), p);
            ctx.succeed();
        });
    }

    @GameTest(padding = 32)
    public void frost_absoluteZero_refusedBelowMaxStacksWithNoCooldown(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        ServerPlayer p = T3TestSupport.player(ctx, ModItems.FROZEN_SWORD, 3.5, 3.5, 0.0F);
        FrozenSwordItem.setStacks(p, FrozenSwordItem.Tuning.MAX_STACKS - 1);
        ctx.assertFalse(sword().onFKey(p, p.getMainHandItem()), "refused below max stacks");
        ctx.assertTrue(sword().absoluteZeroAbility().remainingTicks(p) == 0, "no cooldown when refused");
        ctx.assertTrue(FrozenSwordItem.stacks(p) == FrozenSwordItem.Tuning.MAX_STACKS - 1, "stacks preserved");
        FrozenSwordItem.cleanupPlayer(p.getUUID(), p);
        ctx.succeed();
    }

    @GameTest(maxTicks = 80, padding = 32)
    public void frost_absoluteZero_replacesSafelyAndRestores100PercentWithNoDrops(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        ServerLevel level = ctx.getLevel();
        // Protected blocks inside radius 3: chest (block entity), water, bedrock, player-placed swap, and entity-occupied air
        BlockPos chestRel = new BlockPos(2, 0, 2);
        BlockPos waterRel = new BlockPos(5, 0, 2);
        BlockPos bedrockRel = new BlockPos(2, 0, 5);
        BlockPos logRel = new BlockPos(4, 0, 4);
        BlockPos playerEditRel = new BlockPos(3, 0, 5);
        BlockState rotatedLog = Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);

        ctx.setBlock(chestRel, Blocks.CHEST);
        if (level.getBlockEntity(ctx.absolutePos(chestRel)) instanceof ChestBlockEntity chest) {
            chest.setItem(0, new ItemStack(Items.DIAMOND, 3));
        }
        ctx.setBlock(waterRel, Blocks.WATER);
        ctx.setBlock(bedrockRel, Blocks.BEDROCK);
        ctx.setBlock(logRel, rotatedLog);
        ctx.setBlock(playerEditRel, Blocks.STONE);

        ServerPlayer p = T3TestSupport.player(ctx, ModItems.FROZEN_SWORD, 3.5, 3.5, 0.0F);
        IronGolem standing = T3TestSupport.dummy(ctx, EntityTypes.IRON_GOLEM, 5.5, 3.5);
        FrozenSwordItem.setStacks(p, FrozenSwordItem.Tuning.MAX_STACKS);

        ctx.runAfterDelay(2, () -> {
            ctx.assertTrue(sword().castAbsoluteZero(p, 3, 20), "Absolute Zero cast");
            ctx.assertTrue(FrozenSwordItem.stacks(p) == 0, "stacks consumed");
            // Protected blocks untouched
            ctx.assertTrue(level.getBlockState(ctx.absolutePos(chestRel)).is(Blocks.CHEST), "chest preserved");
            ctx.assertTrue(level.getBlockState(ctx.absolutePos(waterRel)).is(Blocks.WATER), "water preserved");
            ctx.assertTrue(level.getBlockState(ctx.absolutePos(bedrockRel)).is(Blocks.BEDROCK), "bedrock preserved");
            // Normal terrain turned to packed/blue ice
            BlockState logNow = level.getBlockState(ctx.absolutePos(logRel));
            ctx.assertTrue(logNow.is(Blocks.PACKED_ICE) || logNow.is(Blocks.BLUE_ICE), "replaceable ground became ice: " + logNow);
            // Standing golem's cell stays air (no suffocation)
            ctx.assertTrue(level.getBlockState(standing.blockPosition()).isAir(), "no block placed inside entity");
            // Player replaces one ice block with gold block during domain -> must NOT be overwritten on restore
            ctx.setBlock(playerEditRel, Blocks.GOLD_BLOCK);
        });
        ctx.runAfterDelay(28, () -> {
            ctx.assertTrue(level.getBlockState(ctx.absolutePos(logRel)).equals(rotatedLog),
                    "rotated log blockstate restored 100% identically");
            ctx.assertTrue(level.getBlockState(ctx.absolutePos(playerEditRel)).is(Blocks.GOLD_BLOCK),
                    "player-placed block not overwritten");
            ctx.assertTrue(level.getBlockState(ctx.absolutePos(chestRel)).is(Blocks.CHEST), "chest still intact");
            if (level.getBlockEntity(ctx.absolutePos(chestRel)) instanceof ChestBlockEntity chest) {
                ctx.assertTrue(chest.getItem(0).is(Items.DIAMOND) && chest.getItem(0).getCount() == 3, "chest contents intact");
            }
            // No item drops created by restoration
            AABB area = new AABB(ctx.absolutePos(new BlockPos(0, 0, 0))).inflate(8.0);
            ctx.assertTrue(level.getEntitiesOfClass(ItemEntity.class, area).isEmpty(), "no item drops on restore");
            FrozenSwordItem.cleanupPlayer(p.getUUID(), p);
            ctx.succeed();
        });
    }

    @GameTest(maxTicks = 60, padding = 32)
    public void frost_absoluteZero_restoresEvenAfterCasterLeavesOrDies(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        ServerLevel level = ctx.getLevel();
        BlockPos sampleRel = new BlockPos(4, 0, 4);
        ctx.setBlock(sampleRel, Blocks.DIRT);
        ServerPlayer p = T3TestSupport.player(ctx, ModItems.FROZEN_SWORD, 3.5, 3.5, 0.0F);
        FrozenSwordItem.setStacks(p, FrozenSwordItem.Tuning.MAX_STACKS);

        ctx.runAfterDelay(2, () -> {
            ctx.assertTrue(sword().castAbsoluteZero(p, 3, 15), "domain cast");
            BlockState iced = level.getBlockState(ctx.absolutePos(sampleRel));
            ctx.assertTrue(iced.is(Blocks.PACKED_ICE) || iced.is(Blocks.BLUE_ICE), "turned to ice");
            // Simulate caster leaving/dying right after casting
            FrozenSwordItem.cleanupPlayer(p.getUUID(), p);
            T3Scheduler.cancelAll(p);
        });
        ctx.runAfterDelay(25, () -> {
            ctx.assertTrue(level.getBlockState(ctx.absolutePos(sampleRel)).is(Blocks.DIRT),
                    "SavedData/server-tick restored block even after caster left");
            ctx.succeed();
        });
    }

    @GameTest(maxTicks = 40, padding = 32)
    public void frost_absoluteZero_savedDataEncodeDecodeRestoresLosslessly(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        ServerLevel level = ctx.getLevel();
        BlockPos sampleRel = new BlockPos(4, 0, 3);
        BlockState original = Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z);
        ctx.setBlock(sampleRel, original);

        ServerPlayer p = T3TestSupport.player(ctx, ModItems.FROZEN_SWORD, 3.5, 3.5, 0.0F);
        FrozenSwordItem.setStacks(p, FrozenSwordItem.Tuning.MAX_STACKS);
        ctx.assertTrue(sword().castAbsoluteZero(p, 3, 200), "domain cast");
        ctx.assertTrue(level.getBlockState(ctx.absolutePos(sampleRel)).is(Blocks.PACKED_ICE)
                || level.getBlockState(ctx.absolutePos(sampleRel)).is(Blocks.BLUE_ICE), "block is ice");

        // Round-trip FrostDomainData through NBT Codec (simulates server restart persistence)
        FrostDomainData live = FrostDomainManager.data(level);
        var encoded = FrostDomainData.CODEC.encodeStart(NbtOps.INSTANCE, live).getOrThrow();
        FrostDomainData reloaded = FrostDomainData.CODEC.parse(NbtOps.INSTANCE, encoded).getOrThrow();
        ctx.assertTrue(reloaded.totalPendingCells() > 0, "reloaded SavedData contains saved cells");

        // Restore using the reloaded data instance (scoped to this caster so concurrent Frost tests are untouched)
        FrostDomainManager.restoreCasterInData(level, reloaded, p.getUUID(), true);
        ctx.assertTrue(level.getBlockState(ctx.absolutePos(sampleRel)).equals(original),
                "reloaded SavedData restored exact original BlockState");
        // Clean up live data for this caster too
        FrostDomainManager.forceRestoreForCaster(level, p.getUUID());
        FrozenSwordItem.cleanupPlayer(p.getUUID(), p);
        ctx.succeed();
    }

    @GameTest(maxTicks = 70, padding = 32)
    public void frost_absoluteZero_overlappingDomainsPreserveTrueOriginals(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        ServerLevel level = ctx.getLevel();
        BlockPos overlapRel = new BlockPos(4, 0, 4);
        ctx.setBlock(overlapRel, Blocks.DEEPSLATE);

        ServerPlayer p1 = T3TestSupport.player(ctx, ModItems.FROZEN_SWORD, 3.5, 3.5, 0.0F);
        ServerPlayer p2 = T3TestSupport.player(ctx, ModItems.FROZEN_SWORD, 4.5, 4.5, 0.0F);
        FrozenSwordItem.setStacks(p1, FrozenSwordItem.Tuning.MAX_STACKS);
        FrozenSwordItem.setStacks(p2, FrozenSwordItem.Tuning.MAX_STACKS);

        ctx.runAfterDelay(2, () -> {
            ctx.assertTrue(sword().castAbsoluteZero(p1, 3, 15), "first domain cast");
            ctx.assertTrue(sword().castAbsoluteZero(p2, 3, 25), "overlapping second domain cast");
        });
        ctx.runAfterDelay(35, () -> {
            ctx.assertTrue(level.getBlockState(ctx.absolutePos(overlapRel)).is(Blocks.DEEPSLATE),
                    "overlapping cell restored to true original DEEPSLATE, never packed/blue ice");
            FrozenSwordItem.cleanupPlayer(p1.getUUID(), p1);
            FrozenSwordItem.cleanupPlayer(p2.getUUID(), p2);
            ctx.succeed();
        });
    }

    @GameTest(maxTicks = 40, padding = 32)
    public void frost_absoluteZero_iceSlipImmunityCasterOnly(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        ServerPlayer caster = T3TestSupport.player(ctx, ModItems.FROZEN_SWORD, 3.5, 3.5, 0.0F);
        ServerPlayer other = T3TestSupport.player(ctx, null, 4.5, 3.5, 0.0F);
        FrozenSwordItem.setStacks(caster, FrozenSwordItem.Tuning.MAX_STACKS);

        ctx.runAfterDelay(2, () -> {
            ctx.assertFalse(FrozenSwordItem.ignoresIceSlip(caster), "no slip immunity before domain");
            ctx.assertTrue(sword().castAbsoluteZero(caster, 3, 60), "domain cast");
            ctx.assertTrue(FrozenSwordItem.ignoresIceSlip(caster), "caster ignores ice slip inside own domain");
            ctx.assertFalse(FrozenSwordItem.ignoresIceSlip(other), "other player does NOT ignore ice slip");
            ctx.assertTrue(FrozenSwordItem.isDomainBuffActive(caster), "caster combat buff active");

            // Stepping outside domain removes slip immunity & buff
            Vec3 outside = caster.position().add(10.0, 0.0, 0.0);
            caster.teleportTo(outside.x, outside.y, outside.z);
            FrozenSwordItem.syncDomainBuff(caster);
            ctx.assertFalse(FrozenSwordItem.ignoresIceSlip(caster), "no slip immunity outside domain");
            ctx.assertFalse(FrozenSwordItem.isDomainBuffActive(caster), "combat buff removed outside domain");

            FrostDomainManager.forceRestoreForCaster(ctx.getLevel(), caster.getUUID());
            FrozenSwordItem.cleanupPlayer(caster.getUUID(), caster);
            ctx.succeed();
        });
    }
}
