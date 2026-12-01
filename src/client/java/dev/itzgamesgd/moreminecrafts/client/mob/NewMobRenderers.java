package dev.itzgamesgd.moreminecrafts.client.mob;

import dev.itzgamesgd.moreminecrafts.mob.NewMobEntities;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/** Registers renderers and placeholder animations (walk cycle, idle sway) for the custom-geometry mob roster. */
public final class NewMobRenderers {
    private NewMobRenderers() {}

    private static final float DEG = (float) Math.PI / 180F;

    private static float walk(LivingEntityRenderState s, float phase, float amp) {
        return (float) Math.cos(s.walkAnimationPos * 0.5F + phase) * amp * Math.min(1.0F, s.walkAnimationSpeed * 2.0F);
    }

    private static void look(ModelPart head, LivingEntityRenderState s, float k) {
        head.yRot = s.yRot * DEG * k;
        head.xRot = s.xRot * DEG * k;
    }

    public static void register() {
        BbMobRenderer.register(NewMobEntities.BASALT_COLOSSUS_GOLEM, "basalt_colossus_golem", "basalt_colossus", 1.2F, (m, s) -> {
            ModelPart root = m.part("root"), body = root.getChild("body");
            root.getChild("leg_left").xRot = walk(s, 0, 0.7F);
            root.getChild("leg_right").xRot = walk(s, (float) Math.PI, 0.7F);
            body.getChild("arm_left").xRot = walk(s, (float) Math.PI, 0.5F);
            body.getChild("arm_right").xRot = walk(s, 0, 0.5F);
            look(body.getChild("head"), s, 0.6F);
        });
        BbMobRenderer.register(NewMobEntities.ABYSSAL_CRAB_JUGGERNAUT, "abyssal_crab_juggernaut", "abyssal_crab_juggernaut", 1.6F, (m, s) -> {
            ModelPart body = m.part("root", "body");
            float idle = (float) Math.sin(s.ageInTicks * 0.08F) * 0.04F;
            body.getChild("claw_left").xRot = idle + walk(s, 0, 0.25F);
            body.getChild("claw_right").xRot = -idle + walk(s, (float) Math.PI, 0.25F);
            body.getChild("leg_front_left").xRot = walk(s, 0, 0.6F);
            body.getChild("leg_rear_right").xRot = walk(s, 0, 0.6F);
            body.getChild("leg_front_right").xRot = walk(s, (float) Math.PI, 0.6F);
            body.getChild("leg_rear_left").xRot = walk(s, (float) Math.PI, 0.6F);
        });
        BbMobRenderer.register(NewMobEntities.MAGMA_WYRM_GUARD, "magma_wyrm_guard", "magma_wyrm_guard", 1.4F, (m, s) -> {
            ModelPart body = m.part("root", "body");
            body.getChild("fl_right").xRot = walk(s, 0, 0.6F);
            body.getChild("fl_left").xRot = walk(s, (float) Math.PI, 0.6F);
            body.getChild("hl_right").xRot = walk(s, (float) Math.PI, 0.6F);
            body.getChild("hl_left").xRot = walk(s, 0, 0.6F);
            ModelPart neck1 = body.getChild("neck1"), neck2 = neck1.getChild("neck2"), neck3 = neck2.getChild("neck3");
            neck1.xRot = (float) Math.sin(s.ageInTicks * 0.07F) * 0.03F;
            look(neck3.getChild("head"), s, 0.5F);
            body.getChild("wing_right").zRot = (float) Math.sin(s.ageInTicks * 0.1F) * 0.06F;
            body.getChild("wing_left").zRot = -(float) Math.sin(s.ageInTicks * 0.1F) * 0.06F;
            ModelPart tail = body.getChild("tail1");
            for (int i = 1; i <= 7; i++) {
                tail.yRot = (float) Math.sin(s.ageInTicks * 0.1F - i * 0.5F) * 0.12F;
                if (i < 7) tail = tail.getChild("tail" + (i + 1));
            }
        });
        BbMobRenderer.register(NewMobEntities.CRIMSON_PYRE_EXECUTIONER, "crimson_pyre_executioner", "crimson_pyre_executioner", 0.9F, (m, s) -> {
            ModelPart root = m.part("root"), body = root.getChild("body");
            root.getChild("leg_right").xRot = walk(s, 0, 0.7F);
            root.getChild("leg_left").xRot = walk(s, (float) Math.PI, 0.7F);
            body.getChild("arm_right").xRot = walk(s, (float) Math.PI, 0.45F);
            body.getChild("arm_left").xRot = walk(s, 0, 0.45F);
            look(body.getChild("head"), s, 0.6F);
        });
        BbMobRenderer.register(NewMobEntities.ABYSSAL_TRIDENT_GUARD, "abyssal_trident_guard", "abyssal_trident_guard", 0.8F, (m, s) -> {
            ModelPart hips = m.part("root", "hips_bone"), torso = hips.getChild("torso_bone");
            hips.getChild("leg_upper_right_bone").xRot = walk(s, 0, 0.7F);
            hips.getChild("leg_upper_left_bone").xRot = walk(s, (float) Math.PI, 0.7F);
            torso.getChild("arm_upper_right_bone").xRot = walk(s, (float) Math.PI, 0.45F);
            torso.getChild("arm_upper_left_bone").xRot = walk(s, 0, 0.45F);
            look(torso.getChild("head_bone"), s, 0.6F);
        });
        BbMobRenderer.register(NewMobEntities.MAGMA_CORE_SIEGE_GOLEM, "magma_core_siege_golem", "magma_core_siege_golem", 1.4F, (m, s) -> {
            ModelPart root = m.part("root"), body = root.getChild("body");
            root.getChild("leg_right").xRot = walk(s, 0, 0.6F);
            root.getChild("leg_left").xRot = walk(s, (float) Math.PI, 0.6F);
            body.getChild("arm_right").xRot = walk(s, (float) Math.PI, 0.4F);
            body.getChild("arm_left").xRot = walk(s, 0, 0.4F);
            look(body.getChild("head"), s, 0.4F);
        });
        BbMobRenderer.register(NewMobEntities.CORAL_CRESTED_HARPOONER, "coral_crested_harpooner", "coral_crested_harpooner", 0.6F, (m, s) -> {
            ModelPart body = m.part("root", "body");
            body.getChild("arm_right").xRot = walk(s, (float) Math.PI, 0.3F);
            body.getChild("arm_left").xRot = walk(s, 0, 0.3F);
            look(body.getChild("head"), s, 0.6F);
            ModelPart tail = body.getChild("tail1");
            for (int i = 1; i <= 4; i++) {
                tail.xRot = (float) Math.sin(s.ageInTicks * 0.15F - i * 0.7F) * 0.12F;
                if (i < 4) tail = tail.getChild("tail" + (i + 1));
            }
        });
        BbMobRenderer.register(NewMobEntities.EMBER_BLAZE_HOUND, "ember_blaze_hound", "ember_blaze_hound", 0.7F, (m, s) -> {
            ModelPart body = m.part("root", "body");
            body.getChild("leg_front_right").xRot = walk(s, 0, 0.8F);
            body.getChild("leg_rear_left").xRot = walk(s, 0, 0.8F);
            body.getChild("leg_front_left").xRot = walk(s, (float) Math.PI, 0.8F);
            body.getChild("leg_rear_right").xRot = walk(s, (float) Math.PI, 0.8F);
            look(body.getChild("head"), s, 0.6F);
            body.getChild("tail").yRot = (float) Math.sin(s.ageInTicks * 0.2F) * 0.2F;
        });
    }
}
