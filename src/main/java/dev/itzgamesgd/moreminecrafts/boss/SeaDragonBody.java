package dev.itzgamesgd.moreminecrafts.boss;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * Server side of the sea dragon's body (owner 2026-12-15: per-segment hitboxes, every segment takes the same damage).
 * The body is drawn on the client only (see the renderer's DragonBody), so the server keeps the same head trail and
 * the same stretch factor and lays {@link SeaDragonSegment} hitboxes along it: on the model's resting S-coil while the
 * dragon floats, on the path the head has swum while it travels, and blended in between, as the renderer does.
 * Every hit on a segment is passed to the dragon unchanged.
 */
final class SeaDragonBody {
    static final class Tuning {
        private Tuning() {}
        /** Edge of each segment's cube hitbox, in blocks (PROVISIONAL: generous over the thin spine so it can be hit). */
        static final float SEGMENT_SIZE = 1.0F;
        /** A segment that its dragon has not moved for this many ticks removes itself. */
        static final int ORPHAN_TICKS = 5;
    }

    /**
     * Sampled spine links of {@code entity_models/hydrothermal_prismarine_sea_dragon.json} (44 links, 7.26 blocks):
     * link index, distance along the spine from the head link in blocks, and the link's resting pivot in model pixels
     * (summed parent-relative offsets). One sample about every 0.85 blocks, head to tail tip.
     */
    static final int[] LINKS = {4, 9, 13, 17, 21, 26, 31, 38};
    static final double[] ARC = {0.763, 1.780, 2.598, 3.414, 4.221, 5.128, 5.921, 6.825};
    static final double[][] REST = {
            {1.87, -14.48, 5.11}, {1.87, -1.54, -3.54}, {1.87, 7.33, -12.76}, {1.93, 18.67, -8.40},
            {-3.73, 20.67, 1.51}, {-4.52, 19.89, 12.43}, {7.72, 19.07, 10.92}, {6.55, 17.01, 1.05}};
    /** Resting pivot of the head link (seg_0) in model pixels. */
    static final double[] HEAD = {1.8662, -23.4089, -2.2715};
    static final double CHAIN = 7.26;

    private final PrismarineSeaDragon dragon;
    private final ArrayDeque<Vec3> trail = new ArrayDeque<>();
    private final List<SeaDragonSegment> segments = new ArrayList<>();
    private float swim;

    SeaDragonBody(PrismarineSeaDragon dragon) {
        this.dragon = dragon;
    }

    /** Model pixels -> offset from the entity position (mirrors the renderer: flip, -1.501, body yaw). */
    static Vec3 modelToWorld(double[] m, double yBodyRot) {
        double a = Math.toRadians(180.0 - yBodyRot);
        double x = -m[0] / 16.0, y = -(m[1] / 16.0 - 1.501), z = m[2] / 16.0;
        double c = Math.cos(a), s = Math.sin(a);
        return new Vec3(x * c + z * s, y, -x * s + z * c);
    }

    float swim() {
        return swim;
    }

    List<SeaDragonSegment> segments() {
        return segments;
    }

    /** Centre of segment {@code k} this tick. */
    Vec3 centre(int k) {
        Vec3 rest = dragon.position().add(modelToWorld(REST[k], dragon.yBodyRot));
        if (swim <= 0.0F) return rest;
        Vec3 along = pointAt(ARC[k]);
        return rest.lerp(along, swim);
    }

    void tick(ServerLevel level) {
        Vec3 head = dragon.position().add(modelToWorld(HEAD, dragon.yBodyRot));
        Vec3 prev = trail.peekFirst();
        if (prev != null && prev.distanceTo(head) > 3.0) trail.clear(); // teleported
        if (prev == null || prev.distanceTo(head) > 0.02) trail.addFirst(head);
        double kept = 0;
        Vec3 before = null;
        for (Iterator<Vec3> it = trail.iterator(); it.hasNext(); ) {
            Vec3 p = it.next();
            if (before != null) kept += before.distanceTo(p);
            if (kept > CHAIN + 2.0) it.remove();
            before = p;
        }
        double speed = dragon.position().subtract(dragon.xo, dragon.yo, dragon.zo).length();
        float target = (float) Math.max(0.0, Math.min(1.0, (speed - 0.03) / 0.08));
        swim += (target - swim) * (target > swim ? 0.15F : 0.035F); // stretch fast, curl back slowly

        segments.removeIf(s -> s.isRemoved());
        if (segments.size() != LINKS.length) {
            for (SeaDragonSegment s : segments) s.discard();
            segments.clear();
            for (int k = 0; k < LINKS.length; k++) {
                SeaDragonSegment s = SeaDragonSegment.create(level, dragon, k);
                if (s == null) return;
                Vec3 c = centre(k);
                s.snapTo(c.x, c.y - Tuning.SEGMENT_SIZE * 0.5, c.z, 0.0F, 0.0F);
                level.addFreshEntity(s);
                segments.add(s);
            }
        }
        for (int k = 0; k < segments.size(); k++) {
            Vec3 c = centre(k);
            segments.get(k).follow(c.x, c.y - Tuning.SEGMENT_SIZE * 0.5, c.z);
        }
    }

    void removeAll() {
        for (SeaDragonSegment s : segments) s.discard();
        segments.clear();
    }

    /** Point {@code s} blocks back along the head trail (extended straight behind the body past its end). */
    private Vec3 pointAt(double s) {
        double yaw = Math.toRadians(dragon.yBodyRot);
        Vec3 backward = new Vec3(Math.sin(yaw), 0, -Math.cos(yaw));
        Vec3 head = dragon.position().add(modelToWorld(HEAD, dragon.yBodyRot));
        List<Vec3> path = new ArrayList<>();
        path.add(head);
        for (Vec3 p : trail) if (p.distanceTo(head) > 0.05 || path.size() > 1) path.add(p);
        double walked = 0;
        for (int i = 0; i + 1 < path.size(); i++) {
            Vec3 a = path.get(i), b = path.get(i + 1);
            double d = a.distanceTo(b);
            if (walked + d >= s && d > 1.0E-6) return a.add(b.subtract(a).scale((s - walked) / d));
            walked += d;
        }
        Vec3 last = path.get(path.size() - 1);
        Vec3 dir = path.size() >= 2 ? last.subtract(path.get(path.size() - 2)) : backward;
        dir = dir.lengthSqr() < 1.0E-8 ? backward : dir.normalize();
        return last.add(dir.scale(s - walked));
    }
}
