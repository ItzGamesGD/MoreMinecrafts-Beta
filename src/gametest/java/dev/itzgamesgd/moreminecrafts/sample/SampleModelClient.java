package dev.itzgamesgd.moreminecrafts.sample;

import dev.itzgamesgd.moreminecrafts.client.model.BoneModelLoader;
import dev.itzgamesgd.moreminecrafts.core.ModIds;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;

/** Static (unanimated) renderer for the preview entities, using the production bone-model loader. Validation only. */
public final class SampleModelClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        for (int i = 0; i < SampleModelRegistry.TYPES.size(); i++) {
            String key = SampleModelRegistry.ENTRIES.get(i).key();
            EntityRendererRegistry.register(SampleModelRegistry.TYPES.get(i), ctx -> new Renderer(ctx, key));
        }
    }

    private static final class Renderer extends MobRenderer<SampleModelMob, LivingEntityRenderState, Model> {
        private final Identifier texture;

        Renderer(EntityRendererProvider.Context ctx, String key) {
            super(ctx, new Model(BoneModelLoader.load(ctx.getResourceManager(), ModIds.id("entity_models/" + key + ".json")).root()), 0.6F);
            this.texture = ModIds.id("textures/entity/" + key + ".png");
        }

        @Override public LivingEntityRenderState createRenderState() { return new LivingEntityRenderState(); }

        @Override public Identifier getTextureLocation(LivingEntityRenderState state) { return texture; }
    }

    private static final class Model extends EntityModel<LivingEntityRenderState> {
        Model(ModelPart root) { super(root); }
    }
}
