package dev.itzgamesgd.moreminecrafts.special.t3;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * Per-dimension {@link SavedData} storing every active or pending-restoration Frozen Sword Absolute Zero glacier
 * domain (T3 design §2.7). Stores full {@link BlockState} snapshots so blocks are restored losslessly across caster
 * disconnect/death/dimension change, chunk unload/reload, and server restart.
 */
public final class FrostDomainData extends SavedData {
    public record SavedCell(long posLong, BlockState originalState, BlockState placedState) {
        public static final Codec<SavedCell> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.LONG.fieldOf("pos").forGetter(SavedCell::posLong),
                BlockState.CODEC.fieldOf("original").forGetter(SavedCell::originalState),
                BlockState.CODEC.fieldOf("placed").forGetter(SavedCell::placedState)
        ).apply(i, SavedCell::new));
    }

    public static final class DomainEntry {
        final UUID id;
        final UUID casterId;
        final int cx;
        final int cy;
        final int cz;
        final int radius;
        long expireGameTime;
        boolean expired;
        final List<SavedCell> cells;

        DomainEntry(UUID id, UUID casterId, int cx, int cy, int cz, int radius, long expireGameTime,
                    boolean expired, List<SavedCell> cells) {
            this.id = id;
            this.casterId = casterId;
            this.cx = cx;
            this.cy = cy;
            this.cz = cz;
            this.radius = radius;
            this.expireGameTime = expireGameTime;
            this.expired = expired;
            this.cells = new ArrayList<>(cells);
        }

        public BlockPos center() {
            return new BlockPos(cx, cy, cz);
        }

        public boolean containsHorizontal(double x, double y, double z) {
            double dx = x - (cx + 0.5);
            double dz = z - (cz + 0.5);
            double dy = Math.abs(y - cy);
            return dx * dx + dz * dz <= (double) radius * radius && dy <= FrozenSwordItem.Tuning.DOMAIN_HALF_HEIGHT;
        }
    }

    private record EntrySave(String id, String casterId, int cx, int cy, int cz, int radius,
                             long expireGameTime, boolean expired, List<SavedCell> cells) {}

    private static final Codec<EntrySave> ENTRY_CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("id").forGetter(EntrySave::id),
            Codec.STRING.fieldOf("caster").forGetter(EntrySave::casterId),
            Codec.INT.fieldOf("cx").forGetter(EntrySave::cx),
            Codec.INT.fieldOf("cy").forGetter(EntrySave::cy),
            Codec.INT.fieldOf("cz").forGetter(EntrySave::cz),
            Codec.INT.fieldOf("radius").forGetter(EntrySave::radius),
            Codec.LONG.fieldOf("expire_tick").forGetter(EntrySave::expireGameTime),
            Codec.BOOL.fieldOf("expired").forGetter(EntrySave::expired),
            SavedCell.CODEC.listOf().fieldOf("cells").forGetter(EntrySave::cells)
    ).apply(i, EntrySave::new));

    private static final Codec<List<EntrySave>> LIST_CODEC = ENTRY_CODEC.listOf().fieldOf("domains").codec();

    public static final Codec<FrostDomainData> CODEC = LIST_CODEC.xmap(FrostDomainData::fromSave, FrostDomainData::toSave);

    public static final SavedDataType<FrostDomainData> TYPE = new SavedDataType<>(
            Identifier.parse("moreminecrafts:t3_frost_domains"), FrostDomainData::new, CODEC, DataFixTypes.LEVEL);

    final List<DomainEntry> domains = new ArrayList<>();
    private final Set<Long> claimed = new HashSet<>();

    public FrostDomainData() {}

    private static FrostDomainData fromSave(List<EntrySave> list) {
        FrostDomainData data = new FrostDomainData();
        for (EntrySave s : list) {
            DomainEntry entry = new DomainEntry(
                    UUID.fromString(s.id()), UUID.fromString(s.casterId()),
                    s.cx(), s.cy(), s.cz(), s.radius(), s.expireGameTime(), s.expired(), s.cells());
            data.domains.add(entry);
            for (SavedCell c : entry.cells) data.claimed.add(c.posLong());
        }
        return data;
    }

    private List<EntrySave> toSave() {
        List<EntrySave> out = new ArrayList<>(domains.size());
        for (DomainEntry d : domains) {
            out.add(new EntrySave(d.id.toString(), d.casterId.toString(), d.cx, d.cy, d.cz, d.radius,
                    d.expireGameTime, d.expired, List.copyOf(d.cells)));
        }
        return out;
    }

    public boolean isClaimed(long posLong) {
        return claimed.contains(posLong);
    }

    void addDomain(DomainEntry entry) {
        domains.add(entry);
        for (SavedCell c : entry.cells) claimed.add(c.posLong());
        setDirty();
    }

    void rebuildClaimed() {
        claimed.clear();
        for (DomainEntry d : domains) {
            for (SavedCell c : d.cells) claimed.add(c.posLong());
        }
        setDirty();
    }

    public int activeDomainCount() {
        int n = 0;
        for (DomainEntry d : domains) if (!d.expired) n++;
        return n;
    }

    public int totalPendingCells() {
        int n = 0;
        for (DomainEntry d : domains) n += d.cells.size();
        return n;
    }

    void changed() {
        setDirty();
    }
}
