package dev.itzgamesgd.moreminecrafts.endpalace.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

/**
 * One ST-06 template tile. Placed as authored: {@code knownShape} keeps exported stair/state shapes at clipped chunk
 * edges, explicit interior air is placed (the export's carve list), cells absent from the template leave terrain alone.
 */
public final class St06SkyPalacePiece extends TemplateStructurePiece {
    private final int tileIndex;
    private final BlockPos ground;

    public St06SkyPalacePiece(StructureTemplateManager templates, int tileIndex, BlockPos ground, Rotation rotation) {
        super(St06Worldgen.PALACE_PIECE, 0, templates, tile(tileIndex).template(), tile(tileIndex).template().toString(),
                settings(tileIndex, rotation), tile(tileIndex).placementOrigin(ground));
        this.tileIndex = tileIndex;
        this.ground = ground.immutable();
    }

    public St06SkyPalacePiece(StructurePieceSerializationContext ctx, CompoundTag tag) {
        super(St06Worldgen.PALACE_PIECE, tag, ctx.structureTemplateManager(),
                id -> settings(tag.getIntOr("St06Tile", 0), Rotation.valueOf(tag.getStringOr("St06Rotation", "NONE"))));
        this.tileIndex = tag.getIntOr("St06Tile", 0);
        this.ground = new BlockPos(tag.getIntOr("St06GX", 0), tag.getIntOr("St06GY", 0), tag.getIntOr("St06GZ", 0));
    }

    private static St06SkyPalaceLayout.Tile tile(int index) { return St06SkyPalaceLayout.TILES.get(index); }

    public static StructurePlaceSettings settings(int tileIndex, Rotation rotation) {
        return new StructurePlaceSettings().setMirror(Mirror.NONE).setRotation(rotation)
                .setRotationPivot(tile(tileIndex).pivot()).setKnownShape(true)
                .setLiquidSettings(LiquidSettings.IGNORE_WATERLOGGING).addProcessor(BlockIgnoreProcessor.STRUCTURE_BLOCK);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
        super.addAdditionalSaveData(ctx, tag);
        tag.putInt("St06Tile", tileIndex);
        tag.putInt("St06GX", ground.getX());
        tag.putInt("St06GY", ground.getY());
        tag.putInt("St06GZ", ground.getZ());
        tag.putString("St06Rotation", placeSettings.getRotation().name());
    }

    public int tileIndex() { return tileIndex; }
    public BlockPos ground() { return ground; }

    @Override
    public Rotation getRotation() { return placeSettings.getRotation(); }

    @Override
    protected void handleDataMarker(String marker, BlockPos pos, ServerLevelAccessor level, RandomSource random, BoundingBox box) {
        // The owner-supplied build carries no data markers.
    }
}
