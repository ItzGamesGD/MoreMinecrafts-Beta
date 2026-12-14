package dev.itzgamesgd.moreminecrafts.boss;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * Per-dimension saved state of the Rift-Weaver summoning ritual (one arena per dimension, the End in play): which of
 * the four return-portal sockets hold a rift eye, where the ritual is in its timeline, and every block it changed, so
 * the island, the pillars and the return portal are put back exactly after the fight, also across a restart.
 */
public final class RiftArenaData extends SavedData {
    public static final int IDLE = 0, TRANSFORMING = 1, FIGHT = 2, RESTORING = 3;

    int phase = IDLE;
    boolean hasCenter;
    int cx, cy, cz;
    /** Bit {@code 1 << Direction.get2DDataValue()} per socket that holds an eye. */
    int eyes;
    /** Ticks since the ritual started. */
    int tick;
    /** Horizontal radius of the island remake; fixed when the ritual starts. */
    int radius;
    /** Columns closer than this to the centre are already remade. */
    int doneRadius;
    /** How far above the altar a column scan starts. Not saved: only GameTests lower it, to stay inside their structure. */
    int scanUp = RiftWeaverRitual.Tuning.SCAN_UP;
    String boss = "";
    /** Return-portal blocks the ritual removed. */
    final List<Long> portal = new ArrayList<>();
    /** End stone surface blocks the ritual remade (restored to end stone). */
    final List<Long> endStone = new ArrayList<>();
    /** Pillar obsidian the ritual turned to crying obsidian (restored to obsidian). */
    final List<Long> obsidian = new ArrayList<>();

    private record Save(int phase, boolean hasCenter, int cx, int cy, int cz, int eyes, int tick, int radius,
                        int doneRadius, String boss, List<Long> portal, List<Long> endStone, List<Long> obsidian) {}

    private static final Codec<Save> SAVE_CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("phase").forGetter(Save::phase),
            Codec.BOOL.fieldOf("has_center").forGetter(Save::hasCenter),
            Codec.INT.fieldOf("cx").forGetter(Save::cx),
            Codec.INT.fieldOf("cy").forGetter(Save::cy),
            Codec.INT.fieldOf("cz").forGetter(Save::cz),
            Codec.INT.fieldOf("eyes").forGetter(Save::eyes),
            Codec.INT.fieldOf("tick").forGetter(Save::tick),
            Codec.INT.fieldOf("radius").forGetter(Save::radius),
            Codec.INT.fieldOf("done_radius").forGetter(Save::doneRadius),
            Codec.STRING.fieldOf("boss").forGetter(Save::boss),
            Codec.LONG.listOf().fieldOf("portal").forGetter(Save::portal),
            Codec.LONG.listOf().fieldOf("end_stone").forGetter(Save::endStone),
            Codec.LONG.listOf().fieldOf("obsidian").forGetter(Save::obsidian)
    ).apply(i, Save::new));

    private static final Codec<RiftArenaData> CODEC = SAVE_CODEC.xmap(RiftArenaData::fromSave, RiftArenaData::toSave);

    public static final SavedDataType<RiftArenaData> TYPE = new SavedDataType<>(
            Identifier.parse("moreminecrafts:rift_weaver_arena"), RiftArenaData::new, CODEC, DataFixTypes.LEVEL);

    public RiftArenaData() {}

    private static RiftArenaData fromSave(Save s) {
        RiftArenaData d = new RiftArenaData();
        d.phase = s.phase();
        d.hasCenter = s.hasCenter();
        d.cx = s.cx();
        d.cy = s.cy();
        d.cz = s.cz();
        d.eyes = s.eyes();
        d.tick = s.tick();
        d.radius = s.radius();
        d.doneRadius = s.doneRadius();
        d.boss = s.boss();
        d.portal.addAll(s.portal());
        d.endStone.addAll(s.endStone());
        d.obsidian.addAll(s.obsidian());
        return d;
    }

    private Save toSave() {
        return new Save(phase, hasCenter, cx, cy, cz, eyes, tick, radius, doneRadius, boss,
                List.copyOf(portal), List.copyOf(endStone), List.copyOf(obsidian));
    }

    public BlockPos center() { return new BlockPos(cx, cy, cz); }

    public int phase() { return phase; }

    public int eyes() { return eyes; }

    public String boss() { return boss; }

    void reset() {
        phase = IDLE;
        hasCenter = false;
        eyes = 0;
        tick = 0;
        radius = 0;
        doneRadius = 0;
        scanUp = RiftWeaverRitual.Tuning.SCAN_UP;
        boss = "";
        portal.clear();
        endStone.clear();
        obsidian.clear();
        setDirty();
    }

    void changed() { setDirty(); }
}
