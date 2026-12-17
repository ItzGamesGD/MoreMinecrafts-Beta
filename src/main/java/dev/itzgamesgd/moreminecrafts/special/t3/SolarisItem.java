package dev.itzgamesgd.moreminecrafts.special.t3;

import dev.itzgamesgd.moreminecrafts.ability.AbilityActivation;
import dev.itzgamesgd.moreminecrafts.vfx.VfxCues;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * 성검 · 솔라리스 (Holy Sword Solaris), T3 design §2.5: no stacking marks, immediate light pillars, a falling holy sword
 * and a solar sanctuary. One-point and the meteor shower reuse the Paper prototype's numbers ({@code SolarisListener},
 * {@code special-equipment.yml solaris}: {@code one-point}, {@code judgment}).
 * <ul>
 *   <li>Passive 빛의 강타 &amp; 낙하 가호: a jump-critical hit raises a small light pillar (area damage) at the hit;
 *       while Solaris is in the main hand the wielder's fall damage is reduced.</li>
 *   <li>Right-click 일점: a holy sword drops straight onto the nearest enemy.</li>
 *   <li>F 솔라리스의 성역 &amp; 심판: a sun rises, a golden sanctuary protects/regenerates allies and meteors of judgment
 *       fall on enemies. Allies (temporary interpretation): the caster, other players, the caster's tamed animals.</li>
 * </ul>
 * The sun, sword and meteors are only VFX cues; every hit is decided on the server. No fire blocks are placed.
 */
public final class SolarisItem extends T3WeaponItem {
    public static final String ID = "holy_sword_solaris";

    public static final class Tuning {
        private Tuning() {}
        public static final float ATTACK_DAMAGE_BASELINE = 5.0F; // PROVISIONAL (설계서 수치 없음): netherite sword material → 10
        public static final float ATTACK_SPEED_BASELINE = -2.4F; // PROVISIONAL (설계서 수치 없음): 1.6 attacks/s

        public static final double LIGHT_PILLAR_RADIUS = 2.5;    // PROVISIONAL (설계서 수치 없음)
        public static final float LIGHT_PILLAR_DAMAGE = 6.0F;    // PROVISIONAL (설계서 수치 없음)
        public static final float FALL_DAMAGE_MULTIPLIER = 0.5F; // PROVISIONAL (설계서 "일정량", 수치 없음): −50 %

        public static final double ONE_POINT_RANGE = 20.0;       // Paper one-point target-range 20
        public static final int ONE_POINT_TELEGRAPH = 12;        // Paper telegraph-ticks 12
        public static final int ONE_POINT_FALL = 5;              // Paper fall-ticks 5
        public static final float ONE_POINT_DAMAGE = 16.0F;      // Paper damage 16
        public static final int ONE_POINT_COOLDOWN = 160;        // Paper cooldown-seconds 8
        public static final double ONE_POINT_DROP_HEIGHT = 5.0;  // Paper: sword appears 5 above the target
        public static final double ONE_POINT_SWORD_SIZE = 1.8;   // Paper display size 1.8 (cue size only)

        public static final int SANCTUARY_COOLDOWN = 1200;       // Paper judgment cooldown-seconds 60
        public static final double SANCTUARY_RADIUS = 30.0;      // Paper judgment effect-radius 30 (sanctuary = judgment area)
        public static final int SUN_RISE_TICKS = 50;             // Paper sun-rise-ticks 50
        public static final double SUN_RISE_HEIGHT = 10.0;       // Paper rise height 10
        public static final double SUN_FORWARD = 2.0;            // Paper: sun 2 blocks in front of the caster
        public static final int SHOWER_TICKS = 160;              // Paper shower-ticks 160
        public static final int METEOR_COUNT = 30;               // Paper meteor-count 30
        public static final int METEOR_FALL_TICKS = 10;          // Paper meteor-fall-ticks 10
        public static final double METEOR_SPAWN_HEIGHT = 18.0;   // Paper: meteors spawn 18 above the centre
        public static final float METEOR_DIRECT_DAMAGE = 8.0F;   // Paper direct-damage 8
        public static final double METEOR_DIRECT_DISTANCE_SQR = 0.8; // Paper: direct hit when distance² < 0.8
        public static final float METEOR_EXPLOSION_DAMAGE = 5.0F; // Paper explosion-damage 5
        public static final double METEOR_IMPACT_RADIUS = 2.5;   // Paper impact-radius 2.5
        public static final float METEOR_FIRE_SECONDS = 5.0F;    // Paper fire-seconds 5 (entities only, no fire blocks)
        public static final int ALLY_PULSE_TICKS = 20;           // PROVISIONAL (설계서 수치 없음)
        public static final int ALLY_EFFECT_TICKS = 40;          // PROVISIONAL (설계서 수치 없음)
        public static final int ALLY_REGENERATION_LEVEL = 0;     // PROVISIONAL (설계서 수치 없음): Regeneration I
        public static final int ALLY_RESISTANCE_LEVEL = 0;       // PROVISIONAL (설계서 수치 없음): Resistance I
    }

    private final T3Ability onePoint = T3Ability.of(ID, "one_point", Tuning.ONE_POINT_COOLDOWN,
            (player, stack) -> onePoint(player, aimPoint(player)));
    private final T3Ability sanctuary = T3Ability.of(ID, "sanctuary_judgment", Tuning.SANCTUARY_COOLDOWN, (player, stack) -> {
        sanctuary(player);
        return true;
    });

    public SolarisItem(Properties properties) {
        super(properties);
    }

    @Override public String weaponId() { return ID; }
    @Override public Set<T3Skill> skills() { return EnumSet.of(T3Skill.PASSIVE, T3Skill.RIGHT, T3Skill.F); }
    @Override protected T3Ability rightClick() { return onePoint; }
    public T3Ability onePointAbility() { return onePoint; }
    public T3Ability sanctuaryAbility() { return sanctuary; }

    // ------------------------------------------------------------------ passive

    /** Fall-damage multiplier of {@code player}: reduced while Solaris is in the main hand. */
    public static float fallDamageMultiplier(ServerPlayer player) {
        return player.getMainHandItem().getItem() instanceof SolarisItem ? Tuning.FALL_DAMAGE_MULTIPLIER : 1.0F;
    }

    @Override
    public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (attacker instanceof ServerPlayer player && T3AttackContext.current().jumpCritical()) lightPillar(player, target.position());
        super.hurtEnemy(stack, target, attacker);
    }

    private static void lightPillar(ServerPlayer player, Vec3 at) {
        ServerLevel level = player.level();
        for (LivingEntity e : T3Combat.enemiesNear(player, at, Tuning.LIGHT_PILLAR_RADIUS)) T3Combat.hit(player, e, Tuning.LIGHT_PILLAR_DAMAGE);
        VfxCues.play(level, VfxCues.Cue.T3_SOLARIS_LIGHT_PILLAR, at, Tuning.LIGHT_PILLAR_RADIUS, 1.0);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 1.7F);
    }

    @Override
    protected boolean forcePassive(ServerPlayer player, ItemStack stack, @Nullable Vec3 at) {
        LivingEntity target = T3Combat.nearestEnemy(player, aimPoint(player), 16.0);
        if (target == null) return false;
        lightPillar(player, target.position());
        return true;
    }

    // ------------------------------------------------------------------ right-click: 일점

    /** False (no cooldown) when no enemy is within range. */
    private static boolean onePoint(ServerPlayer player, Vec3 near) {
        LivingEntity target = T3Combat.nearestEnemy(player, near, Tuning.ONE_POINT_RANGE);
        if (target == null) return false;
        ServerLevel level = player.level();
        level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.8F, 1.6F);
        int total = Tuning.ONE_POINT_TELEGRAPH + Tuning.ONE_POINT_FALL;
        T3Scheduler.repeat(player, 0, 1, tick -> {
            // Cancel if the target died or left the caster's level (e.g. a portal during the telegraph).
            if (!target.isAlive() || target.level() != level) return false;
            Vec3 top = target.position().add(0, Tuning.ONE_POINT_DROP_HEIGHT, 0);
            if (tick < Tuning.ONE_POINT_TELEGRAPH) {
                if (tick % 3 == 0) VfxCues.play(level, VfxCues.Cue.T3_SOLARIS_ONE_POINT_TELEGRAPH, top, Tuning.ONE_POINT_SWORD_SIZE,
                        tick / (double) Tuning.ONE_POINT_TELEGRAPH);
                return true;
            }
            double fall = (tick - Tuning.ONE_POINT_TELEGRAPH + 1) / (double) Tuning.ONE_POINT_FALL;
            VfxCues.playLine(level, VfxCues.Cue.T3_SOLARIS_ONE_POINT_SWORD, top,
                    top.add(0, -Tuning.ONE_POINT_DROP_HEIGHT * fall, 0), Tuning.ONE_POINT_SWORD_SIZE * 0.25, fall);
            if (tick + 1 < total) return true;
            if (T3Combat.isEnemy(player, target)) T3Combat.hit(player, target, Tuning.ONE_POINT_DAMAGE);
            Vec3 at = target.position().add(0, 0.8, 0);
            VfxCues.play(level, VfxCues.Cue.T3_SOLARIS_ONE_POINT_IMPACT, at, 1.0, 1.0);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 1.0F, 1.5F);
            return false;
        });
        return true;
    }

    // ------------------------------------------------------------------ F: 솔라리스의 성역 & 심판

    @Override
    public boolean onFKey(ServerPlayer player, ItemStack stack) {
        return sanctuary.tryActivate(player, stack) == AbilityActivation.Result.ACTIVATED;
    }

    /** Uniform random points in the sanctuary disc for the meteors (offsets from the centre). */
    public static List<Vec3> meteorOffsets(RandomSource random) {
        List<Vec3> offsets = new ArrayList<>(Tuning.METEOR_COUNT);
        for (int i = 0; i < Tuning.METEOR_COUNT; i++) {
            double r = Math.sqrt(random.nextDouble()) * Tuning.SANCTUARY_RADIUS;
            double a = random.nextDouble() * Math.PI * 2.0;
            offsets.add(new Vec3(Math.cos(a) * r, 0, Math.sin(a) * r));
        }
        return offsets;
    }

    private static void sanctuary(ServerPlayer player) {
        ServerLevel level = player.level();
        Vec3 centre = player.position().add(T3Combat.flatFacing(player).scale(Tuning.SUN_FORWARD));
        level.playSound(null, centre.x, centre.y, centre.z, SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.2F, 0.8F);
        int duration = Tuning.SUN_RISE_TICKS + Tuning.SHOWER_TICKS;
        // The sun, the sanctuary ring and the ally blessing run for the whole cast.
        T3Scheduler.repeat(player, 0, 1, tick -> {
            double rise = Math.min(1.0, tick / (double) Tuning.SUN_RISE_TICKS);
            if (tick % 2 == 0) VfxCues.play(level, VfxCues.Cue.T3_SOLARIS_SUN, centre.add(0, 2.0 + rise * Tuning.SUN_RISE_HEIGHT, 0),
                    Tuning.SANCTUARY_RADIUS, rise);
            if (tick % 10 == 0) VfxCues.play(level, VfxCues.Cue.T3_SOLARIS_SANCTUARY, centre, Tuning.SANCTUARY_RADIUS,
                    tick / (double) duration);
            if (tick % Tuning.ALLY_PULSE_TICKS == 0) blessAllies(player, centre);
            return tick + 1 < duration;
        });
        T3Scheduler.later(player, Tuning.SUN_RISE_TICKS, () -> {
            for (LivingEntity e : T3Combat.enemiesNear(player, centre, Tuning.SANCTUARY_RADIUS))
                e.addEffect(new MobEffectInstance(MobEffects.GLOWING, Tuning.SHOWER_TICKS, 0));
            List<Vec3> offsets = meteorOffsets(level.getRandom());
            for (int n = 0; n < offsets.size(); n++) {
                Vec3 offset = offsets.get(n);
                T3Scheduler.later(player, n * Tuning.SHOWER_TICKS / offsets.size(), () -> meteorAt(player, centre.add(offset)));
            }
        });
    }

    /** Allies inside the sanctuary: the caster, other players, the caster's tamed animals. Count changes nothing. */
    public static List<LivingEntity> alliesIn(ServerPlayer player, Vec3 centre) {
        double r = Tuning.SANCTUARY_RADIUS;
        return player.level().getEntitiesOfClass(LivingEntity.class, AABB.ofSize(centre, r * 2, r * 2, r * 2),
                e -> T3Combat.isAlly(player, e) && e.position().distanceToSqr(centre) <= r * r);
    }

    private static void blessAllies(ServerPlayer player, Vec3 centre) {
        for (LivingEntity ally : alliesIn(player, centre)) {
            ally.addEffect(new MobEffectInstance(MobEffects.REGENERATION, Tuning.ALLY_EFFECT_TICKS, Tuning.ALLY_REGENERATION_LEVEL, true, true));
            ally.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, Tuning.ALLY_EFFECT_TICKS, Tuning.ALLY_RESISTANCE_LEVEL, true, true));
        }
    }

    /** One meteor of judgment falling on the ground under {@code column} (the sanctuary schedules {@link Tuning#METEOR_COUNT}). */
    public static void meteorAt(ServerPlayer player, Vec3 column) {
        ServerLevel level = player.level();
        Vec3 spawn = column.add(0, Tuning.METEOR_SPAWN_HEIGHT, 0);
        Vec3 found = T3Combat.groundBelow(level, spawn, 0, (int) Tuning.METEOR_SPAWN_HEIGHT + 24);
        Vec3 ground = found != null ? found : column;
        T3Scheduler.repeat(player, 0, 1, tick -> {
            double f = (tick + 1) / (double) Tuning.METEOR_FALL_TICKS;
            VfxCues.playLine(level, VfxCues.Cue.T3_SOLARIS_METEOR, spawn, spawn.add(ground.subtract(spawn).scale(f)),
                    Tuning.METEOR_IMPACT_RADIUS, f);
            if (tick + 1 < Tuning.METEOR_FALL_TICKS) return true;
            impact(player, ground);
            return false;
        });
    }

    private static void impact(ServerPlayer player, Vec3 at) {
        ServerLevel level = player.level();
        for (LivingEntity e : T3Combat.enemiesNear(player, at, Tuning.METEOR_IMPACT_RADIUS)) {
            float damage = e.position().distanceToSqr(at) < Tuning.METEOR_DIRECT_DISTANCE_SQR
                    ? Tuning.METEOR_DIRECT_DAMAGE : Tuning.METEOR_EXPLOSION_DAMAGE;
            if (T3Combat.hit(player, e, damage)) e.igniteForSeconds(Tuning.METEOR_FIRE_SECONDS);
        }
        VfxCues.play(level, VfxCues.Cue.T3_SOLARIS_METEOR_IMPACT, at, Tuning.METEOR_IMPACT_RADIUS, 1.0);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.7F, 0.8F);
    }

    @Override
    public String describeState(ServerPlayer player) {
        return "one_point cd " + onePoint.remainingTicks(player) + "t, sanctuary_judgment cd "
                + sanctuary.remainingTicks(player) + "t, running tasks " + T3Scheduler.activeFor(player);
    }
}
