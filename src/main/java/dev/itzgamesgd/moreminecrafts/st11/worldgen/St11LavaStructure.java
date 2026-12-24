package dev.itzgamesgd.moreminecrafts.st11.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

/**
 * ST-11 Nether lava-sea structure: one registered structure per final build, picked by {@code final_id} (owner
 * decisions 2026-12-19: 5.1 all Nether biomes, 5.2 site rule, 5.3 authored y 0 at world y 31 with supports, 5.5 four
 * rotations, 5.6 no spawn overrides). The structure looks for its own site around the start chunk
 * ({@link St11SiteEvaluator}); the structure set's weighted pick tries the next build when one finds no site (5.4 plan
 * C, see the structure set notes in {@code St11Worldgen}).
 *
 * <p>Column rule (same as the PR #392 probe): open lava = y 31 is lava and y 32 is air; the ceiling is the first non-air
 * block above y 32. A column that is not open lava (shore, island) climbs through its solid part up to y 64 first and
 * takes the ceiling of the air above that; solid through y 65 counts as a ceiling at y 32. Such columns never count as
 * lava.
 */
public final class St11LavaStructure extends Structure {
    public static final MapCodec<St11LavaStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(settingsCodec(i),
            Codec.STRING.validate(id -> St11Layout.known(id) ? DataResult.success(id) : DataResult.error(() -> "unknown ST-11 final_id " + id))
                    .fieldOf("final_id").forGetter(St11LavaStructure::finalId),
            Codec.doubleRange(0.0, 1.0).optionalFieldOf("acceptance", 1.0).forGetter(St11LavaStructure::acceptance))
            .apply(i, St11LavaStructure::new));

    private final String finalId;
    private final double acceptance;

    public St11LavaStructure(StructureSettings settings, String finalId, double acceptance) {
        super(settings);
        this.finalId = finalId;
        this.acceptance = acceptance;
    }

    public String finalId() { return finalId; }

    /**
     * Share of start chunks in which this build tries at all (owner decision 2026-12-19, PR #394 item 1: H and I a little
     * less often; the values in the structure JSONs are PROVISIONAL). When a chunk is not accepted the structure reports
     * no site, so the structure set's weighted pick moves on to the next build exactly as when no site fits.
     */
    public double acceptance() { return acceptance; }

    /** Per-structure salt of the acceptance roll (fixed; changing it reshuffles which chunks accept). */
    static int acceptanceSalt(String finalId) { return 0x5711_0000 ^ finalId.hashCode(); }

    /**
     * Whether a build tries in a start chunk: a roll that depends only on the world seed, the chunk and the build (its own
     * random, never {@code context.random()}, so no other build's result in the same chunk changes). Used by the site
     * probe to replay the structure set's pick.
     */
    public static boolean accepted(long seed, int chunkX, int chunkZ, String finalId, double acceptance) {
        if (acceptance >= 1.0) return true;
        return acceptanceRoll(seed, chunkX, chunkZ, finalId) < acceptance;
    }

    /** The roll in [0, 1) that {@link #accepted} compares with the acceptance. */
    public static double acceptanceRoll(long seed, int chunkX, int chunkZ, String finalId) {
        WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(0L));
        random.setLargeFeatureWithSalt(seed, chunkX, chunkZ, acceptanceSalt(finalId));
        return random.nextDouble();
    }

    public St11Layout.Def def() { return St11Layout.def(finalId); }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        if (!accepted(context.seed(), context.chunkPos().x(), context.chunkPos().z(), finalId, acceptance)) return Optional.empty();
        Optional<St11SiteEvaluator.Site> found = site(context);
        if (found.isEmpty()) return Optional.empty();
        St11SiteEvaluator.Site site = found.get();
        St11Layout.Def def = def();
        BlockPos ground = new BlockPos(site.groundX(), St11Layout.LAVA_Y, site.groundZ());
        Rotation rotation = St11Layout.rotation(site.rotation());
        int minY = context.heightAccessor().getMinY();
        BoundingBox box = St11Layout.completionBox(def, ground, rotation, minY + St11Layout.SUPPORT_FLOOR_ABOVE_MIN_Y);
        if (box.minY() < minY || box.maxY() > context.heightAccessor().getMaxY()) return Optional.empty();
        StructureTemplateManager templates = context.structureTemplateManager();
        return Optional.of(new GenerationStub(ground, builder -> addPieces(builder, templates, def, ground, rotation, minY)));
    }

    /**
     * Column memo shared by all calls for one world's noise ({@code RandomState}): up to eight ST-11 structures are tried
     * in the same start chunk and they look at the same columns. A column depends only on the world's noise and its
     * position, so the cache never changes a result (St11SiteEvaluatorTest checks cached and uncached searches agree).
     * Bounded (about 10 MB) and dropped with the world.
     */
    private static final Map<RandomState, St11SiteEvaluator.SharedColumnCache> COLUMN_CACHES =
            Collections.synchronizedMap(new WeakHashMap<>());
    static final int COLUMN_CACHE_ENTRIES = 1 << 17;

    public static St11SiteEvaluator.SharedColumnCache columnCache(RandomState randomState) {
        return COLUMN_CACHES.computeIfAbsent(randomState, k -> new St11SiteEvaluator.SharedColumnCache(COLUMN_CACHE_ENTRIES));
    }

    /** The site this structure takes in the context's start chunk (empty when none passes). Used by the probes too. */
    public Optional<St11SiteEvaluator.Site> site(GenerationContext context) {
        return site(context, columnCache(context.randomState()).over(
                (x, z) -> column(context.chunkGenerator().getBaseColumn(x, z, context.heightAccessor(), context.randomState()))));
    }

    /**
     * Same rule with another column source (the site probe shares one memo across calls to cover 81,920 chunks; a
     * column's content depends only on seed and position, so the result is the same).
     */
    public Optional<St11SiteEvaluator.Site> site(GenerationContext context, St11SiteEvaluator.ColumnSampler sampler) {
        St11SiteEvaluator.Shape shape = St11Layout.shape(def(), context.structureTemplateManager());
        return St11SiteEvaluator.find(shape, context.chunkPos().x(), context.chunkPos().z(), rotationOrder(context.random()), sampler);
    }

    /** The four rotations in an order shuffled by the start's world-gen random (seed + chunk only). */
    public static int[] rotationOrder(RandomSource random) {
        int[] order = {0, 1, 2, 3};
        for (int i = order.length - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            int t = order[i];
            order[i] = order[j];
            order[j] = t;
        }
        return order;
    }

    public static St11SiteEvaluator.Column column(NoiseColumn col) {
        int lavaY = St11Layout.LAVA_Y;
        // which of the 32 blocks from y 32 up are air or lava (entrance check)
        int mask = 0;
        for (int i = 0; i < 32; i++) {
            BlockState b = col.getBlock(St11SiteEvaluator.OPEN_MASK_BASE + i);
            if (b.isAir() || b.getFluidState().is(FluidTags.LAVA)) mask |= 1 << i;
        }
        boolean open = col.getBlock(lavaY).getFluidState().is(FluidTags.LAVA) && col.getBlock(lavaY + 1).isAir();
        int y = lavaY + 1;
        if (!open) {
            while (y <= 64 && !col.getBlock(y).isAir()) y++;
            if (y > 64 && !col.getBlock(y).isAir()) return new St11SiteEvaluator.Column(false, lavaY + 1, mask);
        }
        while (y <= 126 && col.getBlock(y).isAir()) y++;
        return new St11SiteEvaluator.Column(open, y, mask);
    }

    /**
     * Runs once per decorated chunk the structure reaches, after that chunk's pieces (26.3 {@code
     * StructureStart.placeInChunk}). Decoration writes reach one chunk around the chunk being decorated, so a neighbour
     * decorated after this structure was placed can overwrite build cells there; each tile puts its changed cells back in
     * the 3 x 3 chunks around this one. The start's box is widened by 16 blocks horizontally ({@link #adjustBoundingBox})
     * so the chunks next to the pieces are referenced too and run this pass after their own features.
     */
    /**
     * The start box (references, so the chunks that run {@link #afterPlace}) reaches 16 blocks past the pieces: a feature
     * of a chunk next to the build can write up to one chunk into it, and only a referenced chunk repairs that. The
     * pieces, the site rule and the 7-chunk reach are unchanged; 7 chunks plus this margin stay inside the 8-chunk
     * reference radius of 26.3 {@code ChunkGenerator.createReferences}.
     */
    @Override
    public BoundingBox adjustBoundingBox(BoundingBox box) {
        return box.inflatedBy(16, 0, 16);
    }

    @Override
    public void afterPlace(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator, RandomSource random,
            BoundingBox chunkBB, ChunkPos chunkPos, PiecesContainer pieces) {
        BoundingBox around = new BoundingBox(chunkBB.minX() - 16, level.getMinY(), chunkBB.minZ() - 16,
                chunkBB.maxX() + 16, level.getMaxY(), chunkBB.maxZ() + 16);
        for (StructurePiece piece : pieces.pieces()) {
            if (piece instanceof St11LavaPiece tile) tile.repair(level, around);
        }
    }

    public static void addPieces(StructurePiecesBuilder builder, StructureTemplateManager templates, St11Layout.Def def,
            BlockPos ground, Rotation rotation, int levelMinY) {
        for (St11Layout.Tile tile : def.tiles()) {
            builder.addPiece(new St11LavaPiece(templates, tile, ground, rotation, levelMinY));
        }
    }

    @Override
    public StructureType<?> type() { return St11Worldgen.STRUCTURE_TYPE; }
}
