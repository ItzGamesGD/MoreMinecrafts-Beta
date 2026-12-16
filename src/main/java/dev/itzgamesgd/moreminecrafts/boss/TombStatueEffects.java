package dev.itzgamesgd.moreminecrafts.boss;

import dev.itzgamesgd.moreminecrafts.vfx.VfxCues;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Server-sent telegraph visuals for the Tomb Guardian's area attacks. */
final class TombStatueEffects {
    private static final DustParticleOptions CIRCLE_GOLD = new DustParticleOptions(0xFFC440, 1.2F);
    private static final DustParticleOptions WAVE_DUST = new DustParticleOptions(0xC8B078, 1.6F);

    private TombStatueEffects() {}

    /** Gold magic-circle tell at the fixed Tomb Spikes site; visible for the whole warning. */
    static void spawnCircle(ServerLevel level, Vec3 point, int warningTicks) {
        TombVfxDisplay.magicCircle(level, point, warningTicks + 1);
    }

    /**
     * Red floor telegraph of a direct attack (spec 4.2): a round zone of the given radius is tinted light red and a dark
     * red gauge fills it in proportion to the windup; the hit lands when the gauge is full.
     */
    static void spawnRedZone(ServerLevel level, Vec3 centre, double radius, int windupTicks) {
        TombVfxDisplay.redArea(level, centre, radius, windupTicks + 1);
        TombVfxDisplay.redFill(level, centre, radius, windupTicks + 1);
    }

    /** Glyph-ring particle accent drawn along the circle each tick (the display carries the readable shape). */
    static void circleParticles(ServerLevel level, Vec3 point, int tick) {
        double radius = TombGuardianTuning.SPIKE_RADIUS;
        int points = 12;
        for (int i = 0; i < points; i++) {
            double angle = Math.PI * 2.0D * i / points + tick * 0.08D;
            VfxCues.emit(level, VfxCues.Cue.TOMB_STATUE_CIRCLE, CIRCLE_GOLD, true, true, point.x + Math.cos(angle) * radius, point.y + 0.1D,
                    point.z + Math.sin(angle) * radius, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
        if (tick % 4 == 0)
            VfxCues.emit(level, VfxCues.Cue.TOMB_STATUE_CIRCLE_GLYPHS, ParticleTypes.ENCHANT, point.x, point.y + 0.6D, point.z, 8, radius * 0.5D, 0.3D,
                    radius * 0.5D, 0.2D);
    }

    static void spawnStatue(ServerLevel level, Vec3 point, int visibleTicks) {
        TombVfxDisplay.statue(level, point, visibleTicks);
        TombStatueCollider.spawn(level, point, visibleTicks);
        BlockState floor = level.getBlockState(BlockPos.containing(point).below());
        if (floor.isAir()) floor = Blocks.SANDSTONE.defaultBlockState();
        VfxCues.emit(level, VfxCues.Cue.TOMB_STATUE_RISE, new BlockParticleOption(ParticleTypes.BLOCK, floor), true, true, point.x, point.y + 0.2D,
                point.z, 40, 0.6D, 0.3D, 0.6D, 0.15D);
    }

    /** Outward-moving floor ring of the ground smash, drawn at the current wave front. */
    static void waveRing(ServerLevel level, Vec3 origin, double front) {
        if (front <= 0.0D) return;
        int points = Math.max(10, (int) (front * 10.0D));
        BlockState floor = level.getBlockState(BlockPos.containing(origin).below());
        if (floor.isAir()) floor = Blocks.SANDSTONE.defaultBlockState();
        BlockParticleOption debris = new BlockParticleOption(ParticleTypes.BLOCK, floor);
        for (int i = 0; i < points; i++) {
            double angle = Math.PI * 2.0D * i / points;
            double x = origin.x + Math.cos(angle) * front;
            double z = origin.z + Math.sin(angle) * front;
            VfxCues.emit(level, VfxCues.Cue.TOMB_WAVE_RING, WAVE_DUST, true, true, x, origin.y + 0.15D, z, 1, 0.0D, 0.05D, 0.0D, 0.0D);
            if (i % 2 == 0)
                VfxCues.emit(level, VfxCues.Cue.TOMB_WAVE_DEBRIS, debris, true, true, x, origin.y + 0.1D, z, 1, 0.1D, 0.1D, 0.1D, 0.1D);
        }
    }
}
