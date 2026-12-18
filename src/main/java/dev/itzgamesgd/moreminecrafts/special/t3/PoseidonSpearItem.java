package dev.itzgamesgd.moreminecrafts.special.t3;

import dev.itzgamesgd.moreminecrafts.ability.AbilityActivation;
import dev.itzgamesgd.moreminecrafts.core.ModIds;
import dev.itzgamesgd.moreminecrafts.network.PoseidonFlightPosePayload;
import dev.itzgamesgd.moreminecrafts.vfx.VfxCues;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * 포세이돈의 창 (Poseidon Spear), T3 design §2.2.
 * <ul>
 *   <li>Passive 1 수압 찌르기: 3 consecutive hits on the same target trigger a hydro-pressure burst (extra damage + small
 *       AoE). Timeout and reset rules follow the Paper prototype ({@code WaterTridentState}: 60 t timeout, reset on
 *       different target).</li>
 *   <li>Passive 2 해신의 권능: while holding Poseidon's Spear in water ({@code isInWater()}, rain excluded) or inside the
 *       caster's own Ocean Domain, attack speed, movement speed, attack/skill damage, and life-steal are strongly
 *       boosted; toggled immediately with fixed transient attribute modifier IDs.</li>
 *   <li>Right-click (throw · flight · mid-flight vault): draw and release to throw a dedicated {@link PoseidonSpearProjectile}
 *       (pierces enemies, auto-returns on block hit; item stays in inventory). Right-click before impact to fly toward
 *       the still-flying spear (slightly forward-leaning pose via {@link PoseidonFlightPosePayload}, no vanilla Riptide
 *       spin). Right-click again while flying to vault into the air and immediately recall the spear.</li>
 *   <li>F 대해의 결계: arms the domain; hitting an enemy with melee or thrown spear creates a fixed radius-10 circular
 *       Ocean Domain for 20 s (no water blocks placed). Grants Conduit Power + Dolphin's Grace to the caster inside
 *       (removed immediately on exit) and unlocks domain-only left-click dash and right-click 8-way 2-hit homing
 *       trident volley.</li>
 * </ul>
 * All static maps hold only UUIDs, dimension keys and plain values (never {@code ServerPlayer} or {@code Entity}) and
 * are cleaned up on disconnect, death, respawn, dimension change, task stop and server stop.
 */
public final class PoseidonSpearItem extends T3WeaponItem {
    public static final String ID = "poseidon_spear";

    /** All Poseidon Spear numbers. Sources: design §2.2, Paper prototype, or PROVISIONAL. */
    public static final class Tuning {
        private Tuning() {}

        public static final double BASE_ATTACK_DAMAGE = 9.0;         // PROVISIONAL (설계서 수치 없음): matches vanilla trident 9
        public static final double BASE_ATTACK_SPEED = 1.1;          // PROVISIONAL (설계서 수치 없음): matches vanilla trident 1.1/s

        public static final int PRESSURE_COMBO_HITS = 3;             // 설계서 §2.2: 동일 대상 3연속 타격
        public static final int PRESSURE_COMBO_TIMEOUT = 60;         // Paper pressure-thrust combo-timeout-ticks 60 (3 s)
        public static final float PRESSURE_BURST_DAMAGE = 6.0F;      // PROVISIONAL (Paper combo-damage 4.0, raised for T3)
        public static final double PRESSURE_BURST_RADIUS = 2.5;      // PROVISIONAL (설계서 수치 없음): small burst AoE
        public static final double PRESSURE_BURST_KNOCKBACK = 0.45;  // Paper pressure-thrust combo-knockback 0.45

        public static final double MIGHT_ATTACK_SPEED_BONUS = 0.40;  // PROVISIONAL (설계서 "공속 대폭 강화"): +40 % total
        public static final double MIGHT_MOVE_SPEED_BONUS = 0.35;    // PROVISIONAL (설계서 "이속 대폭 강화"): +35 % total
        public static final double MIGHT_DAMAGE_BONUS = 0.35;        // PROVISIONAL (설계서 "피해 대폭 강화"): +35 % total
        public static final float MIGHT_LIFESTEAL = 0.15F;           // PROVISIONAL (설계서 "생명력 흡수 대폭 강화"; Paper 0.005)

        public static final int THROW_MIN_DRAW_TICKS = 10;           // PROVISIONAL: vanilla trident 10 t draw
        public static final int THROW_COOLDOWN = 60;                 // PROVISIONAL (설계서 수치 없음, §1.4): 3 s
        public static final double THROW_SPEED = 1.8;                // PROVISIONAL (설계서 수치 없음)
        public static final double THROW_GRAVITY = 0.03;             // PROVISIONAL (설계서 수치 없음): gentle trident arc
        public static final double THROW_HIT_RADIUS = 0.65;          // PROVISIONAL (설계서 수치 없음)
        public static final float THROW_DAMAGE = 10.0F;              // PROVISIONAL (Paper current-throw direct-damage 6.0, raised for T3)
        public static final int THROW_MAX_OUTWARD_TICKS = 80;        // PROVISIONAL: auto-returns after 4 s if nothing hit
        public static final int THROW_MAX_TOTAL_TICKS = 160;         // Paper current-throw lifecycle-timeout-ticks 160 (8 s)
        public static final double RETURN_SPEED = 2.0;               // PROVISIONAL
        public static final double RETURN_CATCH_RADIUS = 1.6;        // PROVISIONAL

        public static final double FLIGHT_SPEED = 1.35;              // PROVISIONAL (설계서 수치 없음): flying toward spear
        public static final double FLIGHT_CATCH_RADIUS = 1.8;        // PROVISIONAL: stop flight when reaching spear
        public static final int FLIGHT_MAX_TICKS = 40;               // PROVISIONAL: max 2 s flight if spear hits nothing
        public static final double FLIGHT_VAULT_UP = 1.05;           // PROVISIONAL (설계서 "공중으로 튀어오르면서"): ~5.5 blocks
        public static final double FLIGHT_VAULT_FORWARD = 0.35;      // PROVISIONAL: slight forward carry on vault
        public static final int MAX_FALL_GUARD_TICKS = 160;          // PROVISIONAL: fall guard ends on landing or 8 s max

        public static final int DOMAIN_COOLDOWN = 600;               // PROVISIONAL (설계서 수치 없음, §1.4): 30 s
        public static final int DOMAIN_ARM_WINDOW = 100;             // PROVISIONAL: 5 s to hit an enemy after pressing F
        public static final double DOMAIN_RADIUS = 10.0;             // 설계서 §2.2: 반지름 10블록
        public static final double DOMAIN_HALF_HEIGHT = 8.0;         // PROVISIONAL: vertical cylinder bounds for domain checks
        public static final int DOMAIN_DURATION = 400;               // 설계서 §2.2: 20초 지속
        public static final int DOMAIN_INTRO_TICKS = 20;             // PROVISIONAL: sea dragon spiral + water pillars intro

        public static final int DOMAIN_DASH_COOLDOWN = 40;           // PROVISIONAL (설계서 수치 없음): 2 s
        public static final double DOMAIN_DASH_RANGE = 16.0;         // PROVISIONAL (설계서 수치 없음)
        public static final double DOMAIN_DASH_CONE_COS = 0.50;      // PROVISIONAL: 60° half-cone in facing direction
        public static final double DOMAIN_DASH_SPEED = 1.6;          // PROVISIONAL
        public static final int DOMAIN_DASH_TICKS = 6;               // PROVISIONAL
        public static final float DOMAIN_DASH_DAMAGE = 8.0F;         // PROVISIONAL (설계서 수치 없음)

        public static final int VOLLEY_COOLDOWN = 120;               // PROVISIONAL (설계서 수치 없음): 6 s
        public static final int VOLLEY_COUNT = 8;                    // 설계서 §2.2: 8방향
        public static final int VOLLEY_MAX_HITS = 2;                 // 설계서 §2.2: 자동 추적 2회(중복 타격 허용)
        public static final double VOLLEY_RANGE = 16.0;              // PROVISIONAL (설계서 수치 없음)
        public static final float VOLLEY_DAMAGE = 4.0F;              // PROVISIONAL (Paper signature trident-damage 3.0, raised for T3)
        public static final double VOLLEY_SPEED = 1.25;              // PROVISIONAL (Paper signature trident-speed 1.1)
        public static final double VOLLEY_RETURN_SPEED = 1.65;       // PROVISIONAL
        public static final double VOLLEY_TURN = 0.35;               // PROVISIONAL
        public static final double VOLLEY_HIT_RADIUS = 1.2;          // Paper signature hit-radius 1.2
        public static final int VOLLEY_OUTWARD_TICKS = 6;            // PROVISIONAL: fly radially out briefly before homing
        public static final int VOLLEY_PASS_TICKS = 4;               // PROVISIONAL: brief pass-through before curving for 2nd hit
        public static final int VOLLEY_MAX_LIFE_TICKS = 100;         // PROVISIONAL: return anyway after 5 s
    }

    /** Single sound entry point for Poseidon's Spear so future T3 SFX hook migration only touches this class. */
    public static final class Sounds {
        private Sounds() {}

        static void pressureBurst(ServerLevel level, Vec3 at) {
            level.playSound(null, at.x, at.y, at.z, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.PLAYERS, 1.1F, 1.3F);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.5F, 1.6F);
        }

        static void spearThrow(ServerLevel level, Vec3 at) {
            level.playSound(null, at.x, at.y, at.z, SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 1.0F, 1.0F);
        }

        static void spearHit(ServerLevel level, Vec3 at) {
            level.playSound(null, at.x, at.y, at.z, SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 1.0F, 1.05F);
        }

        static void spearHitGround(ServerLevel level, Vec3 at) {
            level.playSound(null, at.x, at.y, at.z, SoundEvents.TRIDENT_HIT_GROUND, SoundSource.PLAYERS, 1.0F, 1.0F);
        }

        static void spearReturn(ServerLevel level, Vec3 at) {
            level.playSound(null, at.x, at.y, at.z, SoundEvents.TRIDENT_RETURN, SoundSource.PLAYERS, 1.0F, 1.15F);
        }

        static void flightStart(ServerLevel level, Vec3 at) {
            level.playSound(null, at.x, at.y, at.z, SoundEvents.TRIDENT_RIPTIDE_2.value(), SoundSource.PLAYERS, 1.0F, 1.15F);
        }

        static void flightVault(ServerLevel level, Vec3 at) {
            level.playSound(null, at.x, at.y, at.z, SoundEvents.BREEZE_JUMP, SoundSource.PLAYERS, 1.0F, 1.3F);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.TRIDENT_RETURN, SoundSource.PLAYERS, 1.0F, 1.35F);
        }

        static void domainArm(ServerLevel level, Vec3 at) {
            level.playSound(null, at.x, at.y, at.z, SoundEvents.CONDUIT_ACTIVATE, SoundSource.PLAYERS, 0.9F, 1.35F);
        }

        static void domainCreate(ServerLevel level, Vec3 at) {
            level.playSound(null, at.x, at.y, at.z, SoundEvents.CONDUIT_ACTIVATE, SoundSource.PLAYERS, 1.5F, 0.75F);
        }

        static void domainMegaPillar(ServerLevel level, Vec3 at) {
            level.playSound(null, at.x, at.y, at.z, SoundEvents.TRIDENT_RIPTIDE_3.value(), SoundSource.PLAYERS, 1.6F, 0.75F);
        }

        static void domainDash(ServerLevel level, Vec3 at) {
            level.playSound(null, at.x, at.y, at.z, SoundEvents.TRIDENT_RIPTIDE_1.value(), SoundSource.PLAYERS, 1.0F, 1.25F);
        }

        static void domainVolley(ServerLevel level, Vec3 at) {
            level.playSound(null, at.x, at.y, at.z, SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 1.2F, 1.25F);
        }
    }

    private static final Identifier MIGHT_ATTACK_SPEED_ID = ModIds.id("t3_poseidon_might_attack_speed");
    private static final Identifier MIGHT_MOVE_SPEED_ID = ModIds.id("t3_poseidon_might_move_speed");
    private static final Identifier MIGHT_DAMAGE_ID = ModIds.id("t3_poseidon_might_attack_damage");

    public enum ThrowPhase { OUTWARD, FLYING, RETURNING }

    private record PressureCombo(UUID targetId, ResourceKey<Level> dimension, int hits, long expiresAt) {}

    private static final class ThrowState {
        final UUID entityId;
        final ResourceKey<Level> dimension;
        ThrowPhase phase = ThrowPhase.OUTWARD;
        Vec3 launchOrigin = Vec3.ZERO;
        int flightTicks;

        ThrowState(UUID entityId, ResourceKey<Level> dimension) {
            this.entityId = entityId;
            this.dimension = dimension;
        }
    }

    private record ArmedDomain(ResourceKey<Level> dimension, long expiresAt) {}

    private static final class OceanDomain {
        final ResourceKey<Level> dimension;
        final Vec3 center;
        final double radius;
        final long startTick;
        final long endTick;
        boolean effectsApplied;

        OceanDomain(ResourceKey<Level> dimension, Vec3 center, double radius, long startTick, long endTick) {
            this.dimension = dimension;
            this.center = center;
            this.radius = radius;
            this.startTick = startTick;
            this.endTick = endTick;
        }

        boolean contains(ServerPlayer player) {
            if (!player.level().dimension().equals(dimension)) return false;
            double dx = player.getX() - center.x;
            double dz = player.getZ() - center.z;
            double dy = Math.abs(player.getY() - center.y);
            return dx * dx + dz * dz <= radius * radius && dy <= Tuning.DOMAIN_HALF_HEIGHT;
        }
    }

    // All static state maps hold ONLY UUIDs, dimension keys and plain values — never ServerPlayer or Entity.
    private static final Map<UUID, PressureCombo> COMBOS = new ConcurrentHashMap<>();
    private static final Set<UUID> MIGHT_ACTIVE = ConcurrentHashMap.newKeySet();
    private static final Map<UUID, ThrowState> THROWS = new ConcurrentHashMap<>();
    private static final Map<UUID, ArmedDomain> ARMED = new ConcurrentHashMap<>();
    private static final Map<UUID, OceanDomain> DOMAINS = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> VOLLEY_COUNTS = new ConcurrentHashMap<>();
    private static final Map<UUID, ResourceKey<Level>> LAST_DIMENSION = new ConcurrentHashMap<>();

    private final T3Ability throwAbility = T3Ability.of(ID, "spear_throw", Tuning.THROW_COOLDOWN,
            (player, stack) -> launchPrimaryThrow(player));
    private final T3Ability domainAbility = T3Ability.of(ID, "ocean_domain", Tuning.DOMAIN_COOLDOWN,
            (player, stack) -> true); // cooldown starts only when an armed hit creates the domain
    private final T3Ability domainDash = T3Ability.of(ID, "domain_dash", Tuning.DOMAIN_DASH_COOLDOWN,
            (player, stack) -> startDomainDash(player));
    private final T3Ability domainVolley = T3Ability.of(ID, "domain_volley", Tuning.VOLLEY_COOLDOWN,
            (player, stack) -> castDomainVolley(player));

    public PoseidonSpearItem(Properties properties) {
        super(properties);
    }

    public static ItemAttributeModifiers createAttributes() {
        return ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID,
                        Tuning.BASE_ATTACK_DAMAGE - 1.0, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED, new AttributeModifier(Item.BASE_ATTACK_SPEED_ID,
                        Tuning.BASE_ATTACK_SPEED - 4.0, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .build();
    }

    static void initialize() {
        ServerTickEvents.END_SERVER_TICK.register(PoseidonSpearItem::tickServer);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                cleanupPlayer(server, handler.player.getUUID(), handler.player));
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof ServerPlayer player) cleanupPlayer(player.level().getServer(), player.getUUID(), player);
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            cleanupPlayer(newPlayer.level().getServer(), newPlayer.getUUID(), newPlayer);
            LAST_DIMENSION.put(newPlayer.getUUID(), newPlayer.level().dimension());
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> clearAllRuntimeState());
    }

    @Override public String weaponId() { return ID; }
    @Override public Set<T3Skill> skills() { return EnumSet.of(T3Skill.PASSIVE, T3Skill.RIGHT, T3Skill.CHARGE, T3Skill.F, T3Skill.SPECIAL); }
    public T3Ability throwAbility() { return throwAbility; }
    public T3Ability domainAbility() { return domainAbility; }
    public T3Ability domainDashAbility() { return domainDash; }
    public T3Ability domainVolleyAbility() { return domainVolley; }

    // ------------------------------------------------------------------ server tick & lifecycle cleanup

    private static @Nullable ServerPlayer findPlayer(MinecraftServer server, UUID id) {
        ServerPlayer listed = server.getPlayerList().getPlayer(id);
        if (listed != null) return listed;
        for (ServerLevel level : server.getAllLevels()) {
            if (level.getEntity(id) instanceof ServerPlayer sp) return sp;
        }
        return null;
    }

    private static void tickServer(MinecraftServer server) {
        Set<UUID> onlineIds = new HashSet<>();
        for (ServerLevel level : server.getAllLevels()) {
            for (ServerPlayer player : List.copyOf(level.players())) {
                UUID id = player.getUUID();
                if (!onlineIds.add(id)) continue;
                ResourceKey<Level> dim = player.level().dimension();
                ResourceKey<Level> prev = LAST_DIMENSION.put(id, dim);
                if (prev != null && !prev.equals(dim)) {
                    cleanupPlayer(server, id, player);
                    LAST_DIMENSION.put(id, dim);
                }
                if (!player.isAlive() || player.isRemoved()) {
                    cleanupPlayer(server, id, player);
                    continue;
                }
                syncMight(player);
                tickArmed(player);
                tickDomain(player);
                tickThrowFlight(player);
            }
        }
        // Clean up any offline/removed players that never fired DISCONNECT.
        pruneDetached(server, onlineIds);
    }

    private static void pruneDetached(MinecraftServer server, Set<UUID> onlineIds) {
        Set<UUID> tracked = new HashSet<>();
        tracked.addAll(COMBOS.keySet());
        tracked.addAll(MIGHT_ACTIVE);
        tracked.addAll(THROWS.keySet());
        tracked.addAll(ARMED.keySet());
        tracked.addAll(DOMAINS.keySet());
        tracked.addAll(VOLLEY_COUNTS.keySet());
        for (UUID id : tracked) {
            if (!onlineIds.contains(id)) {
                ServerPlayer maybe = findPlayer(server, id);
                if (maybe == null || maybe.isRemoved() || !maybe.isAlive()) {
                    cleanupPlayer(server, id, maybe);
                }
            }
        }
        LAST_DIMENSION.keySet().removeIf(id -> !onlineIds.contains(id));
    }

    /** Clears every Poseidon runtime state owned by {@code playerId} (disconnect, death, dimension change). */
    public static void cleanupPlayer(MinecraftServer server, UUID playerId, @Nullable ServerPlayer player) {
        COMBOS.remove(playerId);
        ARMED.remove(playerId);
        LAST_DIMENSION.remove(playerId);
        T3AttackContext.clearPlayer(playerId);

        if (MIGHT_ACTIVE.remove(playerId) && player != null) {
            removeMightModifiers(player);
        }

        ThrowState thrown = THROWS.remove(playerId);
        if (thrown != null) {
            if (thrown.phase == ThrowPhase.FLYING && player != null) {
                broadcastFlightPose(player, false);
            }
            ServerLevel dimLevel = server.getLevel(thrown.dimension);
            if (dimLevel != null) {
                Entity entity = dimLevel.getEntity(thrown.entityId);
                if (entity != null) entity.discard();
            }
        }

        OceanDomain domain = DOMAINS.remove(playerId);
        if (domain != null && domain.effectsApplied && player != null) {
            clearDomainEffects(player);
        }

        // Discard any live volley projectiles belonging to this player across all loaded levels.
        if (VOLLEY_COUNTS.containsKey(playerId)) {
            for (ServerLevel level : server.getAllLevels()) {
                for (PoseidonSpearProjectile proj : level.getEntities(T3Entities.POSEIDON_SPEAR,
                        p -> playerId.equals(p.ownerId()))) {
                    proj.discard();
                }
            }
            VOLLEY_COUNTS.remove(playerId);
        }
    }

    private static void clearAllRuntimeState() {
        COMBOS.clear();
        MIGHT_ACTIVE.clear();
        THROWS.clear();
        ARMED.clear();
        DOMAINS.clear();
        VOLLEY_COUNTS.clear();
        LAST_DIMENSION.clear();
        T3AttackContext.clearAllTransient();
    }

    /** True if any Poseidon runtime map still holds an entry for {@code playerId} (leak verification in tests). */
    public static boolean hasAnyRuntimeState(UUID playerId) {
        return COMBOS.containsKey(playerId)
                || MIGHT_ACTIVE.contains(playerId)
                || THROWS.containsKey(playerId)
                || ARMED.containsKey(playerId)
                || DOMAINS.containsKey(playerId)
                || VOLLEY_COUNTS.containsKey(playerId);
    }

    // ------------------------------------------------------------------ passive 1: 수압 찌르기

    @Override
    public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (attacker instanceof ServerPlayer player && T3AttackContext.current().isMainTarget(target)
                && T3Combat.wasEnemy(player, target)) {
            // Apply Sea God's Might life-steal on melee hits (proportional to held weapon damage).
            if (isMightActive(player)) {
                float approxDamage = (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE);
                applyMightLifesteal(player, approxDamage);
            }
            tryTriggerArmedDomain(player, target);
            registerPressureHit(player, target);
        }
        super.hurtEnemy(stack, target, attacker);
    }

    private static void registerPressureHit(ServerPlayer player, LivingEntity target) {
        ServerLevel level = player.level();
        long now = level.getGameTime();
        ResourceKey<Level> dim = level.dimension();
        PressureCombo prev = COMBOS.get(player.getUUID());
        int hits = (prev == null || prev.expiresAt() < now || !prev.dimension().equals(dim)
                || !prev.targetId().equals(target.getUUID()))
                ? 1 : prev.hits() + 1;
        if (hits >= Tuning.PRESSURE_COMBO_HITS) {
            COMBOS.remove(player.getUUID());
            pressureBurst(player, target);
        } else {
            COMBOS.put(player.getUUID(), new PressureCombo(target.getUUID(), dim, hits, now + Tuning.PRESSURE_COMBO_TIMEOUT));
        }
    }

    private static void pressureBurst(ServerPlayer player, LivingEntity primaryTarget) {
        ServerLevel level = player.level();
        Vec3 centre = primaryTarget.position().add(0.0, primaryTarget.getBbHeight() * 0.5, 0.0);
        float damage = scaledSkillDamage(player, Tuning.PRESSURE_BURST_DAMAGE);
        Vec3 dir = T3Combat.flatFacing(player);
        for (LivingEntity enemy : T3Combat.enemiesNear(player, primaryTarget.position(), Tuning.PRESSURE_BURST_RADIUS)) {
            float hpBefore = enemy.getHealth() + enemy.getAbsorptionAmount();
            if (T3Combat.hit(player, enemy, damage)) {
                float dealt = Math.max(0.0F, hpBefore - enemy.getHealth() - enemy.getAbsorptionAmount());
                applyMightLifesteal(player, dealt);
                Vec3 push = enemy.getDeltaMovement().add(dir.scale(Tuning.PRESSURE_BURST_KNOCKBACK)).add(0.0, 0.12, 0.0);
                T3Combat.pushEntity(enemy, push);
            }
        }
        VfxCues.play(level, VfxCues.Cue.T3_POSEIDON_PRESSURE_BURST, centre, Tuning.PRESSURE_BURST_RADIUS, 1.0);
        Sounds.pressureBurst(level, centre);
    }

    public static int pressureComboCount(ServerPlayer player) {
        PressureCombo c = COMBOS.get(player.getUUID());
        if (c == null || c.expiresAt() < player.level().getGameTime() || !c.dimension().equals(player.level().dimension())) {
            return 0;
        }
        return c.hits();
    }

    // ------------------------------------------------------------------ passive 2: 해신의 권능

    /** Whether Sea God's Might should currently be active for {@code player} (main hand + in water or own Ocean Domain). */
    public static boolean shouldHaveMight(ServerPlayer player) {
        if (!player.isAlive() || !(player.getMainHandItem().getItem() instanceof PoseidonSpearItem)) return false;
        return player.isInWater() || isInsideOwnDomain(player);
    }

    public static boolean isMightActive(ServerPlayer player) {
        return MIGHT_ACTIVE.contains(player.getUUID());
    }

    /** Immediately synchronizes Sea God's Might transient attribute modifiers (safe to call from tick or tests). */
    public static void syncMight(ServerPlayer player) {
        boolean want = shouldHaveMight(player);
        UUID id = player.getUUID();
        if (want) {
            if (MIGHT_ACTIVE.add(id)) {
                applyMightModifiers(player);
            } else {
                ensureMightModifiers(player);
            }
            if (player.level().getGameTime() % 10 == 0) {
                VfxCues.play(player.level(), VfxCues.Cue.T3_POSEIDON_MIGHT_AURA, player.position(), 1.0, 1.0);
            }
        } else if (MIGHT_ACTIVE.remove(id)) {
            removeMightModifiers(player);
        }
    }

    private static void applyMightModifiers(ServerPlayer player) {
        setModifier(player.getAttribute(Attributes.ATTACK_SPEED), MIGHT_ATTACK_SPEED_ID, Tuning.MIGHT_ATTACK_SPEED_BONUS);
        setModifier(player.getAttribute(Attributes.MOVEMENT_SPEED), MIGHT_MOVE_SPEED_ID, Tuning.MIGHT_MOVE_SPEED_BONUS);
        setModifier(player.getAttribute(Attributes.ATTACK_DAMAGE), MIGHT_DAMAGE_ID, Tuning.MIGHT_DAMAGE_BONUS);
    }

    private static void ensureMightModifiers(ServerPlayer player) {
        AttributeInstance atk = player.getAttribute(Attributes.ATTACK_DAMAGE);
        if (atk != null && atk.getModifier(MIGHT_DAMAGE_ID) == null) applyMightModifiers(player);
    }

    private static void setModifier(@Nullable AttributeInstance instance, Identifier id, double amount) {
        if (instance == null) return;
        if (instance.getModifier(id) != null) instance.removeModifier(id);
        instance.addTransientModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    private static void removeMightModifiers(ServerPlayer player) {
        removeModifier(player.getAttribute(Attributes.ATTACK_SPEED), MIGHT_ATTACK_SPEED_ID);
        removeModifier(player.getAttribute(Attributes.MOVEMENT_SPEED), MIGHT_MOVE_SPEED_ID);
        removeModifier(player.getAttribute(Attributes.ATTACK_DAMAGE), MIGHT_DAMAGE_ID);
    }

    private static void removeModifier(@Nullable AttributeInstance instance, Identifier id) {
        if (instance != null && instance.getModifier(id) != null) instance.removeModifier(id);
    }

    static float scaledSkillDamage(ServerPlayer player, float baseDamage) {
        return isMightActive(player) ? baseDamage * (1.0F + (float) Tuning.MIGHT_DAMAGE_BONUS) : baseDamage;
    }

    static void applyMightLifesteal(ServerPlayer player, float dealtDamage) {
        if (dealtDamage <= 0.0F || !isMightActive(player)) return;
        player.heal(dealtDamage * Tuning.MIGHT_LIFESTEAL);
    }

    // ------------------------------------------------------------------ right-click: throw / flight / vault / domain 8-way

    public static boolean isThrown(ServerPlayer player) {
        return THROWS.containsKey(player.getUUID());
    }

    public static @Nullable ThrowPhase throwPhase(ServerPlayer player) {
        ThrowState s = THROWS.get(player.getUUID());
        return s == null ? null : s.phase;
    }

    static boolean isOwnedPrimary(UUID ownerId, UUID entityId) {
        ThrowState s = THROWS.get(ownerId);
        return s != null && s.entityId.equals(entityId);
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return USE_DURATION;
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.TRIDENT;
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int ticksRemaining) {
        if (level instanceof ServerLevel server && (USE_DURATION - ticksRemaining) % 4 == 0) {
            double progress = Math.min(1.0, (USE_DURATION - ticksRemaining) / (double) Tuning.THROW_MIN_DRAW_TICKS);
            VfxCues.play(server, VfxCues.Cue.T3_POSEIDON_CHARGE, entity.position(), 1.0, progress);
        }
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (level.isClientSide()) {
            player.startUsingItem(hand);
            return InteractionResult.CONSUME;
        }
        if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResult.PASS;
        ItemStack stack = serverPlayer.getItemInHand(hand);

        // Priority 1: if a primary spear is already out, handle re-input flight or mid-flight vault+recall.
        ThrowState thrown = THROWS.get(serverPlayer.getUUID());
        if (thrown != null) {
            serverPlayer.stopUsingItem();
            if (thrown.phase == ThrowPhase.OUTWARD) {
                return startFlightToSpear(serverPlayer, thrown) ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
            }
            if (thrown.phase == ThrowPhase.FLYING) {
                return vaultAndRecall(serverPlayer, thrown) ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
            }
            return InteractionResult.FAIL; // currently returning: wait for return
        }

        // Priority 2: inside own Ocean Domain, right-click launches the 8-way homing volley.
        if (isInsideOwnDomain(serverPlayer)) {
            serverPlayer.stopUsingItem();
            return domainVolley.tryActivate(serverPlayer, stack) == AbilityActivation.Result.ACTIVATED
                    ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
        }

        // Priority 3: outside domain & idle -> begin trident draw if cooldown is ready.
        if (!throwAbility.ready(serverPlayer)) {
            long rem = throwAbility.remainingTicks(serverPlayer);
            serverPlayer.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("moreminecrafts.t3.cooldown",
                    String.format(java.util.Locale.ROOT, "%.1f", rem / 20.0)));
            serverPlayer.stopUsingItem();
            return InteractionResult.FAIL;
        }
        serverPlayer.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    @Override
    public boolean releaseUsing(ItemStack stack, Level level, LivingEntity entity, int remainingTime) {
        if (!(entity instanceof ServerPlayer player)) return false;
        if (THROWS.containsKey(player.getUUID()) || isInsideOwnDomain(player)) return false;
        int held = USE_DURATION - remainingTime;
        if (held < Tuning.THROW_MIN_DRAW_TICKS) return false;
        return throwAbility.tryActivate(player, stack) == AbilityActivation.Result.ACTIVATED;
    }

    /** Throws a dedicated PoseidonSpearProjectile; item stays in the player's inventory (no item loss/duplication). */
    private boolean launchPrimaryThrow(ServerPlayer player) {
        if (THROWS.containsKey(player.getUUID())) return false;
        ServerLevel level = player.level();
        Vec3 dir = player.getLookAngle();
        Vec3 origin = player.getEyePosition().add(dir.scale(0.5));
        PoseidonSpearProjectile spear = PoseidonSpearProjectile.launchPrimary(level, player, origin, dir);
        THROWS.put(player.getUUID(), new ThrowState(spear.getUUID(), level.dimension()));
        Sounds.spearThrow(level, origin);
        return true;
    }

    /** Phase 1 -> 2: right-click re-input while spear is flying outward. Player flies toward the spear. */
    private static boolean startFlightToSpear(ServerPlayer player, ThrowState thrown) {
        ServerLevel level = player.level();
        if (!level.dimension().equals(thrown.dimension)) return false;
        Entity entity = level.getEntity(thrown.entityId);
        if (!(entity instanceof PoseidonSpearProjectile spear) || !spear.isAlive() || spear.isReturning()) return false;
        thrown.phase = ThrowPhase.FLYING;
        thrown.launchOrigin = player.position();
        thrown.flightTicks = 0;
        // Vanilla wind-charge fall rule: height gained during flight does not become fall damage.
        player.setIgnoreFallDamageFromCurrentImpulse(true, thrown.launchOrigin);
        broadcastFlightPose(player, true);
        pullPlayerTowardSpear(player, spear);
        VfxCues.play(level, VfxCues.Cue.T3_POSEIDON_FLIGHT_STREAM, player.position(), 1.2, 0.0);
        Sounds.flightStart(level, player.position());
        return true;
    }

    private static void pullPlayerTowardSpear(ServerPlayer player, PoseidonSpearProjectile spear) {
        Vec3 delta = spear.position().subtract(player.getEyePosition());
        if (delta.lengthSqr() < 1.0E-6) return;
        Vec3 vel = delta.normalize().scale(Tuning.FLIGHT_SPEED);
        T3Combat.pushEntity(player, vel);
    }

    /** Phase 2 -> recall: right-click again while flying. Vault upward and immediately recall the spear. */
    private static boolean vaultAndRecall(ServerPlayer player, ThrowState thrown) {
        ServerLevel level = player.level();
        THROWS.remove(player.getUUID(), thrown);
        broadcastFlightPose(player, false);
        Vec3 spearPos = player.position();
        Entity entity = level.getEntity(thrown.entityId);
        if (entity instanceof PoseidonSpearProjectile spear) {
            spearPos = spear.position();
            VfxCues.playLine(level, VfxCues.Cue.T3_POSEIDON_SPEAR_RETURN, spearPos, player.getEyePosition(), 0.5, 1.0);
            spear.discard();
        }
        Vec3 flat = T3Combat.flatFacing(player);
        Vec3 vaultVel = new Vec3(flat.x * Tuning.FLIGHT_VAULT_FORWARD, Tuning.FLIGHT_VAULT_UP, flat.z * Tuning.FLIGHT_VAULT_FORWARD);
        player.setIgnoreFallDamageFromCurrentImpulse(true, thrown.launchOrigin);
        T3Combat.pushEntity(player, vaultVel);
        guardUntilLanding(player);
        VfxCues.play(level, VfxCues.Cue.T3_POSEIDON_FLIGHT_VAULT, player.position(), 1.5, 1.0);
        Sounds.flightVault(level, player.position());
        return true;
    }

    private static void tickThrowFlight(ServerPlayer player) {
        ThrowState thrown = THROWS.get(player.getUUID());
        if (thrown == null) return;
        ServerLevel level = player.level();
        if (!level.dimension().equals(thrown.dimension)) {
            cleanupPlayer(level.getServer(), player.getUUID(), player);
            return;
        }
        Entity entity = level.getEntity(thrown.entityId);
        if (!(entity instanceof PoseidonSpearProjectile spear) || !spear.isAlive()) {
            THROWS.remove(player.getUUID(), thrown);
            if (thrown.phase == ThrowPhase.FLYING) {
                broadcastFlightPose(player, false);
                guardUntilLanding(player);
            }
            return;
        }
        if (thrown.phase != ThrowPhase.FLYING) return;

        thrown.flightTicks++;
        player.applyPostImpulseGraceTime(5);
        double dist = player.getEyePosition().distanceTo(spear.position());
        if (spear.isReturning() || dist <= Tuning.FLIGHT_CATCH_RADIUS || thrown.flightTicks >= Tuning.FLIGHT_MAX_TICKS) {
            broadcastFlightPose(player, false);
            guardUntilLanding(player);
            if (dist <= Tuning.FLIGHT_CATCH_RADIUS) {
                THROWS.remove(player.getUUID(), thrown);
                Sounds.spearReturn(level, player.position());
                spear.discard();
            } else {
                thrown.phase = ThrowPhase.RETURNING;
                spear.beginReturn();
            }
            return;
        }
        pullPlayerTowardSpear(player, spear);
        if (thrown.flightTicks % 2 == 0) {
            VfxCues.play(level, VfxCues.Cue.T3_POSEIDON_FLIGHT_STREAM, player.position(), 1.2,
                    Math.min(1.0, thrown.flightTicks / (double) Tuning.FLIGHT_MAX_TICKS));
        }
    }

    static void onPrimaryStartedReturning(ServerPlayer owner) {
        ThrowState thrown = THROWS.get(owner.getUUID());
        if (thrown == null) return;
        if (thrown.phase == ThrowPhase.FLYING) {
            broadcastFlightPose(owner, false);
            guardUntilLanding(owner);
        }
        thrown.phase = ThrowPhase.RETURNING;
    }

    static void onPrimaryReturned(ServerPlayer owner, UUID entityId) {
        ThrowState thrown = THROWS.get(owner.getUUID());
        if (thrown != null && thrown.entityId.equals(entityId)) {
            THROWS.remove(owner.getUUID(), thrown);
            if (thrown.phase == ThrowPhase.FLYING) {
                broadcastFlightPose(owner, false);
                guardUntilLanding(owner);
            }
        }
    }

    private static void guardUntilLanding(ServerPlayer player) {
        T3Scheduler.repeat(player, 1, 1, tick -> {
            player.applyPostImpulseGraceTime(5);
            return !(tick >= 1 && (player.onGround() || player.isInWater())) && tick < Tuning.MAX_FALL_GUARD_TICKS;
        });
    }

    private static void broadcastFlightPose(ServerPlayer flyingPlayer, boolean flying) {
        PoseidonFlightPosePayload payload = new PoseidonFlightPosePayload(flyingPlayer.getId(), flying);
        for (ServerPlayer viewer : flyingPlayer.level().players()) {
            if (viewer == flyingPlayer || viewer.distanceToSqr(flyingPlayer) <= 64.0 * 64.0) {
                if (ServerPlayNetworking.canSend(viewer, PoseidonFlightPosePayload.TYPE)) {
                    ServerPlayNetworking.send(viewer, payload);
                }
            }
        }
    }

    // ------------------------------------------------------------------ F: 대해의 결계

    @Override
    public boolean onFKey(ServerPlayer player, ItemStack stack) {
        if (DOMAINS.containsKey(player.getUUID())) return false;
        if (!domainAbility.ready(player)) {
            long rem = domainAbility.remainingTicks(player);
            player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("moreminecrafts.t3.cooldown",
                    String.format(java.util.Locale.ROOT, "%.1f", rem / 20.0)));
            return false;
        }
        if (isDomainArmed(player)) return false;
        ServerLevel level = player.level();
        long expiresAt = level.getGameTime() + Tuning.DOMAIN_ARM_WINDOW;
        ArmedDomain armed = new ArmedDomain(level.dimension(), expiresAt);
        ARMED.put(player.getUUID(), armed);
        VfxCues.play(level, VfxCues.Cue.T3_POSEIDON_DOMAIN_ARM, player.position(), 1.4, 0.0);
        Sounds.domainArm(level, player.position());
        // No cooldown yet: if the window expires without hitting an enemy, armed state clears with zero cooldown.
        return true;
    }

    public static boolean isDomainArmed(ServerPlayer player) {
        ArmedDomain armed = ARMED.get(player.getUUID());
        return armed != null && armed.dimension().equals(player.level().dimension())
                && player.level().getGameTime() <= armed.expiresAt();
    }

    private static void tickArmed(ServerPlayer player) {
        ArmedDomain armed = ARMED.get(player.getUUID());
        if (armed == null) return;
        if (!armed.dimension().equals(player.level().dimension()) || player.level().getGameTime() > armed.expiresAt()) {
            ARMED.remove(player.getUUID(), armed);
        }
    }

    /** Called on Poseidon melee hit or thrown spear hit: if F armed the domain, spawn it centered on {@code target}. */
    static boolean tryTriggerArmedDomain(ServerPlayer player, LivingEntity target) {
        ArmedDomain armed = ARMED.get(player.getUUID());
        if (armed == null) return false;
        ServerLevel level = player.level();
        if (!armed.dimension().equals(level.dimension()) || level.getGameTime() > armed.expiresAt()) {
            ARMED.remove(player.getUUID(), armed);
            return false;
        }
        ARMED.remove(player.getUUID(), armed);
        if (DOMAINS.containsKey(player.getUUID())) return false;
        if (player.getMainHandItem().getItem() instanceof PoseidonSpearItem item) {
            if (item.domainAbility.tryActivate(player, player.getMainHandItem()) != AbilityActivation.Result.ACTIVATED) {
                return false;
            }
        } else if (dev.itzgamesgd.moreminecrafts.registry.ModItems.POSEIDON_SPEAR instanceof PoseidonSpearItem item) {
            if (item.domainAbility.tryActivate(player, new ItemStack(item)) != AbilityActivation.Result.ACTIVATED) {
                return false;
            }
        }
        createOceanDomain(player, target.position());
        return true;
    }

    private static void createOceanDomain(ServerPlayer player, Vec3 center) {
        ServerLevel level = player.level();
        long now = level.getGameTime();
        OceanDomain domain = new OceanDomain(level.dimension(), center, Tuning.DOMAIN_RADIUS, now, now + Tuning.DOMAIN_DURATION);
        DOMAINS.put(player.getUUID(), domain);
        Sounds.domainCreate(level, center);
        VfxCues.play(level, VfxCues.Cue.T3_POSEIDON_DOMAIN_FIELD, center, Tuning.DOMAIN_RADIUS, 0.0);
        syncMight(player);
        tickDomain(player);
    }

    public static boolean hasActiveDomain(ServerPlayer player) {
        return DOMAINS.containsKey(player.getUUID());
    }

    public static boolean isInsideOwnDomain(ServerPlayer player) {
        OceanDomain d = DOMAINS.get(player.getUUID());
        return d != null && d.contains(player);
    }

    public static @Nullable Vec3 domainCenter(ServerPlayer player) {
        OceanDomain d = DOMAINS.get(player.getUUID());
        return d == null ? null : d.center;
    }

    private static void tickDomain(ServerPlayer player) {
        OceanDomain domain = DOMAINS.get(player.getUUID());
        if (domain == null) return;
        ServerLevel level = player.level();
        long now = level.getGameTime();
        if (!level.dimension().equals(domain.dimension) || now >= domain.endTick) {
            DOMAINS.remove(player.getUUID(), domain);
            if (domain.effectsApplied) clearDomainEffects(player);
            syncMight(player);
            return;
        }

        long elapsed = now - domain.startTick;
        // Intro sequence: sea dragon spiraling up the rim + rising water pillars -> giant central pillar at tick 20.
        if (elapsed <= Tuning.DOMAIN_INTRO_TICKS) {
            double introProgress = elapsed / (double) Tuning.DOMAIN_INTRO_TICKS;
            if (elapsed % 2 == 0) {
                VfxCues.play(level, VfxCues.Cue.T3_POSEIDON_DOMAIN_DRAGON_SPIRAL, domain.center, domain.radius, introProgress);
                VfxCues.play(level, VfxCues.Cue.T3_POSEIDON_DOMAIN_WATER_PILLARS, domain.center, domain.radius, introProgress);
            }
            if (elapsed == Tuning.DOMAIN_INTRO_TICKS) {
                VfxCues.playLine(level, VfxCues.Cue.T3_POSEIDON_DOMAIN_MEGA_PILLAR, domain.center,
                        domain.center.add(0.0, 22.0, 0.0), 3.0, 1.0);
                Sounds.domainMegaPillar(level, domain.center);
            }
        }
        if (elapsed % 5 == 0) {
            VfxCues.play(level, VfxCues.Cue.T3_POSEIDON_DOMAIN_FIELD, domain.center, domain.radius,
                    elapsed / (double) Tuning.DOMAIN_DURATION);
        }

        // Caster-only Conduit Power + Dolphin's Grace while inside the domain; removed immediately upon stepping out.
        if (domain.contains(player)) {
            domain.effectsApplied = true;
            if (elapsed % 5 == 0 || !player.hasEffect(MobEffects.CONDUIT_POWER) || !player.hasEffect(MobEffects.DOLPHINS_GRACE)) {
                player.addEffect(new MobEffectInstance(MobEffects.CONDUIT_POWER, 30, 0, true, false, true));
                player.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, 30, 0, true, false, true));
            }
        } else if (domain.effectsApplied) {
            domain.effectsApplied = false;
            clearDomainEffects(player);
        }
    }

    private static void clearDomainEffects(ServerPlayer player) {
        player.removeEffect(MobEffects.CONDUIT_POWER);
        player.removeEffect(MobEffects.DOLPHINS_GRACE);
    }

    // ------------------------------------------------------------------ domain-only left-click dash & right-click 8-way

    /**
     * Air left-click inside own Ocean Domain: dashes like Riptide toward the nearest enemy in the facing cone.
     * Ignored when the same tick already processed a melee {@code Player.attack} or when mining a block.
     */
    public boolean onMainHandSwing(ServerPlayer player, ItemStack stack) {
        if (!isInsideOwnDomain(player) || isThrown(player)) return false;
        if (T3AttackContext.attackedThisTick(player) || T3AttackContext.isBlockDigSwing(player)) return false;
        return domainDash.tryActivate(player, stack) == AbilityActivation.Result.ACTIVATED;
    }

    private @Nullable LivingEntity findDashTarget(ServerPlayer player) {
        if (forcedAt != null) return T3Combat.nearestEnemy(player, forcedAt, Tuning.DOMAIN_DASH_RANGE);
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        LivingEntity best = null;
        double bestDist2 = Double.MAX_VALUE;
        for (LivingEntity e : T3Combat.enemiesNear(player, player.position(), Tuning.DOMAIN_DASH_RANGE)) {
            Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
            double len2 = to.lengthSqr();
            if (len2 < 1.0E-6) continue;
            double cos = to.normalize().dot(look);
            if (cos >= Tuning.DOMAIN_DASH_CONE_COS && len2 < bestDist2) {
                bestDist2 = len2;
                best = e;
            }
        }
        return best;
    }

    private boolean startDomainDash(ServerPlayer player) {
        LivingEntity target = findDashTarget(player);
        if (target == null) return false;
        ServerLevel level = player.level();
        UUID targetId = target.getUUID();
        Vec3 start = player.position();
        Vec3 dir = target.position().subtract(start);
        Vec3 norm = dir.lengthSqr() < 1.0E-6 ? T3Combat.flatFacing(player) : dir.normalize();
        player.setIgnoreFallDamageFromCurrentImpulse(true, start);
        T3Combat.pushEntity(player, norm.scale(Tuning.DOMAIN_DASH_SPEED));
        Sounds.domainDash(level, start);
        Set<UUID> hit = new HashSet<>();
        T3Scheduler.repeat(player, 0, 1, tick -> {
            if (!isInsideOwnDomain(player)) return false;
            Entity raw = level.getEntity(targetId);
            if (!(raw instanceof LivingEntity living) || !living.isAlive() || living.level() != level) return false;
            Vec3 from = player.position();
            Vec3 toTarget = living.position().subtract(from);
            double dist = toTarget.length();
            Vec3 stepDir = dist < 1.0E-4 ? norm : toTarget.normalize();
            T3Combat.pushEntity(player, stepDir.scale(Math.min(Tuning.DOMAIN_DASH_SPEED, Math.max(0.4, dist * 0.55))));
            VfxCues.playLine(level, VfxCues.Cue.T3_POSEIDON_DOMAIN_DASH, from.add(0, 0.9, 0),
                    from.add(stepDir.scale(2.0)).add(0, 0.9, 0), 1.2, (tick + 1) / (double) Tuning.DOMAIN_DASH_TICKS);
            for (LivingEntity e : T3Combat.enemiesIn(player, player.getBoundingBox().inflate(1.3))) {
                if (hit.add(e.getUUID())) {
                    float damage = scaledSkillDamage(player, Tuning.DOMAIN_DASH_DAMAGE);
                    float hpBefore = e.getHealth() + e.getAbsorptionAmount();
                    if (T3Combat.hit(player, e, damage)) {
                        float dealt = Math.max(0.0F, hpBefore - e.getHealth() - e.getAbsorptionAmount());
                        applyMightLifesteal(player, dealt);
                    }
                }
            }
            if (dist <= 2.0 && hit.add(living.getUUID())) {
                float damage = scaledSkillDamage(player, Tuning.DOMAIN_DASH_DAMAGE);
                float hpBefore = living.getHealth() + living.getAbsorptionAmount();
                if (T3Combat.hit(player, living, damage)) {
                    float dealt = Math.max(0.0F, hpBefore - living.getHealth() - living.getAbsorptionAmount());
                    applyMightLifesteal(player, dealt);
                }
                return false;
            }
            return tick + 1 < Tuning.DOMAIN_DASH_TICKS;
        });
        return true;
    }

    /** In-domain right-click: fires 8 radial homing tridents (2 hits each, repeats allowed; returns if no target). */
    private static boolean castDomainVolley(ServerPlayer player) {
        ServerLevel level = player.level();
        Vec3 origin = player.position().add(0.0, 1.1, 0.0);
        float yaw = (float) Math.toRadians(-player.getYRot());
        for (int i = 0; i < Tuning.VOLLEY_COUNT; i++) {
            double angle = yaw + Math.PI * 2.0 * i / Tuning.VOLLEY_COUNT;
            Vec3 outward = new Vec3(Math.sin(-angle), 0.05, Math.cos(angle));
            PoseidonSpearProjectile.launchVolley(level, player, origin, outward, i);
        }
        Sounds.domainVolley(level, origin);
        return true;
    }

    static void onVolleyLaunched(UUID ownerId) {
        VOLLEY_COUNTS.merge(ownerId, 1, Integer::sum);
    }

    static void onVolleyEnded(UUID ownerId) {
        VOLLEY_COUNTS.computeIfPresent(ownerId, (k, v) -> v <= 1 ? null : v - 1);
    }

    public static int volleysInFlight(ServerPlayer player) {
        return VOLLEY_COUNTS.getOrDefault(player.getUUID(), 0);
    }

    // ------------------------------------------------------------------ test / command entry

    @Override
    protected boolean forcePassive(ServerPlayer player, ItemStack stack, @Nullable Vec3 at) {
        LivingEntity target = T3Combat.nearestEnemy(player, aimPoint(player), 16.0);
        if (target == null) return false;
        pressureBurst(player, target);
        return true;
    }

    @Override
    public boolean forceSkill(ServerPlayer player, ItemStack stack, T3Skill skill, @Nullable Vec3 at) {
        forcedAt = at;
        try {
            return switch (skill) {
                case PASSIVE -> forcePassive(player, stack, at);
                case CHARGE -> throwAbility.tryActivate(player, stack) == AbilityActivation.Result.ACTIVATED;
                case RIGHT -> {
                    ThrowState thrown = THROWS.get(player.getUUID());
                    if (thrown != null) {
                        if (thrown.phase == ThrowPhase.OUTWARD) yield startFlightToSpear(player, thrown);
                        if (thrown.phase == ThrowPhase.FLYING) yield vaultAndRecall(player, thrown);
                        yield false;
                    }
                    if (isInsideOwnDomain(player)) {
                        yield domainVolley.tryActivate(player, stack) == AbilityActivation.Result.ACTIVATED;
                    }
                    yield throwAbility.tryActivate(player, stack) == AbilityActivation.Result.ACTIVATED;
                }
                case F -> {
                    if (onFKey(player, stack)) {
                        if (at != null) {
                            LivingEntity target = T3Combat.nearestEnemy(player, at, 16.0);
                            if (target != null) yield tryTriggerArmedDomain(player, target);
                        }
                        yield true;
                    }
                    yield false;
                }
                case SPECIAL -> isInsideOwnDomain(player)
                        && domainDash.tryActivate(player, stack) == AbilityActivation.Result.ACTIVATED;
            };
        } finally {
            forcedAt = null;
        }
    }

    @Override
    public String describeState(ServerPlayer player) {
        OceanDomain d = DOMAINS.get(player.getUUID());
        long domainRem = d == null ? 0 : Math.max(0, d.endTick - player.level().getGameTime());
        return "might " + isMightActive(player)
                + ", combo " + pressureComboCount(player) + "/" + Tuning.PRESSURE_COMBO_HITS
                + ", throw " + throwPhase(player)
                + ", armed " + isDomainArmed(player)
                + ", domain " + (d == null ? "none" : domainRem + "t" + (d.contains(player) ? " (inside)" : " (outside)"))
                + ", volleys " + volleysInFlight(player)
                + ", throw cd " + throwAbility.remainingTicks(player) + "t"
                + ", domain cd " + domainAbility.remainingTicks(player) + "t"
                + ", dash cd " + domainDash.remainingTicks(player) + "t"
                + ", volley cd " + domainVolley.remainingTicks(player) + "t";
    }
}
