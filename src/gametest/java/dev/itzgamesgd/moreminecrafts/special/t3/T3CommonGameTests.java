package dev.itzgamesgd.moreminecrafts.special.t3;

import dev.itzgamesgd.moreminecrafts.enhancement.EnhancementCatalog;
import dev.itzgamesgd.moreminecrafts.enhancement.EnhancementCategory;
import dev.itzgamesgd.moreminecrafts.enhancement.EnhancementOperation;
import dev.itzgamesgd.moreminecrafts.registry.ModItems;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** T3 shared base: the F key, registration and the Enhancement exclusion. */
public final class T3CommonGameTests {
    private static void pressF(ServerPlayer p) {
        p.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
        p.connection.handlePlayerAction(new ServerboundPlayerActionPacket(
                ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND, BlockPos.ZERO, Direction.DOWN));
    }

    @GameTest(padding = 32)
    public void t3_fKey_mainHandT3CancelsSwapAndCastsFSkill(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        ServerPlayer p = T3TestSupport.player(ctx, ModItems.FLAME_AXE, 4.5, 4.5, 0.0F);
        p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TORCH));
        T3TestSupport.dummy(ctx, EntityTypes.HUSK, 4.5, 7.0);
        FlameAxeItem axe = (FlameAxeItem) ModItems.FLAME_AXE;
        pressF(p);
        ctx.assertTrue(p.getMainHandItem().is(ModItems.FLAME_AXE), "the T3 weapon stays in the main hand");
        ctx.assertTrue(p.getOffhandItem().is(Items.TORCH), "the off hand is not swapped");
        ctx.assertTrue(axe.pillarAbility().remainingTicks(p) > 0, "F started the Flame Axe F skill (its cooldown runs)");
        ctx.succeed();
    }

    @GameTest(padding = 32)
    public void t3_fKey_nonT3MainHandKeepsVanillaSwap(GameTestHelper ctx) {
        ServerPlayer p = T3TestSupport.player(ctx, Items.DIAMOND_SWORD, 4.5, 4.5, 0.0F);
        p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.THUNDER_GODS_AXE));
        pressF(p);
        ctx.assertTrue(p.getMainHandItem().is(ModItems.THUNDER_GODS_AXE) && p.getOffhandItem().is(Items.DIAMOND_SWORD),
                "with no T3 weapon in the main hand vanilla swaps hands (a T3 weapon in the off hand comes to the main hand)");
        ThunderGodsAxeItem axe = (ThunderGodsAxeItem) ModItems.THUNDER_GODS_AXE;
        ctx.assertTrue(axe.burstAbility().remainingTicks(p) == 0, "no T3 skill was cast");
        pressF(p);
        ctx.assertTrue(p.getMainHandItem().is(ModItems.THUNDER_GODS_AXE), "now the T3 weapon is in the main hand, F is taken");
        ctx.assertTrue(axe.burstAbility().remainingTicks(p) > 0, "and the second F cast its skill");
        ctx.succeed();
    }

    @GameTest
    public void t3_items_registeredUnbreakableSingleStack(GameTestHelper ctx) {
        ctx.assertTrue(T3Weapons.items().size() == 7, "all seven LOCKED T3 weapons are registered");
        for (Item item : T3Weapons.items()) {
            ItemStack stack = new ItemStack(item);
            String id = BuiltInRegistries.ITEM.getKey(item).getPath();
            ctx.assertTrue(item instanceof T3Weapon w && w.weaponId().equals(id), "weapon id matches registry path " + id);
            ctx.assertTrue(T3Weapons.ALL_IDS.contains(id), id + " is one of the seven LOCKED T3 weapons");
            ctx.assertTrue(stack.getMaxStackSize() == 1, id + " stacks to 1");
            ctx.assertTrue(stack.has(net.minecraft.core.component.DataComponents.UNBREAKABLE), id + " is unbreakable");
        }
        ctx.succeed();
    }

    @GameTest
    public void t3_anvil_enhancementRefusedAsSpecial(GameTestHelper ctx) {
        ItemStack stones = new ItemStack(ModItems.ENHANCEMENT_STONE, 64);
        for (Item item : T3Weapons.items()) {
            ItemStack weapon = new ItemStack(item);
            ctx.assertTrue(EnhancementCatalog.definition(item).orElseThrow().category() == EnhancementCategory.SPECIAL,
                    item + " is catalogued SPECIAL");
            ctx.assertTrue(EnhancementOperation.preview(weapon, stones).isEmpty(), item + " cannot be enhanced at the anvil");
            ctx.assertTrue(EnhancementOperation.requirement(weapon).isEmpty(), item + " shows no enhancement requirement");
        }
        ctx.succeed();
    }

    @GameTest(padding = 32)
    public void t3_fKey_batch2WeaponsCancelSwapAndCastTheirFSkill(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        T3TestSupport.dummy(ctx, EntityTypes.IRON_GOLEM, 4.5, 6.5);
        ServerPlayer thanatos = T3TestSupport.player(ctx, ModItems.THANATOS_MACE, 4.5, 2.5, 0.0F);
        thanatos.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TORCH));
        pressF(thanatos);
        ctx.assertTrue(thanatos.getMainHandItem().is(ModItems.THANATOS_MACE) && thanatos.getOffhandItem().is(Items.TORCH), "Thanatos: no swap");
        ctx.assertTrue(((ThanatosMaceItem) ModItems.THANATOS_MACE).sentenceAbility().remainingTicks(thanatos) > 0, "Thanatos: Death Sentence");
        ServerPlayer moonlit = T3TestSupport.player(ctx, ModItems.MOONLIT_AFTERGLOW, 3.5, 2.5, 0.0F);
        moonlit.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TORCH));
        pressF(moonlit);
        ctx.assertTrue(moonlit.getMainHandItem().is(ModItems.MOONLIT_AFTERGLOW) && moonlit.getOffhandItem().is(Items.TORCH), "Moonlit: no swap");
        ctx.assertTrue(((MoonlitAfterglowItem) ModItems.MOONLIT_AFTERGLOW).boomerangAbility().remainingTicks(moonlit) > 0,
                "Moonlit: Full Moon Boomerang");
        T3Scheduler.cancelAll(thanatos);
        T3Scheduler.cancelAll(moonlit);
        ctx.succeed();
    }

    /** Delayed skills stop when the target leaves the caster's level (Mortal), or when the caster changes dimension. */
    @GameTest(maxTicks = 40, padding = 32)
    public void t3_delayedSkills_cancelWhenTargetOrCasterChangesDimension(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        ServerPlayer p = T3TestSupport.player(ctx, ModItems.THANATOS_MACE, 1.5, 1.5, 0.0F);
        net.minecraft.world.entity.monster.zombie.Husk leaver = T3TestSupport.dummy(ctx, EntityTypes.HUSK, 3.5, 3.5);
        net.minecraft.world.entity.monster.zombie.Husk stayer = T3TestSupport.dummy(ctx, EntityTypes.HUSK, 5.5, 3.5);
        ThanatosMaceItem.applyMortal(p, leaver);
        ThanatosMaceItem.applyMortal(p, stayer);
        net.minecraft.server.level.ServerLevel nether = p.level().getServer().getLevel(net.minecraft.world.level.Level.NETHER);
        ctx.assertTrue(nether != null, "the nether exists in the test server");
        ctx.runAfterDelay(3, () -> {
            net.minecraft.world.entity.Entity moved = leaver.teleport(new net.minecraft.world.level.portal.TeleportTransition(nether,
                    new net.minecraft.world.phys.Vec3(0.5, 120, 0.5), net.minecraft.world.phys.Vec3.ZERO, 0, 0,
                    net.minecraft.world.level.portal.TeleportTransition.DO_NOTHING));
            ctx.assertTrue(moved == null || moved.level() == nether, "the target went to the nether");
        });
        ctx.runAfterDelay(6, () -> {
            ctx.assertFalse(ThanatosMaceItem.isMarked(leaver), "a target that left the caster's level loses its mark");
            ctx.assertTrue(ThanatosMaceItem.isMarked(stayer), "the other mark still runs");
            p.teleport(new net.minecraft.world.level.portal.TeleportTransition(nether, new net.minecraft.world.phys.Vec3(8.5, 120, 8.5),
                    net.minecraft.world.phys.Vec3.ZERO, 0, 0, net.minecraft.world.level.portal.TeleportTransition.DO_NOTHING));
        });
        ctx.runAfterDelay(10, () -> {
            ctx.assertTrue(p.level() == nether, "the caster is in the nether");
            ctx.assertTrue(T3Scheduler.activeFor(p) == 0, "the caster's running skill parts stopped");
            ctx.assertFalse(ThanatosMaceItem.isMarked(stayer), "its marks no longer count");
            ctx.succeed();
        });
    }

    /** [LOCKED] no multiplayer player-count scaling: batch 2 damage is the same with more players nearby. */
    @GameTest(maxTicks = 60, padding = 32)
    public void t3_noPlayerCountScaling_batch2DamageSameWithMorePlayers(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        ServerPlayer p = T3TestSupport.player(ctx, ModItems.MOONLIT_AFTERGLOW, 1.5, 1.5, 0.0F);
        IronGolem first = T3TestSupport.dummy(ctx, EntityTypes.IRON_GOLEM, 1.5, 3.5);
        T3TestSupport.fullSwing(p);
        p.attack(first);
        float[] alone = new float[1];
        IronGolem[] second = new IronGolem[1];
        ctx.runAfterDelay(MoonlitAfterglowItem.Tuning.AFTERGLOW_DELAY + 2, () -> {
            alone[0] = first.getMaxHealth() - first.getHealth();
            first.discard();
            for (int i = 0; i < 4; i++) T3TestSupport.player(ctx, null, 3.5 + i * 0.8, 6.5, 0.0F);
            T3Ability.resetAll(p);
            p.teleportTo(ctx.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 1.0, 1.5)).x, p.getY(),
                    ctx.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 1.0, 1.5)).z);
            second[0] = T3TestSupport.dummy(ctx, EntityTypes.IRON_GOLEM, 1.5, 3.5);
        });
        ctx.runAfterDelay(MoonlitAfterglowItem.Tuning.AFTERGLOW_DELAY + 4, () -> {
            T3TestSupport.fullSwing(p);
            p.attack(second[0]);
        });
        ctx.runAfterDelay(2 * MoonlitAfterglowItem.Tuning.AFTERGLOW_DELAY + 8, () -> {
            float crowd = second[0].getMaxHealth() - second[0].getHealth();
            ctx.assertTrue(crowd == alone[0], "same melee + afterimage damage with four more players: " + alone[0] + " vs " + crowd);
            ctx.succeed();
        });
    }

    /**
     * Owner 2026-12-16 (design §1.4): PvP-attackable players are enemies; with PvP off, in creative, or in the caster's
     * team without friendly fire they are not. Real (non-mock) players with their own names, because the vanilla mock
     * player is always creative and every mock player shares one name (so one team would hold them all).
     */
    @GameTest(padding = 32)
    public void t3_enemies_includePvpPlayersOnly(GameTestHelper ctx) {
        var level = ctx.getLevel();
        var server = level.getServer();
        var board = level.getScoreboard();
        var rules = level.getGameRules();
        var pvp = net.minecraft.world.level.gamerules.GameRules.PVP;
        boolean pvpBefore = rules.get(pvp);
        String suffix = Long.toString(level.getGameTime() % 100000);
        ServerPlayer caster = realPlayer(ctx, "t3c" + suffix, net.minecraft.world.level.GameType.SURVIVAL, 1.5);
        ServerPlayer rival = realPlayer(ctx, "t3r" + suffix, net.minecraft.world.level.GameType.SURVIVAL, 2.5);
        ServerPlayer builder = realPlayer(ctx, "t3b" + suffix, net.minecraft.world.level.GameType.CREATIVE, 3.5);
        ServerPlayer mate = realPlayer(ctx, "t3m" + suffix, net.minecraft.world.level.GameType.SURVIVAL, 4.5);
        var team = board.addPlayerTeam("t3_pvp_" + suffix);
        team.setAllowFriendlyFire(false);
        board.addPlayerToTeam(caster.getScoreboardName(), team);
        board.addPlayerToTeam(mate.getScoreboardName(), team);
        try {
            rules.set(pvp, true, server);
            ctx.assertTrue(T3Combat.isEnemy(caster, rival), "a PvP-attackable player is an enemy");
            ctx.assertFalse(T3Combat.isEnemy(caster, builder), "a creative player is not an enemy");
            ctx.assertFalse(T3Combat.isEnemy(caster, mate), "a team mate without friendly fire is not an enemy");
            ctx.assertTrue(T3Combat.enemiesNear(caster, caster.position(), 8.0).contains(rival), "area skills find the PvP player");
            rules.set(pvp, false, server);
            ctx.assertFalse(T3Combat.isEnemy(caster, rival), "with PvP off no player is an enemy");
        } finally {
            rules.set(pvp, pvpBefore, server);
            board.removePlayerTeam(team);
            for (ServerPlayer p : java.util.List.of(caster, rival, builder, mate)) server.getPlayerList().remove(p);
        }
        ctx.succeed();
    }

    @GameTest(padding = 32)
    public void t3_fKey_batch3WeaponsCancelSwapAndCastTheirFSkill(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        ServerPlayer poseidon = T3TestSupport.player(ctx, ModItems.POSEIDON_SPEAR, 2.5, 2.5, 0.0F);
        poseidon.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TORCH));
        pressF(poseidon);
        ctx.assertTrue(poseidon.getMainHandItem().is(ModItems.POSEIDON_SPEAR) && poseidon.getOffhandItem().is(Items.TORCH),
                "Poseidon: F never swaps hands");
        ctx.assertTrue(PoseidonSpearItem.isDomainArmed(poseidon), "Poseidon: F arms Ocean Domain");
        PoseidonSpearItem.cleanupPlayer(poseidon.level().getServer(), poseidon.getUUID(), poseidon);

        ServerPlayer frost = T3TestSupport.player(ctx, ModItems.FROZEN_SWORD, 4.5, 2.5, 0.0F);
        frost.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TORCH));
        FrozenSwordItem.setStacks(frost, FrozenSwordItem.Tuning.MAX_STACKS);
        pressF(frost);
        ctx.assertTrue(frost.getMainHandItem().is(ModItems.FROZEN_SWORD) && frost.getOffhandItem().is(Items.TORCH),
                "Frozen Sword: F never swaps hands");
        ctx.assertTrue(((FrozenSwordItem) ModItems.FROZEN_SWORD).absoluteZeroAbility().remainingTicks(frost) > 0,
                "Frozen Sword: F casts Absolute Zero");
        FrostDomainManager.forceRestoreForCaster(ctx.getLevel(), frost.getUUID());
        FrozenSwordItem.cleanupPlayer(frost.getUUID(), frost);
        ctx.succeed();
    }

    /** Lesson 6: after death, disconnect, or dimension change, every Batch 3 per-caster state map is empty. */
    @GameTest(maxTicks = 50, padding = 32)
    public void t3_batch3_noStateLeakAfterDeathDisconnectOrDimensionChange(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                for (int y = 7; y <= 10; y++) {
                    BlockPos ceil = new BlockPos(x, y, z);
                    if (ctx.getBlockState(ceil).is(net.minecraft.world.level.block.Blocks.BARRIER)) {
                        ctx.setBlock(ceil, net.minecraft.world.level.block.Blocks.AIR);
                    }
                }
            }
        }
        var level = ctx.getLevel();
        var server = level.getServer();
        var nether = server.getLevel(net.minecraft.world.level.Level.NETHER);
        ctx.assertTrue(nether != null, "nether exists");
        String suffix = Long.toString(level.getGameTime() % 100000);
        ServerPlayer mover = realPlayer(ctx, "b3m" + suffix, net.minecraft.world.level.GameType.SURVIVAL, 2.5);
        ServerPlayer leaver = realPlayer(ctx, "b3l" + suffix, net.minecraft.world.level.GameType.SURVIVAL, 4.5);
        ServerPlayer victim = realPlayer(ctx, "b3d" + suffix, net.minecraft.world.level.GameType.SURVIVAL, 6.5);
        mover.setXRot(-60.0F);
        victim.setXRot(-60.0F);

        mover.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.POSEIDON_SPEAR));
        leaver.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.FROZEN_SWORD));
        victim.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.POSEIDON_SPEAR));

        // Populate Batch 3 states on all three players
        ((PoseidonSpearItem) ModItems.POSEIDON_SPEAR).forceSkill(mover, mover.getMainHandItem(), T3Skill.CHARGE, null);
        pressF(mover);
        FrozenSwordItem.setStacks(leaver, 5);
        ((FrozenSwordItem) ModItems.FROZEN_SWORD).forceSkill(leaver, leaver.getMainHandItem(), T3Skill.RIGHT, null);
        ((PoseidonSpearItem) ModItems.POSEIDON_SPEAR).forceSkill(victim, victim.getMainHandItem(), T3Skill.CHARGE, null);
        FrozenSwordItem.setStacks(victim, 4);

        ctx.runAfterDelay(3, () -> {
            // 1. Dimension change
            mover.teleport(new net.minecraft.world.level.portal.TeleportTransition(nether,
                    new net.minecraft.world.phys.Vec3(4.5, 120.0, 4.5), net.minecraft.world.phys.Vec3.ZERO, 0, 0,
                    net.minecraft.world.level.portal.TeleportTransition.DO_NOTHING));
            // 2. Disconnect (remove from player list)
            server.getPlayerList().remove(leaver);
            // 3. Death
            victim.kill(level);
        });
        ctx.runAfterDelay(8, () -> {
            ctx.assertFalse(PoseidonSpearItem.hasAnyRuntimeState(mover.getUUID()), "mover Poseidon maps empty after dimension change");
            ctx.assertFalse(FrozenSwordItem.hasAnyRuntimeState(mover.getUUID()), "mover Frost maps empty after dimension change");
            ctx.assertTrue(T3Scheduler.activeFor(mover) == 0, "mover scheduler tasks stopped");

            ctx.assertFalse(PoseidonSpearItem.hasAnyRuntimeState(leaver.getUUID()), "leaver Poseidon maps empty after disconnect");
            ctx.assertFalse(FrozenSwordItem.hasAnyRuntimeState(leaver.getUUID()), "leaver Frost maps empty after disconnect");
            ctx.assertTrue(T3Scheduler.activeFor(leaver) == 0, "leaver scheduler tasks stopped");

            ctx.assertFalse(victim.isAlive(), "victim died");
            ctx.assertFalse(PoseidonSpearItem.hasAnyRuntimeState(victim.getUUID()), "victim Poseidon maps empty after death");
            ctx.assertFalse(FrozenSwordItem.hasAnyRuntimeState(victim.getUUID()), "victim Frost maps empty after death");
            ctx.assertTrue(T3Scheduler.activeFor(victim) == 0, "victim scheduler tasks stopped");

            server.getPlayerList().remove(mover);
            server.getPlayerList().remove(victim);
            ctx.succeed();
        });
    }

    /** [LOCKED] no multiplayer player-count scaling: Batch 3 damage is identical with 4 extra players nearby. */
    @GameTest(maxTicks = 50, padding = 32)
    public void t3_noPlayerCountScaling_batch3DamageSameWithMorePlayers(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        ServerPlayer p = T3TestSupport.player(ctx, ModItems.FROZEN_SWORD, 1.5, 1.5, 0.0F);
        IronGolem soloTarget = T3TestSupport.dummy(ctx, EntityTypes.IRON_GOLEM, 1.5, 3.0);
        float[] soloDamage = new float[1];
        IronGolem[] crowdTarget = new IronGolem[1];

        ctx.runAfterDelay(2, () -> {
            T3TestSupport.fullSwing(p);
            p.attack(soloTarget);
            soloTarget.damageCooldownTime = 0;
            T3TestSupport.fullSwing(p);
            p.attack(soloTarget);
            soloDamage[0] = soloTarget.getMaxHealth() - soloTarget.getHealth();
            soloTarget.discard();

            for (int i = 0; i < 4; i++) T3TestSupport.player(ctx, null, 3.5 + i * 0.8, 6.0, 0.0F);
            crowdTarget[0] = T3TestSupport.dummy(ctx, EntityTypes.IRON_GOLEM, 1.5, 3.0);
        });
        ctx.runAfterDelay(6, () -> {
            T3TestSupport.fullSwing(p);
            p.attack(crowdTarget[0]);
            crowdTarget[0].damageCooldownTime = 0;
            T3TestSupport.fullSwing(p);
            p.attack(crowdTarget[0]);
            float crowdDamage = crowdTarget[0].getMaxHealth() - crowdTarget[0].getHealth();
            ctx.assertTrue(Math.abs(crowdDamage - soloDamage[0]) < 0.01F,
                    "Frozen Sword damage unchanged with 4 extra players: solo=" + soloDamage[0] + " crowd=" + crowdDamage);
            FrozenSwordItem.cleanupPlayer(p.getUUID(), p);
            ctx.succeed();
        });
    }

    private static ServerPlayer realPlayer(GameTestHelper ctx, String name, net.minecraft.world.level.GameType mode, double x) {
        var cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), name), false);
        ServerPlayer p = new ServerPlayer(ctx.getLevel().getServer(), ctx.getLevel(), cookie.gameProfile(), cookie.clientInformation());
        var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(connection);
        ctx.getLevel().getServer().getPlayerList().placeNewPlayer(connection, p, cookie);
        p.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
        p.setGameMode(mode);
        p.snapTo(ctx.absoluteVec(new net.minecraft.world.phys.Vec3(x, 1.0, x)), 0.0F, 0.0F);
        return p;
    }
}
