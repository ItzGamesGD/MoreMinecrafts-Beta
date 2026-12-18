package dev.itzgamesgd.moreminecrafts.st11.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.level.storage.TagValueInput;

/**
 * One ST-11 template tile, placed as authored (like ST-06): {@code knownShape} keeps stair/state shapes at clipped chunk
 * edges, explicit air cells are placed (they carve lava and terrain), cells absent from the template leave the world
 * alone, and the guards (persistent, in the template's entity list) are placed with the blocks.
 *
 * <p>Decision 5.3 supports: for the six builds with {@link St11Layout.Def#extendSupports()}, every full block of the
 * build's lowest authored layer (world y 19) is continued straight down with the same placed state while the world
 * below holds air or lava, stopping on the first other block (the lava floor) or at level min y +
 * {@value St11Layout#SUPPORT_FLOOR_ABOVE_MIN_Y}. Only the current chunk is written. The piece box is lowered to that
 * floor so the chunks below are visited; the lowered floor is saved and restored with the piece.
 */
public final class St11LavaPiece extends TemplateStructurePiece {
    public static final int NO_SUPPORT = Integer.MIN_VALUE;
    private final String finalId;
    private final int tileIndex;
    private final BlockPos ground;
    private final int supportMinY;

    public St11LavaPiece(StructureTemplateManager templates, St11Layout.Tile tile, BlockPos ground, Rotation rotation, int levelMinY) {
        super(St11Worldgen.TILE_PIECE, 0, templates, tile.template(), tile.template().toString(), settings(tile, rotation),
                tile.placementOrigin(ground));
        this.finalId = tile.def().id();
        this.tileIndex = tile.index();
        this.ground = ground.immutable();
        this.supportMinY = tile.def().extendSupports() && !St11Layout.supports(template).isEmpty()
                ? levelMinY + St11Layout.SUPPORT_FLOOR_ABOVE_MIN_Y : NO_SUPPORT;
        this.boundingBox = lowered(this.boundingBox);
    }

    public St11LavaPiece(StructurePieceSerializationContext ctx, CompoundTag tag) {
        super(St11Worldgen.TILE_PIECE, tag, ctx.structureTemplateManager(), id -> settings(
                St11Layout.def(tag.getStringOr("St11Id", "")).tile(tag.getIntOr("St11Tile", 0)),
                Rotation.valueOf(tag.getStringOr("St11Rotation", "NONE"))));
        this.finalId = tag.getStringOr("St11Id", "");
        this.tileIndex = tag.getIntOr("St11Tile", 0);
        this.ground = new BlockPos(tag.getIntOr("St11GX", 0), tag.getIntOr("St11GY", 0), tag.getIntOr("St11GZ", 0));
        this.supportMinY = tag.getIntOr("St11SupportMinY", NO_SUPPORT);
        this.boundingBox = lowered(this.boundingBox);
    }

    public static StructurePlaceSettings settings(St11Layout.Tile tile, Rotation rotation) {
        return new StructurePlaceSettings().setMirror(Mirror.NONE).setRotation(rotation)
                .setRotationPivot(tile.pivot()).setKnownShape(true)
                .setLiquidSettings(LiquidSettings.IGNORE_WATERLOGGING).addProcessor(BlockIgnoreProcessor.STRUCTURE_BLOCK);
    }

    private BoundingBox lowered(BoundingBox box) {
        if (supportMinY == NO_SUPPORT || supportMinY >= box.minY()) return box;
        return new BoundingBox(box.minX(), supportMinY, box.minZ(), box.maxX(), box.maxY(), box.maxZ());
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
        super.addAdditionalSaveData(ctx, tag);
        tag.putString("St11Id", finalId);
        tag.putInt("St11Tile", tileIndex);
        tag.putInt("St11GX", ground.getX());
        tag.putInt("St11GY", ground.getY());
        tag.putInt("St11GZ", ground.getZ());
        tag.putString("St11Rotation", placeSettings.getRotation().name());
        tag.putInt("St11SupportMinY", supportMinY);
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator, RandomSource random,
            BoundingBox chunkBB, ChunkPos chunkPos, BlockPos referencePos) {
        super.postProcess(level, structureManager, generator, random, chunkBB, chunkPos, referencePos);
        // TemplateStructurePiece.postProcess recomputes the box from the template; put the support floor back.
        this.boundingBox = lowered(this.boundingBox);
        if (supportMinY != NO_SUPPORT) extendSupports(level, chunkBB);
    }

    /**
     * Continues every support column of this tile down to the lava floor, inside {@code chunkBB} only. Support blocks
     * already there are passed over, so a column a later feature cut (lava from a basalt delta rim, for example) is
     * filled again by {@link #repair}.
     */
    private int extendSupports(WorldGenLevel level, BoundingBox chunkBB) {
        int added = 0;
        Rotation rotation = placeSettings.getRotation();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (St11Layout.Support s : St11Layout.supports(template)) {
            BlockPos top = StructureTemplate.transform(new BlockPos(s.localX(), 0, s.localZ()), Mirror.NONE, rotation,
                    placeSettings.getRotationPivot()).offset(templatePosition);
            if (top.getX() < chunkBB.minX() || top.getX() > chunkBB.maxX() || top.getZ() < chunkBB.minZ() || top.getZ() > chunkBB.maxZ()) continue;
            BlockState placed = s.state().rotate(rotation);
            for (int y = top.getY() - 1; y >= supportMinY; y--) {
                cursor.set(top.getX(), y, top.getZ());
                BlockState world = level.getBlockState(cursor);
                if (world.equals(placed)) continue;
                if (!world.isAir() && !world.getFluidState().is(FluidTags.LAVA)) break;
                level.setBlock(cursor, placed, Block.UPDATE_CLIENTS);
                added++;
            }
        }
        return added;
    }

    /**
     * Puts back this tile's cells inside {@code area} that no longer hold the placed state. Called (from
     * {@link St11LavaStructure#afterPlace}) for the chunks around the one being decorated: a feature of a neighbouring
     * chunk that is decorated after this tile was placed can write into it (ores, basalt deltas, fungi). Cells that
     * still match are left alone, so intact chests keep their loot seed; a replaced block entity gets its template
     * data back with a loot seed taken from the world seed and position. Support columns cut by such a feature are
     * filled again. Entities are never placed here.
     *
     * @return how many cells were put back
     */
    public int repair(WorldGenLevel level, BoundingBox area) {
        if (!boundingBox.intersects(area)) return 0;
        Rotation rotation = placeSettings.getRotation();
        BlockPos pivot = placeSettings.getRotationPivot();
        int fixed = 0;
        for (St11Layout.TemplateCell c : St11Layout.cells(template)) {
            BlockPos w = StructureTemplate.transform(c.local(), Mirror.NONE, rotation, pivot).offset(templatePosition);
            if (!area.isInside(w)) continue;
            BlockState expected = c.state().mirror(Mirror.NONE).rotate(rotation);
            if (level.getBlockState(w).equals(expected)) continue;
            level.setBlock(w, expected, Block.UPDATE_CLIENTS);
            if (c.nbt() != null) {
                BlockEntity be = level.getBlockEntity(w);
                if (be != null) {
                    CompoundTag nbt = c.nbt().copy();
                    if (be instanceof RandomizableContainer) nbt.putLong("LootTableSeed", level.getSeed() ^ Mth.getSeed(w));
                    be.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), nbt));
                }
            }
            fixed++;
        }
        if (supportMinY != NO_SUPPORT) fixed += extendSupports(level, area);
        return fixed;
    }

    public String finalId() { return finalId; }
    public int tileIndex() { return tileIndex; }
    public BlockPos ground() { return ground; }
    public int supportMinY() { return supportMinY; }

    @Override
    public Rotation getRotation() { return placeSettings.getRotation(); }

    @Override
    protected void handleDataMarker(String marker, BlockPos pos, ServerLevelAccessor level, RandomSource random, BoundingBox box) {
        // The final builds carry no data markers.
    }
}
