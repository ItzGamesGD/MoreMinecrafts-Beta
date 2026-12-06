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
import dev.itzgamesgd.moreminecrafts.mob.elite.EliteMob;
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
public final class BbMobRenderer<T extends Mob> extends MobRenderer<T, BbMobRenderer.State, BbMobRenderer.Model> {
    private static final int FULL_BRIGHT = 15728640;
    private final Identifier texture;

    /** Render state plus the synced elite action (0 idle, 1-2 basic attacks, 3-5 skills) and its 0..1 progress. */
    public static final class State extends LivingEntityRenderState {
        public int action;
        public float progress;
    }

    /** Procedural animation hook: walk/idle plus action poses, driven only by render state. */
    public interface Animator {
        void animate(Model model, State state);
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

    @Override public State createRenderState() { return new State(); }

    @Override
    public void extractRenderState(T entity, State state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        if (entity instanceof EliteMob elite) {
            state.action = elite.actionId();
            state.progress = state.action == 0 ? 0.0F : elite.actionProgress(partialTick);
        } else {
            state.action = 0;
            state.progress = 0.0F;
        }
    }

    @Override public Identifier getTextureLocation(State state) { return texture; }

    public static final class Model extends EntityModel<State> {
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
        public void setupAnim(State state) {
            super.setupAnim(state);
            animator.animate(this, state);
        }
    }

    /** Emissive layer (lava cracks, eyes, glow) drawn at full brightness. */
    private static final class Glow extends RenderLayer<State, Model> {
        private final RenderType type;

        Glow(BbMobRenderer<?> parent, Identifier emissiveTexture) {
            super(parent);
            this.type = RenderTypes.eyes(emissiveTexture);
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, State state, float yRot, float xRot) {
            collector.order(1).submitModel(getParentModel(), state, poseStack, type, FULL_BRIGHT,
                    OverlayTexture.NO_OVERLAY, state.outlineColor);
        }
    }
}
