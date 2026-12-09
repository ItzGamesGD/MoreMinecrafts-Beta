package dev.itzgamesgd.moreminecrafts.boss;

import java.lang.reflect.Method;
import net.fabricmc.fabric.api.gametest.v1.CustomTestMethodInvoker;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;

/** Verifies the U-01 33x33 Nether Forgemaster Arena and Deep Ocean Poseidon Temple NBT templates load and place cleanly. */
public final class BossArenaTemplatesGameTests implements CustomTestMethodInvoker {
    public static final Identifier NETHER_ARENA_ID = Identifier.parse("moreminecrafts:boss_arenas/nether_forgemaster_arena");
    public static final Identifier OCEAN_TEMPLE_ID = Identifier.parse("moreminecrafts:boss_arenas/deep_ocean_poseidon_temple");

    @GameTest
    public void netherForgemasterArenaLoadsWithExactSizeAndCore(GameTestHelper context) {
        var level = context.getLevel();
        var template = level.getStructureTemplateManager().get(NETHER_ARENA_ID).orElse(null);
        context.assertTrue(template != null, "Nether Forgemaster Arena template must load from resources");
        Vec3i size = template.getSize();
        context.assertTrue(size.getX() == 33 && size.getY() == 28 && size.getZ() == 33,
                "Expected 33x28x33 Nether Forgemaster Arena, got " + size);

        BlockPos origin = new BlockPos(6400, 64, 6400);
        boolean placed = template.placeInWorld(level, origin, origin, new StructurePlaceSettings(), level.getRandom(), Block.UPDATE_CLIENTS);
        context.assertTrue(placed, "Nether Forgemaster Arena must place cleanly");

        // Center (16, 16) == 1-indexed (17, 17) anvil altar & open combat clearance
        context.assertTrue(level.getBlockState(origin.offset(16, 12, 16)).is(Blocks.CRYING_OBSIDIAN), "Anvil core base must be crying_obsidian");
        context.assertTrue(level.getBlockState(origin.offset(16, 14, 16)).is(Blocks.GOLD_BLOCK), "Anvil crown center must be gold_block");
        for (int y = 15; y < 28; y++) {
            context.assertTrue(level.getBlockState(origin.offset(16, y, 16)).isAir(), "Vertical clearance must be open at y=" + y);
        }
        // 4 cardinal forge pillars
        for (int[] off : new int[][]{{0, -14}, {0, 14}, {-14, 0}, {14, 0}}) {
            context.assertTrue(level.getBlockState(origin.offset(16 + off[0], 19, 16 + off[1])).is(Blocks.CRYING_OBSIDIAN),
                    "Cardinal forge pillar crown must exist at " + off[0] + "," + off[1]);
        }
        context.succeed();
    }

    @GameTest
    public void deepOceanPoseidonTempleLoadsWithExactSizeAndCore(GameTestHelper context) {
        var level = context.getLevel();
        var template = level.getStructureTemplateManager().get(OCEAN_TEMPLE_ID).orElse(null);
        context.assertTrue(template != null, "Deep Ocean Poseidon Temple template must load from resources");
        Vec3i size = template.getSize();
        context.assertTrue(size.getX() == 33 && size.getY() == 24 && size.getZ() == 33,
                "Expected 33x24x33 Deep Ocean Poseidon Temple, got " + size);

        BlockPos origin = new BlockPos(6560, 64, 6400);
        boolean placed = template.placeInWorld(level, origin, origin, new StructurePlaceSettings(), level.getRandom(), Block.UPDATE_CLIENTS);
        context.assertTrue(placed, "Deep Ocean Poseidon Temple must place cleanly");

        // Center (16, 16) == 1-indexed (17, 17) golden conch altar & open water clearance
        context.assertTrue(level.getBlockState(origin.offset(16, 6, 16)).is(Blocks.GOLD_BLOCK), "Conch altar table must be gold_block");
        context.assertTrue(level.getBlockState(origin.offset(16, 8, 16)).is(Blocks.RAW_GOLD_BLOCK), "Conch altar crest must be raw_gold_block");
        for (int y = 9; y < 24; y++) {
            context.assertTrue(level.getBlockState(origin.offset(16, y, 16)).is(Blocks.WATER), "Underwater clearance must be water at y=" + y);
        }
        // 4 cardinal trident spires & floor conduits
        for (int[] off : new int[][]{{0, -14}, {0, 14}, {-14, 0}, {14, 0}}) {
            context.assertTrue(level.getBlockState(origin.offset(16 + off[0], 18, 16 + off[1])).is(Blocks.SEA_LANTERN),
                    "Cardinal trident spire tip must be sea_lantern at " + off[0] + "," + off[1]);
        }
        for (int[] off : new int[][]{{0, -8}, {0, 8}, {-8, 0}, {8, 0}}) {
            context.assertTrue(level.getBlockState(origin.offset(16 + off[0], 1, 16 + off[1])).is(Blocks.SEA_LANTERN),
                    "Cardinal floor conduit light must be sea_lantern at " + off[0] + "," + off[1]);
            var coverKey = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(
                    level.getBlockState(origin.offset(16 + off[0], 2, 16 + off[1])).getBlock());
            context.assertTrue(coverKey.equals(Identifier.parse("minecraft:cyan_stained_glass")),
                    "Cardinal floor conduit cover must be cyan_stained_glass, got " + coverKey);
        }
        context.succeed();
    }

    @Override
    public void invokeTestMethod(GameTestHelper context, Method method) throws ReflectiveOperationException {
        method.invoke(this, context);
    }
}
