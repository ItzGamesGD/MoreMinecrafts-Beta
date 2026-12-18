package dev.itzgamesgd.moreminecrafts.special.t3;

import dev.itzgamesgd.moreminecrafts.registry.ModItems;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** 포세이돈의 창 (design §2.2): 수압 찌르기, 해신의 권능, 투척·비행·튀어오르기, 대해의 결계 및 결계 전용 조작. */
public final class T3PoseidonGameTests {
    private static PoseidonSpearItem spear() {
        return (PoseidonSpearItem) ModItems.POSEIDON_SPEAR;
    }

    private static void pressF(ServerPlayer p) {
        p.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
        p.connection.handlePlayerAction(new ServerboundPlayerActionPacket(
                ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND, BlockPos.ZERO, Direction.DOWN));
    }

    private static void openAirCorridor(GameTestHelper ctx) {
        // Clear any GameTest barrier walls/ceiling along +Z and above so thrown spears do not bounce off the cage.
        for (int x = 0; x < 8; x++) {
            for (int y = 1; y <= 16; y++) {
                for (int z = 0; z <= 16; z++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    if (ctx.getBlockState(pos).is(Blocks.BARRIER)) ctx.setBlock(pos, Blocks.AIR);
                }
            }
        }
    }

    @GameTest(maxTicks = 40, padding = 32)
    public void poseidon_pressureThrust_burstOnlyOnThirdConsecutiveSameTarget(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        ServerPlayer p = T3TestSupport.player(ctx, ModItems.POSEIDON_SPEAR, 3.5, 1.5, 0.0F);
        IronGolem main = T3TestSupport.dummy(ctx, EntityTypes.IRON_GOLEM, 3.5, 3.0);
        IronGolem side = T3TestSupport.dummy(ctx, EntityTypes.IRON_GOLEM, 5.2, 3.0); // within burst radius 2.5
        IronGolem other = T3TestSupport.dummy(ctx, EntityTypes.IRON_GOLEM, 1.8, 2.5);

        ctx.runAfterDelay(2, () -> {
            // Hit 1 & 2 on main: no burst yet
            T3TestSupport.fullSwing(p);
            p.attack(main);
            ctx.assertTrue(PoseidonSpearItem.pressureComboCount(p) == 1, "combo 1");
            ctx.assertTrue(side.getHealth() == side.getMaxHealth(), "no burst on hit 1");

            main.damageCooldownTime = 0;
            T3TestSupport.fullSwing(p);
            p.attack(main);
            ctx.assertTrue(PoseidonSpearItem.pressureComboCount(p) == 2, "combo 2");
            ctx.assertTrue(side.getHealth() == side.getMaxHealth(), "no burst on hit 2");

            // Hitting a different target resets the combo to 1
            T3TestSupport.fullSwing(p);
            p.attack(other);
            ctx.assertTrue(PoseidonSpearItem.pressureComboCount(p) == 1, "different target resets combo to 1");
            ctx.assertTrue(side.getHealth() == side.getMaxHealth(), "still no burst after reset");

            // 3 consecutive hits on main now trigger burst + small AoE
            main.damageCooldownTime = 0;
            T3TestSupport.fullSwing(p);
            p.attack(main);
            main.damageCooldownTime = 0;
            T3TestSupport.fullSwing(p);
            p.attack(main);
            float beforeThird = main.getHealth();
            main.damageCooldownTime = 0;
            T3TestSupport.fullSwing(p);
            p.attack(main);

            ctx.assertTrue(PoseidonSpearItem.pressureComboCount(p) == 0, "combo resets after 3rd-hit burst");
            ctx.assertTrue(side.getHealth() < side.getMaxHealth(), "3rd hit burst damages nearby enemy in AoE");
            ctx.assertTrue(beforeThird - main.getHealth() > PoseidonSpearItem.Tuning.PRESSURE_BURST_DAMAGE,
                    "3rd hit deals melee + pressure burst damage");
            ctx.succeed();
        });
    }

    @GameTest(maxTicks = 60, padding = 32)
    public void poseidon_seaGodsMight_waterAndDomainToggleAndRestoreAttributes(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        // Carve a 2x2 water pool at (4..5, 1, 4..5) with containment walls
        for (int x = 3; x <= 6; x++) {
            for (int z = 3; z <= 6; z++) {
                boolean rim = x == 3 || x == 6 || z == 3 || z == 6;
                ctx.setBlock(new BlockPos(x, 1, z), rim ? Blocks.STONE : Blocks.WATER);
            }
        }
        ServerPlayer p = T3TestSupport.player(ctx, ModItems.POSEIDON_SPEAR, 1.5, 1.5, 0.0F);
        double[] baseAtk = new double[1];
        double[] baseSpd = new double[1];
        double[] baseMove = new double[1];

        ctx.runAfterDelay(2, () -> {
            PoseidonSpearItem.syncMight(p);
            ctx.assertFalse(PoseidonSpearItem.isMightActive(p), "off on dry land outside domain");
            baseAtk[0] = p.getAttributeValue(Attributes.ATTACK_DAMAGE);
            baseSpd[0] = p.getAttributeValue(Attributes.ATTACK_SPEED);
            baseMove[0] = p.getAttributeValue(Attributes.MOVEMENT_SPEED);

            // Step into water
            Vec3 water = ctx.absoluteVec(new Vec3(4.5, 1.0, 4.5));
            p.teleportTo(water.x, water.y, water.z);
            p.baseTick();
        });
        ctx.runAfterDelay(5, () -> {
            p.baseTick();
            PoseidonSpearItem.syncMight(p);
            ctx.assertTrue(p.isInWater(), "player is in water");
            ctx.assertTrue(PoseidonSpearItem.isMightActive(p), "Might turns on in water");
            // Might multiplies the totals (ADD_MULTIPLIED_TOTAL). The mock player never ticks, so the spear's own +8
            // attack damage modifier is not applied and the base is the bare 1.0: compare ratios, not fixed offsets.
            double atk = p.getAttributeValue(Attributes.ATTACK_DAMAGE);
            double spd = p.getAttributeValue(Attributes.ATTACK_SPEED);
            double move = p.getAttributeValue(Attributes.MOVEMENT_SPEED);
            ctx.assertTrue(atk > baseAtk[0] * (1.0 + PoseidonSpearItem.Tuning.MIGHT_DAMAGE_BONUS) - 1.0E-4,
                    "attack damage boosted: " + baseAtk[0] + " -> " + atk);
            ctx.assertTrue(spd > baseSpd[0] * (1.0 + PoseidonSpearItem.Tuning.MIGHT_ATTACK_SPEED_BONUS) - 1.0E-4,
                    "attack speed boosted: " + baseSpd[0] + " -> " + spd);
            ctx.assertTrue(move > baseMove[0] * (1.0 + PoseidonSpearItem.Tuning.MIGHT_MOVE_SPEED_BONUS) - 1.0E-4,
                    "move speed boosted: " + baseMove[0] + " -> " + move);

            // Step back onto dry land
            Vec3 dry = ctx.absoluteVec(new Vec3(1.5, 1.0, 1.5));
            p.teleportTo(dry.x, dry.y, dry.z);
            p.baseTick();
        });
        ctx.runAfterDelay(9, () -> {
            p.baseTick();
            PoseidonSpearItem.syncMight(p);
            ctx.assertFalse(PoseidonSpearItem.isMightActive(p), "Might turns off immediately out of water");
            ctx.assertTrue(Math.abs(p.getAttributeValue(Attributes.ATTACK_DAMAGE) - baseAtk[0]) < 1.0E-4, "attack damage restored exactly");
            ctx.assertTrue(Math.abs(p.getAttributeValue(Attributes.ATTACK_SPEED) - baseSpd[0]) < 1.0E-4, "attack speed restored exactly");
            ctx.assertTrue(Math.abs(p.getAttributeValue(Attributes.MOVEMENT_SPEED) - baseMove[0]) < 1.0E-4, "move speed restored exactly");

            // Create Ocean Domain on dry land -> Might activates inside domain
            IronGolem dummy = T3TestSupport.dummy(ctx, EntityTypes.IRON_GOLEM, 1.5, 2.5);
            pressF(p);
            T3TestSupport.fullSwing(p);
            p.attack(dummy);
            PoseidonSpearItem.syncMight(p);
            ctx.assertTrue(PoseidonSpearItem.isInsideOwnDomain(p), "inside Ocean Domain");
            ctx.assertTrue(PoseidonSpearItem.isMightActive(p), "Might turns on inside Ocean Domain");
            PoseidonSpearItem.cleanupPlayer(p.level().getServer(), p.getUUID(), p);
            ctx.assertTrue(Math.abs(p.getAttributeValue(Attributes.ATTACK_DAMAGE) - baseAtk[0]) < 1.0E-4, "restored after domain cleanup");
            ctx.succeed();
        });
    }

    @GameTest(maxTicks = 80, padding = 32)
    public void poseidon_throw_piercesEnemiesReturnsOnBlockHitAndItemStaysInInventory(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        // Put a stone wall at z = 7 to catch the thrown spear
        for (int y = 1; y <= 4; y++) ctx.setBlock(new BlockPos(3, y, 7), Blocks.STONE);
        ServerPlayer p = T3TestSupport.player(ctx, ModItems.POSEIDON_SPEAR, 3.5, 1.5, 0.0F);
        p.setXRot(0.0F);
        IronGolem first = T3TestSupport.dummy(ctx, EntityTypes.IRON_GOLEM, 3.5, 3.5);
        IronGolem second = T3TestSupport.dummy(ctx, EntityTypes.IRON_GOLEM, 3.5, 5.5);

        ctx.runAfterDelay(2, () -> {
            ctx.assertTrue(spear().releaseUsing(p.getMainHandItem(), p.level(), p, T3WeaponItem.USE_DURATION - 15),
                    "charged throw launches spear");
            ctx.assertTrue(PoseidonSpearItem.isThrown(p), "spear is in thrown state");
            ctx.assertTrue(p.getMainHandItem().is(ModItems.POSEIDON_SPEAR) && p.getMainHandItem().getCount() == 1,
                    "spear stays in inventory without loss or duplication");
            // Melee attack while thrown is refused
            float hpBeforeMelee = first.getHealth();
            T3TestSupport.fullSwing(p);
            p.attack(first);
            ctx.assertTrue(first.getHealth() == hpBeforeMelee, "melee is refused while spear is thrown");
        });
        ctx.runAfterDelay(25, () -> {
            ctx.assertTrue(first.getHealth() < first.getMaxHealth(), "spear pierced first golem");
            ctx.assertTrue(second.getHealth() < second.getMaxHealth(), "spear pierced second golem too");
            ctx.assertFalse(PoseidonSpearItem.isThrown(p), "spear hit wall and returned automatically");
            int count = p.getInventory().countItem(ModItems.POSEIDON_SPEAR);
            ctx.assertTrue(count == 1, "still exactly 1 spear in inventory: " + count);
            ctx.succeed();
        });
    }

    @GameTest(maxTicks = 60, padding = 32)
    public void poseidon_flight_reinputFliesTowardSpearWithoutRiptideThenVaultRecalls(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        openAirCorridor(ctx);
        ServerPlayer p = T3TestSupport.player(ctx, ModItems.POSEIDON_SPEAR, 3.5, 1.5, 0.0F);
        p.setXRot(-25.0F); // throw slightly upward into open sky

        ctx.runAfterDelay(2, () -> {
            ctx.assertTrue(spear().releaseUsing(p.getMainHandItem(), p.level(), p, T3WeaponItem.USE_DURATION - 15), "throw");
            ctx.assertTrue(PoseidonSpearItem.throwPhase(p) == PoseidonSpearItem.ThrowPhase.OUTWARD, "outward");
        });
        ctx.runAfterDelay(5, () -> {
            // Phase 1 -> 2: right-click re-input enters flight
            spear().use(p.level(), p, InteractionHand.MAIN_HAND);
            ctx.assertTrue(PoseidonSpearItem.throwPhase(p) == PoseidonSpearItem.ThrowPhase.FLYING, "re-input enters flight");
            ctx.assertFalse(p.isAutoSpinAttack(), "never sets vanilla riptide spin state");
            Vec3 vel = p.getDeltaMovement();
            ctx.assertTrue(vel.z > 0.5 && vel.y > 0.1, "player flies toward the thrown spear: " + vel);
        });
        ctx.runAfterDelay(8, () -> {
            // Phase 2 -> vault + immediate recall
            spear().use(p.level(), p, InteractionHand.MAIN_HAND);
            ctx.assertFalse(PoseidonSpearItem.isThrown(p), "spear immediately recalled on mid-flight right-click");
            ctx.assertFalse(p.isAutoSpinAttack(), "still no vanilla riptide spin");
            ctx.assertTrue(p.getDeltaMovement().y > 0.8, "vaulted upward into the air: " + p.getDeltaMovement());
            ctx.assertTrue(p.level().getEntities(T3Entities.POSEIDON_SPEAR, e -> p.getUUID().equals(e.ownerId())).isEmpty(),
                    "thrown projectile entity discarded immediately");
            PoseidonSpearItem.cleanupPlayer(p.level().getServer(), p.getUUID(), p);
            ctx.succeed();
        });
    }

    @GameTest(maxTicks = 40, padding = 32)
    public void poseidon_throw_casterExitDiscardsProjectileAndClearsState(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        openAirCorridor(ctx);
        ServerPlayer p = T3TestSupport.player(ctx, ModItems.POSEIDON_SPEAR, 3.5, 1.5, 0.0F);
        p.setXRot(-30.0F);
        ctx.runAfterDelay(2, () -> {
            ctx.assertTrue(spear().releaseUsing(p.getMainHandItem(), p.level(), p, T3WeaponItem.USE_DURATION - 15), "throw");
            ctx.assertTrue(PoseidonSpearItem.isThrown(p), "thrown");
            ctx.assertFalse(p.level().getEntities(T3Entities.POSEIDON_SPEAR, e -> p.getUUID().equals(e.ownerId())).isEmpty(),
                    "projectile exists");
            // Simulate disconnect/exit cleanup
            PoseidonSpearItem.cleanupPlayer(p.level().getServer(), p.getUUID(), p);
            ctx.assertFalse(PoseidonSpearItem.hasAnyRuntimeState(p.getUUID()), "all Poseidon maps empty after cleanup");
            ctx.assertTrue(p.level().getEntities(T3Entities.POSEIDON_SPEAR, e -> p.getUUID().equals(e.ownerId())).isEmpty(),
                    "thrown projectile removed immediately");
            ctx.succeed();
        });
    }

    @GameTest(maxTicks = 130, padding = 32)
    public void poseidon_domain_fArmsHitCreatesRadius10For20sAndTimeoutHasNoCooldown(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        ServerPlayer p = T3TestSupport.player(ctx, ModItems.POSEIDON_SPEAR, 2.5, 1.5, 0.0F);
        ServerPlayer bystander = T3TestSupport.player(ctx, null, 2.5, 3.0, 0.0F);
        IronGolem golem = T3TestSupport.dummy(ctx, EntityTypes.IRON_GOLEM, 2.5, 3.5);

        // 1. Arm and let window expire -> zero cooldown
        pressF(p);
        ctx.assertTrue(PoseidonSpearItem.isDomainArmed(p), "F arms the domain");
        ctx.assertTrue(spear().domainAbility().remainingTicks(p) == 0, "no cooldown while armed");

        ctx.runAfterDelay(PoseidonSpearItem.Tuning.DOMAIN_ARM_WINDOW + 3, () -> {
            ctx.assertFalse(PoseidonSpearItem.isDomainArmed(p), "arm window expired");
            ctx.assertTrue(spear().domainAbility().remainingTicks(p) == 0, "no cooldown after arm timeout");

            // 2. Arm again and strike golem -> creates radius-10 domain centered on golem
            pressF(p);
            T3TestSupport.fullSwing(p);
            p.attack(golem);
            ctx.assertTrue(PoseidonSpearItem.hasActiveDomain(p), "domain created on hit");
            ctx.assertTrue(spear().domainAbility().remainingTicks(p) > 0, "F cooldown started on domain creation");
            ctx.assertTrue(PoseidonSpearItem.domainCenter(p).distanceTo(golem.position()) < 0.1, "centered on hit enemy");
            ctx.assertTrue(p.hasEffect(MobEffects.CONDUIT_POWER), "caster has Conduit Power inside domain");
            ctx.assertTrue(p.hasEffect(MobEffects.DOLPHINS_GRACE), "caster has Dolphin's Grace inside domain");
            ctx.assertFalse(bystander.hasEffect(MobEffects.CONDUIT_POWER), "only caster gets Conduit Power");
            ctx.assertFalse(bystander.hasEffect(MobEffects.DOLPHINS_GRACE), "only caster gets Dolphin's Grace");

            // 3. Step outside radius 10 -> effects immediately removed
            Vec3 far = golem.position().add(14.0, 0.0, 0.0);
            p.teleportTo(far.x, far.y, far.z);
        });
        ctx.runAfterDelay(PoseidonSpearItem.Tuning.DOMAIN_ARM_WINDOW + 7, () -> {
            ctx.assertFalse(PoseidonSpearItem.isInsideOwnDomain(p), "caster is outside radius 10");
            ctx.assertFalse(p.hasEffect(MobEffects.CONDUIT_POWER), "Conduit Power removed immediately on exit");
            ctx.assertFalse(p.hasEffect(MobEffects.DOLPHINS_GRACE), "Dolphin's Grace removed immediately on exit");
            PoseidonSpearItem.cleanupPlayer(p.level().getServer(), p.getUUID(), p);
            ctx.succeed();
        });
    }

    @GameTest(maxTicks = 40, padding = 32)
    public void poseidon_domain_leftClickDashAndNoDoubleTriggerOrBlockBreak(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        ServerPlayer p = T3TestSupport.player(ctx, ModItems.POSEIDON_SPEAR, 2.5, 1.5, 0.0F);
        p.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
        IronGolem close = T3TestSupport.dummy(ctx, EntityTypes.IRON_GOLEM, 2.5, 3.0);
        IronGolem ahead = T3TestSupport.dummy(ctx, EntityTypes.IRON_GOLEM, 2.5, 6.0);

        ctx.runAfterDelay(2, () -> {
            // Outside domain: swing does nothing
            T3Input.onMainHandSwing(p);
            ctx.assertTrue(spear().domainDashAbility().remainingTicks(p) == 0, "no dash outside domain");

            // Create domain by F + melee hit on close golem
            pressF(p);
            T3TestSupport.fullSwing(p);
            p.attack(close);
            // Same-tick swing packet right after melee hit MUST NOT also trigger domain dash
            T3Input.onMainHandSwing(p);
            ctx.assertTrue(spear().domainDashAbility().remainingTicks(p) == 0, "melee hit + swing never double-triggers dash");
            close.discard();
        });
        ctx.runAfterDelay(5, () -> {
            // Block-break swing must NOT trigger domain dash
            p.connection.handlePlayerAction(new ServerboundPlayerActionPacket(
                    ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK, ctx.absolutePos(new BlockPos(2, 0, 2)), Direction.UP));
            T3Input.onMainHandSwing(p);
            ctx.assertTrue(spear().domainDashAbility().remainingTicks(p) == 0, "block-break swing ignored");
            p.connection.handlePlayerAction(new ServerboundPlayerActionPacket(
                    ServerboundPlayerActionPacket.Action.ABORT_DESTROY_BLOCK, ctx.absolutePos(new BlockPos(2, 0, 2)), Direction.UP));
        });
        ctx.runAfterDelay(8, () -> {
            // Clean air left-click facing enemy inside domain triggers dash
            T3Input.onMainHandSwing(p);
            ctx.assertTrue(spear().domainDashAbility().remainingTicks(p) > 0, "air left-click inside domain starts dash");
            ctx.assertTrue(p.getDeltaMovement().z > 0.5, "caster dashes toward enemy: " + p.getDeltaMovement());
        });
        ctx.runAfterDelay(10, () -> {
            // Mock players do not integrate server-sent motion packets on their own; step along the dash velocity.
            Vec3 v = p.getDeltaMovement();
            p.teleportTo(p.getX() + v.x * 2.5, p.getY(), p.getZ() + v.z * 2.5);
        });
        ctx.runAfterDelay(20, () -> {
            ctx.assertTrue(ahead.getHealth() < ahead.getMaxHealth(), "domain dash damaged target");
            PoseidonSpearItem.cleanupPlayer(p.level().getServer(), p.getUUID(), p);
            ctx.succeed();
        });
    }

    @GameTest(maxTicks = 320, padding = 32)
    public void poseidon_domain_rightClickVolley8WayTracksTwiceAndReturns(GameTestHelper ctx) {
        T3TestSupport.floor(ctx);
        ServerPlayer p = T3TestSupport.player(ctx, ModItems.POSEIDON_SPEAR, 3.5, 3.5, 0.0F);
        IronGolem golem = T3TestSupport.dummy(ctx, EntityTypes.IRON_GOLEM, 3.5, 5.5);
        BlockPos center = p.blockPosition();

        // The 8 tridents fly ~7.5 blocks out of the 8-wide test box before homing; keep the chunks around the
        // caster entity-ticking so none freezes in an unforced neighbour chunk (a real player's chunks always tick).
        ctx.runAfterDelay(2, () -> T3TestSupport.whenEntityTickingAround(ctx, center, () -> {
            pressF(p);
            T3TestSupport.fullSwing(p);
            p.attack(golem);
            ctx.assertTrue(PoseidonSpearItem.isInsideOwnDomain(p), "inside domain");
            golem.setHealth(golem.getMaxHealth());
            // Right-click inside domain fires 8 homing tridents
            spear().use(p.level(), p, InteractionHand.MAIN_HAND);
            ctx.assertTrue(PoseidonSpearItem.volleysInFlight(p) == 8, "8 tridents launched: " + PoseidonSpearItem.volleysInFlight(p));
            ctx.assertTrue(spear().domainVolleyAbility().remainingTicks(p) > 0, "volley cooldown started");

            // Every trident is discarded by VOLLEY_MAX_LIFE_TICKS + 40 at the latest.
            ctx.runAfterDelay(PoseidonSpearItem.Tuning.VOLLEY_MAX_LIFE_TICKS + 45, () -> {
                T3TestSupport.releaseEntityTicking(ctx, center);
                ctx.assertTrue(PoseidonSpearItem.volleysInFlight(p) == 0,
                        "all 8 volley tridents returned: " + PoseidonSpearItem.volleysInFlight(p) + " still in flight");
                float lost = golem.getMaxHealth() - golem.getHealth();
                float perHit = PoseidonSpearItem.scaledSkillDamage(p, PoseidonSpearItem.Tuning.VOLLEY_DAMAGE);
                ctx.assertTrue(lost > perHit * 8.0F - 0.1F, "repeat hits on one enemy occurred (up to 2 per trident): " + lost);
                ctx.assertTrue(lost <= perHit * 16.0F + 0.5F, "at most 2 hits per trident: " + lost);
                PoseidonSpearItem.cleanupPlayer(p.level().getServer(), p.getUUID(), p);
                ctx.succeed();
            });
        }));
    }

    @GameTest(padding = 32)
    public void poseidon_noVanillaTridentEnchantsOrThrownTridentMixin(GameTestHelper ctx) {
        ItemStack stack = new ItemStack(ModItems.POSEIDON_SPEAR);
        ctx.assertFalse(ModItems.POSEIDON_SPEAR instanceof TridentItem, "not a vanilla TridentItem");
        var reg = ctx.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        ctx.assertFalse(reg.getOrThrow(Enchantments.RIPTIDE).value().canEnchant(stack), "Riptide cannot apply");
        ctx.assertFalse(reg.getOrThrow(Enchantments.LOYALTY).value().canEnchant(stack), "Loyalty cannot apply");
        ctx.assertFalse(reg.getOrThrow(Enchantments.CHANNELING).value().canEnchant(stack), "Channeling cannot apply");
        ctx.assertFalse(reg.getOrThrow(Enchantments.IMPALING).value().canEnchant(stack), "Impaling cannot apply");
        ctx.assertFalse(ThrownTrident.class.isAssignableFrom(PoseidonSpearProjectile.class),
                "dedicated projectile does not inherit ThrownTrident (ThrownTridentMixin never applies)");
        ctx.succeed();
    }
}
