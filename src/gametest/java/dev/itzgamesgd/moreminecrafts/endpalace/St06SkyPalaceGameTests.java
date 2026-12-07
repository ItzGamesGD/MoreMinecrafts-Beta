package dev.itzgamesgd.moreminecrafts.endpalace;

import dev.itzgamesgd.moreminecrafts.endpalace.worldgen.St06SkyPalaceLayout;
import dev.itzgamesgd.moreminecrafts.endpalace.worldgen.St06SkyPalaceStructure;
import dev.itzgamesgd.moreminecrafts.endpalace.worldgen.St06Worldgen;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.BuiltinStructureSets;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;

/** ST-06 Obsidian Sky Palace: assets, structure-set spacing and the shared tile transform. */
public final class St06SkyPalaceGameTests {
    @GameTest(maxTicks = 400)
    public void templatesMatchOwnerExport(GameTestHelper ctx) {
        var cells = St06PlacementCheck.authoredCells(ctx.getLevel().getStructureTemplateManager());
        long nonAir = cells.stream().filter(c -> !c.state().isAir()).count();
        long banners = cells.stream().filter(St06PlacementCheck.Cell::bannerEntity).count();
        BoundingBox bounds = BoundingBox.encapsulatingPositions(cells.stream().map(St06PlacementCheck.Cell::authored).toList()).orElseThrow();
        ctx.assertTrue(cells.size() == St06SkyPalaceLayout.TEMPLATE_CELLS, "template cells " + cells.size());
        ctx.assertTrue(nonAir == St06SkyPalaceLayout.NON_AIR_CELLS, "non-air cells " + nonAir);
        ctx.assertTrue(banners == St06SkyPalaceLayout.BANNERS, "banner block entities " + banners);
        ctx.assertTrue(bounds.equals(BoundingBox.fromCorners(St06SkyPalaceLayout.AUTHORED_MIN, St06SkyPalaceLayout.AUTHORED_MAX)),
                "authored bounds " + bounds);
        ctx.succeed();
    }

    @GameTest
    public void spacingIsSixtyFivePercentOfVanillaEndCities(GameTestHelper ctx) {
        var sets = ctx.getLevel().registryAccess().lookupOrThrow(Registries.STRUCTURE_SET);
        var palace = (RandomSpreadStructurePlacement) sets.get(St06Worldgen.STRUCTURE_ID).orElseThrow().value().placement();
        var endCities = (RandomSpreadStructurePlacement) sets.getOrThrow(BuiltinStructureSets.END_CITIES).value().placement();
        ctx.assertTrue(endCities.spacing() == 20 && endCities.separation() == 11,
                "vanilla End City placement changed: " + endCities.spacing() + "/" + endCities.separation());
        ctx.assertTrue(palace.spacing() == Math.round(endCities.spacing() * 0.65) && palace.separation() == (int) (endCities.separation() * 0.65),
                "palace placement " + palace.spacing() + "/" + palace.separation());
        ctx.succeed();
    }

    @GameTest
    public void allTilesShareOneTransform(GameTestHelper ctx) {
        BlockPos ground = new BlockPos(16 * 3000 + 8, 70, 16 * 3000 + 8);
        for (Rotation rotation : Rotation.values()) {
            StructurePiecesBuilder builder = new StructurePiecesBuilder();
            St06SkyPalaceStructure.addPieces(builder, ctx.getLevel().getStructureTemplateManager(), ground, rotation);
            List<BoundingBox> boxes = new ArrayList<>();
            for (StructurePiece piece : builder.build().pieces()) boxes.add(piece.getBoundingBox());
            BoundingBox union = BoundingBox.encapsulatingBoxes(boxes).orElseThrow();
            ctx.assertTrue(boxes.size() == St06SkyPalaceLayout.TILES.size(), rotation + " pieces " + boxes.size());
            ctx.assertTrue(union.equals(St06SkyPalaceLayout.completionBox(ground, rotation)), rotation + " union " + union
                    + " != " + St06SkyPalaceLayout.completionBox(ground, rotation));
        }
        ctx.succeed();
    }
}
