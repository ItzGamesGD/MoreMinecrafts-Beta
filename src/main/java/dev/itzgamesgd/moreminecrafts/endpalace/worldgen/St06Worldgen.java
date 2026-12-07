package dev.itzgamesgd.moreminecrafts.endpalace.worldgen;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/** Registers the ST-06 Obsidian Sky Palace structure type and piece type; data lives in {@code data/moreminecrafts/worldgen}. */
public final class St06Worldgen {
    private St06Worldgen() {}

    public static final Identifier STRUCTURE_ID = Identifier.fromNamespaceAndPath("moreminecrafts", "st06_obsidian_sky_palace");
    public static final Identifier PALACE_PIECE_ID = Identifier.fromNamespaceAndPath("moreminecrafts", "st06_sky_palace_piece");

    public static StructureType<St06SkyPalaceStructure> STRUCTURE_TYPE;
    public static StructurePieceType PALACE_PIECE;

    public static void initialize() {
        if (STRUCTURE_TYPE != null) return;
        STRUCTURE_TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE, STRUCTURE_ID, () -> St06SkyPalaceStructure.CODEC);
        PALACE_PIECE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE, PALACE_PIECE_ID, (StructurePieceType) St06SkyPalacePiece::new);
    }
}
