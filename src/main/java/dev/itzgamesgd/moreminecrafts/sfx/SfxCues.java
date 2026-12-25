package dev.itzgamesgd.moreminecrafts.sfx;

import dev.itzgamesgd.moreminecrafts.core.ModIds;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Named sound cues of the T3 weapons, the sound twin of {@code VfxCues} (owner 2026-12-16 / 2026-12-19, T3 design §1.5:
 * one shared {@code SfxCues}, moments, positions, volumes and pitches unchanged, vanilla sounds for now). Skill code only
 * says WHAT sounds and WHERE ({@link #play}); this class decides what is heard.
 *
 * <p>Each cue is one or more layers played at the same instant. A layer is a mod sound event
 * ({@code moreminecrafts:<cue>} for the first layer, {@code moreminecrafts:<cue>_<n>} for layer n &ge; 2) whose
 * {@code sounds.json} entry points at the listed vanilla event ({@code "type": "event"}), so it sounds exactly like the
 * vanilla sound while carrying the weapon's own subtitle (first layer only; later layers have no subtitle so one moment
 * shows one subtitle). The mod event copies the vanilla event's hearing range rule.
 *
 * <p>Final sounds: either point the cue's {@code sounds.json} entry at the final {@code .ogg}, or register a
 * {@link #replace replacement} (called once at mod start). Rules, so replacing sounds never changes gameplay:
 * <ul>
 *   <li>Cues carry no gameplay: damage, timing and hit tests stay in the skill.</li>
 *   <li>Sounds go to every nearby player (no caster-only sounds, owner 2026-12-19).</li>
 * </ul>
 */
public final class SfxCues {
    private SfxCues() {}

    /** One placeholder layer: the vanilla sound and the volume / pitch the skill used before the cue existed. */
    public record Layer(SoundEvent vanilla, float volume, float pitch) {}

    private static Layer l(SoundEvent vanilla, float volume, float pitch) {
        return new Layer(vanilla, volume, pitch);
    }

    /** One cue per sound moment. Names say who and what; add new ones next to their skill. */
    public enum Cue {
        // T3 Flame Axe (화염 도끼, design §2.3)
        T3_FLAME_AXE_GROUND_SPLIT(l(SoundEvents.ANVIL_LAND, 1.2F, 0.5F), l(SoundEvents.GENERIC_EXPLODE.value(), 0.8F, 0.6F)),
        T3_FLAME_AXE_WAVE(l(SoundEvents.FIRECHARGE_USE, 1.2F, 0.6F)),
        T3_FLAME_AXE_PILLAR_CAST(l(SoundEvents.BLAZE_SHOOT, 1.0F, 0.6F)),
        T3_FLAME_AXE_PILLAR_ERUPT(l(SoundEvents.FIRECHARGE_USE, 1.0F, 0.8F)),
        // T3 Thunder God's Axe (뇌신의 도끼, design §2.4)
        T3_THUNDER_CHAIN(l(SoundEvents.LIGHTNING_BOLT_IMPACT, 0.6F, 1.6F)),
        T3_THUNDER_STRIKE_CAST(l(SoundEvents.TRIDENT_THUNDER.value(), 1.0F, 1.2F)),
        /** Pitch rises by 0.1 per wave: callers pass {@code wave * 0.1F} as the pitch offset. */
        T3_THUNDER_STRIKE_BOLT(l(SoundEvents.LIGHTNING_BOLT_IMPACT, 0.8F, 1.0F)),
        T3_THUNDER_BURST_CAST(l(SoundEvents.TRIDENT_THUNDER.value(), 1.1F, 0.85F)),
        // T3 Holy Sword Solaris (성검 · 솔라리스, design §2.5)
        T3_SOLARIS_LIGHT_PILLAR(l(SoundEvents.AMETHYST_BLOCK_CHIME, 1.0F, 1.7F)),
        T3_SOLARIS_ONE_POINT_CAST(l(SoundEvents.BEACON_ACTIVATE, 0.8F, 1.6F)),
        T3_SOLARIS_ONE_POINT_IMPACT(l(SoundEvents.ANVIL_LAND, 1.0F, 1.5F)),
        T3_SOLARIS_SANCTUARY(l(SoundEvents.BEACON_POWER_SELECT, 1.2F, 0.8F)),
        T3_SOLARIS_METEOR_IMPACT(l(SoundEvents.GENERIC_EXPLODE.value(), 0.7F, 0.8F)),
        // T3 Thanatos Mace (타나토스의 철퇴, design §2.1)
        T3_THANATOS_SOUL_RIFT(l(SoundEvents.HEAVY_CORE_PLACE, 0.65F, 0.65F)),
        T3_THANATOS_MORTAL_IMPACT(l(SoundEvents.ANVIL_LAND, 0.9F, 0.55F)),
        T3_THANATOS_OPPRESSION(l(SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.2F, 0.6F)),
        T3_THANATOS_EMPOWER(l(SoundEvents.SOUL_ESCAPE.value(), 1.0F, 0.7F)),
        T3_THANATOS_JUDGMENT_CHARGE(l(SoundEvents.WARDEN_SONIC_CHARGE, 1.0F, 0.8F)),
        T3_THANATOS_JUDGMENT_IMPACT(l(SoundEvents.MACE_SMASH_GROUND_HEAVY, 2.0F, 0.45F)),
        T3_THANATOS_SENTENCE_FIELD(l(SoundEvents.SOUL_SAND_BREAK, 1.5F, 0.5F)),
        T3_THANATOS_SENTENCE_IMPACT(l(SoundEvents.HEAVY_CORE_PLACE, 2.0F, 0.45F)),
        // T3 Moonlit Afterglow (월야잔광, design §2.6)
        T3_MOONLIT_AFTERGLOW_SLASH(l(SoundEvents.PLAYER_ATTACK_SWEEP, 0.6F, 1.6F)),
        T3_MOONLIT_DESCENT_RISE(l(SoundEvents.BREEZE_JUMP, 1.0F, 1.2F)),
        T3_MOONLIT_DESCENT_LANDING(l(SoundEvents.MACE_SMASH_GROUND, 1.0F, 1.4F)),
        T3_MOONLIT_DESCENT_SLASH(l(SoundEvents.PLAYER_ATTACK_SWEEP, 1.2F, 0.8F)),
        T3_MOONLIT_BOOMERANG(l(SoundEvents.TRIDENT_RIPTIDE_3.value(), 1.0F, 1.5F)),
        // T3 Poseidon Spear (포세이돈의 창, design §2.2)
        T3_POSEIDON_PRESSURE_BURST(l(SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1.1F, 1.3F),
                l(SoundEvents.TRIDENT_THUNDER.value(), 0.5F, 1.6F)),
        T3_POSEIDON_SPEAR_THROW(l(SoundEvents.TRIDENT_THROW.value(), 1.0F, 1.0F)),
        T3_POSEIDON_SPEAR_HIT(l(SoundEvents.TRIDENT_HIT, 1.0F, 1.05F)),
        T3_POSEIDON_SPEAR_HIT_GROUND(l(SoundEvents.TRIDENT_HIT_GROUND, 1.0F, 1.0F)),
        T3_POSEIDON_SPEAR_RETURN(l(SoundEvents.TRIDENT_RETURN, 1.0F, 1.15F)),
        T3_POSEIDON_FLIGHT_START(l(SoundEvents.TRIDENT_RIPTIDE_2.value(), 1.0F, 1.15F)),
        T3_POSEIDON_FLIGHT_VAULT(l(SoundEvents.BREEZE_JUMP, 1.0F, 1.3F), l(SoundEvents.TRIDENT_RETURN, 1.0F, 1.35F)),
        T3_POSEIDON_DOMAIN_ARM(l(SoundEvents.CONDUIT_ACTIVATE, 0.9F, 1.35F)),
        T3_POSEIDON_DOMAIN_CREATE(l(SoundEvents.CONDUIT_ACTIVATE, 1.5F, 0.75F)),
        /** New moment (owner 2026-12-19): sea dragon + water pillars start rising. Vanilla choice is PROVISIONAL. */
        T3_POSEIDON_DOMAIN_RISE(l(SoundEvents.BUBBLE_COLUMN_UPWARDS_INSIDE, 1.5F, 0.8F),
                l(SoundEvents.ELDER_GUARDIAN_AMBIENT, 1.0F, 0.6F)),
        T3_POSEIDON_DOMAIN_MEGA_PILLAR(l(SoundEvents.TRIDENT_RIPTIDE_3.value(), 1.6F, 0.75F)),
        T3_POSEIDON_DOMAIN_DASH(l(SoundEvents.TRIDENT_RIPTIDE_1.value(), 1.0F, 1.25F)),
        T3_POSEIDON_DOMAIN_VOLLEY(l(SoundEvents.TRIDENT_THROW.value(), 1.2F, 1.25F)),
        // T3 Frozen Sword (빙결검, design §2.7)
        T3_FROST_HIT(l(SoundEvents.PLAYER_HURT_FREEZE, 0.7F, 1.35F)),
        T3_FROST_SPIKE(l(SoundEvents.GLASS_BREAK, 0.75F, 1.45F)),
        T3_FROST_WALL(l(SoundEvents.AMETHYST_BLOCK_CHIME, 1.0F, 1.6F)),
        T3_FROST_WALL_BLOCK(l(SoundEvents.GLASS_HIT, 0.9F, 1.8F)),
        T3_FROST_DOMAIN_CAST(l(SoundEvents.GLASS_BREAK, 1.6F, 0.6F), l(SoundEvents.PLAYER_HURT_FREEZE, 1.4F, 0.75F)),
        /** New moment (owner 2026-12-19): the glacier domain ends and its blocks are restored. Vanilla choice is PROVISIONAL. */
        T3_FROST_DOMAIN_END(l(SoundEvents.POWDER_SNOW_BREAK, 1.5F, 0.7F), l(SoundEvents.AMETHYST_BLOCK_CHIME, 1.2F, 0.6F));

        private final List<Layer> layers;
        private final SoundEvent[] events;

        Cue(Layer... layers) {
            this.layers = List.of(layers);
            this.events = new SoundEvent[layers.length];
        }

        public List<Layer> layers() {
            return layers;
        }

        /** Mod sound event id of layer {@code index} (0-based). */
        public Identifier eventId(int index) {
            String base = name().toLowerCase(Locale.ROOT);
            return ModIds.id(index == 0 ? base : base + "_" + (index + 1));
        }

        /** Subtitle translation key (first layer only). */
        public String subtitleKey() {
            return "subtitles.moreminecrafts." + name().toLowerCase(Locale.ROOT);
        }

        /** The registered mod event of layer {@code index}, or null before {@link #register()}. */
        @Nullable public SoundEvent event(int index) {
            return events[index];
        }
    }

    /**
     * Final-SFX hook: a replacement registered for a cue plays instead of the placeholder layers (return true), or in
     * addition to them (return false). {@code pitchOffset} is what the skill passed to {@link #play(ServerLevel, Cue, Vec3, float)}.
     */
    @FunctionalInterface
    public interface Replacement {
        boolean play(ServerLevel level, Cue cue, Vec3 at, float pitchOffset);
    }

    private static final Map<Cue, Replacement> REPLACEMENTS = new EnumMap<>(Cue.class);
    private static boolean registered;

    /** Registers the final sound for {@code cue}; {@code null} removes it. */
    public static void replace(Cue cue, @Nullable Replacement replacement) {
        if (replacement == null) REPLACEMENTS.remove(cue);
        else REPLACEMENTS.put(cue, replacement);
    }

    /** Registers one mod sound event per cue layer. Called once at mod start. */
    public static void register() {
        if (registered) return;
        registered = true;
        for (Cue cue : Cue.values()) {
            for (int i = 0; i < cue.layers.size(); i++) {
                Identifier id = cue.eventId(i);
                SoundEvent vanilla = cue.layers.get(i).vanilla();
                SoundEvent event = vanilla.fixedRange()
                        .map(range -> SoundEvent.createFixedRangeEvent(id, range))
                        .orElseGet(() -> SoundEvent.createVariableRangeEvent(id));
                cue.events[i] = Registry.register(BuiltInRegistries.SOUND_EVENT, id, event);
            }
        }
    }

    /** Plays {@code cue} at {@code at} to every nearby player. */
    public static void play(ServerLevel level, Cue cue, Vec3 at) {
        play(level, cue, at, 0.0F);
    }

    /** As {@link #play(ServerLevel, Cue, Vec3)}, with {@code pitchOffset} added to every layer's pitch. */
    public static void play(ServerLevel level, Cue cue, Vec3 at, float pitchOffset) {
        Replacement r = REPLACEMENTS.get(cue);
        if (r != null && r.play(level, cue, at, pitchOffset)) return;
        for (int i = 0; i < cue.layers.size(); i++) {
            Layer layer = cue.layers.get(i);
            SoundEvent event = cue.events[i] != null ? cue.events[i] : layer.vanilla();
            level.playSound(null, at.x, at.y, at.z, event, SoundSource.PLAYERS, layer.volume(), layer.pitch() + pitchOffset);
        }
    }
}
