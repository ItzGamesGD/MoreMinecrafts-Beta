package dev.itzgamesgd.moreminecrafts.st11.worldgen;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/**
 * Registers the ST-11 Nether lava-sea structure type and tile piece type; data lives in {@code data/moreminecrafts/worldgen}
 * ({@code structure/st11_*.json}, {@code structure_set/st11_*.json}, tag {@code #moreminecrafts:st11_lava_sea}).
 *
 * <p>Structure-set behaviour relied on for decision 5.4 (plan C), from 26.3 {@code ChunkGenerator.createStructures}: for a
 * set holding several structures, a placement chunk picks among the remaining entries by weight (a
 * {@code WorldgenRandom} seeded with {@code setLargeFeatureSeed(levelSeed, chunkX, chunkZ)}), calls
 * {@code tryGenerateStructure}, and on failure removes that entry and draws again until one generates or none is left.
 * So a structure that finds no site in its chunk hands the chunk to another build.
 */
public final class St11Worldgen {
    private St11Worldgen() {}

    public static final Identifier STRUCTURE_TYPE_ID = Identifier.fromNamespaceAndPath("moreminecrafts", "st11_lava_structure");
    public static final Identifier TILE_PIECE_ID = Identifier.fromNamespaceAndPath("moreminecrafts", "st11_lava_tile");

    public static StructureType<St11LavaStructure> STRUCTURE_TYPE;
    public static StructurePieceType TILE_PIECE;

    public static void initialize() {
        if (STRUCTURE_TYPE != null) return;
        STRUCTURE_TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE, STRUCTURE_TYPE_ID, () -> St11LavaStructure.CODEC);
        TILE_PIECE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE, TILE_PIECE_ID, (StructurePieceType) St11LavaPiece::new);
    }
}
