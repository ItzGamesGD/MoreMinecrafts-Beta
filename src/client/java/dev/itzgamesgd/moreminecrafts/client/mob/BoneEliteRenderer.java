package dev.itzgamesgd.moreminecrafts.client.mob;

import dev.itzgamesgd.moreminecrafts.client.model.BoneModelLoader;
import dev.itzgamesgd.moreminecrafts.core.ModIds;
import dev.itzgamesgd.moreminecrafts.mob.elite.EliteMob;
import java.util.Map;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;

/**
 * Renderer for {@link EliteMob} entities whose geometry is converted via {@code convert_bbmodel.py} into
 * {@code entity_models/<key>.json} + {@code textures/entity/<key>.png} and loaded by {@link BoneModelLoader}.
 */
public final class BoneEliteRenderer extends MobRenderer<EliteMob, BoneEliteRenderer.State, BoneEliteRenderer.Model> {
    public static final class State extends LivingEntityRenderState {
        public int action;
        public float progress;
    }

    private final Identifier texture;

    private BoneEliteRenderer(EntityRendererProvider.Context ctx, String key, float shadow,
                              BiConsumer<Model, State> animator) {
        super(ctx, new Model(BoneModelLoader.load(ctx.getResourceManager(), ModIds.id("entity_models/" + key + ".json")),
                animator), shadow);
        this.texture = ModIds.id("textures/entity/" + key + ".png");
    }

    public static void register(EntityType<EliteMob> type, String key, float shadow,
                                BiConsumer<Model, State> animator) {
        EntityRendererRegistry.register(type, ctx -> new BoneEliteRenderer(ctx, key, shadow, animator));
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(EliteMob mob, State state, float partialTick) {
        super.extractRenderState(mob, state, partialTick);
        state.action = mob.actionId();
        state.progress = mob.actionProgress(partialTick);
    }

    @Override
    public Identifier getTextureLocation(State state) {
        return texture;
    }

    public static final class Model extends EntityModel<State> {
        private final Map<String, ModelPart> bones;
        private final BiConsumer<Model, State> animator;

        Model(BoneModelLoader.Loaded loaded, BiConsumer<Model, State> animator) {
            super(loaded.root());
            this.bones = loaded.bones();
            this.animator = animator;
        }

        public ModelPart bone(String name) {
            return bones.get(name);
        }

        @Override
        public void setupAnim(State state) {
            super.setupAnim(state);
            if (animator != null) animator.accept(this, state);
        }
    }
}
