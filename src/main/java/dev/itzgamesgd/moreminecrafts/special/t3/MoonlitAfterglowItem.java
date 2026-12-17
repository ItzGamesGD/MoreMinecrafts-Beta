package dev.itzgamesgd.moreminecrafts.special.t3;

import dev.itzgamesgd.moreminecrafts.ability.AbilityActivation;
import dev.itzgamesgd.moreminecrafts.network.MoonlitNightSkyPayload;
import dev.itzgamesgd.moreminecrafts.vfx.VfxCues;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * 월야잔광 (Moonlit Afterglow), T3 design §2.6. Passive numbers follow the Paper prototype
 * ({@code MoonlitAfterglowListener}, {@code special-equipment.yml moonlit_afterglow}: {@code passive}, {@code yugwang}).
 * <ul>
 *   <li>Passive 여광 &amp; 잔광: fast attacks; each hit is followed a moment later by a moonlight afterimage slash, gives a
 *       short damage reduction and a short step in the movement direction.</li>
 *   <li>Shift+Jump 월야 강하: a high rise (night sky on the caster's client only), a re-jump dives toward where the
 *       caster looks and slides on; 1 s after landing moonlight slashes cross the landing point from several directions,
 *       piercing every enemy on their path.</li>
 *   <li>F 만월의 부메랑 참격: 16 crescent slashes fly out in 8 directions, home in on enemies within 15 like boomerangs,
 *       hit up to 3 times each (the same enemy may be hit again) and return to the caster, healing 1 % of their damage.</li>
 * </ul>
 * Slashes, the afterimage and the sky are VFX cues; every hit is decided on the server.
 */
public final class MoonlitAfterglowItem extends T3WeaponItem {
    public static final String ID = "moonlit_afterglow";

    /** All Moonlit Afterglow numbers. Sources: the design (§2.6), the Paper prototype, or PROVISIONAL. */
    public static final class Tuning {
        private Tuning() {}
        public static final float ATTACK_DAMAGE_BASELINE = 2.0F; // PROVISIONAL (설계서 수치 없음): netherite sword material → 7
        public static final float ATTACK_SPEED_BASELINE = -1.5F; // PROVISIONAL (설계서 "빠른 공격 속도"): 2.5/s (Paper 6.4/s, no Paper damage)

        public static final int AFTERGLOW_DELAY = 4;             // PROVISIONAL (설계서 "짧은 시간차", 수치 없음)
        public static final float AFTERGLOW_DAMAGE = 1.5F;       // Paper passive additional-damage 1.5
        public static final float MITIGATION = 0.30F;            // Paper passive damage-reduction 0.30
        public static final int MITIGATION_TICKS = 3;            // Paper passive mitigation-duration-ticks 3
        public static final double STEP_DISTANCE = 2.4;          // Paper yugwang distance 2.4
        public static final int STEP_COOLDOWN = 60;              // Paper yugwang cooldown-seconds 3

        public static final int DESCENT_COOLDOWN = 160;          // PROVISIONAL (설계서 수치 없음): 8 s
        public static final double RISE_VELOCITY = 1.6;          // PROVISIONAL (설계서 "크게 떠오름"): about 13 blocks
        public static final int REJUMP_WINDOW = 60;              // PROVISIONAL: 3 s to re-jump, then the descent ends
        public static final int MAX_FALL_GUARD = 200;            // PROVISIONAL: fall guard ends 10 s after the cast at the latest
        public static final double DIVE_SPEED = 2.4;             // PROVISIONAL (설계서 수치 없음)
        public static final double DIVE_MIN_DOWN = 0.6;          // PROVISIONAL: the dive always points at least this far down
        public static final int DIVE_MAX_TICKS = 60;             // PROVISIONAL: lands anyway after 3 s of diving
        public static final double SLIDE_SPEED = 1.3;            // PROVISIONAL (설계서 "더 미끄러짐", 수치 없음): ~5 blocks
        public static final int SLASH_DELAY = 20;                // 설계서 §2.6: 1 s after the landing
        public static final int SLASH_COUNT = 6;                 // PROVISIONAL (설계서 "여러 방향"): 6 lines, 30° apart
        public static final double SLASH_LENGTH = 12.0;          // PROVISIONAL: each line crosses the landing point, 6 each side
        public static final double SLASH_HIT_RADIUS = 1.25;      // PROVISIONAL
        public static final int SLASH_TRAVEL = 4;                // PROVISIONAL: ticks a slash takes to cross
        public static final float SLASH_DAMAGE = 6.0F;           // PROVISIONAL (설계서 수치 없음)

        public static final int BOOMERANG_COOLDOWN = 480;        // PROVISIONAL (설계서 수치 없음; = Paper moon-shadow F 24 s)
        public static final int BOOMERANG_DIRECTIONS = 8;        // 설계서 §2.6: 8 directions
        public static final int BOOMERANG_PER_DIRECTION = 2;     // 설계서 §2.6: 16 or more slashes → 2 per direction
        public static final int BOOMERANG_SECOND_DELAY = 4;      // PROVISIONAL: the second slash of a direction leaves 4 t later
        public static final double BOOMERANG_RADIUS = 15.0;      // 설계서 §2.6: enemies within 15
        public static final int BOOMERANG_MAX_HITS = 3;          // 설계서 §2.6: at most 3 hits, repeats allowed
        public static final float BOOMERANG_HEAL = 0.01F;        // 설계서 §2.6: 1 % of each slash's damage
        public static final float BOOMERANG_DAMAGE = 1.5F;       // PROVISIONAL (설계서 수치 없음)
        public static final int BOOMERANG_OUT_TICKS = 6;         // PROVISIONAL: fly straight out first
        public static final double BOOMERANG_OUT_SPEED = 1.0;    // PROVISIONAL
        public static final double BOOMERANG_SPEED = 1.2;        // PROVISIONAL: homing speed per tick
        public static final double BOOMERANG_TURN = 0.35;        // PROVISIONAL: how fast a slash turns toward its target
        public static final double BOOMERANG_HIT_RADIUS = 1.2;   // PROVISIONAL
        public static final int BOOMERANG_PASS_TICKS = 3;        // PROVISIONAL: flies past a hit target before turning back
        public static final double BOOMERANG_RETURN_SPEED = 1.6; // PROVISIONAL
        public static final double BOOMERANG_ABSORB_RADIUS = 1.5; // PROVISIONAL
        public static final int BOOMERANG_MAX_LIFE = 140;        // PROVISIONAL: absorbed anyway after 7 s
    }

    private final T3Ability step = T3Ability.of(ID, "afterglow_step", Tuning.STEP_COOLDOWN, (player, stack) -> {
        afterglowStep(player);
        return true;
    });
    private final T3Ability descent = T3Ability.of(ID, "moonlit_descent", Tuning.DESCENT_COOLDOWN, (player, stack) -> {
        startDescent(player);
        return true;
    });
    private final T3Ability boomerang = T3Ability.of(ID, "full_moon_boomerang", Tuning.BOOMERANG_COOLDOWN,
            (player, stack) -> fullMoonBoomerang(player));

    /** Game time until which each player's incoming damage is reduced (in memory only). */
    private static final Map<UUID, Long> MITIGATED_UNTIL = new ConcurrentHashMap<>();
    /** Running descents by caster. */
    private static final Map<UUID, Descent> DESCENTS = new ConcurrentHashMap<>();

    public enum DescentPhase { RISING, DIVING, LANDED }

    private static final class Descent {
        DescentPhase phase = DescentPhase.RISING;
        int phaseStart;
        Vec3 diveDirection = Vec3.ZERO;
        boolean diveRequested;
        long lastStep;
    }

    /** The player's running descent; a descent whose task was stopped (caster left, died, changed dimension) is dropped. */
    private static @Nullable Descent running(ServerPlayer player) {
        Descent d = DESCENTS.get(player.getUUID());
        if (d != null && player.level().getGameTime() - d.lastStep > 2) {
            DESCENTS.remove(player.getUUID(), d);
            return null;
        }
        return d;
    }

    public MoonlitAfterglowItem(Properties properties) {
        super(properties);
    }

    @Override public String weaponId() { return ID; }
    @Override public Set<T3Skill> skills() { return EnumSet.of(T3Skill.PASSIVE, T3Skill.SPECIAL, T3Skill.F); }
    public T3Ability stepAbility() { return step; }
    public T3Ability descentAbility() { return descent; }
    public T3Ability boomerangAbility() { return boomerang; }

    // ------------------------------------------------------------------ passive: 여광 & 잔광

    @Override
    public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        // Sweep targets also pass through hurtEnemy; only the struck target triggers the passive (Paper: no sweep).
        if (attacker instanceof ServerPlayer player && T3AttackContext.current().isMainTarget(target)) afterglow(player, stack, target);
        super.hurtEnemy(stack, target, attacker);
    }

    private void afterglow(ServerPlayer player, ItemStack stack, LivingEntity target) {
        ServerLevel level = player.level();
        MITIGATED_UNTIL.put(player.getUUID(), level.getGameTime() + Tuning.MITIGATION_TICKS);
        T3Scheduler.later(player, Tuning.AFTERGLOW_DELAY, () -> {
            if (!target.isAlive() || target.level() != level || !T3Combat.isEnemy(player, target)) return;
            T3Combat.hit(player, target, Tuning.AFTERGLOW_DAMAGE);
            Vec3 c = target.position().add(0, target.getBbHeight() * 0.6, 0);
            Vec3 across = T3Combat.flatFacing(player).yRot((float) (Math.PI / 2)).scale(target.getBbWidth() + 0.6);
            VfxCues.playLine(level, VfxCues.Cue.T3_MOONLIT_AFTERGLOW_SLASH, c.subtract(across).add(0, 0.5, 0),
                    c.add(across).subtract(0, 0.5, 0), 0.4, 1.0);
            level.playSound(null, c.x, c.y, c.z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.6F, 1.6F);
        });
        if (step.ready(player)) step.tryActivate(player, stack);
    }

    /** Incoming-damage multiplier of {@code player} (Paper: −30 % for 3 ticks after each Moonlit hit). */
    public static float incomingDamageMultiplier(ServerPlayer player) {
        Long until = MITIGATED_UNTIL.get(player.getUUID());
        if (until == null) return 1.0F;
        if (player.level().getGameTime() >= until) {
            MITIGATED_UNTIL.remove(player.getUUID());
            return 1.0F;
        }
        return 1.0F - Tuning.MITIGATION;
    }

    /** Short collision-clamped step in the movement direction (facing when standing still); keeps the player's velocity. */
    private static void afterglowStep(ServerPlayer player) {
        Vec3 dir = stepDirection(player);
        ServerLevel level = player.level();
        Vec3 start = player.position();
        Vec3 safe = start;
        for (double d = 0.2; d <= Tuning.STEP_DISTANCE + 1.0E-6; d += 0.2) {
            Vec3 offset = dir.scale(Math.min(d, Tuning.STEP_DISTANCE));
            if (!level.noCollision(player, player.getBoundingBox().move(offset))) break;
            safe = start.add(offset);
        }
        if (safe.distanceToSqr(start) < 1.0E-3) return;
        player.teleportTo(safe.x, safe.y, safe.z);
        VfxCues.playLine(level, VfxCues.Cue.T3_MOONLIT_STEP, start.add(0, 1, 0), safe.add(0, 1, 0), 0.3, 1.0);
    }

    /** WASD direction relative to the camera (Paper {@code MoonlitAfterglowMath.movementDirection}), else facing. */
    static Vec3 stepDirection(ServerPlayer player) {
        Vec3 facing = T3Combat.flatFacing(player);
        Vec3 right = new Vec3(-facing.z, 0, facing.x);
        Input input = player.getLastClientInput();
        double along = (input.forward() ? 1 : 0) - (input.backward() ? 1 : 0);
        double side = (input.right() ? 1 : 0) - (input.left() ? 1 : 0);
        Vec3 dir = facing.scale(along).add(right.scale(side));
        return dir.lengthSqr() < 1.0E-8 ? facing : dir.normalize();
    }

    @Override
    protected boolean forcePassive(ServerPlayer player, ItemStack stack, @Nullable Vec3 at) {
        LivingEntity target = T3Combat.nearestEnemy(player, aimPoint(player), 16.0);
        if (target == null) return false;
        afterglow(player, stack, target);
        return true;
    }

    // ------------------------------------------------------------------ Shift+Jump: 월야 강하

    /** Current descent phase of {@code player}, or null (tests, {@code /mmt3 state}). */
    public static @Nullable DescentPhase descentPhase(ServerPlayer player) {
        Descent d = running(player);
        return d == null ? null : d.phase;
    }

    /**
     * A jump-key press with this weapon in the main hand: a re-jump while rising starts the dive, any jump during the
     * descent is taken, Shift+Jump starts a descent. Every other jump is left to the usual jump handlers.
     */
    public boolean onJump(ServerPlayer player, ItemStack stack) {
        Descent running = running(player);
        if (running != null) {
            if (running.phase == DescentPhase.RISING) running.diveRequested = true;
            return true;
        }
        if (!player.isShiftKeyDown() && !player.getLastClientInput().shift()) return false;
        descent.tryActivate(player, stack);
        return true;
    }

    private static void sky(ServerPlayer player, int ticks) {
        if (ServerPlayNetworking.canSend(player, MoonlitNightSkyPayload.TYPE))
            ServerPlayNetworking.send(player, new MoonlitNightSkyPayload(ticks));
    }

    private static void push(ServerPlayer player, Vec3 velocity) {
        player.setDeltaMovement(velocity);
        player.needsSync = true;
        player.connection.send(new ClientboundSetEntityMotionPacket(player));
    }

    private static void startDescent(ServerPlayer player) {
        ServerLevel level = player.level();
        Descent d = new Descent();
        d.lastStep = level.getGameTime();
        DESCENTS.put(player.getUUID(), d);
        Vec3 launch = player.position();
        // Vanilla wind-charge rule: height gained by the descent never counts as fall damage.
        player.setIgnoreFallDamageFromCurrentImpulse(true, launch);
        push(player, new Vec3(player.getDeltaMovement().x, Tuning.RISE_VELOCITY, player.getDeltaMovement().z));
        sky(player, Tuning.REJUMP_WINDOW + Tuning.DIVE_MAX_TICKS + Tuning.SLASH_DELAY + Tuning.SLASH_TRAVEL);
        VfxCues.play(level, VfxCues.Cue.T3_MOONLIT_DESCENT_RISE, launch, 1.5, 0.0);
        level.playSound(null, launch.x, launch.y, launch.z, SoundEvents.BREEZE_JUMP, SoundSource.PLAYERS, 1.0F, 1.2F);
        T3Scheduler.repeat(player, 1, 1, tick -> {
            if (DESCENTS.get(player.getUUID()) != d) return false;
            d.lastStep = level.getGameTime();
            player.applyPostImpulseGraceTime(5);
            int inPhase = tick - d.phaseStart;
            switch (d.phase) {
                case RISING -> {
                    if (d.diveRequested) {
                        Vec3 look = player.getLookAngle();
                        Vec3 dir = new Vec3(look.x, Math.min(look.y, -Tuning.DIVE_MIN_DOWN), look.z).normalize();
                        d.diveDirection = dir;
                        d.phase = DescentPhase.DIVING;
                        d.phaseStart = tick;
                        push(player, dir.scale(Tuning.DIVE_SPEED));
                        VfxCues.playLine(level, VfxCues.Cue.T3_MOONLIT_DESCENT_DIVE, player.position(),
                                player.position().add(dir.scale(4.0)), 0.6, 0.0);
                        return true;
                    }
                    if (tick % 4 == 0) VfxCues.play(level, VfxCues.Cue.T3_MOONLIT_DESCENT_RISE, player.position(), 1.5,
                            Math.min(1.0, tick / (double) Tuning.REJUMP_WINDOW));
                    if (inPhase < Tuning.REJUMP_WINDOW) return true;
                    // No re-jump in time: the descent ends; the fall guard stays until the caster lands.
                    DESCENTS.remove(player.getUUID(), d);
                    sky(player, 0);
                    guardUntilLanding(player);
                    return false;
                }
                case DIVING -> {
                    if (tick % 2 == 0) VfxCues.playLine(level, VfxCues.Cue.T3_MOONLIT_DESCENT_DIVE, player.position(),
                            player.position().subtract(d.diveDirection.scale(3.0)), 0.6,
                            Math.min(1.0, inPhase / (double) Tuning.DIVE_MAX_TICKS));
                    boolean landed = inPhase >= 1 && (player.onGround() || player.isInWater());
                    if (!landed && inPhase < Tuning.DIVE_MAX_TICKS) return true;
                    d.phase = DescentPhase.LANDED;
                    d.phaseStart = tick;
                    Vec3 flat = new Vec3(d.diveDirection.x, 0, d.diveDirection.z);
                    Vec3 slide = flat.lengthSqr() < 1.0E-6 ? Vec3.ZERO : flat.normalize().scale(Tuning.SLIDE_SPEED);
                    push(player, new Vec3(slide.x, 0.0, slide.z));
                    Vec3 centre = player.position();
                    VfxCues.play(level, VfxCues.Cue.T3_MOONLIT_DESCENT_LANDING, centre, Tuning.SLASH_LENGTH / 2.0, 1.0);
                    level.playSound(null, centre.x, centre.y, centre.z, SoundEvents.MACE_SMASH_GROUND, SoundSource.PLAYERS, 1.0F, 1.4F);
                    moonlightSlashes(player, centre, d);
                    return true;
                }
                default -> {
                    // LANDED: keep the guard through the slide; the slashes end the descent.
                    return DESCENTS.get(player.getUUID()) == d && inPhase < Tuning.SLASH_DELAY + Tuning.SLASH_TRAVEL + 2;
                }
            }
        });
    }

    /** After a descent without a dive: keeps fall damage off until the caster lands (or the guard times out). */
    private static void guardUntilLanding(ServerPlayer player) {
        T3Scheduler.repeat(player, 1, 1, tick -> {
            player.applyPostImpulseGraceTime(5);
            return !(tick >= 1 && (player.onGround() || player.isInWater())) && tick < Tuning.MAX_FALL_GUARD;
        });
    }

    /** 1 s after landing, {@link Tuning#SLASH_COUNT} moonlight slashes cross {@code centre}, each piercing every enemy once. */
    private static void moonlightSlashes(ServerPlayer player, Vec3 centre, Descent d) {
        ServerLevel level = player.level();
        Vec3 mid = centre.add(0, 1.0, 0);
        List<Set<UUID>> hitBy = new ArrayList<>();
        for (int i = 0; i < Tuning.SLASH_COUNT; i++) hitBy.add(new HashSet<>());
        T3Scheduler.repeat(player, Tuning.SLASH_DELAY, 1, tick -> {
            double before = tick / (double) Tuning.SLASH_TRAVEL, after = (tick + 1) / (double) Tuning.SLASH_TRAVEL;
            for (int i = 0; i < Tuning.SLASH_COUNT; i++) {
                double a = Math.PI * i / Tuning.SLASH_COUNT;
                Vec3 dir = new Vec3(Math.cos(a), 0, Math.sin(a));
                Vec3 start = mid.add(dir.scale(Tuning.SLASH_LENGTH / 2.0));
                Vec3 from = start.subtract(dir.scale(Tuning.SLASH_LENGTH * before));
                Vec3 to = start.subtract(dir.scale(Tuning.SLASH_LENGTH * after));
                VfxCues.playLine(level, VfxCues.Cue.T3_MOONLIT_DESCENT_SLASH, from, to, Tuning.SLASH_HIT_RADIUS, after);
                for (LivingEntity e : T3Combat.enemiesNear(player, mid, Tuning.SLASH_LENGTH / 2.0 + Tuning.SLASH_HIT_RADIUS + 1.0)) {
                    if (distanceToSegment(e.position().add(0, e.getBbHeight() * 0.5, 0), from, to) <= Tuning.SLASH_HIT_RADIUS
                            + e.getBbWidth() * 0.5 && hitBy.get(i).add(e.getUUID()))
                        T3Combat.hit(player, e, Tuning.SLASH_DAMAGE);
                }
            }
            if (tick + 1 < Tuning.SLASH_TRAVEL) return true;
            level.playSound(null, mid.x, mid.y, mid.z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.2F, 0.8F);
            DESCENTS.remove(player.getUUID(), d);
            sky(player, 0);
            return false;
        });
    }

    static double distanceToSegment(Vec3 p, Vec3 a, Vec3 b) {
        Vec3 ab = b.subtract(a);
        double len2 = ab.lengthSqr();
        double t = len2 < 1.0E-9 ? 0.0 : Math.max(0.0, Math.min(1.0, p.subtract(a).dot(ab) / len2));
        return p.distanceTo(a.add(ab.scale(t)));
    }

    // ------------------------------------------------------------------ F: 만월의 부메랑 참격

    @Override
    public boolean onFKey(ServerPlayer player, ItemStack stack) {
        return boomerang.tryActivate(player, stack) == AbilityActivation.Result.ACTIVATED;
    }

    /** False (no cooldown) when no enemy is within 15. */
    private static boolean fullMoonBoomerang(ServerPlayer player) {
        if (T3Combat.enemiesNear(player, player.position(), Tuning.BOOMERANG_RADIUS).isEmpty()) return false;
        ServerLevel level = player.level();
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.TRIDENT_RIPTIDE_3.value(), SoundSource.PLAYERS, 1.0F, 1.5F);
        float yaw = (float) Math.toRadians(-player.getYRot());
        int index = 0;
        for (int wave = 0; wave < Tuning.BOOMERANG_PER_DIRECTION; wave++) {
            for (int dirIndex = 0; dirIndex < Tuning.BOOMERANG_DIRECTIONS; dirIndex++) {
                Vec3 dir = new Vec3(0, 0, 1).yRot(yaw + (float) (Math.PI * 2 * dirIndex / Tuning.BOOMERANG_DIRECTIONS));
                launchBoomerang(player, dir, index++, wave % 2 == 0 ? 1 : -1, wave * Tuning.BOOMERANG_SECOND_DELAY);
            }
        }
        return true;
    }

    /** Running boomerang slashes of a player (tests, {@code /mmt3 state}). */
    private static final Map<UUID, Integer> BOOMERANGS = new ConcurrentHashMap<>();

    public static int boomerangsInFlight(ServerPlayer player) {
        return BOOMERANGS.getOrDefault(player.getUUID(), 0);
    }

    private static void launchBoomerang(ServerPlayer player, Vec3 outward, int index, int spin, int delay) {
        ServerLevel level = player.level();
        BOOMERANGS.merge(player.getUUID(), 1, Integer::sum);
        final Vec3[] pos = {player.position().add(0, 1.0, 0)};
        final Vec3[] vel = {outward.scale(Tuning.BOOMERANG_OUT_SPEED)};
        final int[] hits = {0};
        final int[] pass = {0};
        final float[] dealt = {0.0F};
        final boolean[] done = {false};
        T3Scheduler.repeat(player, delay, 1, tick -> {
            Vec3 home = player.position().add(0, 1.0, 0);
            Vec3 prev = pos[0];
            boolean returning = hits[0] >= Tuning.BOOMERANG_MAX_HITS || tick >= Tuning.BOOMERANG_MAX_LIFE;
            LivingEntity target = null;
            if (!returning && tick >= Tuning.BOOMERANG_OUT_TICKS) {
                List<LivingEntity> enemies = T3Combat.enemiesNear(player, player.position(), Tuning.BOOMERANG_RADIUS);
                if (enemies.isEmpty()) returning = true;
                else target = enemies.get((index + hits[0]) % enemies.size());
            }
            if (returning) {
                Vec3 to = home.subtract(pos[0]);
                vel[0] = to.lengthSqr() < 1.0E-6 ? Vec3.ZERO : to.normalize().scale(Tuning.BOOMERANG_RETURN_SPEED);
            } else if (target != null && pass[0] <= 0) {
                Vec3 aim = target.position().add(0, target.getBbHeight() * 0.5, 0).subtract(pos[0]);
                // Boomerang curve: blend toward the target with a sideways spin, so slashes circle in rather than fly straight.
                Vec3 side = new Vec3(-aim.z, 0, aim.x).normalize().scale(0.35 * spin);
                Vec3 want = aim.normalize().add(side).normalize().scale(Tuning.BOOMERANG_SPEED);
                vel[0] = vel[0].scale(1.0 - Tuning.BOOMERANG_TURN).add(want.scale(Tuning.BOOMERANG_TURN));
                if (vel[0].lengthSqr() > 1.0E-6) vel[0] = vel[0].normalize().scale(Tuning.BOOMERANG_SPEED);
            }
            if (pass[0] > 0) pass[0]--;
            pos[0] = pos[0].add(vel[0]);
            VfxCues.playLine(level, VfxCues.Cue.T3_MOONLIT_BOOMERANG, prev, pos[0], Tuning.BOOMERANG_HIT_RADIUS,
                    hits[0] / (double) Tuning.BOOMERANG_MAX_HITS);
            if (!returning && target != null && pass[0] <= 0
                    && distanceToSegment(target.position().add(0, target.getBbHeight() * 0.5, 0), prev, pos[0])
                    <= Tuning.BOOMERANG_HIT_RADIUS + target.getBbWidth() * 0.5) {
                float before = target.getHealth() + target.getAbsorptionAmount();
                if (T3Combat.hit(player, target, Tuning.BOOMERANG_DAMAGE)) {
                    dealt[0] += Math.max(0.0F, before - target.getHealth() - target.getAbsorptionAmount());
                    VfxCues.play(level, VfxCues.Cue.T3_MOONLIT_BOOMERANG_HIT, pos[0], Tuning.BOOMERANG_HIT_RADIUS, (hits[0] + 1)
                            / (double) Tuning.BOOMERANG_MAX_HITS);
                }
                hits[0]++;
                pass[0] = Tuning.BOOMERANG_PASS_TICKS;
            }
            if (returning && pos[0].distanceTo(home) <= Tuning.BOOMERANG_ABSORB_RADIUS) {
                if (dealt[0] > 0.0F) player.heal(dealt[0] * Tuning.BOOMERANG_HEAL);
                VfxCues.play(level, VfxCues.Cue.T3_MOONLIT_BOOMERANG_ABSORB, home, Tuning.BOOMERANG_ABSORB_RADIUS, 1.0);
                finish(player, done);
                return false;
            }
            if (tick >= Tuning.BOOMERANG_MAX_LIFE + 40) { // cannot reach the caster (blocked or far): absorbed where it is
                if (dealt[0] > 0.0F) player.heal(dealt[0] * Tuning.BOOMERANG_HEAL);
                finish(player, done);
                return false;
            }
            return true;
        });
    }

    private static void finish(ServerPlayer player, boolean[] done) {
        if (done[0]) return;
        done[0] = true;
        BOOMERANGS.computeIfPresent(player.getUUID(), (k, v) -> v <= 1 ? null : v - 1);
    }

    // ------------------------------------------------------------------ test / command entry

    @Override
    public boolean forceSkill(ServerPlayer player, ItemStack stack, T3Skill skill, @Nullable Vec3 at) {
        if (skill != T3Skill.SPECIAL) return super.forceSkill(player, stack, skill, at);
        // Same path as the real input: first call = Shift+Jump (rise), a call while rising = the re-jump (dive).
        Descent running = running(player);
        if (running != null) {
            if (running.phase != DescentPhase.RISING) return false;
            running.diveRequested = true;
            return true;
        }
        return descent.tryActivate(player, stack) == AbilityActivation.Result.ACTIVATED;
    }

    /** Test seam: forget the player's running descent (its tasks stop on their next tick). */
    static void clearDescent(ServerPlayer player) {
        DESCENTS.remove(player.getUUID());
    }

    @Override
    public String describeState(ServerPlayer player) {
        return "descent " + descentPhase(player) + ", step cd " + step.remainingTicks(player) + "t, moonlit_descent cd "
                + descent.remainingTicks(player) + "t, full_moon_boomerang cd " + boomerang.remainingTicks(player)
                + "t, boomerangs " + boomerangsInFlight(player) + ", running tasks " + T3Scheduler.activeFor(player);
    }
}
