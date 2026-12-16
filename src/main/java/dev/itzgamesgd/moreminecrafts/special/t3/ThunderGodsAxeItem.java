package dev.itzgamesgd.moreminecrafts.special.t3;

import dev.itzgamesgd.moreminecrafts.ability.AbilityActivation;
import dev.itzgamesgd.moreminecrafts.vfx.VfxCues;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * 뇌신의 도끼 (Thunder God's Axe), T3 design §2.4, inheriting the Paper prototype ({@code ThunderAxeListener},
 * {@code special-equipment.yml thunder_gods_axe}): structure and numbers below are Paper's unless marked otherwise.
 * <ul>
 *   <li>Passive 체인 라이트닝: every hit chains to at most 2 nearby enemies. It is separate from the T2 Lightning Sword's
 *       5-hit counter (this weapon never touches {@code ElementalHitProgress}).</li>
 *   <li>Right-click charge 뇌신격: on release, a 5-stage widening fan of lightning walks forward.</li>
 *   <li>F 천뢰폭발: lightning spreads in waves to enemies around, nearest first.</li>
 * </ul>
 * Lightning is visual only (VFX cues); damage is explicit skill damage, as in Paper. No vanilla lightning bolt is spawned.
 */
public final class ThunderGodsAxeItem extends T3WeaponItem {
    public static final String ID = "thunder_gods_axe";

    public static final class Tuning {
        private Tuning() {}
        public static final float ATTACK_DAMAGE_BASELINE = 6.0F; // PROVISIONAL (설계서 수치 없음): netherite axe material → 11
        public static final float ATTACK_SPEED_BASELINE = -3.0F; // PROVISIONAL (설계서 수치 없음): 1.0 attacks/s

        public static final int CHAIN_MAX_JUMPS = 2;             // 설계서 §2.4: at most 2 chains
        public static final double CHAIN_RADIUS = 5.0;           // Paper chain-lightning radius 5.0
        public static final float CHAIN_DAMAGE = 3.0F;           // Paper chain-lightning damage 3.0
        public static final double CHAIN_FALLOFF = 0.75;         // Paper chain-lightning damage-falloff 0.75
        public static final int CHAIN_STEP_TICKS = 2;            // Paper chain timer period 2 ticks
        public static final boolean CHAIN_NEEDS_FULL_STRENGTH = true; // PROVISIONAL (설계서 수치 없음): spam clicks do not chain

        public static final int STRIKE_FULL_CHARGE = 20;         // Paper thunder-god-strike full-charge-ticks 20
        public static final int STRIKE_COOLDOWN = 240;           // Paper thunder-god-strike cooldown-ticks 240
        public static final float STRIKE_DAMAGE = 6.0F;          // Paper damage 6.0
        public static final int STRIKE_WAVES = 5;                // 설계서 §2.4 / Paper wave-count 5
        public static final int STRIKE_LANES = 5;                // Paper direction-count 5
        public static final int STRIKE_WAVE_INTERVAL = 4;        // Paper wave-interval-ticks 4
        public static final double STRIKE_FIRST_DISTANCE = 2.0;  // Paper first-distance 2.0
        public static final double STRIKE_DISTANCE_STEP = 4.0;   // Paper distance-step 4.0
        public static final double STRIKE_FAN_DEGREES = 50.0;    // Paper fan-angle-degrees 50
        public static final double STRIKE_HIT_RADIUS = 1.5;      // Paper hit-radius 1.5
        public static final double STRIKE_HIT_HALF_HEIGHT = 2.25; // Paper nearby-entity box half height 2.25
        public static final double STRIKE_BOLT_HEIGHT = 24.0;    // Paper vertical-lightning-height 24
        public static final boolean STRIKE_REPEAT_ACROSS_WAVES = false; // Paper allow-repeat-across-waves false

        public static final int BURST_COOLDOWN = 400;            // Paper heavenly-thunder-burst cooldown-ticks 400
        public static final double BURST_RADIUS = 12.0;          // Paper radius 12
        public static final float BURST_DAMAGE = 5.0F;           // Paper damage 5
        public static final int BURST_TARGETS_PER_WAVE = 4;      // Paper targets-per-wave 4
        public static final int BURST_WAVE_INTERVAL = 4;         // Paper wave-interval-ticks 4
        public static final int BURST_MAX_TARGETS = 16;          // Paper maximum-targets 16
        public static final int BURST_MAX_WAVES = 4;             // Paper maximum-waves 4
    }

    private final T3Ability strike = T3Ability.of(ID, "thunder_god_strike", Tuning.STRIKE_COOLDOWN, (player, stack) -> {
        thunderGodStrike(player);
        return true;
    });
    private final T3Ability burst = T3Ability.of(ID, "heavenly_thunder_burst", Tuning.BURST_COOLDOWN,
            (player, stack) -> heavenlyBurst(player));

    public ThunderGodsAxeItem(Properties properties) {
        super(properties);
    }

    @Override public String weaponId() { return ID; }
    @Override public Set<T3Skill> skills() { return EnumSet.of(T3Skill.PASSIVE, T3Skill.CHARGE, T3Skill.F); }
    @Override protected T3Ability charge() { return strike; }
    @Override protected int fullChargeTicks() { return Tuning.STRIKE_FULL_CHARGE; }
    @Override protected VfxCues.Cue chargeCue() { return VfxCues.Cue.T3_THUNDER_CHARGE; }
    public T3Ability strikeAbility() { return strike; }
    public T3Ability burstAbility() { return burst; }

    // ------------------------------------------------------------------ passive: 체인 라이트닝

    @Override
    public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (attacker instanceof ServerPlayer player
                && (!Tuning.CHAIN_NEEDS_FULL_STRENGTH || T3AttackContext.current().fullStrength())) {
            chainLightning(player, target);
        }
        super.hurtEnemy(stack, target, attacker);
    }

    /** The chain route from {@code origin}: greedy nearest unvisited enemy, at most {@link Tuning#CHAIN_MAX_JUMPS}. */
    public static List<LivingEntity> chainRoute(ServerPlayer owner, LivingEntity origin) {
        List<LivingEntity> route = new ArrayList<>();
        Set<LivingEntity> visited = new HashSet<>();
        visited.add(origin);
        LivingEntity cursor = origin;
        while (route.size() < Tuning.CHAIN_MAX_JUMPS) {
            Vec3 from = cursor.position();
            LivingEntity next = T3Combat.enemiesNear(owner, from, Tuning.CHAIN_RADIUS).stream()
                    .filter(e -> !visited.contains(e)).findFirst().orElse(null);
            if (next == null) break;
            visited.add(next);
            route.add(next);
            cursor = next;
        }
        return route;
    }

    private static void chainLightning(ServerPlayer player, LivingEntity origin) {
        List<LivingEntity> route = chainRoute(player, origin);
        if (route.isEmpty()) return;
        ServerLevel level = player.level();
        level.playSound(null, origin.getX(), origin.getY(), origin.getZ(), SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.6F, 1.6F);
        Vec3[] source = {mid(origin)};
        T3Scheduler.repeat(player, 0, Tuning.CHAIN_STEP_TICKS, i -> {
            LivingEntity target = route.get(i);
            if (T3Combat.isEnemy(player, target)) {
                Vec3 end = mid(target);
                VfxCues.playLine(level, VfxCues.Cue.T3_THUNDER_CHAIN, source[0], end, 0.3, (i + 1) / (double) route.size());
                T3Combat.hit(player, target, (float) (Tuning.CHAIN_DAMAGE * Math.pow(Tuning.CHAIN_FALLOFF, i)));
                source[0] = end;
            }
            return i + 1 < route.size();
        });
    }

    private static Vec3 mid(LivingEntity e) {
        return e.position().add(0, e.getBbHeight() * 0.55, 0);
    }

    @Override
    protected boolean forcePassive(ServerPlayer player, ItemStack stack, @Nullable Vec3 at) {
        LivingEntity target = T3Combat.nearestEnemy(player, aimPoint(player), 16.0);
        if (target == null) return false;
        chainLightning(player, target);
        return true;
    }

    // ------------------------------------------------------------------ charge: 뇌신격

    /** Strike points of wave {@code wave} (1-based): wave 1 is one central point, later waves are 5 widening lanes. */
    public static List<Vec3> fan(int wave, Vec3 base, Vec3 facing) {
        if (wave < 1 || wave > Tuning.STRIKE_WAVES) return List.of();
        double distance = Tuning.STRIKE_FIRST_DISTANCE + (wave - 1) * Tuning.STRIKE_DISTANCE_STEP;
        if (wave == 1) return List.of(base.add(facing.scale(distance)));
        List<Vec3> points = new ArrayList<>(Tuning.STRIKE_LANES);
        for (int lane = 0; lane < Tuning.STRIKE_LANES; lane++) {
            double fraction = (lane - (Tuning.STRIKE_LANES - 1) / 2.0) / ((Tuning.STRIKE_LANES - 1) / 2.0);
            points.add(base.add(facing.yRot((float) Math.toRadians(Tuning.STRIKE_FAN_DEGREES * fraction)).scale(distance)));
        }
        return points;
    }

    private static void thunderGodStrike(ServerPlayer player) {
        ServerLevel level = player.level();
        Vec3 base = player.position();
        Vec3 facing = T3Combat.flatFacing(player);
        Set<LivingEntity> castHits = new HashSet<>();
        level.playSound(null, base.x, base.y, base.z, SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 1.0F, 1.2F);
        int lastTick = (Tuning.STRIKE_WAVES - 1) * Tuning.STRIKE_WAVE_INTERVAL;
        T3Scheduler.repeat(player, 0, 1, tick -> {
            if (tick % Tuning.STRIKE_WAVE_INTERVAL == 0) strikeWave(player, base, facing, tick / Tuning.STRIKE_WAVE_INTERVAL + 1, castHits);
            double front = Math.min(Tuning.STRIKE_FIRST_DISTANCE + (Tuning.STRIKE_WAVES - 1) * Tuning.STRIKE_DISTANCE_STEP,
                    Tuning.STRIKE_FIRST_DISTANCE + Tuning.STRIKE_DISTANCE_STEP * tick / (double) Tuning.STRIKE_WAVE_INTERVAL);
            if (tick % 2 == 0) VfxCues.play(level, VfxCues.Cue.T3_THUNDER_STRIKE_FRONT, base, front, tick / (double) lastTick);
            return tick < lastTick;
        });
    }

    private static void strikeWave(ServerPlayer player, Vec3 base, Vec3 facing, int wave, Set<LivingEntity> castHits) {
        ServerLevel level = player.level();
        Set<LivingEntity> waveHits = new HashSet<>();
        for (Vec3 point : fan(wave, base, facing)) {
            Vec3 ground = T3Combat.groundBelow(level, point, 2, 3);
            Vec3 strikeAt = ground != null ? ground : point;
            VfxCues.playLine(level, VfxCues.Cue.T3_THUNDER_STRIKE_BOLT, strikeAt.add(0, Tuning.STRIKE_BOLT_HEIGHT, 0), strikeAt,
                    Tuning.STRIKE_HIT_RADIUS, wave / (double) Tuning.STRIKE_WAVES);
            AABB box = AABB.ofSize(strikeAt, Tuning.STRIKE_HIT_RADIUS * 2, Tuning.STRIKE_HIT_HALF_HEIGHT * 2, Tuning.STRIKE_HIT_RADIUS * 2);
            for (LivingEntity e : T3Combat.enemiesIn(player, box)) {
                if (!waveHits.add(e) || (!Tuning.STRIKE_REPEAT_ACROSS_WAVES && !castHits.add(e))) continue;
                T3Combat.hit(player, e, Tuning.STRIKE_DAMAGE);
            }
        }
        level.playSound(null, base.x, base.y, base.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.8F, 1.0F + wave * 0.1F);
    }

    // ------------------------------------------------------------------ F: 천뢰폭발

    @Override
    public boolean onFKey(ServerPlayer player, ItemStack stack) {
        return burst.tryActivate(player, stack) == AbilityActivation.Result.ACTIVATED;
    }

    /** Distance-ordered waves of targets (Paper {@code ThunderAxeMath.distanceWaves}). */
    public static List<List<LivingEntity>> burstWaves(ServerPlayer player, Vec3 centre) {
        List<LivingEntity> sorted = T3Combat.enemiesNear(player, centre, Tuning.BURST_RADIUS).stream()
                .sorted(Comparator.comparingDouble(e -> e.position().distanceToSqr(centre)))
                .limit(Tuning.BURST_MAX_TARGETS).toList();
        List<List<LivingEntity>> waves = new ArrayList<>();
        for (int i = 0; i < sorted.size() && waves.size() < Tuning.BURST_MAX_WAVES; i += Tuning.BURST_TARGETS_PER_WAVE)
            waves.add(List.copyOf(sorted.subList(i, Math.min(sorted.size(), i + Tuning.BURST_TARGETS_PER_WAVE))));
        return waves;
    }

    private static boolean heavenlyBurst(ServerPlayer player) {
        ServerLevel level = player.level();
        Vec3 centre = player.position();
        List<List<LivingEntity>> waves = burstWaves(player, centre);
        VfxCues.play(level, VfxCues.Cue.T3_THUNDER_BURST_CAST, centre, Tuning.BURST_RADIUS, 1.0);
        level.playSound(null, centre.x, centre.y, centre.z, SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 1.1F, 0.85F);
        if (waves.isEmpty()) return true; // the burst still goes off (and cools down) with nobody around, as in Paper
        double r2 = Tuning.BURST_RADIUS * Tuning.BURST_RADIUS;
        T3Scheduler.repeat(player, 0, Tuning.BURST_WAVE_INTERVAL, w -> {
            for (LivingEntity target : waves.get(w)) {
                if (!T3Combat.isEnemy(player, target) || target.position().distanceToSqr(centre) > r2) continue;
                VfxCues.playLine(level, VfxCues.Cue.T3_THUNDER_BURST_BOLT, centre.add(0, 1, 0), mid(target), 0.3,
                        (w + 1) / (double) waves.size());
                T3Combat.hit(player, target, Tuning.BURST_DAMAGE);
            }
            return w + 1 < waves.size();
        });
        return true;
    }

    @Override
    public String describeState(ServerPlayer player) {
        return "thunder_god_strike cd " + strike.remainingTicks(player) + "t, heavenly_thunder_burst cd "
                + burst.remainingTicks(player) + "t, running tasks " + T3Scheduler.activeFor(player);
    }
}
