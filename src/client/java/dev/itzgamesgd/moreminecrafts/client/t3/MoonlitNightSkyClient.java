package dev.itzgamesgd.moreminecrafts.client.t3;

import net.minecraft.client.Minecraft;
import net.minecraft.util.ARGB;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * Client-only night sky of Moonlit Afterglow's 월야 강하 (T3 design §2.6: "하늘만 빠르게 이동하여 밤이 됨", shown only to the
 * caster so multiplayer time never changes). The server sends a duration; the sky turns to night over
 * {@link #TRANSITION_TICKS}, holds, and turns back. The world's day time is not touched: only the sky's
 * environment-attribute values are blended (sun/moon/star angles, star brightness, sky colour).
 * Placeholder look (LIVE VALIDATION PENDING).
 */
public final class MoonlitNightSkyClient {
    public static final int TRANSITION_TICKS = 10;
    private static final float NIGHT_SUN_ANGLE = 180.0F;   // sun straight below
    private static final float NIGHT_MOON_ANGLE = 0.0F;    // moon overhead
    private static final float NIGHT_STAR_BRIGHTNESS = 0.5F;
    private static final Vector3fc NIGHT_SKY = new Vector3f(0.02F, 0.03F, 0.09F);

    private static long startTick = Long.MIN_VALUE;
    private static long endTick = Long.MIN_VALUE;

    private MoonlitNightSkyClient() {}

    /** Server message: night for {@code durationTicks} from now (0 ends it). */
    public static void apply(int durationTicks) {
        long now = now();
        if (durationTicks <= 0) {
            if (endTick > now) endTick = now;
            return;
        }
        if (endTick < now) startTick = now;
        endTick = now + durationTicks;
    }

    private static long now() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level != null ? mc.level.getGameTime() : 0L;
    }

    /** 0 = normal sky, 1 = full night. */
    public static float factor() {
        if (endTick == Long.MIN_VALUE) return 0.0F;
        long now = now();
        float in = (now - startTick) / (float) TRANSITION_TICKS;
        float out = (endTick + TRANSITION_TICKS - now) / (float) TRANSITION_TICKS;
        return Math.max(0.0F, Math.min(1.0F, Math.min(in, out)));
    }

    public static float sunAngle(float base) { return angle(base, NIGHT_SUN_ANGLE); }
    public static float moonAngle(float base) { return angle(base, NIGHT_MOON_ANGLE); }
    public static float starAngle(float base) { return angle(base, NIGHT_SUN_ANGLE); }

    public static float starBrightness(float base) {
        float f = factor();
        return f <= 0.0F ? base : base + (Math.max(base, NIGHT_STAR_BRIGHTNESS) - base) * f;
    }

    public static Vector3fc skyColor(Vector3fc base) {
        float f = factor();
        return f <= 0.0F ? base : ARGB.srgbLerp(f, base, NIGHT_SKY);
    }

    private static float angle(float base, float night) {
        float f = factor();
        if (f <= 0.0F) return base;
        float delta = ((night - base) % 360.0F + 540.0F) % 360.0F - 180.0F; // shortest way round
        return base + delta * f;
    }
}
