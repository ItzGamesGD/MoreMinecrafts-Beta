package dev.itzgamesgd.moreminecrafts.client.boss;

import dev.itzgamesgd.moreminecrafts.boss.PiglinForgemaster;
import dev.itzgamesgd.moreminecrafts.boss.PiglinForgemasterEntities;
import dev.itzgamesgd.moreminecrafts.client.model.BoneAnimations;
import dev.itzgamesgd.moreminecrafts.client.model.BoneModelLoader;
import dev.itzgamesgd.moreminecrafts.client.model.PoseBlend;
import dev.itzgamesgd.moreminecrafts.core.ModIds;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.AnimationState;

/**
 * Lava Forgemaster renderer. The mesh and every animation clip come from
 * {@code assets/moreminecrafts/entity_models/piglin_forgemaster.json}, converted from
 * {@code tools/bbmodel/source/piglin_forgemaster.bbmodel} by {@code convert_bbmodel.py --animations}.
 */
public final class PiglinForgemasterRenderer
        extends MobRenderer<PiglinForgemaster, PiglinForgemasterRenderer.State, PiglinForgemasterRenderer.Model> {
    public static final Identifier MODEL = ModIds.id("entity_models/piglin_forgemaster.json");
    private static final Identifier TEXTURE = ModIds.id("textures/entity/piglin_forgemaster.png");

    public static final class State extends LivingEntityRenderState {
        final AnimationState[] pose = new AnimationState[PiglinForgemaster.Skill.values().length];
        boolean phaseTwo;
        boolean dying;
        float speed = 1.0F;
        final PoseBlend.Frame blend = new PoseBlend.Frame();

        State() {
            for (int i = 0; i < pose.length; i++) pose[i] = new AnimationState();
        }
    }

    private final Map<PiglinForgemaster, PoseBlend.Tracker> trackers = new WeakHashMap<>();

    public PiglinForgemasterRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new Model(BoneModelLoader.load(ctx.getResourceManager(), MODEL), BoneAnimations.load(ctx.getResourceManager(), MODEL)), 1.4F);
    }

    public static void register() {
        EntityRendererRegistry.register(PiglinForgemasterEntities.PIGLIN_FORGEMASTER, PiglinForgemasterRenderer::new);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(PiglinForgemaster boss, State state, float partialTick) {
        super.extractRenderState(boss, state, partialTick);
        state.phaseTwo = boss.phaseTwo();
        state.dying = boss.isDeadOrDying();
        for (int i = 0; i < state.pose.length; i++) state.pose[i].copyFrom(boss.poseStates[i]);
        state.speed = state.phaseTwo ? 1.2F : 1.0F; // matches the server's +20% attack speed

        int layer = PoseBlend.LOCO;
        float ms = 0.0F;
        if (state.dying) {
            layer = PoseBlend.DEATH;
            ms = state.deathTime * 50.0F; // deathTime counts ticks since death; the clip holds its last pose
        } else {
            for (int i = 1; i < state.pose.length; i++) {
                if (state.pose[i].isStarted()) {
                    layer = i;
                    ms = state.pose[i].getTimeInMillis(state.ageInTicks) * state.speed;
                    break;
                }
            }
        }
        trackers.computeIfAbsent(boss, k -> new PoseBlend.Tracker()).update(state.blend, layer, state.ageInTicks, ms, state.speed);
    }

    @Override
    public Identifier getTextureLocation(State state) {
        return TEXTURE;
    }

    /** The death clip lays the boss down itself, so the vanilla 90 degree corpse flip is disabled. */
    @Override
    protected float getFlipDegrees() {
        return 0.0F;
    }

    public static final class Model extends EntityModel<State> {
        private final ModelPart head;
        private final KeyframeAnimation idle;
        private final KeyframeAnimation walk;
        private final KeyframeAnimation death;
        private final KeyframeAnimation[] skills = new KeyframeAnimation[PiglinForgemaster.Skill.values().length];

        Model(BoneModelLoader.Loaded loaded, BoneAnimations anims) {
            super(loaded.root());
            this.head = loaded.require("head_bone");
            ModelPart root = loaded.root();
            this.idle = anims.bake("idle", root);
            this.walk = anims.bake("walk", root);
            this.death = anims.bake("death", root);
            for (PiglinForgemaster.Skill skill : PiglinForgemaster.Skill.values()) {
                if (skill != PiglinForgemaster.Skill.NONE) skills[skill.id] = anims.bake(skill.animation, root);
            }
        }

        private void layer(State s, int id, float weight, float ms) {
            if (weight <= 0.0F) return;
            if (id == PoseBlend.DEATH) {
                death.apply((long) ms, weight);
            } else if (id == PoseBlend.LOCO) {
                idle.apply((long) (s.ageInTicks * 50.0F), weight);
                // same maths as KeyframeAnimation.applyWalk(pos, speed, 3.0, 2.5), with the fade weight on top
                walk.apply((long) (s.walkAnimationPos * 50.0F * 3.0F), Math.min(s.walkAnimationSpeed * 2.5F, 1.0F) * weight);
            } else if (skills[id] != null) {
                skills[id].apply((long) ms, weight);
            }
        }

        @Override
        public void setupAnim(State s) {
            super.setupAnim(s);
            head.yRot += s.yRot * ((float) Math.PI / 180.0F);
            head.xRot += s.xRot * ((float) Math.PI / 180.0F);

            PoseBlend.Frame b = s.blend;
            if (b.prevLayer != b.layer) layer(s, b.prevLayer, 1.0F - b.weight, b.prevMs);
            layer(s, b.layer, b.weight, b.ms);
            if (!s.dying) {
                for (int i = 1; i < skills.length; i++) {
                    if (i != b.layer && s.pose[i].isStarted()) skills[i].apply(s.pose[i], s.ageInTicks, s.speed);
                }
            }
        }
    }
}
