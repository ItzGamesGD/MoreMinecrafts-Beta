package dev.itzgamesgd.moreminecrafts.client.model;

/**
 * Render-side crossfade between the animation "layers" of a skill mob: layer {@link #LOCO} is the idle + walk loops,
 * layer i (>= 1) is skill clip i, {@link #DEATH} is the death clip. When the active layer changes the old one is kept
 * running for {@link #FADE_TICKS} while its weight falls 1 -> 0 and the new one's rises 0 -> 1 (smoothstep), so the pose
 * never jumps. Purely visual: the server's skill ids, timing and movement are untouched.
 *
 * Vanilla {@code KeyframeAnimation.apply(long, float)} multiplies its result by the second argument, so weights blend
 * the additive offsets of both layers directly (verified against the 26.3 client jar).
 */
public final class PoseBlend {
    /** PROVISIONAL (owner prompt 2026-12-19: start value 4 ticks). */
    public static final float FADE_TICKS = 4.0F;
    public static final int LOCO = 0;
    public static final int DEATH = 1000;

    private PoseBlend() {}

    /** What the model needs for one frame; filled by {@link Tracker#update}. */
    public static final class Frame {
        public int layer = LOCO;
        public int prevLayer = LOCO;
        /** Eased weight of {@link #layer}; the previous layer gets {@code 1 - weight}. 1 = no fade running. */
        public float weight = 1.0F;
        /** Clip time (ms) of the current layer, already multiplied by the layer's speed. */
        public float ms;
        /** Clip time (ms) of the previous layer, still advancing during the fade. */
        public float prevMs;
    }

    /** Per-entity memory (kept in a WeakHashMap by the renderer). */
    public static final class Tracker {
        private int layer = -1;
        private int prev = LOCO;
        private float switchAge;
        private float prevMsAtSwitch;
        private float prevSpeed = 1.0F;
        private float lastMs;
        private float lastSpeed = 1.0F;
        private float lastAge = -1.0F;

        /**
         * @param ms    elapsed clip time of {@code layer} in ms (already speed-scaled); ignored for LOCO
         * @param speed playback speed of that layer (how fast {@code ms} advances per tick = 50 * speed)
         */
        public void update(Frame out, int newLayer, float ageTicks, float ms, float speed) {
            if (layer < 0 || ageTicks < lastAge - 1.0F) { // first sight, or the entity restarted
                layer = newLayer;
                prev = newLayer;
                switchAge = ageTicks - FADE_TICKS;
            } else if (newLayer != layer) {
                prev = layer;
                prevMsAtSwitch = lastMs;
                prevSpeed = lastSpeed;
                layer = newLayer;
                switchAge = ageTicks;
            }
            lastMs = ms;
            lastSpeed = speed;
            lastAge = ageTicks;
            float t = Math.min(1.0F, Math.max(0.0F, (ageTicks - switchAge) / FADE_TICKS));
            out.layer = layer;
            out.prevLayer = t < 1.0F ? prev : layer;
            out.weight = t * t * (3.0F - 2.0F * t);
            out.ms = ms;
            out.prevMs = prevMsAtSwitch + (ageTicks - switchAge) * 50.0F * prevSpeed;
        }
    }
}
