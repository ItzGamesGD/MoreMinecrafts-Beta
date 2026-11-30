package dev.itzgamesgd.moreminecrafts.client.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.itzgamesgd.moreminecrafts.core.ModIds;
import dev.itzgamesgd.moreminecrafts.mob.BasaltColossusGolem;
import dev.itzgamesgd.moreminecrafts.mob.NewMobEntities;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

/** Custom-geometry renderer for the Basalt Colossus Golem (model baked by tools/mob-models/build_basalt_colossus.py). */
public final class BasaltColossusRenderer extends MobRenderer<BasaltColossusGolem, BasaltColossusRenderer.State, BasaltColossusRenderer.Model> {
    private static final ModelLayerLocation LAYER = new ModelLayerLocation(ModIds.id("basalt_colossus_golem"), "main");
    private static final Identifier TEXTURE = ModIds.id("textures/entity/basalt_colossus/basalt_colossus.png");
    private static final Identifier EMISSIVE = ModIds.id("textures/entity/basalt_colossus/basalt_colossus_e.png");
    private static final int FULL_BRIGHT = 15728640;

    public static final class State extends LivingEntityRenderState {}

    public BasaltColossusRenderer(EntityRendererProvider.Context context) {
        super(context, new Model(context.bakeLayer(LAYER)), 1.2F);
        addLayer(new Glow(this));
    }

    public static void register() {
        ModelLayerRegistry.registerModelLayer(LAYER, () -> BbEntityModel.load("/assets/moreminecrafts/models/entity/basalt_colossus.json"));
        EntityRendererRegistry.register(NewMobEntities.BASALT_COLOSSUS_GOLEM, BasaltColossusRenderer::new);
    }

    @Override public State createRenderState() { return new State(); }

    @Override public Identifier getTextureLocation(State state) { return TEXTURE; }

    public static final class Model extends EntityModel<State> {
        private final ModelPart legLeft, legRight, armLeft, armRight, body, head;

        Model(ModelPart root) {
            super(root);
            ModelPart r = root.getChild("root");
            legLeft = r.getChild("leg_left");
            legRight = r.getChild("leg_right");
            body = r.getChild("body");
            head = body.getChild("head");
            armLeft = body.getChild("arm_left");
            armRight = body.getChild("arm_right");
        }

        @Override
        public void setupAnim(State state) {
            super.setupAnim(state);
            float swing = state.walkAnimationPos * 0.5F;
            float amount = Math.min(1.0F, state.walkAnimationSpeed * 2.0F);
            legLeft.xRot = (float) Math.cos(swing) * 0.7F * amount;
            legRight.xRot = (float) Math.cos(swing + Math.PI) * 0.7F * amount;
            armLeft.xRot = (float) Math.cos(swing + Math.PI) * 0.5F * amount;
            armRight.xRot = (float) Math.cos(swing) * 0.5F * amount;
            head.yRot = state.yRot * ((float) Math.PI / 180F) * 0.6F;
            head.xRot = state.xRot * ((float) Math.PI / 180F) * 0.6F;
        }
    }

    /** Emissive lava cracks / eyes drawn at full brightness from basalt_colossus_e.png. */
    private static final class Glow extends RenderLayer<State, Model> {
        private final RenderType type = RenderTypes.eyes(EMISSIVE);

        Glow(BasaltColossusRenderer parent) { super(parent); }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, State state, float yRot, float xRot) {
            collector.order(1).submitModel(getParentModel(), state, poseStack, type, FULL_BRIGHT,
                    OverlayTexture.NO_OVERLAY, state.outlineColor);
        }
    }
}
