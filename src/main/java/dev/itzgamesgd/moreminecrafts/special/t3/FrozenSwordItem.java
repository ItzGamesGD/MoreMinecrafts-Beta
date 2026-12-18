package dev.itzgamesgd.moreminecrafts.special.t3;

import dev.itzgamesgd.moreminecrafts.ability.AbilityActivation;
import dev.itzgamesgd.moreminecrafts.core.ModIds;
import dev.itzgamesgd.moreminecrafts.network.FrostDomainClientPayload;
import dev.itzgamesgd.moreminecrafts.vfx.VfxCues;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * 빙결검 (Frozen Sword), T3 design §2.7 (T4 §3 brainstorming directions are intentionally excluded).
 * <ul>
 *   <li>Passive 만년설의 빙결 스택: attacking or killing enemies accumulates caster frost stacks (up to {@link Tuning#MAX_STACKS}),
 *       chills/slows targets (no vanilla frost screen overlay on players), and deals bonus damage to chilled/slowed targets.</li>
 *   <li>Right-click 빙하 쇄도 / 서리 장막: temporary interpretation — one right-click triggers both cascading ground ice
 *       spikes (follows ground height, no blocks placed, launches and roots enemies including PvP players, grants stacks)
 *       and a forward frost wall that blocks and discards enemy/unowned projectiles while letting caster/ally projectiles pass.</li>
 *   <li>F 절대영도: 빙하 결계: requires max stacks (refused with no cooldown if below max), consumes stacks, safely replaces
 *       surrounding ground with packed/blue ice and raises entity-safe glacier spikes via {@link FrostDomainManager} /
 *       {@link FrostDomainData}, maximizes caster combat stats, completely removes ice slipperiness for the caster inside
 *       their own domain, deeply freezes enemies (including PvP players, no screen effects), and automatically restores
 *       original block states losslessly even across caster leave/death/dimension change, chunk unload, and server restart.</li>
 * </ul>
 * All static maps store only UUIDs, dimension keys and plain values — never {@code ServerPlayer} or {@code Entity}.
 */
public final class FrozenSwordItem extends T3WeaponItem {
    public static final String ID = "frozen_sword";

    /** All Frozen Sword numbers. Sources: design §2.7, Paper ice_special_sword where applicable, or PROVISIONAL. */
    public static final class Tuning {
        private Tuning() {}

        public static final float ATTACK_DAMAGE_BASELINE = 4.0F;     // PROVISIONAL (설계서 수치 없음): netherite sword material → 9
        public static final float ATTACK_SPEED_BASELINE = -2.4F;     // PROVISIONAL (설계서 수치 없음): 1.6 attacks/s

        public static final int MAX_STACKS = 10;                     // PROVISIONAL (설계서 수치 없음; Paper ice_special_sword was 5 per-target)
        public static final int STACK_PER_HIT = 1;                   // PROVISIONAL (설계서 수치 없음)
        public static final int STACK_PER_KILL = 2;                  // PROVISIONAL (설계서 "처치할 때마다", 추가량 임시값)
        public static final int STACK_DECAY_IDLE_TICKS = 200;        // PROVISIONAL: begins decaying after 10 s idle
        public static final int STACK_DECAY_INTERVAL_TICKS = 40;     // PROVISIONAL: -1 stack every 2 s while idle
        public static final int CHILL_DURATION_TICKS = 60;           // PROVISIONAL (Paper slowness 40 t / freeze 60 t): 3 s
        public static final int CHILL_SLOWNESS_LEVEL = 1;            // PROVISIONAL: Slowness II
        public static final float CHILLED_BONUS_DAMAGE = 3.0F;       // PROVISIONAL (설계서 "빙결·둔화된 적 타격 시 추가 피해")

        public static final int SURGE_COOLDOWN = 140;                // PROVISIONAL (설계서 수치 없음, §1.4): 7 s
        public static final int SPIKE_STEPS = 8;                     // PROVISIONAL: 8 cascading ice spikes
        public static final double SPIKE_STEP_SPACING = 1.2;         // PROVISIONAL: ~9.6 blocks forward length
        public static final int SPIKE_STEP_INTERVAL = 2;             // PROVISIONAL: 1 spike every 2 t (16 t total)
        public static final double SPIKE_HIT_RADIUS = 1.6;           // PROVISIONAL
        public static final float SPIKE_DAMAGE = 6.0F;               // PROVISIONAL (설계서 수치 없음)
        public static final double SPIKE_LAUNCH_Y = 0.55;            // PROVISIONAL (설계서 "적을 띄우거나 묶고")
        public static final int SPIKE_ROOT_TICKS = 30;               // PROVISIONAL: 1.5 s root (mobs + PvP players)
        public static final int SPIKE_STACK_PER_HIT = 1;             // PROVISIONAL (설계서 "스택을 수급")

        public static final double WALL_FORWARD = 2.0;               // PROVISIONAL: 2 blocks ahead of caster
        public static final double WALL_HALF_WIDTH = 2.5;            // PROVISIONAL: 5 blocks wide
        public static final double WALL_HEIGHT = 3.0;                // PROVISIONAL: 3 blocks tall
        public static final double WALL_HALF_THICKNESS = 0.8;        // PROVISIONAL: capture fast projectiles cleanly
        public static final int WALL_DURATION_TICKS = 60;            // PROVISIONAL: 3 s frost wall

        public static final int DOMAIN_COOLDOWN = 900;               // PROVISIONAL (설계서 수치 없음, §1.4): 45 s
        public static final int DOMAIN_RADIUS = 12;                  // PROVISIONAL (설계서 "초대규모 얼음 영역")
        public static final double DOMAIN_HALF_HEIGHT = 8.0;         // PROVISIONAL: vertical cylinder check
        public static final int DOMAIN_DURATION = 200;               // PROVISIONAL: 10 s
        public static final double DOMAIN_ATTACK_DAMAGE_BONUS = 0.50; // PROVISIONAL (설계서 "공격력 극대화"): +50 % total
        public static final double DOMAIN_ATTACK_SPEED_BONUS = 0.35; // PROVISIONAL (설계서 "능력치 극대화"): +35 % total
        public static final double DOMAIN_MOVE_SPEED_BONUS = 0.30;   // PROVISIONAL (설계서 "능력치 극대화"): +30 % total
        public static final int DOMAIN_CHILL_TICKS = 40;             // PROVISIONAL
        public static final int DOMAIN_SLOWNESS_LEVEL = 5;           // PROVISIONAL (설계서 "극심한 동결·둔화"): Slowness VI
        public static final float DOMAIN_TICK_DAMAGE = 1.5F;         // PROVISIONAL: frost damage per second inside domain
    }

    /** Single sound entry point for Frozen Sword so future T3 SFX hook migration only touches this class. */
    public static final class Sounds {
        private Sounds() {}

        static void frostHit(ServerLevel level, Vec3 at) {
            level.playSound(null, at.x, at.y, at.z, SoundEvents.PLAYER_HURT_FREEZE, SoundSource.PLAYERS, 0.7F, 1.35F);
        }

        static void spikeErupt(ServerLevel level, Vec3 at) {
            level.playSound(null, at.x, at.y, at.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.75F, 1.45F);
        }

        static void wallForm(ServerLevel level, Vec3 at) {
            level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 1.6F);
        }

        static void wallBlock(ServerLevel level, Vec3 at) {
            level.playSound(null, at.x, at.y, at.z, SoundEvents.GLASS_HIT, SoundSource.PLAYERS, 0.9F, 1.8F);
        }

        static void domainCast(ServerLevel level, Vec3 at) {
            level.playSound(null, at.x, at.y, at.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.6F, 0.6F);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.PLAYER_HURT_FREEZE, SoundSource.PLAYERS, 1.4F, 0.75F);
        }
    }

    private static final Identifier DOMAIN_DAMAGE_ID = ModIds.id("t3_frost_domain_attack_damage");
    private static final Identifier DOMAIN_ATTACK_SPEED_ID = ModIds.id("t3_frost_domain_attack_speed");
    private static final Identifier DOMAIN_MOVE_SPEED_ID = ModIds.id("t3_frost_domain_move_speed");

    /** Client-side hook registered by {@code MoreMinecraftsClient} so {@code T3FrostFrictionMixin} works on both sides. */
    private static volatile Predicate<Player> clientIceSlipBypass = player -> false;

    public static void setClientIceSlipBypass(Predicate<Player> bypass) {
        clientIceSlipBypass = bypass;
    }

    private static final class StackState {
        int count;
        long lastGainTick;
        long lastDecayTick;
        final ResourceKey<Level> dimension;

        StackState(int count, long now, ResourceKey<Level> dimension) {
            this.count = count;
            this.lastGainTick = now;
            this.lastDecayTick = now;
            this.dimension = dimension;
        }
    }

    private record RootState(ResourceKey<Level> dimension, double x, double z, long untilTick, boolean lockJump) {}

    private record WallState(ResourceKey<Level> dimension, Vec3 center, Vec3 forward, Vec3 right, long endTick) {}

    // All static maps hold ONLY UUIDs, dimension keys and plain values — never ServerPlayer or Entity.
    private static final Map<UUID, StackState> STACKS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> CHILLED_UNTIL = new ConcurrentHashMap<>();
    private static final Map<UUID, RootState> ROOTS = new ConcurrentHashMap<>();
    private static final Map<UUID, WallState> WALLS = new ConcurrentHashMap<>();
    private static final Set<UUID> DOMAIN_BUFF_ACTIVE = ConcurrentHashMap.newKeySet();
    private static final Map<UUID, String> DOMAIN_CLIENT_KEY = new ConcurrentHashMap<>();
    private static final Map<UUID, ResourceKey<Level>> LAST_DIMENSION = new ConcurrentHashMap<>();

    private final T3Ability surge = T3Ability.of(ID, "glacier_surge", Tuning.SURGE_COOLDOWN,
            (player, stack) -> glacierSurgeAndWall(player));
    private final T3Ability absoluteZero = T3Ability.of(ID, "absolute_zero", Tuning.DOMAIN_COOLDOWN,
            (player, stack) -> castAbsoluteZero(player, Tuning.DOMAIN_RADIUS, Tuning.DOMAIN_DURATION));

    public FrozenSwordItem(Properties properties) {
        super(properties);
    }

    static void initialize() {
        FrostDomainManager.initialize();
        ServerTickEvents.END_SERVER_TICK.register(FrozenSwordItem::tickServer);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                cleanupPlayer(handler.player.getUUID(), handler.player));
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof ServerPlayer dead) {
                cleanupPlayer(dead.getUUID(), dead);
            }
            ROOTS.remove(entity.getUUID());
            CHILLED_UNTIL.remove(entity.getUUID());
            // Passive kill stack gain.
            if (source.getEntity() instanceof ServerPlayer killer
                    && killer.getMainHandItem().getItem() instanceof FrozenSwordItem
                    && T3Combat.wasEnemy(killer, entity)) {
                addStacks(killer, Tuning.STACK_PER_KILL);
            }
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            cleanupPlayer(newPlayer.getUUID(), newPlayer);
            LAST_DIMENSION.put(newPlayer.getUUID(), newPlayer.level().dimension());
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> clearAllRuntimeState());
    }

    @Override public String weaponId() { return ID; }
    @Override public Set<T3Skill> skills() { return EnumSet.of(T3Skill.PASSIVE, T3Skill.RIGHT, T3Skill.F); }
    @Override protected T3Ability rightClick() { return surge; }
    public T3Ability surgeAbility() { return surge; }
    public T3Ability absoluteZeroAbility() { return absoluteZero; }

    // ------------------------------------------------------------------ tick & lifecycle cleanup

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
            for (ServerPlayer player : java.util.List.copyOf(level.players())) {
                UUID id = player.getUUID();
                if (!onlineIds.add(id)) continue;
                ResourceKey<Level> dim = player.level().dimension();
                ResourceKey<Level> prev = LAST_DIMENSION.put(id, dim);
                if (prev != null && !prev.equals(dim)) {
                    cleanupPlayer(id, player);
                    LAST_DIMENSION.put(id, dim);
                }
                if (!player.isAlive() || player.isRemoved()) {
                    cleanupPlayer(id, player);
                    continue;
                }
                tickStackDecay(player);
                syncDomainBuff(player);
            }
        }

        // Prune detached/removed players (including mock players discarded after tests).
        Set<UUID> tracked = new HashSet<>();
        tracked.addAll(STACKS.keySet());
        tracked.addAll(WALLS.keySet());
        tracked.addAll(DOMAIN_BUFF_ACTIVE);
        tracked.addAll(DOMAIN_CLIENT_KEY.keySet());
        for (UUID id : tracked) {
            if (!onlineIds.contains(id)) {
                ServerPlayer maybe = findPlayer(server, id);
                if (maybe == null || maybe.isRemoved() || !maybe.isAlive()) {
                    cleanupPlayer(id, maybe);
                }
            }
        }
        LAST_DIMENSION.keySet().removeIf(id -> !onlineIds.contains(id));

        tickRoots(server);
        if (server.getTickCount() % 40 == 0) pruneExpiredChills(server);
    }

    /**
     * Clears per-caster transient Frozen Sword state on disconnect, death, or dimension change.
     * Note: active/pending glacier block domains live in {@link FrostDomainData} and are intentionally NOT cancelled
     * here so blocks always restore on schedule even after the caster leaves.
     */
    public static void cleanupPlayer(UUID playerId, @Nullable ServerPlayer player) {
        STACKS.remove(playerId);
        WALLS.remove(playerId);
        LAST_DIMENSION.remove(playerId);
        if (DOMAIN_BUFF_ACTIVE.remove(playerId) && player != null) {
            removeDomainModifiers(player);
        }
        if (DOMAIN_CLIENT_KEY.remove(playerId) != null && player != null) {
            sendDomainClientSync(player, false, 0, 0, 0, 0);
        }
    }

    private static void clearAllRuntimeState() {
        STACKS.clear();
        CHILLED_UNTIL.clear();
        ROOTS.clear();
        WALLS.clear();
        DOMAIN_BUFF_ACTIVE.clear();
        DOMAIN_CLIENT_KEY.clear();
        LAST_DIMENSION.clear();
    }

    /** True if any per-caster transient Frozen Sword map holds an entry for {@code playerId} (leak verification). */
    public static boolean hasAnyRuntimeState(UUID playerId) {
        return STACKS.containsKey(playerId)
                || WALLS.containsKey(playerId)
                || DOMAIN_BUFF_ACTIVE.contains(playerId)
                || DOMAIN_CLIENT_KEY.containsKey(playerId);
    }

    // ------------------------------------------------------------------ passive: 만년설의 빙결 스택

    public static int stacks(ServerPlayer player) {
        StackState s = STACKS.get(player.getUUID());
        if (s == null || !s.dimension.equals(player.level().dimension())) return 0;
        return s.count;
    }

    public static void addStacks(ServerPlayer player, int amount) {
        if (amount <= 0) return;
        ServerLevel level = player.level();
        long now = level.getGameTime();
        ResourceKey<Level> dim = level.dimension();
        STACKS.compute(player.getUUID(), (id, cur) -> {
            if (cur == null || !cur.dimension.equals(dim)) {
                return new StackState(Math.min(Tuning.MAX_STACKS, amount), now, dim);
            }
            cur.count = Math.min(Tuning.MAX_STACKS, cur.count + amount);
            cur.lastGainTick = now;
            cur.lastDecayTick = now;
            return cur;
        });
    }

    /** Test seam: sets the caster's frost stack count directly. */
    public static void setStacks(ServerPlayer player, int count) {
        if (count <= 0) {
            STACKS.remove(player.getUUID());
            return;
        }
        STACKS.put(player.getUUID(), new StackState(
                Math.min(Tuning.MAX_STACKS, count), player.level().getGameTime(), player.level().dimension()));
    }

    private static void tickStackDecay(ServerPlayer player) {
        StackState s = STACKS.get(player.getUUID());
        if (s == null) return;
        long now = player.level().getGameTime();
        if (!s.dimension.equals(player.level().dimension())) {
            STACKS.remove(player.getUUID(), s);
            return;
        }
        if (now - s.lastGainTick >= Tuning.STACK_DECAY_IDLE_TICKS
                && now - s.lastDecayTick >= Tuning.STACK_DECAY_INTERVAL_TICKS) {
            s.count--;
            s.lastDecayTick = now;
            if (s.count <= 0) STACKS.remove(player.getUUID(), s);
        }
    }

    /** True when {@code target} is currently chilled or slowed (qualifies for Frozen Sword bonus damage). */
    public static boolean isChilledOrSlowed(LivingEntity target) {
        if (target.hasEffect(MobEffects.SLOWNESS)) return true;
        if (target.getTicksFrozen() > 0) return true;
        Long until = CHILLED_UNTIL.get(target.getUUID());
        return until != null && target.level().getGameTime() < until;
    }

    /** Applies chill + Slowness without setting vanilla {@code setTicksFrozen} (no screen frost overlay on players). */
    static void applyChill(LivingEntity target, int durationTicks, int slownessAmplifier) {
        long until = target.level().getGameTime() + durationTicks;
        CHILLED_UNTIL.merge(target.getUUID(), until, Math::max);
        target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, durationTicks, slownessAmplifier, false, true, true));
    }

    private static void pruneExpiredChills(MinecraftServer server) {
        long maxTime = 0L;
        for (ServerLevel lvl : server.getAllLevels()) maxTime = Math.max(maxTime, lvl.getGameTime());
        long cutoff = maxTime;
        CHILLED_UNTIL.values().removeIf(until -> until < cutoff - 200L);
    }

    @Override
    public float getAttackDamageBonus(Entity victim, float damage, DamageSource source) {
        if (victim instanceof LivingEntity living && isChilledOrSlowed(living)) {
            return Tuning.CHILLED_BONUS_DAMAGE;
        }
        return super.getAttackDamageBonus(victim, damage, source);
    }

    @Override
    public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (attacker instanceof ServerPlayer player && T3AttackContext.current().isMainTarget(target)
                && T3Combat.wasEnemy(player, target)) {
            applyChill(target, Tuning.CHILL_DURATION_TICKS, Tuning.CHILL_SLOWNESS_LEVEL);
            addStacks(player, Tuning.STACK_PER_HIT);
            ServerLevel level = player.level();
            Vec3 at = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0);
            VfxCues.play(level, VfxCues.Cue.T3_FROST_HIT, at, target.getBbWidth(),
                    stacks(player) / (double) Tuning.MAX_STACKS);
            Sounds.frostHit(level, at);
        }
        super.hurtEnemy(stack, target, attacker);
    }

    @Override
    protected boolean forcePassive(ServerPlayer player, ItemStack stack, @Nullable Vec3 at) {
        LivingEntity target = T3Combat.nearestEnemy(player, aimPoint(player), 16.0);
        if (target == null) return false;
        boolean chilled = isChilledOrSlowed(target);
        applyChill(target, Tuning.CHILL_DURATION_TICKS, Tuning.CHILL_SLOWNESS_LEVEL);
        addStacks(player, Tuning.STACK_PER_HIT);
        if (chilled) T3Combat.hit(player, target, Tuning.CHILLED_BONUS_DAMAGE);
        Vec3 pos = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0);
        VfxCues.play(player.level(), VfxCues.Cue.T3_FROST_HIT, pos, target.getBbWidth(),
                stacks(player) / (double) Tuning.MAX_STACKS);
        Sounds.frostHit(player.level(), pos);
        return true;
    }

    // ------------------------------------------------------------------ root / bind (mobs + PvP players, no screen fx)

    /** Roots a mob or PvP player at their current X/Z for {@code durationTicks} (no vanilla frost screen overlay). */
    static void applyRoot(LivingEntity target, int durationTicks, boolean lockJump) {
        if (!(target.level() instanceof ServerLevel level)) return;
        long until = level.getGameTime() + durationTicks;
        ROOTS.put(target.getUUID(), new RootState(level.dimension(), target.getX(), target.getZ(), until, lockJump));
        target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, Math.max(10, durationTicks), 6, false, false, true));
        if (target instanceof Mob mob) {
            mob.getNavigation().stop();
        }
        double vy = lockJump ? Math.min(0.0, target.getDeltaMovement().y) : target.getDeltaMovement().y;
        T3Combat.pushEntity(target, new Vec3(0.0, vy, 0.0));
    }

    public static boolean isRooted(LivingEntity target) {
        RootState r = ROOTS.get(target.getUUID());
        return r != null && r.dimension().equals(target.level().dimension())
                && target.level().getGameTime() < r.untilTick();
    }

    private static void tickRoots(MinecraftServer server) {
        if (ROOTS.isEmpty()) return;
        for (Map.Entry<UUID, RootState> entry : Set.copyOf(ROOTS.entrySet())) {
            UUID entityId = entry.getKey();
            RootState r = entry.getValue();
            ServerLevel level = server.getLevel(r.dimension());
            if (level == null || level.getGameTime() >= r.untilTick()) {
                ROOTS.remove(entityId, r);
                continue;
            }
            Entity raw = level.getEntity(entityId);
            if (!(raw instanceof LivingEntity living) || !living.isAlive() || living.isRemoved()) {
                ROOTS.remove(entityId, r);
                continue;
            }
            living.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 10, 6, false, false, true));
            double vy = r.lockJump() ? Math.min(0.0, living.getDeltaMovement().y) : living.getDeltaMovement().y;
            if (living instanceof Mob mob) {
                mob.getNavigation().stop();
                mob.setDeltaMovement(0.0, vy, 0.0);
                mob.needsSync = true;
            } else if (living instanceof ServerPlayer sp) {
                double dx = sp.getX() - r.x();
                double dz = sp.getZ() - r.z();
                if (dx * dx + dz * dz > 0.0025) {
                    sp.teleportTo(r.x(), sp.getY(), r.z());
                }
                T3Combat.pushEntity(sp, new Vec3(0.0, vy, 0.0));
            }
        }
    }

    // ------------------------------------------------------------------ right-click: 빙하 쇄도 + 서리 장막

    /** Temporary interpretation: one right-click triggers both cascading ground ice spikes and the forward frost wall. */
    private static boolean glacierSurgeAndWall(ServerPlayer player) {
        ServerLevel level = player.level();
        Vec3 origin = player.position();
        Vec3 forward = T3Combat.flatFacing(player);
        Vec3 right = new Vec3(-forward.z, 0.0, forward.x);

        // Part 1: cascading ground-following ice spikes (no blocks placed).
        Set<UUID> hit = new HashSet<>();
        T3Scheduler.repeat(player, 0, Tuning.SPIKE_STEP_INTERVAL, step -> {
            Vec3 rawPos = origin.add(forward.scale((step + 1) * Tuning.SPIKE_STEP_SPACING));
            Vec3 ground = T3Combat.groundBelow(level, rawPos, 3, 4);
            Vec3 at = ground != null ? ground : rawPos;
            double progress = (step + 1) / (double) Tuning.SPIKE_STEPS;
            VfxCues.playLine(level, VfxCues.Cue.T3_FROST_SPIKE, at, at.add(0.0, 2.4, 0.0),
                    Tuning.SPIKE_HIT_RADIUS, progress);
            Sounds.spikeErupt(level, at);

            AABB spikeBox = new AABB(at.x - Tuning.SPIKE_HIT_RADIUS, at.y - 0.5, at.z - Tuning.SPIKE_HIT_RADIUS,
                    at.x + Tuning.SPIKE_HIT_RADIUS, at.y + 3.0, at.z + Tuning.SPIKE_HIT_RADIUS);
            for (LivingEntity enemy : T3Combat.enemiesIn(player, spikeBox)) {
                if (!hit.add(enemy.getUUID())) continue;
                T3Combat.hit(player, enemy, Tuning.SPIKE_DAMAGE);
                applyChill(enemy, Tuning.CHILL_DURATION_TICKS, Tuning.CHILL_SLOWNESS_LEVEL);
                T3Combat.pushEntity(enemy, new Vec3(0.0, Tuning.SPIKE_LAUNCH_Y, 0.0));
                applyRoot(enemy, Tuning.SPIKE_ROOT_TICKS, false);
                addStacks(player, Tuning.SPIKE_STACK_PER_HIT);
            }
            return step + 1 < Tuning.SPIKE_STEPS;
        });

        // Part 2: forward frost wall blocking enemy/unowned projectiles (caster/ally projectiles pass through).
        Vec3 wallCenter = origin.add(forward.scale(Tuning.WALL_FORWARD));
        WallState wall = new WallState(level.dimension(), wallCenter, forward, right,
                level.getGameTime() + Tuning.WALL_DURATION_TICKS);
        UUID ownerId = player.getUUID();
        WALLS.put(ownerId, wall);
        Sounds.wallForm(level, wallCenter);
        Vec3 leftEdge = wallCenter.subtract(right.scale(Tuning.WALL_HALF_WIDTH));
        Vec3 rightEdge = wallCenter.add(right.scale(Tuning.WALL_HALF_WIDTH));
        AABB wallAabb = new AABB(
                wallCenter.x - Tuning.WALL_HALF_WIDTH - Tuning.WALL_HALF_THICKNESS, wallCenter.y - 0.5,
                wallCenter.z - Tuning.WALL_HALF_WIDTH - Tuning.WALL_HALF_THICKNESS,
                wallCenter.x + Tuning.WALL_HALF_WIDTH + Tuning.WALL_HALF_THICKNESS, wallCenter.y + Tuning.WALL_HEIGHT + 0.5,
                wallCenter.z + Tuning.WALL_HALF_WIDTH + Tuning.WALL_HALF_THICKNESS);

        T3Scheduler.repeat(player, 0, 1, tick -> {
            if (WALLS.get(ownerId) != wall) return false;
            double progress = tick / (double) Tuning.WALL_DURATION_TICKS;
            if (tick % 3 == 0) {
                VfxCues.playLine(level, VfxCues.Cue.T3_FROST_WALL, leftEdge, rightEdge, Tuning.WALL_HEIGHT, progress);
            }
            for (Projectile projectile : level.getEntitiesOfClass(Projectile.class, wallAabb, Entity::isAlive)) {
                if (!intersectsWall(wall, projectile)) continue;
                if (shouldBlockProjectile(player, projectile)) {
                    Vec3 p = projectile.position();
                    VfxCues.play(level, VfxCues.Cue.T3_FROST_WALL_BLOCK, p, 0.8, 1.0);
                    Sounds.wallBlock(level, p);
                    projectile.discard();
                }
            }
            return tick + 1 < Tuning.WALL_DURATION_TICKS;
        }, () -> WALLS.remove(ownerId, wall));

        return true;
    }

    private static boolean intersectsWall(WallState wall, Projectile projectile) {
        Vec3 pos = projectile.position();
        Vec3 next = pos.add(projectile.getDeltaMovement());
        return pointInWall(wall, pos) || pointInWall(wall, next) || pointInWall(wall, pos.lerp(next, 0.5));
    }

    private static boolean pointInWall(WallState wall, Vec3 p) {
        double dy = p.y - wall.center().y;
        if (dy < -0.4 || dy > Tuning.WALL_HEIGHT + 0.4) return false;
        Vec3 rel = p.subtract(wall.center());
        double along = Math.abs(rel.x * wall.forward().x + rel.z * wall.forward().z);
        double across = Math.abs(rel.x * wall.right().x + rel.z * wall.right().z);
        return along <= Tuning.WALL_HALF_THICKNESS && across <= Tuning.WALL_HALF_WIDTH;
    }

    /** Blocks projectiles owned by an enemy or with no owner; allows caster's own and allied projectiles through. */
    private static boolean shouldBlockProjectile(ServerPlayer caster, Projectile projectile) {
        Entity owner = projectile.getOwner();
        if (owner == null) return true;
        if (owner == caster) return false;
        if (owner instanceof LivingEntity living) {
            if (T3Combat.isEnemy(caster, living)) return true;
            if (T3Combat.isAlly(caster, living)) return false;
            return true;
        }
        return true;
    }

    public static boolean hasActiveWall(ServerPlayer player) {
        return WALLS.containsKey(player.getUUID());
    }

    // ------------------------------------------------------------------ F: 절대영도: 빙하 결계

    @Override
    public boolean onFKey(ServerPlayer player, ItemStack stack) {
        if (stacks(player) < Tuning.MAX_STACKS) {
            player.sendOverlayMessage(Component.translatable("moreminecrafts.t3.frost.need_max_stacks",
                    stacks(player), Tuning.MAX_STACKS));
            return false;
        }
        return absoluteZero.tryActivate(player, stack) == AbilityActivation.Result.ACTIVATED;
    }

    /** Casts Absolute Zero with explicit radius/duration (package-private seam for focused GameTests). */
    boolean castAbsoluteZero(ServerPlayer player, int radius, int durationTicks) {
        if (stacks(player) < Tuning.MAX_STACKS) return false;
        STACKS.remove(player.getUUID());
        ServerLevel level = player.level();
        FrostDomainManager.createDomain(player, player.blockPosition(), radius, durationTicks);
        Vec3 at = player.position();
        VfxCues.play(level, VfxCues.Cue.T3_FROST_DOMAIN_CAST, at, radius, 1.0);
        Sounds.domainCast(level, at);
        syncDomainBuff(player);
        return true;
    }

    /** Synchronizes Absolute Zero caster stat boost and client ice-slip immunity bounds. */
    static void syncDomainBuff(ServerPlayer player) {
        UUID id = player.getUUID();
        FrostDomainData.DomainEntry inside = player.isAlive() ? FrostDomainManager.activeDomainContaining(player) : null;
        if (inside != null) {
            if (DOMAIN_BUFF_ACTIVE.add(id)) {
                applyDomainModifiers(player);
            } else {
                ensureDomainModifiers(player);
            }
            String key = inside.cx + "," + inside.cy + "," + inside.cz + "," + inside.radius;
            if (!key.equals(DOMAIN_CLIENT_KEY.put(id, key))) {
                sendDomainClientSync(player, true, inside.cx, inside.cy, inside.cz, inside.radius);
            }
        } else {
            if (DOMAIN_BUFF_ACTIVE.remove(id)) {
                removeDomainModifiers(player);
            }
            if (DOMAIN_CLIENT_KEY.remove(id) != null) {
                sendDomainClientSync(player, false, 0, 0, 0, 0);
            }
        }
    }

    /** True when {@code player} should ignore ice friction (caster only, inside their own active glacier domain). */
    public static boolean ignoresIceSlip(Player player) {
        if (player.level().isClientSide()) return clientIceSlipBypass.test(player);
        return player instanceof ServerPlayer sp && FrostDomainManager.activeDomainContaining(sp) != null;
    }

    public static boolean isDomainBuffActive(ServerPlayer player) {
        return DOMAIN_BUFF_ACTIVE.contains(player.getUUID());
    }

    private static void applyDomainModifiers(ServerPlayer player) {
        setModifier(player.getAttribute(Attributes.ATTACK_DAMAGE), DOMAIN_DAMAGE_ID, Tuning.DOMAIN_ATTACK_DAMAGE_BONUS);
        setModifier(player.getAttribute(Attributes.ATTACK_SPEED), DOMAIN_ATTACK_SPEED_ID, Tuning.DOMAIN_ATTACK_SPEED_BONUS);
        setModifier(player.getAttribute(Attributes.MOVEMENT_SPEED), DOMAIN_MOVE_SPEED_ID, Tuning.DOMAIN_MOVE_SPEED_BONUS);
    }

    private static void ensureDomainModifiers(ServerPlayer player) {
        AttributeInstance atk = player.getAttribute(Attributes.ATTACK_DAMAGE);
        if (atk != null && atk.getModifier(DOMAIN_DAMAGE_ID) == null) applyDomainModifiers(player);
    }

    private static void setModifier(@Nullable AttributeInstance instance, Identifier id, double amount) {
        if (instance == null) return;
        if (instance.getModifier(id) != null) instance.removeModifier(id);
        instance.addTransientModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    private static void removeDomainModifiers(ServerPlayer player) {
        removeModifier(player.getAttribute(Attributes.ATTACK_DAMAGE), DOMAIN_DAMAGE_ID);
        removeModifier(player.getAttribute(Attributes.ATTACK_SPEED), DOMAIN_ATTACK_SPEED_ID);
        removeModifier(player.getAttribute(Attributes.MOVEMENT_SPEED), DOMAIN_MOVE_SPEED_ID);
    }

    private static void removeModifier(@Nullable AttributeInstance instance, Identifier id) {
        if (instance != null && instance.getModifier(id) != null) instance.removeModifier(id);
    }

    private static void sendDomainClientSync(ServerPlayer player, boolean active, int cx, int cy, int cz, int radius) {
        if (ServerPlayNetworking.canSend(player, FrostDomainClientPayload.TYPE)) {
            ServerPlayNetworking.send(player, new FrostDomainClientPayload(active, cx, cy, cz, radius));
        }
    }

    @Override
    public String describeState(ServerPlayer player) {
        FrostDomainData data = FrostDomainManager.data(player.level());
        return "stacks " + stacks(player) + "/" + Tuning.MAX_STACKS
                + ", wall " + hasActiveWall(player)
                + ", domain buff " + isDomainBuffActive(player)
                + ", level frost domains " + data.activeDomainCount() + " (pending cells " + data.totalPendingCells() + ")"
                + ", surge cd " + surge.remainingTicks(player) + "t"
                + ", absolute_zero cd " + absoluteZero.remainingTicks(player) + "t";
    }
}
