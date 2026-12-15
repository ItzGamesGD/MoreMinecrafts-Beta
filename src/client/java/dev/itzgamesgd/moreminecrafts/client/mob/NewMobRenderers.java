package dev.itzgamesgd.moreminecrafts.client.mob;

import dev.itzgamesgd.moreminecrafts.mob.NewMobEntities;
import net.minecraft.client.model.geom.ModelPart;

/**
 * Registers renderers and procedural animation for the custom-geometry mob roster: a walk cycle, idle sway and one
 * pose per scripted action (basic attacks and skills by synced action id). Poses are driven by the synced action id and progress,
 * with the hit moment matching the server script's hit tick.
 */
public final class NewMobRenderers {
    private NewMobRenderers() {}

    private static final float PI = (float) Math.PI;
    private static final float DEG = PI / 180F;

    // ------------------------------------------------------------------ helpers
    private static float walk(BbMobRenderer.State s, float phase, float amp) {
        return (float) Math.cos(s.walkAnimationPos * 0.5F + phase) * amp * Math.min(1.0F, s.walkAnimationSpeed * 2.0F);
    }

    private static void look(ModelPart head, BbMobRenderer.State s, float k) {
        head.yRot = s.yRot * DEG * k;
        head.xRot = s.xRot * DEG * k;
    }

    private static float seg(float p, float a, float b) { return Math.max(0F, Math.min(1F, (p - a) / (b - a))); }
    private static float ease(float t) { return t * t * (3F - 2F * t); }
    private static float lerp(float a, float b, float t) { return a + (b - a) * t; }

    /** Wind up to {@code raise}, snap to {@code strike} at {@code hit}, then relax back to 0. */
    private static float chop(float p, float raise, float strike, float hit) {
        if (p < hit) return lerp(0F, raise, ease(seg(p, 0F, hit)));
        if (p < hit + 0.1F) return lerp(raise, strike, ease(seg(p, hit, hit + 0.1F)));
        return lerp(strike, 0F, ease(seg(p, hit + 0.1F, 1F)));
    }

    /** 0 -> 1 over [a, b], held, then back to 0 over [c, 1]. */
    private static float hold(float p, float a, float b, float c) {
        if (p < b) return ease(seg(p, a, b));
        if (p < c) return 1F;
        return 1F - ease(seg(p, c, 1F));
    }

    private static ModelPart child(ModelPart part, String name) { return part.getChild(name); }

    public static void register() {
        // ---------------------------------------------------------------- Basalt Colossus Golem
        BbMobRenderer.register(NewMobEntities.BASALT_COLOSSUS_GOLEM, "basalt_colossus_golem", "basalt_colossus", 1.2F, (m, s) -> {
            ModelPart root = m.part("root"), body = child(root, "body");
            ModelPart armL = child(body, "arm_left"), armR = child(body, "arm_right"), head = child(body, "head");
            child(root, "leg_left").xRot = walk(s, 0, 0.7F);
            child(root, "leg_right").xRot = walk(s, PI, 0.7F);
            armL.xRot = walk(s, PI, 0.5F);
            armR.xRot = walk(s, 0, 0.5F);
            look(head, s, 0.6F);
            float p = s.progress;
            switch (s.action) {
                case 1 -> { armR.xRot = chop(p, -2.4F, 0.3F, 0.5F); body.xRot = 0.25F * hold(p, 0.3F, 0.5F, 0.7F); }
                case 2 -> { armL.xRot = armR.xRot = chop(p, -2.9F, 0.4F, 0.54F); body.xRot = 0.3F * hold(p, 0.4F, 0.58F, 0.8F); }
                case 3 -> { armL.xRot = armR.xRot = -2.6F * hold(p, 0.05F, 0.2F, 0.72F) + (p > 0.72F ? 0.6F * (1 - seg(p, 0.72F, 0.9F)) : 0); head.xRot = 0.3F * hold(p, 0.1F, 0.4F, 0.8F); }
                case 4 -> { armR.xRot = p < 0.58F ? lerp(0F, -2.9F, ease(seg(p, 0.1F, 0.55F))) : lerp(-2.9F, -0.4F, ease(seg(p, 0.58F, 0.7F))); body.yRot = -0.3F * hold(p, 0.1F, 0.5F, 0.75F); }
                case 5 -> { float h = hold(p, 0.05F, 0.2F, 0.9F); armL.xRot = armR.xRot = -1.0F * h; armL.zRot = -0.6F * h; armR.zRot = 0.6F * h; body.xRot = 0.25F * h; }
                default -> { }
            }
        });

        // ---------------------------------------------------------------- Abyssal Crab Juggernaut
        BbMobRenderer.register(NewMobEntities.ABYSSAL_CRAB_JUGGERNAUT, "abyssal_crab_juggernaut", "abyssal_crab_juggernaut", 1.6F, (m, s) -> {
            ModelPart body = m.part("root", "body");
            ModelPart cl = child(body, "claw_left"), cr = child(body, "claw_right"), lid = child(body, "lid");
            float idle = (float) Math.sin(s.ageInTicks * 0.08F) * 0.04F;
            cl.xRot = idle + walk(s, 0, 0.25F);
            cr.xRot = -idle + walk(s, PI, 0.25F);
            child(body, "leg_front_left").xRot = walk(s, 0, 0.6F);
            child(body, "leg_rear_right").xRot = walk(s, 0, 0.6F);
            child(body, "leg_front_right").xRot = walk(s, PI, 0.6F);
            child(body, "leg_rear_left").xRot = walk(s, PI, 0.6F);
            float p = s.progress;
            switch (s.action) {
                case 1 -> { cl.xRot = cr.xRot = chop(p, -1.3F, 0.35F, 0.55F); body.xRot = 0.15F * hold(p, 0.3F, 0.55F, 0.75F); }
                case 2 -> { float sw = hold(p, 0.2F, 0.5F, 0.7F); cr.yRot = 0.9F * sw - 1.6F * seg(p, 0.45F, 0.6F) * sw; cl.yRot = -cr.yRot; cl.xRot = cr.xRot = -0.5F * sw; }
                case 3 -> { float c = chop(p, 1F, 0F, 0.5F); cl.xRot = cr.xRot = -0.9F * hold(p, 0.2F, 0.5F, 0.7F); cl.zRot = 0.5F * c; cr.zRot = -0.5F * c; }
                case 4 -> { float h = hold(p, 0.05F, 0.2F, 0.9F); cl.zRot = 0.9F * h; cr.zRot = -0.9F * h; cl.xRot = cr.xRot = -0.4F * h; lid.xRot = -0.25F * h; body.xRot = 0.08F * h; }
                case 5 -> { float h = hold(p, 0.05F, 0.3F, 0.8F); body.xRot = 0.28F * h; cl.xRot = cr.xRot = -0.6F * h; }
                default -> { }
            }
        });

        // ---------------------------------------------------------------- Magma Wyrm-Guard
        BbMobRenderer.register(NewMobEntities.MAGMA_WYRM_GUARD, "magma_wyrm_guard", "magma_wyrm_guard", 1.4F, (m, s) -> {
            ModelPart body = m.part("root", "body");
            child(body, "fl_right").xRot = walk(s, 0, 0.6F);
            child(body, "fl_left").xRot = walk(s, PI, 0.6F);
            child(body, "hl_right").xRot = walk(s, PI, 0.6F);
            child(body, "hl_left").xRot = walk(s, 0, 0.6F);
            ModelPart neck1 = child(body, "neck1"), neck2 = child(neck1, "neck2"), neck3 = child(neck2, "neck3");
            ModelPart head = child(neck3, "head"), jaw = child(head, "jaw");
            ModelPart wr = child(body, "wing_right"), wl = child(body, "wing_left");
            neck1.xRot = (float) Math.sin(s.ageInTicks * 0.07F) * 0.03F;
            look(head, s, 0.5F);
            wr.zRot = (float) Math.sin(s.ageInTicks * 0.1F) * 0.06F;
            wl.zRot = -wr.zRot;
            ModelPart[] tail = new ModelPart[7];
            ModelPart t = child(body, "tail1");
            for (int i = 0; i < 7; i++) {
                tail[i] = t;
                t.yRot = (float) Math.sin(s.ageInTicks * 0.1F - (i + 1) * 0.5F) * 0.12F;
                if (i < 6) t = child(t, "tail" + (i + 2));
            }
            float p = s.progress;
            switch (s.action) {
                case 1 -> { neck1.xRot = chop(p, -0.35F, 0.3F, 0.5F); jaw.xRot = 0.8F * hold(p, 0.35F, 0.5F, 0.65F); }
                case 2 -> { float sw = hold(p, 0.2F, 0.5F, 0.75F); for (ModelPart tp : tail) tp.yRot = 0.28F * sw - 0.5F * seg(p, 0.45F, 0.6F) * sw; body.yRot = 0.2F * sw; }
                case 3 -> { float h = hold(p, 0.05F, 0.38F, 0.92F); neck1.xRot = -0.5F * h; neck2.xRot = -0.3F * h; head.xRot = -0.35F * h; jaw.xRot = 0.9F * hold(p, 0.36F, 0.42F, 0.9F); }
                case 4 -> { float crouch = hold(p, 0.02F, 0.16F, 0.3F); body.xRot = -0.3F * crouch + 0.35F * hold(p, 0.3F, 0.5F, 0.75F); neck1.xRot = -0.25F * crouch; wr.zRot = wl.zRot = 0; }
                case 5 -> { float f = hold(p, 0.05F, 0.2F, 0.9F); wr.zRot = (float) Math.sin(p * 6 * PI) * 0.9F * f; wl.zRot = -wr.zRot; body.xRot = -0.2F * f; }
                default -> { }
            }
        });

        // ---------------------------------------------------------------- Crimson Pyre Executioner
        BbMobRenderer.register(NewMobEntities.CRIMSON_PYRE_EXECUTIONER, "crimson_pyre_executioner", "crimson_pyre_executioner", 0.9F, (m, s) -> {
            ModelPart root = m.part("root"), body = child(root, "body");
            ModelPart armR = child(body, "arm_right"), armL = child(body, "arm_left"), head = child(body, "head");
            child(root, "leg_right").xRot = walk(s, 0, 0.7F);
            child(root, "leg_left").xRot = walk(s, PI, 0.7F);
            armR.xRot = walk(s, PI, 0.45F);
            armL.xRot = walk(s, 0, 0.45F);
            look(head, s, 0.6F);
            float p = s.progress;
            switch (s.action) {
                case 1 -> { armR.xRot = chop(p, -2.2F, 0.2F, 0.5F); body.yRot = -0.35F * hold(p, 0.1F, 0.5F, 0.7F); }
                case 2 -> { armR.xRot = chop(p, -3.0F, 0.5F, 0.62F); armL.xRot = armR.xRot * 0.6F; body.xRot = 0.25F * hold(p, 0.5F, 0.66F, 0.85F); }
                case 3 -> { armL.xRot = p < 0.25F ? lerp(0F, -1.6F, ease(seg(p, 0.1F, 0.25F))) : lerp(-1.6F, -0.5F, ease(seg(p, 0.3F, 0.75F))); body.yRot = 0.2F * hold(p, 0.1F, 0.3F, 0.8F); }
                case 4 -> { body.yRot = 2F * PI * ease(seg(p, 0.1F, 0.7F)); armR.xRot = -1.3F * hold(p, 0.05F, 0.2F, 0.8F); armL.xRot = -0.4F * hold(p, 0.05F, 0.2F, 0.8F); }
                case 5 -> { float h = hold(p, 0.05F, 0.2F, 0.9F); armL.xRot = -2.4F * h; head.xRot = -0.35F * h; }
                default -> { }
            }
        });

        // ---------------------------------------------------------------- Abyssal Trident Guard
        BbMobRenderer.register(NewMobEntities.ABYSSAL_TRIDENT_GUARD, "abyssal_trident_guard", "abyssal_trident_guard", 0.8F, (m, s) -> {
            ModelPart hips = m.part("root", "hips_bone"), torso = child(hips, "torso_bone");
            ModelPart armR = child(torso, "arm_upper_right_bone"), armL = child(torso, "arm_upper_left_bone"), head = child(torso, "head_bone");
            child(hips, "leg_upper_right_bone").xRot = walk(s, 0, 0.7F);
            child(hips, "leg_upper_left_bone").xRot = walk(s, PI, 0.7F);
            armR.xRot = walk(s, PI, 0.45F);
            armL.xRot = walk(s, 0, 0.45F);
            look(head, s, 0.6F);
            float p = s.progress;
            switch (s.action) {
                case 1 -> { armR.xRot = p < 0.5F ? lerp(0F, 0.6F, ease(seg(p, 0F, 0.45F))) : lerp(0.6F, -1.5F, ease(seg(p, 0.5F, 0.6F))) * (1 - seg(p, 0.75F, 1F)); torso.xRot = 0.2F * hold(p, 0.45F, 0.6F, 0.8F); }
                case 2 -> { torso.yRot = lerp(-0.7F, 0.7F, ease(seg(p, 0.3F, 0.6F))) * (1F - seg(p, 0.8F, 1F)); armR.xRot = -1.2F * hold(p, 0.1F, 0.3F, 0.85F); }
                case 3 -> { float lean = p < 0.55F ? hold(p, 0.05F, 0.4F, 1F) : 1F; hips.xRot = 0.5F * lean * (1F - seg(p, 0.85F, 1F)); armR.xRot = -1.0F * lean; armL.xRot = 0.5F * lean; }
                case 4 -> { armR.xRot = p < 0.55F ? lerp(0F, -2.7F, ease(seg(p, 0.05F, 0.5F))) : lerp(-2.7F, -0.3F, ease(seg(p, 0.55F, 0.68F))) * (1F - seg(p, 0.8F, 1F)); torso.yRot = -0.3F * hold(p, 0.1F, 0.5F, 0.8F); }
                case 5 -> { float h = hold(p, 0.05F, 0.2F, 0.9F); armR.xRot = armL.xRot = -1.1F * h; armL.zRot = -0.5F * h; armR.zRot = 0.5F * h; torso.xRot = 0.15F * h; }
                default -> { }
            }
        });

        // ---------------------------------------------------------------- Magma-Core Siege Golem
        BbMobRenderer.register(NewMobEntities.MAGMA_CORE_SIEGE_GOLEM, "magma_core_siege_golem", "magma_core_siege_golem", 1.4F, (m, s) -> {
            ModelPart root = m.part("root"), body = child(root, "body");
            ModelPart armR = child(body, "arm_right"), armL = child(body, "arm_left"), head = child(body, "head"), hatch = child(body, "hatch");
            child(root, "leg_right").xRot = walk(s, 0, 0.6F);
            child(root, "leg_left").xRot = walk(s, PI, 0.6F);
            armR.xRot = walk(s, PI, 0.4F);
            armL.xRot = walk(s, 0, 0.4F);
            look(head, s, 0.4F);
            float p = s.progress;
            switch (s.action) {
                case 1 -> { armR.xRot = chop(p, -1.6F, -0.6F, 0.36F); armL.xRot = chop(p - 0.28F, -1.6F, -0.6F, 0.36F); body.xRot = 0.15F * hold(p, 0.3F, 0.4F, 0.8F); }
                case 2 -> { float sw = hold(p, 0.1F, 0.4F, 0.8F); body.yRot = lerp(-0.8F, 0.8F, ease(seg(p, 0.35F, 0.65F))) * sw; armR.zRot = 0.8F * sw; armL.zRot = -0.8F * sw; armR.xRot = armL.xRot = -0.9F * sw; }
                case 3 -> { hatch.xRot = 1.1F * hold(p, 0.1F, 0.4F, 0.9F); body.xRot = -0.12F * hold(p, 0.5F, 0.56F, 0.9F); }
                case 4 -> { float h = hold(p, 0.05F, 0.2F, 0.9F); armR.xRot = armL.xRot = -1.2F * h; head.xRot = -0.3F * h; body.xRot = (float) Math.sin(p * 10 * PI) * 0.04F * h; }
                case 5 -> { hatch.xRot = 1.1F * hold(p, 0.05F, 0.2F, 0.95F); float shot = 0F; for (float t : new float[]{0.26F, 0.44F, 0.63F, 0.81F}) shot = Math.max(shot, 1F - Math.min(1F, Math.abs(p - t) * 14F)); body.xRot = -0.14F * shot; }
                default -> { }
            }
        });

        // ---------------------------------------------------------------- Coral-Crested Harpooner
        BbMobRenderer.register(NewMobEntities.CORAL_CRESTED_HARPOONER, "coral_crested_harpooner", "coral_crested_harpooner", 0.6F, (m, s) -> {
            ModelPart body = m.part("root", "body");
            ModelPart armR = child(body, "arm_right"), armL = child(body, "arm_left"), head = child(body, "head");
            armR.xRot = walk(s, PI, 0.3F);
            armL.xRot = walk(s, 0, 0.3F);
            look(head, s, 0.6F);
            ModelPart tail = child(body, "tail1");
            for (int i = 1; i <= 4; i++) {
                tail.xRot = (float) Math.sin(s.ageInTicks * 0.15F - i * 0.7F) * 0.12F;
                if (i < 4) tail = child(tail, "tail" + (i + 1));
            }
            float p = s.progress;
            switch (s.action) {
                case 1 -> { float aim = hold(p, 0.05F, 0.2F, 0.9F); armR.xRot = -1.45F * aim + 0.25F * seg(p, 0.27F, 0.32F) * (1F - seg(p, 0.32F, 0.5F)); armL.xRot = -1.35F * aim; }
                case 2 -> {
                    // Forward thrust: pull the harpoon back, then drive it straight forward at the hit tick (8/16).
                    armR.xRot = p < 0.5F ? lerp(0F, 0.6F, ease(seg(p, 0F, 0.45F))) : lerp(0.6F, -1.6F, ease(seg(p, 0.5F, 0.6F))) * (1F - seg(p, 0.75F, 1F));
                    armL.xRot = -0.9F * hold(p, 0.1F, 0.45F, 0.8F);
                    body.xRot = 0.2F * hold(p, 0.45F, 0.6F, 0.8F);
                }
                case 3 -> {
                    // Horizontal sweep: wind to one side, swing across at the hit tick (10/18).
                    float sw = hold(p, 0.05F, 0.3F, 0.85F);
                    armR.xRot = -1.3F * sw;
                    armR.zRot = 0.4F * sw;
                    body.yRot = lerp(-0.8F, 0.8F, ease(seg(p, 0.45F, 0.65F))) * sw;
                }
                default -> { }
            }
        });

        // ---------------------------------------------------------------- Ember-Spit Blaze-Hound
        BbMobRenderer.register(NewMobEntities.EMBER_BLAZE_HOUND, "ember_blaze_hound", "ember_blaze_hound", 0.7F, (m, s) -> {
            ModelPart body = m.part("root", "body");
            child(body, "leg_front_right").xRot = walk(s, 0, 0.8F);
            child(body, "leg_rear_left").xRot = walk(s, 0, 0.8F);
            child(body, "leg_front_left").xRot = walk(s, PI, 0.8F);
            child(body, "leg_rear_right").xRot = walk(s, PI, 0.8F);
            ModelPart head = child(body, "head"), jaw = child(head, "jaw");
            look(head, s, 0.6F);
            child(body, "tail").yRot = (float) Math.sin(s.ageInTicks * 0.2F) * 0.2F;
            float p = s.progress;
            switch (s.action) {
                case 1, 2 -> { head.xRot = chop(p, -0.35F, 0.45F, 0.5F); jaw.xRot = 0.8F * hold(p, 0.35F, 0.5F, 0.65F); }
                case 3 -> { head.xRot = -0.5F * hold(p, 0.1F, 0.45F, 0.75F); jaw.xRot = 0.9F * hold(p, 0.2F, 0.45F, 0.7F); body.xRot = -0.1F * seg(p, 0.5F, 0.55F) * (1F - seg(p, 0.55F, 0.8F)); }
                default -> { }
            }
        });

        // ---------------------------------------------------------------- Phase 1 & 2 converted bbmodel mobs
        BoneEliteRenderer.register(NewMobEntities.PIGLIN_BASTION_EXECUTIONER, "piglin_bastion_executioner", 0.75F, (m, s) -> {
            ModelPart root = m.bone("root");
            if (root == null) return;
            float sway = (float) Math.sin(s.walkAnimationPos * 0.6F) * 0.06F * Math.min(1.0F, s.walkAnimationSpeed * 2.0F);
            root.zRot = sway;
            if (s.action == 1) {
                root.xRot = chop(s.progress, -0.32F, 0.28F, 0.62F);
            }
        });

        BoneEliteRenderer.register(NewMobEntities.CRIMSON_NETHER_GOLEM, "crimson_nether_golem", 1.15F, (m, s) -> {
            ModelPart root = m.bone("root");
            if (root == null) return;
            root.zRot = (float) Math.sin(s.walkAnimationPos * 0.45F) * 0.05F * Math.min(1.0F, s.walkAnimationSpeed * 2.0F);
            if (s.action == 1 || s.action == 3) {
                root.xRot = chop(s.progress, -0.25F, 0.22F, 0.55F);
            } else if (s.action == 2) {
                root.yRot = (float) Math.sin(s.progress * PI * 2.0F) * 0.35F;
            }
        });

        BoneEliteRenderer.register(NewMobEntities.ABYSSAL_DIVING_BELL_AUTOMATON, "abyssal_diving_bell_automaton", 1.0F, (m, s) -> {
            ModelPart armR = m.bone("Right Shoulder"), armL = m.bone("Left Shoulder");
            ModelPart legR = m.bone("Right Hip"), legL = m.bone("Left Hip");
            float stride = (float) Math.cos(s.walkAnimationPos * 0.5F) * 0.45F * Math.min(1.0F, s.walkAnimationSpeed * 2.0F);
            if (legR != null) legR.xRot = stride;
            if (legL != null) legL.xRot = -stride;
            if (armR != null) armR.xRot = -stride * 0.6F;
            if (armL != null) armL.xRot = stride * 0.6F;
            float p = s.progress;
            switch (s.action) {
                case 1, 2 -> { if (armL != null) armL.xRot = chop(p, -1.8F, 0.4F, 0.55F); }
                case 3 -> { if (armL != null) armL.xRot = -1.5F * hold(p, 0.1F, 0.4F, 0.78F); }
                case 4 -> {
                    ModelPart auto = m.bone("Automaton");
                    if (auto != null) auto.xRot = 0.25F * hold(p, 0.2F, 0.38F, 0.85F);
                }
                case 5 -> {
                    // Pressure valve release: shudder while pressure builds (telegraph), arms thrown wide at the burst (20/36).
                    ModelPart auto = m.bone("Automaton");
                    float build = hold(p, 0.05F, 0.5F, 0.56F);
                    float burst = hold(p, 0.54F, 0.6F, 0.85F);
                    if (auto != null) auto.zRot = (float) Math.sin(p * 40F * PI) * 0.04F * build;
                    if (auto != null) auto.xRot = 0.12F * build - 0.1F * burst;
                    if (armR != null) { armR.xRot = -0.4F * build; armR.zRot = 1.1F * burst; }
                    if (armL != null) { armL.xRot = -0.4F * build; armL.zRot = -1.1F * burst; }
                }
                default -> { }
            }
        });

        BoneEliteRenderer.register(NewMobEntities.BASALT_RIFT_MARAUDER, "basalt_rift_marauder", 1.05F, (m, s) -> {
            ModelPart root = m.bone("root");
            if (root == null) return;
            root.zRot = (float) Math.sin(s.walkAnimationPos * 0.55F) * 0.06F * Math.min(1.0F, s.walkAnimationSpeed * 2.0F);
            float p = s.progress;
            switch (s.action) {
                case 1, 2, 3 -> root.xRot = chop(p, -0.22F, 0.2F, 0.5F);
                case 4, 6 -> root.xRot = chop(p, -0.35F, 0.3F, 0.6F);
                case 5 -> root.xRot = 0.28F * hold(p, 0.2F, 0.35F, 0.75F);
                default -> { }
            }
        });
    }
}
