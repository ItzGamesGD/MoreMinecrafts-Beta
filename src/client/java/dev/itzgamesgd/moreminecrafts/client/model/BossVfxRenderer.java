package dev.itzgamesgd.moreminecrafts.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.itzgamesgd.moreminecrafts.boss.BossVfxEntity;
import dev.itzgamesgd.moreminecrafts.core.ModIds;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import org.jetbrains.annotations.Nullable;

/**
 * Renders {@link BossVfxEntity} with smooth ease-in/ease-out envelopes (no 1-frame pop-in/pop-out), true 32x32 colors
 * (no double-additive white clipping), proper forward-axis alignment, and animated dual-layer 3D laser beams.
 */
public final class BossVfxRenderer extends EntityRenderer<BossVfxEntity, BossVfxRenderer.State> {
    private static final int FULL_BRIGHT = 0xF000F0;
    private static final Identifier BEAM_PURPLE_TEX = ModIds.id("textures/vfx/beam_purple.png");
    private static final Identifier BEAM_CYAN_TEX = ModIds.id("textures/vfx/beam_cyan.png");
    private static final Identifier BEAM_CORE_TEX = ModIds.id("textures/vfx/beam_core.png");

    /**
     * @param litBaseWithEmissive true for dark stone/obsidian models that use world lighting on the base + additive
     *                            _e.png veins; false for pure-energy VFX rendered full-bright in a single pass so
     *                            vivid crimson/cyan/violet colors never clip to white on llvmpipe.
     * @param flipForward         true when the .bbmodel faces -Z (e.g., scythe arc) so yaw aligns with mob facing.
     * @param centeredY           true when the .bbmodel is centered around y=0 instead of sitting on y=0.
     */
    private record VfxSpec(String id, List<String> clips, boolean litBaseWithEmissive, boolean cutout,
                           boolean flipForward, boolean centeredY) {}

    private static final List<VfxSpec> SPECS = List.of(
            new VfxSpec("rift_weaver_crack_pillar", List.of("emerge", "shatter"), true, true, false, false),
            new VfxSpec("rift_weaver_gravity_sigil", List.of("spin"), false, false, false, false),
            new VfxSpec("rift_weaver_countdown_ring", List.of("countdown"), false, false, false, false),
            new VfxSpec("rift_weaver_eye_focus_rings", List.of("charge"), false, false, true, true),
            new VfxSpec("rift_weaver_warp_shackle", List.of("bind"), false, false, false, false),
            new VfxSpec("ferryman_magic_circle", List.of("spin_cw", "spin_ccw"), false, false, false, false),
            new VfxSpec("ferryman_soul_core", List.of("charge"), false, false, false, true),
            new VfxSpec("ferryman_soul_scythe_arc", List.of("slash"), false, false, false, true),
            new VfxSpec("ferryman_omen_gauge_circle", List.of("fill"), false, false, false, false),
            new VfxSpec("ferryman_chain_shackle", List.of("lock"), false, false, false, false),
            new VfxSpec("ferryman_laser_warning_ring", List.of("flash"), false, false, false, false),
            new VfxSpec("sea_dragon_hydrothermal_vent", List.of("erupt"), false, true, false, false),
            new VfxSpec("sea_dragon_whirlpool_disc", List.of("swirl"), false, false, false, false),
            new VfxSpec("sea_dragon_sonar_ring", List.of("pulse"), false, false, false, true)
    );

    public static final class State extends EntityRenderState {
        String modelId = "";
        String clip = "";
        float scale = 1.0F;
        float envelope = 1.0F;
        float yaw;
        float pitch;
        float animSpeed = 1.0F;
        float beamLength;
        float clipElapsedTicks;
    }

    private static final class VfxModel extends EntityModel<State> {
        private final Map<String, KeyframeAnimation> clips;

        VfxModel(ModelPart root, Map<String, KeyframeAnimation> clips) {
            super(root);
            this.clips = clips;
        }

        @Override
        public void setupAnim(State state) {
            super.setupAnim(state);
            KeyframeAnimation anim = clips.get(state.clip);
            if (anim != null) {
                anim.apply((long) (Math.max(0.0F, state.clipElapsedTicks) * 50.0F * state.animSpeed), 1.0F);
            }
        }
    }

    private record Entry(VfxModel model, Identifier texture, @Nullable Identifier emissive,
                         boolean litBaseWithEmissive, boolean cutout, boolean flipForward, boolean centeredY) {}

    private final Map<String, Entry> entries = new HashMap<>();
    private final EntityModel<State> beamModel;

    public BossVfxRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        ResourceManager rm = ctx.getResourceManager();
        for (VfxSpec spec : SPECS) {
            Identifier modelLoc = ModIds.id("entity_models/vfx/" + spec.id() + ".json");
            BoneModelLoader.Loaded loaded = BoneModelLoader.load(rm, modelLoc);
            BoneAnimations anims = BoneAnimations.load(rm, modelLoc);
            Map<String, KeyframeAnimation> baked = new HashMap<>();
            for (String clip : spec.clips()) {
                if (anims.has(clip)) baked.put(clip, anims.bake(clip, loaded.root()));
            }
            Identifier tex = ModIds.id("textures/vfx/" + spec.id() + ".png");
            Identifier em = spec.litBaseWithEmissive() ? ModIds.id("textures/vfx/" + spec.id() + "_e.png") : null;
            entries.put(spec.id(), new Entry(new VfxModel(loaded.root(), baked), tex, em,
                    spec.litBaseWithEmissive(), spec.cutout(), spec.flipForward(), spec.centeredY()));
        }
        ModelPart.Cube cube = new ModelPart.Cube(0, 0, -8.0F, -8.0F, 0.0F, 16.0F, 16.0F, 16.0F,
                0.0F, 0.0F, 0.0F, false, 16, 16, EnumSet.allOf(Direction.class));
        this.beamModel = new EntityModel<>(new ModelPart(List.of(), Map.of("beam", new ModelPart(List.of(cube), Map.of())))) {};
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(BossVfxEntity entity, State state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.modelId = entity.modelId();
        state.clip = entity.clipName();
        state.yaw = entity.vfxYaw();
        state.pitch = entity.vfxPitch();
        state.animSpeed = entity.animSpeed();
        state.beamLength = entity.beamLength();
        float life = Math.max(1.0F, entity.vfxLifetime());
        float age = entity.tickCount + partialTick;
        float t = Math.max(0.0F, Math.min(1.0F, age / life));
        state.scale = entity.startScale() + (entity.endScale() - entity.startScale()) * t;

        // Smooth cubic ease-out on appear and cubic ease-in on vanish (eliminates 1-frame pop-in/pop-out).
        float env = 1.0F;
        int fi = entity.fadeInTicks();
        int fo = entity.fadeOutTicks();
        if (fi > 0 && age < fi) {
            float u = Math.max(0.0F, age / fi);
            env *= 1.0F - (1.0F - u) * (1.0F - u) * (1.0F - u);
        }
        float rem = life - age;
        if (fo > 0 && rem < fo) {
            float u = Math.max(0.0F, rem / fo);
            env *= u * u * (3.0F - 2.0F * u);
        }
        state.envelope = Math.max(0.01F, env);
        state.clipElapsedTicks = Math.max(0.0F, (entity.tickCount - entity.clipStartTick()) + partialTick);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (BossVfxEntity.BEAM_PURPLE.equals(state.modelId) || BossVfxEntity.BEAM_CYAN.equals(state.modelId)) {
            submitBeam(state, pose, collector);
            super.submit(state, pose, collector, camera);
            return;
        }
        Entry entry = entries.get(state.modelId);
        if (entry == null) {
            super.submit(state, pose, collector, camera);
            return;
        }
        float s = Math.max(0.01F, state.scale * state.envelope);
        pose.pushPose();
        pose.rotateDegrees(Axis.YP, (entry.flipForward() ? 0.0F : 180.0F) - state.yaw);
        pose.rotateDegrees(Axis.XP, entry.flipForward() ? state.pitch : -state.pitch);
        pose.scale(-s, -s, s);
        pose.translate(0.0F, entry.centeredY() ? -1.5F : -1.501F, 0.0F);
        RenderType baseType = entry.cutout() ? RenderTypes.entityCutout(entry.texture())
                : RenderTypes.entityTranslucent(entry.texture());
        int baseLight = entry.litBaseWithEmissive() ? state.lightCoords : FULL_BRIGHT;
        collector.submitModel(entry.model(), state, pose, baseType, baseLight, OverlayTexture.NO_OVERLAY, 0);
        if (entry.emissive() != null) {
            collector.order(1).submitModel(entry.model(), state, pose, RenderTypes.eyes(entry.emissive()),
                    FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
        }
        pose.popPose();
        super.submit(state, pose, collector, camera);
    }

    private void submitBeam(State state, PoseStack pose, SubmitNodeCollector collector) {
        Identifier shellTex = BossVfxEntity.BEAM_CYAN.equals(state.modelId) ? BEAM_CYAN_TEX : BEAM_PURPLE_TEX;
        float env = state.envelope;
        float r = Math.max(0.02F, state.scale * env);
        float len = Math.max(0.2F, state.beamLength);
        float pulse = 1.0F + 0.14F * (float) Math.sin(state.ageInTicks * 1.6F);

        pose.pushPose();
        pose.rotateDegrees(Axis.YP, -state.yaw);
        pose.rotateDegrees(Axis.XP, state.pitch);
        // Inner bright core
        pose.pushPose();
        pose.scale(r * 0.42F * pulse, r * 0.42F * pulse, len);
        collector.submitModel(beamModel, state, pose, RenderTypes.entityTranslucent(BEAM_CORE_TEX), FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
        // Outer vivid magenta/cyan shell
        pose.pushPose();
        pose.scale(r * pulse, r * pulse, len);
        collector.order(1).submitModel(beamModel, state, pose, RenderTypes.entityTranslucent(shellTex), FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
        pose.popPose();
    }
}
