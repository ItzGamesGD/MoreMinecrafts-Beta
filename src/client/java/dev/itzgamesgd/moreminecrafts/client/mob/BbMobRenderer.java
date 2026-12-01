package dev.itzgamesgd.moreminecrafts.client.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.itzgamesgd.moreminecrafts.core.ModIds;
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
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;

/**
 * Generic renderer for custom-geometry mobs baked by tools/mob-models (model JSON + box-UV texture + emissive layer).
 * Resource layout: models/entity/{key}.json, textures/entity/{key}/{key}.png and {key}_e.png.
 */
public final class BbMobRenderer<T extends Mob> extends MobRenderer<T, LivingEntityRenderState, BbMobRenderer.Model> {
    private static final int FULL_BRIGHT = 15728640;
    private final Identifier texture;

    /** Procedural animation hook: placeholder motion (walk/idle) driven only by render state. */
    public interface Animator {
        void animate(Model model, LivingEntityRenderState state);
    }

    public static <T extends Mob> void register(EntityType<T> type, String layerId, String key, float shadow, Animator animator) {
        ModelLayerLocation layer = new ModelLayerLocation(ModIds.id(layerId), "main");
        ModelLayerRegistry.registerModelLayer(layer, () -> BbEntityModel.load("/assets/moreminecrafts/models/entity/" + key + ".json"));
        EntityRendererRegistry.register(type, ctx -> new BbMobRenderer<T>(ctx, layer, key, shadow, animator));
    }

    private BbMobRenderer(EntityRendererProvider.Context context, ModelLayerLocation layer, String key, float shadow, Animator animator) {
        super(context, new Model(context.bakeLayer(layer), animator), shadow);
        this.texture = ModIds.id("textures/entity/" + key + "/" + key + ".png");
        addLayer(new Glow(this, ModIds.id("textures/entity/" + key + "/" + key + "_e.png")));
    }

    @Override public LivingEntityRenderState createRenderState() { return new LivingEntityRenderState(); }

    @Override public Identifier getTextureLocation(LivingEntityRenderState state) { return texture; }

    public static final class Model extends EntityModel<LivingEntityRenderState> {
        private final Animator animator;

        Model(ModelPart root, Animator animator) {
            super(root);
            this.animator = animator;
        }

        /** Walks the bone tree by name, e.g. part("root", "body", "head"). */
        public ModelPart part(String... path) {
            ModelPart p = root;
            for (String n : path) p = p.getChild(n);
            return p;
        }

        @Override
        public void setupAnim(LivingEntityRenderState state) {
            super.setupAnim(state);
            animator.animate(this, state);
        }
    }

    /** Emissive layer (lava cracks, eyes, glow) drawn at full brightness. */
    private static final class Glow extends RenderLayer<LivingEntityRenderState, Model> {
        private final RenderType type;

        Glow(BbMobRenderer<?> parent, Identifier emissiveTexture) {
            super(parent);
            this.type = RenderTypes.eyes(emissiveTexture);
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, LivingEntityRenderState state, float yRot, float xRot) {
            collector.order(1).submitModel(getParentModel(), state, poseStack, type, FULL_BRIGHT,
                    OverlayTexture.NO_OVERLAY, state.outlineColor);
        }
    }
}
