package dev.itzgamesgd.moreminecrafts.special.t3;

import dev.itzgamesgd.moreminecrafts.ability.AbilityActivation;
import dev.itzgamesgd.moreminecrafts.vfx.VfxCues;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * 타나토스의 철퇴 (Thanatos Mace), T3 design §2.1, following the Paper prototype ({@code ThanatosMaceListener},
 * {@code special-equipment.yml thanatos_mace}) for structure and numbers where the design keeps them.
 * <ul>
 *   <li>Passive {@code Mortal}: a melee hit marks the target; 5 s later a soul sword falls on it for extra damage. Every
 *       hit also plays a soul-rift cue. A target that is already marked keeps its running mark (Paper: no refresh, no
 *       stacking).</li>
 *   <li>Passive {@code Death's Oppression}: a vanilla falling smash ({@link MaceItem#canSmashAttack}) also marks the
 *       enemies around the target (no pull).</li>
 *   <li>Right-click: 0–2 marked entities within 10 → mode 1 (speed + next first hit +20 %, 5 s cooldown); 3 or more →
 *       mode 2 최종 판결 (compressed leap, area landing judgment, 10 s cooldown). Each mode has its own cooldown.</li>
 *   <li>F {@code Death Sentence}: a soul-sand field (server zone + cue, no blocks) roots and debuffs the enemies in it,
 *       then a giant mace falls for heavy damage.</li>
 * </ul>
 * Vanilla mace smash damage is kept: this extends {@link MaceItem} and only adds to it.
 */
public final class ThanatosMaceItem extends MaceItem implements T3Weapon {
    public static final String ID = "thanatos_mace";

    /** All Thanatos numbers. Sources: the design (§2.1), the Paper prototype, or PROVISIONAL. */
    public static final class Tuning {
        private Tuning() {}
        // Melee stays the vanilla mace (MaceItem.createAttributes: 6 damage, 0.6/s) — PROVISIONAL (설계서 수치 없음):
        // the design says the weapon is not about overwhelming melee.

        public static final int MORTAL_DELAY = 100;              // 설계서 §2.1: 5 s (Paper mortal delay-ticks 100)
        public static final int MORTAL_FALL = 8;                 // Paper mortal fall-ticks 8
        public static final float MORTAL_DAMAGE = 6.0F;          // Paper mortal damage 6
        public static final double MORTAL_SWORD_HEIGHT = 1.8;    // Paper: sword appears 1.8 above the head

        public static final double OPPRESSION_RADIUS = 5.0;      // Paper deaths-oppression radius 5
        public static final float OPPRESSION_DAMAGE = 4.0F;      // Paper deaths-oppression damage 4
        public static final int OPPRESSION_DURATION = 40;        // Paper deaths-oppression duration-ticks 40 (slowness)
        public static final int OPPRESSION_COOLDOWN = 200;       // Paper deaths-oppression cooldown-ticks 200
        public static final int PRESSURE_SLOWNESS_LEVEL = 5;     // Paper pressure: Slowness amplifier 5

        public static final double MARK_COUNT_RADIUS = 10.0;     // 설계서 §2.1: radius 10
        public static final int JUDGMENT_MIN_MARKS = 3;          // 설계서 §2.1: 0–2 → mode 1, 3+ → mode 2

        public static final int EMPOWER_COOLDOWN = 100;          // 설계서 §2.1: 5 s
        public static final float EMPOWER_BONUS = 0.20F;         // 설계서 §2.1: next first hit +20 %
        public static final int EMPOWER_SPEED_TICKS = 100;       // PROVISIONAL (설계서 수치 없음): 5 s
        public static final int EMPOWER_SPEED_LEVEL = 1;         // PROVISIONAL (설계서 수치 없음): Speed II

        public static final int JUDGMENT_COOLDOWN = 200;         // 설계서 §2.1: 10 s (Paper ultimatum 600 t)
        public static final int JUDGMENT_CHARGE = 15;            // Paper ultimatum charge-ticks 15
        public static final double JUDGMENT_LAUNCH = 1.55;       // Paper ultimatum launch-velocity 1.55
        public static final double JUDGMENT_RADIUS = 10.0;       // Paper ultimatum impact-radius 10
        public static final float JUDGMENT_DAMAGE = 12.0F;       // Paper ultimatum damage 12
        public static final float JUDGMENT_MARK_BONUS = 6.0F;    // PROVISIONAL (설계서 "표식 연계 피해", 수치 없음): = Mortal damage
        public static final int JUDGMENT_MIN_AIR = 5;            // PROVISIONAL: ticks before a landing can count
        public static final int JUDGMENT_MAX_AIR = 100;          // PROVISIONAL: lands anyway after 5 s in the air
        public static final int JUDGMENT_WITHER_TICKS = 100;     // PROVISIONAL (설계서 수치 없음; Paper sentence wither 100 t)
        public static final int JUDGMENT_WITHER_LEVEL = 1;       // PROVISIONAL (Paper sentence wither-amplifier 1)
        public static final int JUDGMENT_WEAKNESS_TICKS = 100;   // PROVISIONAL (설계서 수치 없음)
        public static final int JUDGMENT_WEAKNESS_LEVEL = 0;     // PROVISIONAL: Weakness I
        public static final int JUDGMENT_SLOWNESS_TICKS = 40;    // Paper ultimatum pressure = oppression duration 40 t

        public static final int SENTENCE_COOLDOWN = 300;         // Paper death-sentence cooldown-ticks 300
        public static final double SENTENCE_RANGE = 24.0;        // Paper death-sentence target-range 24
        public static final double SENTENCE_FACING_COSINE = 0.35; // Paper minimum-facing-cosine 0.35
        public static final int SENTENCE_FALL = 24;              // Paper telegraph-ticks 24 (mace fall)
        public static final double SENTENCE_RADIUS = 5.0;        // Paper ground-radius 5
        public static final int SENTENCE_DURATION = 120;         // Paper ground-duration-ticks 120
        public static final int SENTENCE_WITHER_TICKS = 100;     // Paper wither-duration-ticks 100
        public static final int SENTENCE_WITHER_LEVEL = 1;       // Paper wither-amplifier 1
        public static final int SENTENCE_WEAKNESS_TICKS = 100;   // PROVISIONAL (설계서 "나약", Paper had none)
        public static final int SENTENCE_WEAKNESS_LEVEL = 0;     // PROVISIONAL: Weakness I
        public static final float SENTENCE_DAMAGE = 20.0F;       // PROVISIONAL (설계서 "큰 피해", Paper had no damage)
        public static final double SENTENCE_MACE_HEIGHT = 16.0;  // PROVISIONAL (cue only): mace appears 16 above
        public static final double SENTENCE_MACE_SIZE = 3.0;     // PROVISIONAL (cue only)
    }

    private final T3Ability empower = T3Ability.of(ID, "empower", Tuning.EMPOWER_COOLDOWN, (player, stack) -> {
        empower(player);
        return true;
    });
    private final T3Ability judgment = T3Ability.of(ID, "final_judgment", Tuning.JUDGMENT_COOLDOWN, (player, stack) -> {
        finalJudgment(player);
        return true;
    });
    private final T3Ability oppression = T3Ability.of(ID, "deaths_oppression", Tuning.OPPRESSION_COOLDOWN, (player, stack) -> {
        LivingEntity target = this.oppressionTarget;
        if (target == null) return false;
        deathsOppression(player, target);
        return true;
    });
    private final T3Ability sentence = T3Ability.of(ID, "death_sentence", Tuning.SENTENCE_COOLDOWN,
            (player, stack) -> deathSentence(player));
    private @Nullable LivingEntity oppressionTarget;
    private @Nullable Vec3 forcedAt;

    /** Players whose next Thanatos melee hit is empowered by mode 1 (in memory only). */
    private static final Set<UUID> EMPOWERED = ConcurrentHashMap.newKeySet();
    /** Running Mortal marks by target (one per target, whoever placed it; Paper {@code ThanatosState}). Never saved. */
    private static final Map<UUID, Mark> MARKS = new ConcurrentHashMap<>();

    /** A Mortal mark: {@code lastStep} is the game time of the mark task's last tick (a stale mark no longer counts). */
    private static final class Mark {
        final ServerPlayer owner;
        final LivingEntity target;
        long lastStep;

        Mark(ServerPlayer owner, LivingEntity target, long now) {
            this.owner = owner;
            this.target = target;
            this.lastStep = now;
        }

        boolean live() {
            return target.isAlive() && !target.isRemoved() && !owner.isRemoved() && owner.isAlive()
                    && target.level() == owner.level() && owner.level().getGameTime() - lastStep <= 1;
        }
    }

    public ThanatosMaceItem(Properties properties) {
        super(properties);
    }

    @Override public String weaponId() { return ID; }
    @Override public Set<T3Skill> skills() { return EnumSet.of(T3Skill.PASSIVE, T3Skill.RIGHT, T3Skill.F); }
    public T3Ability empowerAbility() { return empower; }
    public T3Ability judgmentAbility() { return judgment; }
    public T3Ability oppressionAbility() { return oppression; }
    public T3Ability sentenceAbility() { return sentence; }

    // ------------------------------------------------------------------ Mortal

    /** Whether {@code target} carries a live Mortal mark. */
    public static boolean isMarked(LivingEntity target) {
        Mark mark = MARKS.get(target.getUUID());
        return mark != null && mark.live();
    }

    /** Live marks placed by {@code owner} on entities within {@code radius} of the owner. */
    public static int marksNear(ServerPlayer owner, double radius) {
        int n = 0;
        double r2 = radius * radius;
        for (Mark mark : MARKS.values())
            if (mark.owner == owner && mark.live() && mark.target.position().distanceToSqr(owner.position()) <= r2) n++;
        return n;
    }

    /**
     * Marks {@code target}: after {@link Tuning#MORTAL_DELAY} a soul sword falls on it for {@link Tuning#MORTAL_DAMAGE}.
     * A target with a running mark is left as it is (Paper: no refresh, no stacking). The mark ends when the target dies or
     * leaves the caster's level, or when the caster leaves, dies or changes dimension ({@link T3Scheduler}).
     */
    public static boolean applyMortal(ServerPlayer owner, LivingEntity target) {
        if (!T3Combat.isEnemy(owner, target)) return false;
        Mark existing = MARKS.get(target.getUUID());
        if (existing != null && existing.live()) return false;
        // A mark whose task T3Scheduler stopped (caster died, left or changed dimension) never removes itself; drop
        // every such stale mark here so the map does not keep old players and entities alive.
        MARKS.values().removeIf(m -> !m.live());
        ServerLevel level = owner.level();
        Mark mark = new Mark(owner, target, level.getGameTime());
        MARKS.put(target.getUUID(), mark);
        T3Scheduler.repeat(owner, 0, 1, tick -> {
            if (MARKS.get(target.getUUID()) != mark) return false;
            if (!target.isAlive() || target.isRemoved() || target.level() != level) {
                MARKS.remove(target.getUUID(), mark);
                return false;
            }
            mark.lastStep = level.getGameTime();
            Vec3 head = target.position().add(0, target.getBbHeight() + Tuning.MORTAL_SWORD_HEIGHT, 0);
            if (tick < Tuning.MORTAL_DELAY) {
                if (tick % 5 == 0) VfxCues.play(level, VfxCues.Cue.T3_THANATOS_MORTAL_MARK, head, target.getBbWidth(),
                        tick / (double) Tuning.MORTAL_DELAY);
                return true;
            }
            int fallTick = tick - Tuning.MORTAL_DELAY + 1;
            Vec3 body = target.position().add(0, target.getBbHeight() * 0.55, 0);
            double f = Math.min(1.0, fallTick / (double) Tuning.MORTAL_FALL);
            VfxCues.playLine(level, VfxCues.Cue.T3_THANATOS_MORTAL_SWORD, head, head.add(body.subtract(head).scale(f)), 0.3, f);
            if (fallTick < Tuning.MORTAL_FALL) return true;
            MARKS.remove(target.getUUID(), mark);
            if (T3Combat.isEnemy(owner, target)) T3Combat.hit(owner, target, Tuning.MORTAL_DAMAGE);
            Vec3 at = target.position().add(0, target.getBbHeight() * 0.65, 0);
            VfxCues.play(level, VfxCues.Cue.T3_THANATOS_MORTAL_IMPACT, at, target.getBbWidth(), 1.0);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.9F, 0.55F);
            return false;
        });
        return true;
    }

    @Override
    public float getAttackDamageBonus(Entity victim, float damage, DamageSource source) {
        float smash = super.getAttackDamageBonus(victim, damage, source);
        if (source.getDirectEntity() instanceof ServerPlayer player && EMPOWERED.contains(player.getUUID()))
            return smash + (damage + smash) * Tuning.EMPOWER_BONUS;
        return smash;
    }

    @Override
    public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (attacker instanceof ServerPlayer player) {
            boolean smash = MaceItem.canSmashAttack(attacker);
            if (T3AttackContext.current().isMainTarget(target)) {
                EMPOWERED.remove(player.getUUID()); // the empowered first hit has landed
                ServerLevel level = player.level();
                VfxCues.play(level, VfxCues.Cue.T3_THANATOS_SOUL_RIFT, target.position().add(0, target.getBbHeight() * 0.5, 0),
                        target.getBbWidth(), 1.0);
                level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.HEAVY_CORE_PLACE,
                        SoundSource.PLAYERS, 0.65F, 0.65F);
                applyMortal(player, target);
                if (smash && oppression.ready(player)) {
                    oppressionTarget = target;
                    try {
                        oppression.tryActivate(player, stack);
                    } finally {
                        oppressionTarget = null;
                    }
                }
            }
        }
        super.hurtEnemy(stack, target, attacker);
    }

    /** Death's Oppression: the enemies around a smashed target are marked and pressed down (no pull). */
    private static void deathsOppression(ServerPlayer player, LivingEntity target) {
        ServerLevel level = player.level();
        Vec3 centre = target.position();
        for (LivingEntity e : T3Combat.enemiesNear(player, centre, Tuning.OPPRESSION_RADIUS)) {
            if (e != target) T3Combat.hit(player, e, Tuning.OPPRESSION_DAMAGE);
            applyMortal(player, e);
            e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, Tuning.OPPRESSION_DURATION, Tuning.PRESSURE_SLOWNESS_LEVEL));
        }
        VfxCues.play(level, VfxCues.Cue.T3_THANATOS_OPPRESSION, centre, Tuning.OPPRESSION_RADIUS, 1.0);
        level.playSound(null, centre.x, centre.y, centre.z, SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.PLAYERS, 1.2F, 0.6F);
    }

    // ------------------------------------------------------------------ right-click (2 modes)

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        return player instanceof ServerPlayer server && rightClick(server, player.getItemInHand(hand))
                ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
    }

    /** Picks the mode from the caster's marks within 10 blocks; each mode has its own cooldown. */
    public boolean rightClick(ServerPlayer player, ItemStack stack) {
        T3Ability mode = marksNear(player, Tuning.MARK_COUNT_RADIUS) >= Tuning.JUDGMENT_MIN_MARKS ? judgment : empower;
        return mode.tryActivate(player, stack) == AbilityActivation.Result.ACTIVATED;
    }

    /** Whether the player's next Thanatos melee hit is empowered (tests, {@code /mmt3 state}). */
    public static boolean isEmpowered(ServerPlayer player) {
        return EMPOWERED.contains(player.getUUID());
    }

    private static void empower(ServerPlayer player) {
        player.addEffect(new MobEffectInstance(MobEffects.SPEED, Tuning.EMPOWER_SPEED_TICKS, Tuning.EMPOWER_SPEED_LEVEL));
        EMPOWERED.add(player.getUUID());
        VfxCues.play(player.level(), VfxCues.Cue.T3_THANATOS_EMPOWER, player.position(), 1.0, 1.0);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SOUL_ESCAPE.value(),
                SoundSource.PLAYERS, 1.0F, 0.7F);
    }

    /** Mode 2: compress, leap, and pass judgment where the caster lands. */
    private static void finalJudgment(ServerPlayer player) {
        ServerLevel level = player.level();
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.PLAYERS, 1.0F, 0.8F);
        T3Scheduler.repeat(player, 0, 1, tick -> {
            if (tick < Tuning.JUDGMENT_CHARGE) {
                if (tick % 3 == 0) VfxCues.play(level, VfxCues.Cue.T3_THANATOS_JUDGMENT_CHARGE, player.position(), 2.2,
                        tick / (double) Tuning.JUDGMENT_CHARGE);
                return true;
            }
            if (tick == Tuning.JUDGMENT_CHARGE) {
                // Vanilla wind-charge rule: no fall damage for height gained by this leap.
                player.setIgnoreFallDamageFromCurrentImpulse(true, player.position());
                player.setDeltaMovement(player.getDeltaMovement().x, Tuning.JUDGMENT_LAUNCH, player.getDeltaMovement().z);
                player.needsSync = true;
                player.connection.send(new ClientboundSetEntityMotionPacket(player));
                return true;
            }
            int air = tick - Tuning.JUDGMENT_CHARGE;
            player.applyPostImpulseGraceTime(5);
            boolean landed = air >= Tuning.JUDGMENT_MIN_AIR && (player.onGround() || player.isInWater());
            if (!landed && air < Tuning.JUDGMENT_MAX_AIR) return true;
            judgmentImpact(player);
            return false;
        });
    }

    private static void judgmentImpact(ServerPlayer player) {
        ServerLevel level = player.level();
        Vec3 centre = player.position();
        for (LivingEntity e : T3Combat.enemiesNear(player, centre, Tuning.JUDGMENT_RADIUS)) {
            boolean marked = isMarked(e);
            T3Combat.hit(player, e, Tuning.JUDGMENT_DAMAGE + (marked ? Tuning.JUDGMENT_MARK_BONUS : 0.0F));
            e.addEffect(new MobEffectInstance(MobEffects.WITHER, Tuning.JUDGMENT_WITHER_TICKS, Tuning.JUDGMENT_WITHER_LEVEL));
            e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, Tuning.JUDGMENT_SLOWNESS_TICKS, Tuning.PRESSURE_SLOWNESS_LEVEL));
            e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, Tuning.JUDGMENT_WEAKNESS_TICKS, Tuning.JUDGMENT_WEAKNESS_LEVEL));
            applyMortal(player, e); // Paper: the judgment marks everything it hits (already marked ones keep their mark)
        }
        VfxCues.play(level, VfxCues.Cue.T3_THANATOS_JUDGMENT_IMPACT, centre, Tuning.JUDGMENT_RADIUS, 1.0);
        level.playSound(null, centre.x, centre.y, centre.z, SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.PLAYERS, 2.0F, 0.45F);
    }

    // ------------------------------------------------------------------ F: Death Sentence

    @Override
    public boolean onFKey(ServerPlayer player, ItemStack stack) {
        return sentence.tryActivate(player, stack) == AbilityActivation.Result.ACTIVATED;
    }

    /** Paper target choice: a random enemy within 24 in front of the caster (or the one nearest a forced point). */
    private @Nullable LivingEntity sentenceTarget(ServerPlayer player) {
        if (forcedAt != null) return T3Combat.nearestEnemy(player, forcedAt, Tuning.SENTENCE_RANGE);
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        List<LivingEntity> front = new ArrayList<>();
        for (LivingEntity e : T3Combat.enemiesNear(player, player.position(), Tuning.SENTENCE_RANGE)) {
            Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
            double len = to.length();
            if (len > 1.0E-6 && len <= Tuning.SENTENCE_RANGE && to.dot(look) / len >= Tuning.SENTENCE_FACING_COSINE) front.add(e);
        }
        return front.isEmpty() ? null : front.get(player.getRandom().nextInt(front.size()));
    }

    /** False (no cooldown) when no enemy is in front. */
    private boolean deathSentence(ServerPlayer player) {
        LivingEntity target = sentenceTarget(player);
        if (target == null) return false;
        ServerLevel level = player.level();
        Vec3 centre = target.position(); // locked at selection (Paper)
        Set<UUID> debuffed = new HashSet<>();
        level.playSound(null, centre.x, centre.y, centre.z, SoundEvents.SOUL_SAND_BREAK, SoundSource.PLAYERS, 1.5F, 0.5F);
        T3Scheduler.repeat(player, 0, 1, tick -> {
            double progress = tick / (double) Tuning.SENTENCE_DURATION;
            if (tick % 5 == 0) VfxCues.play(level, VfxCues.Cue.T3_THANATOS_SENTENCE_FIELD, centre, Tuning.SENTENCE_RADIUS, progress);
            for (LivingEntity e : enemiesInField(player, centre)) {
                root(e);
                if (debuffed.add(e.getUUID())) {
                    e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, Tuning.SENTENCE_WEAKNESS_TICKS, Tuning.SENTENCE_WEAKNESS_LEVEL));
                    e.addEffect(new MobEffectInstance(MobEffects.WITHER, Tuning.SENTENCE_WITHER_TICKS, Tuning.SENTENCE_WITHER_LEVEL));
                }
            }
            if (tick < Tuning.SENTENCE_FALL) {
                double f = (tick + 1) / (double) Tuning.SENTENCE_FALL;
                Vec3 top = centre.add(0, Tuning.SENTENCE_MACE_HEIGHT, 0);
                VfxCues.playLine(level, VfxCues.Cue.T3_THANATOS_SENTENCE_MACE, top, top.add(0, -Tuning.SENTENCE_MACE_HEIGHT * f, 0),
                        Tuning.SENTENCE_MACE_SIZE, f);
            } else if (tick == Tuning.SENTENCE_FALL) {
                for (LivingEntity e : enemiesInField(player, centre)) {
                    T3Combat.hit(player, e, Tuning.SENTENCE_DAMAGE);
                    applyMortal(player, e); // Paper: the sentence marks those it judges
                }
                VfxCues.play(level, VfxCues.Cue.T3_THANATOS_SENTENCE_IMPACT, centre, Tuning.SENTENCE_RADIUS, 1.0);
                level.playSound(null, centre.x, centre.y, centre.z, SoundEvents.HEAVY_CORE_PLACE, SoundSource.PLAYERS, 2.0F, 0.45F);
            }
            return tick + 1 < Tuning.SENTENCE_DURATION;
        });
        return true;
    }

    private static List<LivingEntity> enemiesInField(ServerPlayer player, Vec3 centre) {
        double r2 = Tuning.SENTENCE_RADIUS * Tuning.SENTENCE_RADIUS;
        return T3Combat.enemiesNear(player, centre, Tuning.SENTENCE_RADIUS + 3.0).stream().filter(e -> {
            double dx = e.getX() - centre.x, dz = e.getZ() - centre.z;
            return dx * dx + dz * dz <= r2 && Math.abs(e.getY() - centre.y) <= 3.0;
        }).toList();
    }

    /** Holds an enemy in place: deep Slowness (Paper pressure); a mob also loses its horizontal motion and path. */
    private static void root(LivingEntity e) {
        e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 10, Tuning.PRESSURE_SLOWNESS_LEVEL, false, false, true));
        if (e instanceof Mob mob) {
            mob.getNavigation().stop();
            mob.setDeltaMovement(0.0, Math.min(0.0, mob.getDeltaMovement().y), 0.0);
        }
    }

    // ------------------------------------------------------------------ test / command entry

    @Override
    public boolean forceSkill(ServerPlayer player, ItemStack stack, T3Skill skill, @Nullable Vec3 at) {
        forcedAt = at;
        try {
            return switch (skill) {
                case RIGHT -> rightClick(player, stack);
                case F -> onFKey(player, stack);
                case PASSIVE -> {
                    LivingEntity target = T3Combat.nearestEnemy(player, at != null ? at : player.position(), 16.0);
                    yield target != null && applyMortal(player, target);
                }
                default -> false;
            };
        } finally {
            forcedAt = null;
        }
    }

    @Override
    public String describeState(ServerPlayer player) {
        return "marks near " + marksNear(player, Tuning.MARK_COUNT_RADIUS) + ", empowered " + isEmpowered(player)
                + ", empower cd " + empower.remainingTicks(player) + "t, final_judgment cd " + judgment.remainingTicks(player)
                + "t, deaths_oppression cd " + oppression.remainingTicks(player) + "t, death_sentence cd "
                + sentence.remainingTicks(player) + "t, running tasks " + T3Scheduler.activeFor(player);
    }
}
