package dev.itzgamesgd.moreminecrafts.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.itzgamesgd.moreminecrafts.boss.CryingObsidianRiftWeaver;
import dev.itzgamesgd.moreminecrafts.boss.FerrymanSkull;
import dev.itzgamesgd.moreminecrafts.boss.RiftWeaverArm;
import dev.itzgamesgd.moreminecrafts.core.ModIds;
import dev.itzgamesgd.moreminecrafts.mob.bone.BoneMobs;
import dev.itzgamesgd.moreminecrafts.mob.bone.BoneSkillMonster;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import org.joml.Vector3f;

/**
 * Client rendering of the Phase 3/4 bosses. Their owner-supplied models ship without bones or clips, so
 * tools/bbmodel/rig_phase34_bosses.py only regroups cubes (Rift-Weaver arms, the sea dragon's 44-link spine) and all
 * motion here is procedural:
 * <ul>
 *   <li>Rift-Weaver body hides the two floating-arm pieces; each is drawn by its own {@link RiftWeaverArm} entity.</li>
 *   <li>Ferryman: hover bob plus simple pose cues per skill.</li>
 *   <li>Sea dragon: a travelling wave along the spine chain, faster and wider while swimming.</li>
 *   <li>Ferryman skulls: a placeholder cube (owner: test-only shapes are enough for now).</li>
 * </ul>
 */
public final class Phase34BossRenderers {
    private Phase34BossRenderers() {}

    private static final int FULL_BRIGHT = 0xF000F0;
    /** Rift-Weaver arm-piece bones, indexed by {@link RiftWeaverArm} side. */
    private static final String[] RIFT_BONES = {"arm_gauntlet", "arm_upper"};

    public static void registerAll() {
        EntityRendererRegistry.register(BoneMobs.CRYING_OBSIDIAN_RIFT_WEAVER, ctx -> new Procedural<>(ctx,
                "crying_obsidian_rift_weaver", CryingObsidianRiftWeaver.Tuning.SCALE, 1.6F,
                List.of(RIFT_BONES[0], RIFT_BONES[1]), Phase34BossRenderers::animateRiftWeaver));
        EntityRendererRegistry.register(BoneMobs.RIFT_WEAVER_ARM, ArmRenderer::new);
        EntityRendererRegistry.register(BoneMobs.SOUL_LANTERN_FERRYMAN, ctx -> new Procedural<>(ctx,
                "soul_lantern_ferryman", 1.0F, 0.7F, List.of(), Phase34BossRenderers::animateFerryman));
        EntityRendererRegistry.register(BoneMobs.FERRYMAN_SKULL, ctx -> new SkullRenderer<FerrymanSkull>(ctx, "soul_lantern_ferryman", 6.0F));
        EntityRendererRegistry.register(BoneMobs.RIFT_ARENA_DISPLAY, ctx -> new net.minecraft.client.renderer.entity.DisplayRenderer.ItemDisplayRenderer(ctx) {});
        EntityRendererRegistry.register(BoneMobs.SEA_DRAGON_SEGMENT, net.minecraft.client.renderer.entity.NoopRenderer::new);
        EntityRendererRegistry.register(BoneMobs.SEA_DRAGON_ORB, ctx -> new SkullRenderer<dev.itzgamesgd.moreminecrafts.boss.SeaDragonOrb>(ctx, "hydrothermal_prismarine_sea_dragon", 16.0F));
        EntityRendererRegistry.register(BoneMobs.HYDROTHERMAL_PRISMARINE_SEA_DRAGON, ctx -> new Procedural<>(ctx,
                "hydrothermal_prismarine_sea_dragon", 1.0F, 1.2F, List.of(), new DragonBody()));
    }

    // ------------------------------------------------------------------ procedural animators

    interface Animator {
        void animate(BoneModelLoader.Loaded model, State s);

        /** Called once with the loaded model (rest pose). */
        default void bind(BoneModelLoader.Loaded model) {}

        /** Per-frame data from the entity into the render state. */
        default void extract(net.minecraft.world.entity.Mob mob, State s, float partialTick) {}
    }

    private static void animateRiftWeaver(BoneModelLoader.Loaded m, State s) {
        ModelPart root = m.require("root");
        root.y += (float) Math.sin(s.ageInTicks * 0.06F) * 0.4F;
        switch (s.pose) {
            case 1 -> root.xRot += 0.14F * (float) Math.sin(Math.min(1.0F, s.poseTicks / 14.0F) * Math.PI); // arm strike lean
            case 3 -> root.xRot -= Math.min(0.12F, s.poseTicks * 0.01F);                                       // eye laser rear-up
            case 6 -> root.yRot += s.poseTicks < 10 ? s.poseTicks * 0.06F : 0.6F;                                // gravity warp turn
            default -> { }
        }
    }

    private static void animateFerryman(BoneModelLoader.Loaded m, State s) {
        ModelPart root = m.require("root");
        root.y += (float) Math.sin(s.ageInTicks * 0.1F) * 1.2F;
        root.zRot += (float) Math.sin(s.ageInTicks * 0.05F) * 0.04F;
        switch (s.pose) {
            case 1 -> root.yRot += (float) Math.sin(Math.min(1.0F, s.poseTicks / 16.0F) * Math.PI) * 0.7F; // scythe swing
            case 2 -> root.xRot -= Math.min(0.18F, s.poseTicks * 0.02F);                                    // lean back, circle behind
            case 4 -> root.yRot += s.poseTicks * 0.05F;                                                     // slow turn while casting
            case 5 -> root.xRot += Math.min(0.15F, s.poseTicks * 0.01F);                                    // omen: lean in
            case 6 -> root.xRot -= Math.min(0.12F, s.poseTicks * 0.015F);                                   // soul wave: rise back, staff up
            default -> { }
        }
    }

    /**
     * Sea dragon body (owner 2026-12-09, option A). While swimming, every spine link is laid along the path the head has
     * just swum (head trail sampled each tick, links spaced by their rest lengths), so the body stretches out and its
     * turns travel down to the tail; when it stops it eases back into the model's S-coil. On top: a slow float (up and
     * down) and a faint body sway. Rotations are computed per link as the shortest arc from its rest direction to the
     * wanted direction in its parent's frame, so the nested chain stays connected.
     */
    private static final class DragonBody implements Animator {
        private int n;
        private Vector3f[] pivot, rest, bend, sway;
        private float[] len;
        private float chain;
        private final Map<net.minecraft.world.entity.Mob, Track> tracks = new WeakHashMap<>();
        private static final float WRIGGLE = 0.5F;         // radians, swim wave amplitude (PROVISIONAL)
        private static final float WRIGGLE_SPEED = 0.32F;  // radians per tick
        private static final float WRIGGLE_STEP = 0.38F;   // phase lag per link (~16-link wavelength)

        private static final class Track {
            final java.util.ArrayDeque<net.minecraft.world.phys.Vec3> points = new java.util.ArrayDeque<>();
            int lastTick = -1;
            float swim;
        }

        @Override
        public void bind(BoneModelLoader.Loaded m) {
            n = 0;
            while (m.bones().containsKey("seg_" + n)) n++;
            pivot = new Vector3f[n];
            Vector3f acc = new Vector3f();
            for (int i = 0; i < n; i++) {
                PartPose pose = m.require("seg_" + i).getInitialPose();
                acc = new Vector3f(acc).add(pose.x(), pose.y(), pose.z());
                pivot[i] = acc;
            }
            rest = new Vector3f[n];
            bend = new Vector3f[n];
            sway = new Vector3f[n];
            len = new float[n];
            chain = 0;
            for (int i = 0; i < n; i++) {
                Vector3f t = i + 1 < n ? new Vector3f(pivot[i + 1]).sub(pivot[i]) : new Vector3f(rest[Math.max(0, i - 1)]);
                len[i] = i + 1 < n ? t.length() / 16.0F : 0.0F;
                chain += len[i];
                if (t.lengthSquared() < 1.0E-6F) t.set(0, 1, 0);
                t.normalize();
                rest[i] = t;
                Vector3f a = new Vector3f(t).cross(0, 1, 0);
                if (a.lengthSquared() < 1.0E-3F) a.set(1, 0, 0);
                bend[i] = a.normalize();
                sway[i] = new Vector3f(t).cross(bend[i]).normalize();
            }
        }

        private static net.minecraft.world.phys.Vec3 rotY(net.minecraft.world.phys.Vec3 v, double a) {
            double c = Math.cos(a), sn = Math.sin(a);
            return new net.minecraft.world.phys.Vec3(v.x * c + v.z * sn, v.y, -v.x * sn + v.z * c);
        }

        /** Model pixels -> offset from the entity position (mirrors LivingEntityRenderer: flip, -1.501, yaw). */
        private static net.minecraft.world.phys.Vec3 modelToWorld(Vector3f m, double a) {
            return rotY(new net.minecraft.world.phys.Vec3(-m.x / 16.0, -(m.y / 16.0 - 1.501), m.z / 16.0), a);
        }

        private static Vector3f worldDirToModel(net.minecraft.world.phys.Vec3 w, double a) {
            net.minecraft.world.phys.Vec3 l = rotY(w, -a);
            return new Vector3f((float) -l.x, (float) -l.y, (float) l.z).normalize();
        }

        private static net.minecraft.world.phys.Vec3 pointAt(List<net.minecraft.world.phys.Vec3> path, double s, net.minecraft.world.phys.Vec3 fallback) {
            double walked = 0;
            for (int i = 0; i + 1 < path.size(); i++) {
                net.minecraft.world.phys.Vec3 a = path.get(i), b = path.get(i + 1);
                double d = a.distanceTo(b);
                if (walked + d >= s && d > 1.0E-6) return a.add(b.subtract(a).scale((s - walked) / d));
                walked += d;
            }
            net.minecraft.world.phys.Vec3 last = path.get(path.size() - 1);
            net.minecraft.world.phys.Vec3 dir = path.size() >= 2 ? last.subtract(path.get(path.size() - 2)) : fallback;
            dir = dir.lengthSqr() < 1.0E-8 ? fallback : dir.normalize();
            return last.add(dir.scale(s - walked));
        }

        @Override
        public void extract(net.minecraft.world.entity.Mob mob, State s, float partialTick) {
            if (n < 2) return;
            Track tr = tracks.computeIfAbsent(mob, k -> new Track());
            double a = Math.toRadians(180.0F - s.bodyRot);
            net.minecraft.world.phys.Vec3 head = mob.getPosition(partialTick).add(modelToWorld(pivot[0], a));
            if (mob.tickCount != tr.lastTick) {
                net.minecraft.world.phys.Vec3 prev = tr.points.peekFirst();
                if (prev != null && prev.distanceTo(head) > 3.0) tr.points.clear(); // teleported
                if (prev == null || prev.distanceTo(head) > 0.02) tr.points.addFirst(head);
                double kept = 0;
                net.minecraft.world.phys.Vec3 before = null;
                java.util.Iterator<net.minecraft.world.phys.Vec3> it = tr.points.iterator();
                while (it.hasNext()) {
                    net.minecraft.world.phys.Vec3 p = it.next();
                    if (before != null) kept += before.distanceTo(p);
                    if (kept > chain + 2.0) it.remove();
                    before = p;
                }
                double speed = mob.position().subtract(mob.xo, mob.yo, mob.zo).length();
                float target = (float) Math.max(0.0, Math.min(1.0, (speed - 0.03) / 0.08));
                tr.swim += (target - tr.swim) * (target > tr.swim ? 0.15F : 0.035F); // stretch fast, curl back slowly
                tr.lastTick = mob.tickCount;
            }
            s.swim = tr.swim;
            if (s.seg.length != n * 3) s.seg = new float[n * 3];
            List<net.minecraft.world.phys.Vec3> path = new java.util.ArrayList<>();
            path.add(head);
            for (net.minecraft.world.phys.Vec3 p : tr.points) if (p.distanceTo(head) > 0.05 || path.size() > 1) path.add(p);
            double yaw = Math.toRadians(s.bodyRot);
            net.minecraft.world.phys.Vec3 backward = new net.minecraft.world.phys.Vec3(Math.sin(yaw), 0, -Math.cos(yaw));
            org.joml.Quaternionf parent = new org.joml.Quaternionf();
            double walked = 0;
            net.minecraft.world.phys.Vec3 q = pointAt(path, 0, backward);
            Vector3f lastWanted = rest[0];
            for (int i = 0; i < n; i++) {
                Vector3f wanted;
                if (i + 1 < n) {
                    net.minecraft.world.phys.Vec3 next = pointAt(path, walked + len[i], backward);
                    net.minecraft.world.phys.Vec3 dir = next.subtract(q);
                    Vector3f along = worldDirToModel(dir.lengthSqr() < 1.0E-8 ? backward : dir.normalize(), a);
                    // Side-to-side wriggle travelling from head to tail while swimming (about the vertical axis;
                    // model Y is flipped, which only mirrors the phase).
                    float wriggle = WRIGGLE * (float) Math.sin(s.ageInTicks * WRIGGLE_SPEED - i * WRIGGLE_STEP);
                    along = new org.joml.Quaternionf().rotationY(wriggle).transform(along);
                    wanted = new Vector3f(rest[i]).lerp(along, s.swim);
                    if (wanted.lengthSquared() < 1.0E-6F) wanted = along;
                    wanted.normalize();
                    q = next;
                    walked += len[i];
                    lastWanted = wanted;
                } else {
                    wanted = lastWanted;
                }
                Vector3f local = new org.joml.Quaternionf(parent).conjugate().transform(new Vector3f(wanted));
                org.joml.Quaternionf turn = new org.joml.Quaternionf().rotationTo(rest[i], local);
                parent.mul(turn);
                Vector3f e = turn.getEulerAnglesZYX(new Vector3f());
                s.seg[i * 3] = e.x;
                s.seg[i * 3 + 1] = e.y;
                s.seg[i * 3 + 2] = e.z;
            }
        }

        @Override
        public void animate(BoneModelLoader.Loaded m, State s) {
            if (n < 2) return;
            boolean laid = s.seg.length == n * 3;
            float sway = 0.022F * (1.0F - 0.6F * s.swim);
            float phase = s.ageInTicks * 0.07F;
            for (int i = 0; i < n; i++) {
                ModelPart p = m.require("seg_" + i);
                if (laid) {
                    p.xRot += s.seg[i * 3];
                    p.yRot += s.seg[i * 3 + 1];
                    p.zRot += s.seg[i * 3 + 2];
                }
                float w1 = sway * (float) Math.sin(phase - i * 0.35F);
                float w2 = sway * 0.6F * (float) Math.sin(phase * 0.7F - i * 0.28F + 1.3F);
                p.xRot += bend[i].x * w1 + this.sway[i].x * w2;
                p.yRot += bend[i].y * w1 + this.sway[i].y * w2;
                p.zRot += bend[i].z * w1 + this.sway[i].z * w2;
            }
            ModelPart headSeg = m.require("seg_0");
            headSeg.y += (float) Math.sin(s.ageInTicks * 0.05F) * 2.0F;   // float: about 1/8 block up and down
            headSeg.zRot += (float) Math.sin(s.ageInTicks * 0.031F) * 0.025F;
        }
    }

    // ------------------------------------------------------------------ shared procedural mob renderer

    public static final class State extends LivingEntityRenderState {
        int pose;
        float poseTicks;
        float speed;
        float swim;
        float[] seg = new float[0];
        /** Bit i set: hidden bone i (in the renderer's hidden list order) is not drawn by the body. */
        int hiddenMask = ~0;
    }

    static final class Procedural<T extends BoneSkillMonster> extends MobRenderer<T, State, ProceduralModel> {
        private final Identifier texture;
        private final float scale;
        private final Map<T, int[]> poseStart = new WeakHashMap<>();
        private final Animator animator;

        Procedural(EntityRendererProvider.Context ctx, String id, float scale, float shadow, List<String> hidden, Animator animator) {
            super(ctx, new ProceduralModel(BoneModelLoader.load(ctx.getResourceManager(), ModIds.id("entity_models/" + id + ".json")),
                    hidden, animator), shadow * scale);
            this.texture = ModIds.id("textures/entity/" + id + ".png");
            this.scale = scale;
            this.animator = animator;
        }

        @Override
        public State createRenderState() {
            return new State();
        }

        @Override
        public void extractRenderState(T mob, State state, float partialTick) {
            super.extractRenderState(mob, state, partialTick);
            int pose = mob.pose();
            int[] start = poseStart.computeIfAbsent(mob, k -> new int[]{-1, 0});
            if (start[0] != pose) {
                start[0] = pose;
                start[1] = mob.tickCount;
            }
            state.pose = pose;
            state.poseTicks = mob.tickCount - start[1] + partialTick;
            double dx = mob.getX() - mob.xo, dy = mob.getY() - mob.yo, dz = mob.getZ() - mob.zo;
            state.speed = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            animator.extract(mob, state, partialTick);
            state.hiddenMask = mob instanceof CryingObsidianRiftWeaver weaver ? weaver.detachedMask() : ~0;
        }

        @Override
        protected void scale(State state, PoseStack pose) {
            pose.scale(scale, scale, scale);
            super.scale(state, pose);
        }

        @Override
        public Identifier getTextureLocation(State state) {
            return texture;
        }
    }

    static final class ProceduralModel extends EntityModel<State> {
        private final BoneModelLoader.Loaded loaded;
        private final List<String> hidden;
        private final Animator animator;

        ProceduralModel(BoneModelLoader.Loaded loaded, List<String> hidden, Animator animator) {
            super(loaded.root());
            this.loaded = loaded;
            this.hidden = hidden;
            this.animator = animator;
            animator.bind(loaded);
        }

        @Override
        public void setupAnim(State s) {
            super.setupAnim(s);
            for (int i = 0; i < hidden.size(); i++) loaded.require(hidden.get(i)).visible = (s.hiddenMask & (1 << i)) == 0;
            if (!s.isInvisible) animator.animate(loaded, s);
        }
    }

    // ------------------------------------------------------------------ Rift-Weaver arm

    public static final class ArmState extends EntityRenderState {
        int side;
        float yaw;
        boolean hurt;
        boolean detached;
    }

    static final class ArmRenderer extends EntityRenderer<RiftWeaverArm, ArmState> {
        private static final Identifier TEXTURE = ModIds.id("textures/entity/crying_obsidian_rift_weaver.png");
        private final EntityModel<ArmState>[] models;

        @SuppressWarnings("unchecked")
        ArmRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
            models = new EntityModel[2];
            String[] bones = RIFT_BONES;
            for (int i = 0; i < 2; i++) {
                BoneModelLoader.Loaded loaded = BoneModelLoader.load(ctx.getResourceManager(), ModIds.id("entity_models/crying_obsidian_rift_weaver.json"));
                ModelPart arm = loaded.require(bones[i]);
                arm.setInitialPose(PartPose.ZERO);
                arm.resetPose();
                models[i] = new EntityModel<>(new ModelPart(List.of(), Map.of("arm", arm))) {};
            }
        }

        @Override
        public ArmState createRenderState() {
            return new ArmState();
        }

        @Override
        public void extractRenderState(RiftWeaverArm arm, ArmState state, float partialTick) {
            super.extractRenderState(arm, state, partialTick);
            state.side = Math.max(0, Math.min(1, arm.side()));
            state.yaw = arm.getYRot(partialTick);
            state.hurt = arm.hurtTime > 0;
            state.detached = arm.ownerEntity() instanceof CryingObsidianRiftWeaver weaver
                    && (weaver.detachedMask() & (1 << state.side)) != 0;
        }

        @Override
        public void submit(ArmState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
            if (!state.detached) { // attached: the body model draws this piece
                super.submit(state, pose, collector, camera);
                return;
            }
            float s = CryingObsidianRiftWeaver.Tuning.SCALE;
            pose.pushPose();
            pose.translate(0.0F, RiftWeaverArm.HANG[state.side], 0.0F);
            pose.rotateDegrees(Axis.YP, 180.0F - state.yaw);
            pose.scale(-s, -s, s);
            int overlay = OverlayTexture.pack(OverlayTexture.u(0.0F), OverlayTexture.v(state.hurt));
            collector.submitModel(models[state.side], state, pose, RenderTypes.entityCutout(TEXTURE), state.lightCoords, overlay, 0);
            pose.popPose();
            super.submit(state, pose, collector, camera);
        }
    }

    // ------------------------------------------------------------------ Ferryman skull (placeholder shape)

    public static final class SkullState extends EntityRenderState {
        boolean hurt;
        boolean hidden;
    }

    /** Placeholder spinning cube for small boss projectiles (Ferryman skulls, sea dragon current orbs). */
    static final class SkullRenderer<E extends net.minecraft.world.entity.LivingEntity> extends EntityRenderer<E, SkullState> {
        private final Identifier texture;
        private final float half;
        private final EntityModel<SkullState> model;

        SkullRenderer(EntityRendererProvider.Context ctx, String texture, float sizePixels) {
            super(ctx);
            this.texture = ModIds.id("textures/entity/" + texture + ".png");
            this.half = Math.max(0.25F, sizePixels / 32.0F); // the skull keeps its old 6 px cube raised 0.25
            float h = sizePixels / 2.0F;
            ModelPart.Cube cube = new ModelPart.Cube(0, 0, -h, -h, -h, sizePixels, sizePixels, sizePixels, 0.0F, 0.0F, 0.0F, false, 64, 64,
                    EnumSet.allOf(Direction.class));
            model = new EntityModel<>(new ModelPart(List.of(), Map.of("skull", new ModelPart(List.of(cube), Map.of())))) {};
        }

        @Override
        public SkullState createRenderState() {
            return new SkullState();
        }

        @Override
        public void extractRenderState(E entity, SkullState state, float partialTick) {
            super.extractRenderState(entity, state, partialTick);
            state.hurt = entity.hurtTime > 0;
            state.hidden = entity.isInvisible();
        }

        @Override
        public void submit(SkullState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
            if (!state.hidden) {
                pose.pushPose();
                pose.translate(0.0F, half, 0.0F);
                pose.rotateDegrees(Axis.YP, state.ageInTicks * 12.0F);
                pose.rotateDegrees(Axis.XP, state.ageInTicks * 7.0F);
                int overlay = OverlayTexture.pack(OverlayTexture.u(0.0F), OverlayTexture.v(state.hurt));
                collector.submitModel(model, state, pose, RenderTypes.entityCutout(texture), FULL_BRIGHT, overlay, 0);
                pose.popPose();
            }
            super.submit(state, pose, collector, camera);
        }
    }
}
