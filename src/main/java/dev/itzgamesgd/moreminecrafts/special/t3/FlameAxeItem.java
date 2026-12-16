package dev.itzgamesgd.moreminecrafts.special.t3;

import dev.itzgamesgd.moreminecrafts.vfx.VfxCues;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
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
 * 화염 도끼 (Flame Axe), T3 design §2.3: heavy fire axe that opens fights and holds ground.
 * <ul>
 *   <li>Passive 지각 분쇄: a jump-critical hit after 10 s without hitting anything splits the ground (splash + burning).</li>
 *   <li>Right-click charge 화염 파도: a fire wave runs forward along the ground, breaks shields, knocks back, leaves embers.</li>
 *   <li>F 분출하는 불기둥: fire pillars erupt under up to 5 random enemies within 10 blocks.</li>
 * </ul>
 * Embers are server-side zones with VFX cues; no fire blocks are placed (owner-approved temporary interpretation).
 */
public final class FlameAxeItem extends T3WeaponItem {
    public static final String ID = "flame_axe";

    /** All Flame Axe numbers. Sources are the design document (§2.3), the Paper prototype, or PROVISIONAL. */
    public static final class Tuning {
        private Tuning() {}
        public static final float ATTACK_DAMAGE_BASELINE = 6.0F; // PROVISIONAL (설계서 수치 없음): netherite axe material → 11 damage
        public static final float ATTACK_SPEED_BASELINE = -3.0F; // PROVISIONAL (설계서 수치 없음): 1.0 attacks/s like a netherite axe

        public static final int GROUND_SPLIT_IDLE_TICKS = 200;     // 설계서 §2.3: no hit within 10 s
        public static final int GROUND_SPLIT_COOLDOWN = 400;       // 설계서 §2.3: cooldown 20 s
        public static final double GROUND_SPLIT_RADIUS = 3.5;      // PROVISIONAL (설계서 수치 없음)
        public static final float GROUND_SPLIT_DAMAGE = 8.0F;      // PROVISIONAL (설계서 수치 없음)
        public static final float GROUND_SPLIT_FIRE_SECONDS = 5.0F; // PROVISIONAL (설계서 수치 없음)

        public static final int WAVE_FULL_CHARGE = 20;             // Paper flame_axe heavy-attack full-charge-ticks 20
        public static final int WAVE_COOLDOWN = 160;               // PROVISIONAL (설계서 수치 없음): 8 s
        public static final int WAVE_LENGTH = 12;                  // PROVISIONAL (설계서 수치 없음): blocks, 1 block per tick
        public static final double WAVE_HALF_WIDTH = 1.75;         // PROVISIONAL (설계서 수치 없음)
        public static final float WAVE_DAMAGE = 10.0F;             // PROVISIONAL (Paper heavy-attack 7, raised for T3)
        public static final float WAVE_FIRE_SECONDS = 4.0F;        // Paper heavy-attack fire-ticks 80
        public static final double WAVE_KNOCKBACK = 0.9;           // PROVISIONAL (Paper heavy-attack knockback 0.65, raised)
        public static final float WAVE_SHIELD_DISABLE_SECONDS = 5.0F; // PROVISIONAL: vanilla axe shield disable
        public static final int EMBER_EVERY_BLOCKS = 2;            // PROVISIONAL (설계서 수치 없음)
        public static final int EMBER_TICKS = 60;                  // PROVISIONAL (설계서 수치 없음)
        public static final double EMBER_RADIUS = 1.0;             // PROVISIONAL (설계서 수치 없음)
        public static final float EMBER_FIRE_SECONDS = 3.0F;       // PROVISIONAL (설계서 수치 없음)

        public static final double PILLAR_SEARCH_RADIUS = 10.0;    // 설계서 §2.3: radius 10
        public static final int PILLAR_MAX_TARGETS = 5;            // 설계서 §2.3: at most 5 entities, random
        public static final int PILLAR_TELEGRAPH = 10;             // PROVISIONAL (설계서 수치 없음)
        public static final float PILLAR_DAMAGE = 14.0F;           // PROVISIONAL (설계서 수치 없음)
        public static final double PILLAR_HIT_RADIUS = 1.5;        // PROVISIONAL (설계서 수치 없음)
        public static final double PILLAR_HEIGHT = 6.0;            // PROVISIONAL (설계서 수치 없음)
        public static final double PILLAR_LAUNCH = 0.8;            // PROVISIONAL (설계서 수치 없음)
        public static final float PILLAR_FIRE_SECONDS = 6.0F;      // PROVISIONAL (설계서 수치 없음)
        public static final int PILLAR_COOLDOWN = 300;             // PROVISIONAL (설계서 수치 없음): 15 s
    }

    private final T3Ability groundSplit = T3Ability.of(ID, "ground_split", Tuning.GROUND_SPLIT_COOLDOWN,
            (player, stack) -> {
                LivingEntity target = this.passiveTarget;
                if (target == null) return false;
                groundSplit(player, target);
                return true;
            });
    private final T3Ability wave = T3Ability.of(ID, "flame_wave", Tuning.WAVE_COOLDOWN, (player, stack) -> {
        flameWave(player);
        return true;
    });
    private final T3Ability pillars = T3Ability.of(ID, "fire_pillars", Tuning.PILLAR_COOLDOWN, (player, stack) -> firePillars(player));
    private @Nullable LivingEntity passiveTarget;

    public FlameAxeItem(Properties properties) {
        super(properties);
    }

    @Override public String weaponId() { return ID; }
    @Override public Set<T3Skill> skills() { return EnumSet.of(T3Skill.PASSIVE, T3Skill.CHARGE, T3Skill.F); }
    @Override protected T3Ability charge() { return wave; }
    @Override protected int fullChargeTicks() { return Tuning.WAVE_FULL_CHARGE; }
    @Override protected VfxCues.Cue chargeCue() { return VfxCues.Cue.T3_FLAME_AXE_CHARGE; }
    public T3Ability groundSplitAbility() { return groundSplit; }
    public T3Ability waveAbility() { return wave; }
    public T3Ability pillarAbility() { return pillars; }

    // ------------------------------------------------------------------ passive: 지각 분쇄

    /** Whether a swing may split the ground: a jump-critical after {@link Tuning#GROUND_SPLIT_IDLE_TICKS} without hits. */
    public static boolean groundSplitCondition(T3AttackContext.Swing swing) {
        return swing.jumpCritical() && swing.ticksSinceLastMobHit() >= Tuning.GROUND_SPLIT_IDLE_TICKS;
    }

    @Override
    public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (attacker instanceof ServerPlayer player && groundSplitCondition(T3AttackContext.current())) {
            triggerGroundSplit(player, stack, target);
        }
        super.hurtEnemy(stack, target, attacker);
    }

    private boolean triggerGroundSplit(ServerPlayer player, ItemStack stack, LivingEntity target) {
        passiveTarget = target;
        try {
            return groundSplit.tryActivate(player, stack) == dev.itzgamesgd.moreminecrafts.ability.AbilityActivation.Result.ACTIVATED;
        } finally {
            passiveTarget = null;
        }
    }

    private static void groundSplit(ServerPlayer player, LivingEntity target) {
        ServerLevel level = player.level();
        Vec3 at = target.position();
        for (LivingEntity e : T3Combat.enemiesNear(player, at, Tuning.GROUND_SPLIT_RADIUS)) {
            if (T3Combat.hit(player, e, Tuning.GROUND_SPLIT_DAMAGE)) e.igniteForSeconds(Tuning.GROUND_SPLIT_FIRE_SECONDS);
        }
        VfxCues.play(level, VfxCues.Cue.T3_FLAME_AXE_GROUND_SPLIT, at, Tuning.GROUND_SPLIT_RADIUS, 1.0);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 1.2F, 0.5F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.8F, 0.6F);
    }

    @Override
    protected boolean forcePassive(ServerPlayer player, ItemStack stack, @Nullable Vec3 at) {
        LivingEntity target = T3Combat.nearestEnemy(player, aimPoint(player), 16.0);
        return target != null && triggerGroundSplit(player, stack, target);
    }

    // ------------------------------------------------------------------ charge: 화염 파도

    private static void flameWave(ServerPlayer player) {
        ServerLevel level = player.level();
        Vec3 facing = T3Combat.flatFacing(player);
        Vec3 side = new Vec3(-facing.z, 0, facing.x);
        Set<LivingEntity> hit = new HashSet<>();
        double[] groundY = {player.getY()};
        Vec3 origin = player.position();
        level.playSound(null, origin.x, origin.y, origin.z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.2F, 0.6F);
        T3Scheduler.repeat(player, 0, 1, step -> {
            double distance = step + 1;
            Vec3 column = origin.add(facing.scale(distance));
            Vec3 ground = T3Combat.groundBelow(level, new Vec3(column.x, groundY[0], column.z), 1, 3);
            if (ground == null) return false; // the wave runs along the ground and dies at a cliff or wall
            groundY[0] = ground.y;
            Vec3 left = ground.add(side.scale(Tuning.WAVE_HALF_WIDTH));
            Vec3 right = ground.subtract(side.scale(Tuning.WAVE_HALF_WIDTH));
            AABB box = new AABB(left, right).inflate(0.75, 0.0, 0.75).expandTowards(0, 2.5, 0).move(0, -0.5, 0);
            for (LivingEntity e : T3Combat.enemiesIn(player, box)) {
                Vec3 rel = e.position().subtract(ground);
                if (Math.abs(rel.dot(side)) > Tuning.WAVE_HALF_WIDTH + e.getBbWidth() / 2 || !hit.add(e)) continue;
                T3Combat.breakGuard(level, e, Tuning.WAVE_SHIELD_DISABLE_SECONDS);
                if (T3Combat.hit(player, e, Tuning.WAVE_DAMAGE)) {
                    e.igniteForSeconds(Tuning.WAVE_FIRE_SECONDS);
                    e.push(facing.x * Tuning.WAVE_KNOCKBACK, 0.35, facing.z * Tuning.WAVE_KNOCKBACK);
                    e.needsSync = true;
                    if (e instanceof ServerPlayer other) other.connection.send(new ClientboundSetEntityMotionPacket(other));
                }
            }
            VfxCues.playLine(level, VfxCues.Cue.T3_FLAME_AXE_WAVE_FRONT, left, right, Tuning.WAVE_HALF_WIDTH,
                    distance / Tuning.WAVE_LENGTH);
            if ((step + 1) % Tuning.EMBER_EVERY_BLOCKS == 0) embers(player, ground);
            return distance < Tuning.WAVE_LENGTH;
        });
    }

    /** A burning patch the wave leaves behind: sets enemies standing in it on fire while it lasts. */
    private static void embers(ServerPlayer player, Vec3 at) {
        ServerLevel level = player.level();
        int pulses = Tuning.EMBER_TICKS / 10;
        T3Scheduler.repeat(player, 0, 10, pulse -> {
            AABB box = AABB.ofSize(at, Tuning.EMBER_RADIUS * 2, 3.0, Tuning.EMBER_RADIUS * 2).move(0, 1.0, 0);
            for (LivingEntity e : T3Combat.enemiesIn(player, box)) e.igniteForSeconds(Tuning.EMBER_FIRE_SECONDS);
            VfxCues.play(level, VfxCues.Cue.T3_FLAME_AXE_WAVE_EMBERS, at, Tuning.EMBER_RADIUS, (pulse + 1) / (double) pulses);
            return pulse + 1 < pulses;
        });
    }

    // ------------------------------------------------------------------ F: 분출하는 불기둥

    @Override
    public boolean onFKey(ServerPlayer player, ItemStack stack) {
        return pillars.tryActivate(player, stack) == dev.itzgamesgd.moreminecrafts.ability.AbilityActivation.Result.ACTIVATED;
    }

    /** Picks up to {@link Tuning#PILLAR_MAX_TARGETS} random enemies in range; false (no cooldown) when there are none. */
    public static List<LivingEntity> pillarTargets(ServerPlayer player) {
        List<LivingEntity> all = new ArrayList<>(T3Combat.enemiesNear(player, player.position(), Tuning.PILLAR_SEARCH_RADIUS));
        net.minecraft.util.Util.shuffle(all, player.level().getRandom());
        return all.subList(0, Math.min(Tuning.PILLAR_MAX_TARGETS, all.size()));
    }

    private static boolean firePillars(ServerPlayer player) {
        List<LivingEntity> targets = pillarTargets(player);
        if (targets.isEmpty()) return false;
        ServerLevel level = player.level();
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 1.0F, 0.6F);
        for (LivingEntity target : targets) {
            T3Scheduler.repeat(player, 0, 1, tick -> {
                if (tick < Tuning.PILLAR_TELEGRAPH) {
                    if (tick % 2 == 0 && target.isAlive()) VfxCues.play(level, VfxCues.Cue.T3_FLAME_AXE_PILLAR_TELEGRAPH,
                            target.position(), Tuning.PILLAR_HIT_RADIUS, tick / (double) Tuning.PILLAR_TELEGRAPH);
                    return true;
                }
                erupt(player, target.position());
                return false;
            });
        }
        return true;
    }

    private static void erupt(ServerPlayer player, Vec3 base) {
        ServerLevel level = player.level();
        double r = Tuning.PILLAR_HIT_RADIUS;
        AABB box = new AABB(base.x - r, base.y - 0.5, base.z - r, base.x + r, base.y + Tuning.PILLAR_HEIGHT, base.z + r);
        for (LivingEntity e : T3Combat.enemiesIn(player, box)) {
            double dx = e.getX() - base.x, dz = e.getZ() - base.z;
            if (dx * dx + dz * dz > (r + e.getBbWidth() / 2) * (r + e.getBbWidth() / 2)) continue;
            if (T3Combat.hit(player, e, Tuning.PILLAR_DAMAGE)) {
                e.igniteForSeconds(Tuning.PILLAR_FIRE_SECONDS);
                e.push(0, Tuning.PILLAR_LAUNCH, 0);
                e.needsSync = true;
                // needsSync reaches only clients tracking e; a hit player's own client needs the motion packet itself.
                if (e instanceof ServerPlayer hitPlayer) hitPlayer.connection.send(new ClientboundSetEntityMotionPacket(hitPlayer));
            }
        }
        VfxCues.playLine(level, VfxCues.Cue.T3_FLAME_AXE_PILLAR, base, base.add(0, Tuning.PILLAR_HEIGHT, 0), r, 1.0);
        level.playSound(null, base.x, base.y, base.z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.0F, 0.8F);
    }

    @Override
    public String describeState(ServerPlayer player) {
        return "ground_split cd " + groundSplit.remainingTicks(player) + "t, flame_wave cd " + wave.remainingTicks(player)
                + "t, fire_pillars cd " + pillars.remainingTicks(player) + "t, running tasks " + T3Scheduler.activeFor(player);
    }
}
