package dev.itzgamesgd.moreminecrafts.endpalace.worldgen;

import com.mojang.serialization.MapCodec;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

/**
 * ST-06 Obsidian Sky Palace natural structure (owner decisions 2026-12-07: coexists with vanilla End Cities, on outer
 * island terrain, random rotation, original build unchanged, no loot/mobs yet).
 *
 * <p>Terrain rule mirrors the vanilla End City start check: the lowest surface of four corners of a 5x5 box at the
 * candidate chunk's centre must be at least {@link #MIN_TERRAIN_Y}. The authored island top under the keep is placed on
 * that surface. Biomes come from {@code #minecraft:has_structure/end_city}; spacing comes from the structure set.
 */
public final class St06SkyPalaceStructure extends Structure {
    public static final MapCodec<St06SkyPalaceStructure> CODEC = simpleCodec(St06SkyPalaceStructure::new);
    public static final int MIN_TERRAIN_Y = 60;

    public St06SkyPalaceStructure(StructureSettings settings) { super(settings); }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        Rotation rotation = Rotation.getRandom(context.random());
        int cx = context.chunkPos().getMinBlockX() + 8, cz = context.chunkPos().getMinBlockZ() + 8;
        int surface = Integer.MAX_VALUE;
        for (int dx : new int[] {-2, 2}) for (int dz : new int[] {-2, 2}) {
            surface = Math.min(surface, context.chunkGenerator().getBaseHeight(cx + dx, cz + dz, Heightmap.Types.WORLD_SURFACE_WG,
                    context.heightAccessor(), context.randomState()) - 1);
        }
        if (surface < MIN_TERRAIN_Y) return Optional.empty();
        BlockPos ground = new BlockPos(cx, surface, cz);
        var box = St06SkyPalaceLayout.completionBox(ground, rotation);
        if (box.minY() < context.heightAccessor().getMinY() || box.maxY() > context.heightAccessor().getMaxY()) return Optional.empty();
        return Optional.of(new GenerationStub(ground, builder -> addPieces(builder, context.structureTemplateManager(), ground, rotation)));
    }

    public static void addPieces(StructurePiecesBuilder builder, StructureTemplateManager templates, BlockPos ground, Rotation rotation) {
        for (St06SkyPalaceLayout.Tile tile : St06SkyPalaceLayout.TILES) {
            builder.addPiece(new St06SkyPalacePiece(templates, tile.index(), ground, rotation));
        }
    }

    @Override
    public StructureType<?> type() { return St06Worldgen.STRUCTURE_TYPE; }
}
