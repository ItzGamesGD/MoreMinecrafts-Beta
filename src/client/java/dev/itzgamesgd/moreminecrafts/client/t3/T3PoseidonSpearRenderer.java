package dev.itzgamesgd.moreminecrafts.client.t3;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.itzgamesgd.moreminecrafts.special.t3.PoseidonSpearProjectile;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

/**
 * Placeholder renderer for T3 {@link PoseidonSpearProjectile} using the vanilla trident texture and standard trident
 * geometry (separate from the boss {@code PoseidonTridentRenderer}; temporary until final T3 models/VFX).
 */
public final class T3PoseidonSpearRenderer extends EntityRenderer<PoseidonSpearProjectile, T3PoseidonSpearRenderer.State> {
    private static final Identifier VANILLA_TRIDENT_TEXTURE = Identifier.withDefaultNamespace("textures/entity/trident.png");
    private static final int FULL_BRIGHT = 0xF000F0;

    public static final class State extends EntityRenderState {
        Vec3 direction = new Vec3(0.0, 0.0, 1.0);
        boolean returning;
        boolean volley;
    }

    private final EntityModel<State> model;

    public T3PoseidonSpearRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.model = new EntityModel<>(buildTridentMesh()) {};
    }

    private static ModelPart buildTridentMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition pole = root.addOrReplaceChild("pole",
                CubeListBuilder.create().texOffs(0, 6).addBox(-0.5F, 2.0F, -0.5F, 1.0F, 25.0F, 1.0F), PartPose.ZERO);
        pole.addOrReplaceChild("base",
                CubeListBuilder.create().texOffs(4, 0).addBox(-1.5F, 0.0F, -0.5F, 3.0F, 2.0F, 1.0F), PartPose.ZERO);
        pole.addOrReplaceChild("left_spike",
                CubeListBuilder.create().texOffs(4, 3).addBox(-2.5F, -3.0F, -0.5F, 1.0F, 4.0F, 1.0F), PartPose.ZERO);
        pole.addOrReplaceChild("middle_spike",
                CubeListBuilder.create().texOffs(0, 0).addBox(-0.5F, -4.0F, -0.5F, 1.0F, 4.0F, 1.0F), PartPose.ZERO);
        pole.addOrReplaceChild("right_spike",
                CubeListBuilder.create().texOffs(4, 3).mirror().addBox(1.5F, -3.0F, -0.5F, 1.0F, 4.0F, 1.0F), PartPose.ZERO);
        return LayerDefinition.create(mesh, 32, 32).bakeRoot();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(PoseidonSpearProjectile entity, State state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.direction = entity.clientDirection;
        state.returning = entity.isReturning();
        state.volley = entity.isVolley();
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        Vec3 d = state.returning ? state.direction.scale(-1.0) : state.direction;
        double horizontal = Math.sqrt(d.x * d.x + d.z * d.z);
        float yaw = (float) Math.toDegrees(Math.atan2(d.x, d.z));
        float tilt = (float) Math.toDegrees(Math.atan2(horizontal, d.y));
        pose.pushPose();
        pose.rotateDegrees(Axis.YP, yaw);
        pose.rotateDegrees(Axis.XP, tilt);
        if (state.volley) {
            pose.scale(0.85F, 0.85F, 0.85F);
        }
        pose.scale(-1.0F, -1.0F, 1.0F);
        pose.translate(0.0F, -0.6F, 0.0F);
        collector.submitModel(model, state, pose, RenderTypes.entityCutout(VANILLA_TRIDENT_TEXTURE),
                FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
        super.submit(state, pose, collector, camera);
    }
}
