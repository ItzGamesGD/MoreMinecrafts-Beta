package dev.itzgamesgd.moreminecrafts.endpalace.worldgen;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/**
 * ST-06 Obsidian Sky Palace ("흑요석 천궁 — 엔드 시티") layout: the owner-supplied build, unchanged, as 16 template tiles
 * exported by {@code tools/end-sky-palace/sky_palace_tool.py install} (32x134x32 grid over the authored x/z frame, tile
 * index = xi*4 + zi). Authored frame: x -62..62, y -46..87, z -57..56; authored (0,0,0) is the island's top end stone under
 * the central keep and is placed on the terrain surface. Every tile shares one transform: world(p) = ground + R(p).
 */
public final class St06SkyPalaceLayout {
    private St06SkyPalaceLayout() {}

    public static final BlockPos AUTHORED_MIN = new BlockPos(-62, -46, -57);
    public static final BlockPos AUTHORED_MAX = new BlockPos(62, 87, 56);
    public static final int TILE = 32;
    /** Cells written by the templates: 162,197 blocks plus the export's 35,174 explicit interior air cells. */
    public static final int TEMPLATE_CELLS = 197_371;
    public static final int NON_AIR_CELLS = 162_197;
    public static final int BANNERS = 194;

    public record Tile(int index, Identifier template, BlockPos authoredMin, Vec3i size) {
        public BlockPos placementOrigin(BlockPos ground) { return ground.offset(authoredMin); }
        /** Rotation pivot that makes this tile rotate about authored (0,0,0), like every other tile. */
        public BlockPos pivot() { return BlockPos.ZERO.subtract(authoredMin); }
    }

    public static final List<Tile> TILES = tiles();

    private static List<Tile> tiles() {
        List<Tile> out = new ArrayList<>();
        int xs = AUTHORED_MAX.getX() + 1, zs = AUTHORED_MAX.getZ() + 1, height = AUTHORED_MAX.getY() - AUTHORED_MIN.getY() + 1;
        int i = 0;
        for (int x0 = AUTHORED_MIN.getX(); x0 < xs; x0 += TILE) {
            for (int z0 = AUTHORED_MIN.getZ(); z0 < zs; z0 += TILE) {
                out.add(new Tile(i, Identifier.fromNamespaceAndPath("moreminecrafts", String.format("st06/sky_palace/tile_%02d", i)),
                        new BlockPos(x0, AUTHORED_MIN.getY(), z0), new Vec3i(Math.min(TILE, xs - x0), height, Math.min(TILE, zs - z0))));
                i++;
            }
        }
        return List.copyOf(out);
    }

    public static BlockPos worldPos(BlockPos authored, BlockPos ground, Rotation rotation) {
        return StructureTemplate.transform(authored, Mirror.NONE, rotation, BlockPos.ZERO).offset(ground);
    }

    public static BoundingBox completionBox(BlockPos ground, Rotation rotation) {
        return BoundingBox.fromCorners(worldPos(AUTHORED_MIN, ground, rotation), worldPos(AUTHORED_MAX, ground, rotation));
    }
}
