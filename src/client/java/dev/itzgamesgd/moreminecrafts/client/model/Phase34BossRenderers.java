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
import java.util.Set;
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
 *   <li>Rift-Weaver body hides its two arm bones; each arm is drawn by its own {@link RiftWeaverArm} entity.</li>
 *   <li>Ferryman: hover bob plus simple pose cues per skill.</li>
 *   <li>Sea dragon: a travelling wave along the spine chain, faster and wider while swimming.</li>
 *   <li>Ferryman skulls: a placeholder cube (owner: test-only shapes are enough for now).</li>
 * </ul>
 */
public final class Phase34BossRenderers {
    private Phase34BossRenderers() {}

    private static final int FULL_BRIGHT = 0xF000F0;

    public static void registerAll() {
        EntityRendererRegistry.register(BoneMobs.CRYING_OBSIDIAN_RIFT_WEAVER, ctx -> new Procedural<>(ctx,
                "crying_obsidian_rift_weaver", CryingObsidianRiftWeaver.Tuning.SCALE, 1.6F,
                Set.of("arm_gauntlet", "arm_slender"), Phase34BossRenderers::animateRiftWeaver));
        EntityRendererRegistry.register(BoneMobs.RIFT_WEAVER_ARM, ArmRenderer::new);
        EntityRendererRegistry.register(BoneMobs.SOUL_LANTERN_FERRYMAN, ctx -> new Procedural<>(ctx,
                "soul_lantern_ferryman", 1.0F, 0.7F, Set.of(), Phase34BossRenderers::animateFerryman));
        EntityRendererRegistry.register(BoneMobs.FERRYMAN_SKULL, SkullRenderer::new);
        EntityRendererRegistry.register(BoneMobs.HYDROTHERMAL_PRISMARINE_SEA_DRAGON, ctx -> new Procedural<>(ctx,
                "hydrothermal_prismarine_sea_dragon", 1.0F, 1.2F, Set.of(), new DragonWave()));
    }

    // ------------------------------------------------------------------ procedural animators

    interface Animator {
        void animate(BoneModelLoader.Loaded model, State s);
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
            default -> { }
        }
    }

    /**
     * Bends every spine link a little about the axis across its own length, with a phase lag down the chain, so the
     * bends add up into a wave running from head to tail. Small angles: the rotation vector maps straight to Euler.
     */
    private static final class DragonWave implements Animator {
        private Vector3f[] bend, sway;

        private void init(BoneModelLoader.Loaded m) {
            int n = 0;
            while (m.bones().containsKey("seg_" + n)) n++;
            Vector3f[] pivot = new Vector3f[n];
            Vector3f acc = new Vector3f();
            for (int i = 0; i < n; i++) {
                ModelPart p = m.require("seg_" + i);
                PartPose pose = p.getInitialPose();
                acc = new Vector3f(acc).add(pose.x(), pose.y(), pose.z());
                pivot[i] = acc;
            }
            bend = new Vector3f[n];
            sway = new Vector3f[n];
            for (int i = 0; i < n; i++) {
                Vector3f t = i + 1 < n ? new Vector3f(pivot[i + 1]).sub(pivot[i]) : new Vector3f(pivot[i]).sub(pivot[Math.max(0, i - 1)]);
                if (t.lengthSquared() < 1.0E-6F) t.set(0, 1, 0);
                t.normalize();
                Vector3f a = new Vector3f(t).cross(0, 1, 0);
                if (a.lengthSquared() < 1.0E-3F) a.set(1, 0, 0);
                a.normalize();
                bend[i] = a;
                sway[i] = new Vector3f(t).cross(a).normalize();
            }
        }

        @Override
        public void animate(BoneModelLoader.Loaded m, State s) {
            if (bend == null) init(m);
            float swim = Math.min(1.0F, s.speed * 6.0F);
            float phase = s.ageInTicks * (0.10F + 0.25F * swim);
            float amp = 0.035F + 0.045F * swim;
            for (int i = 0; i < bend.length; i++) {
                ModelPart p = m.require("seg_" + i);
                float w1 = amp * (float) Math.sin(phase - i * 0.45F);
                float w2 = amp * 0.5F * (float) Math.sin(phase * 0.7F - i * 0.35F + 1.3F);
                p.xRot += bend[i].x * w1 + sway[i].x * w2;
                p.yRot += bend[i].y * w1 + sway[i].y * w2;
                p.zRot += bend[i].z * w1 + sway[i].z * w2;
            }
        }
    }

    // ------------------------------------------------------------------ shared procedural mob renderer

    public static final class State extends LivingEntityRenderState {
        int pose;
        float poseTicks;
        float speed;
    }

    static final class Procedural<T extends BoneSkillMonster> extends MobRenderer<T, State, ProceduralModel> {
        private final Identifier texture;
        private final float scale;
        private final Map<T, int[]> poseStart = new WeakHashMap<>();

        Procedural(EntityRendererProvider.Context ctx, String id, float scale, float shadow, Set<String> hidden, Animator animator) {
            super(ctx, new ProceduralModel(BoneModelLoader.load(ctx.getResourceManager(), ModIds.id("entity_models/" + id + ".json")),
                    hidden, animator), shadow * scale);
            this.texture = ModIds.id("textures/entity/" + id + ".png");
            this.scale = scale;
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
        private final Set<String> hidden;
        private final Animator animator;

        ProceduralModel(BoneModelLoader.Loaded loaded, Set<String> hidden, Animator animator) {
            super(loaded.root());
            this.loaded = loaded;
            this.hidden = hidden;
            this.animator = animator;
        }

        @Override
        public void setupAnim(State s) {
            super.setupAnim(s);
            for (String h : hidden) loaded.require(h).visible = false;
            if (!s.isInvisible) animator.animate(loaded, s);
        }
    }

    // ------------------------------------------------------------------ Rift-Weaver arm

    public static final class ArmState extends EntityRenderState {
        int side;
        float yaw;
        boolean hurt;
    }

    static final class ArmRenderer extends EntityRenderer<RiftWeaverArm, ArmState> {
        private static final Identifier TEXTURE = ModIds.id("textures/entity/crying_obsidian_rift_weaver.png");
        private final EntityModel<ArmState>[] models;

        @SuppressWarnings("unchecked")
        ArmRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
            models = new EntityModel[2];
            String[] bones = {"arm_gauntlet", "arm_slender"};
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
        }

        @Override
        public void submit(ArmState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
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
    }

    static final class SkullRenderer extends EntityRenderer<FerrymanSkull, SkullState> {
        private static final Identifier TEXTURE = ModIds.id("textures/entity/soul_lantern_ferryman.png");
        private final EntityModel<SkullState> model;

        SkullRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
            ModelPart.Cube cube = new ModelPart.Cube(0, 0, -3.0F, -3.0F, -3.0F, 6.0F, 6.0F, 6.0F, 0.0F, 0.0F, 0.0F, false, 64, 64,
                    EnumSet.allOf(Direction.class));
            model = new EntityModel<>(new ModelPart(List.of(), Map.of("skull", new ModelPart(List.of(cube), Map.of())))) {};
        }

        @Override
        public SkullState createRenderState() {
            return new SkullState();
        }

        @Override
        public void extractRenderState(FerrymanSkull skull, SkullState state, float partialTick) {
            super.extractRenderState(skull, state, partialTick);
            state.hurt = skull.hurtTime > 0;
        }

        @Override
        public void submit(SkullState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
            pose.pushPose();
            pose.translate(0.0F, 0.25F, 0.0F);
            pose.rotateDegrees(Axis.YP, state.ageInTicks * 12.0F);
            pose.rotateDegrees(Axis.XP, state.ageInTicks * 7.0F);
            int overlay = OverlayTexture.pack(OverlayTexture.u(0.0F), OverlayTexture.v(state.hurt));
            collector.submitModel(model, state, pose, RenderTypes.entityCutout(TEXTURE), FULL_BRIGHT, overlay, 0);
            pose.popPose();
            super.submit(state, pose, collector, camera);
        }
    }
}
