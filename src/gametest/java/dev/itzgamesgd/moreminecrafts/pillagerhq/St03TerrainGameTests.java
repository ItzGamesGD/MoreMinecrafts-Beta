package dev.itzgamesgd.moreminecrafts.pillagerhq;

import dev.itzgamesgd.moreminecrafts.pillagerhq.worldgen.*;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

public final class St03TerrainGameTests {
    @GameTest public void chunkClippedCutFillWaterAndOutsideSentinels(GameTestHelper helper) {
        verifyCorrectionFixture(helper.getLevel(),new BlockPos(400000,80,400000));helper.succeed();
    }
    /** The normal dedicated-server probe also runs this same GameTest fixture in its NoiseBased world. */
    public static java.util.Map<String,Object> verifyCorrectionFixture(net.minecraft.server.level.ServerLevel level,BlockPos origin) {
        int fy=origin.getY();
        // Finish neighboring feature generation before installing the disposable fixture/sentinels.
        for(int x=(origin.getX()-1)>>4;x<=(origin.getX()+112)>>4;x++)
            for(int z=(origin.getZ()-1)>>4;z<=(origin.getZ()+112)>>4;z++)level.getChunk(x,z);
        for(int x=-1;x<=112;x++)for(int z=-1;z<=112;z++) {
            for(int dy=-17;dy<=9;dy++) {
                var state=dy==-17||x<40?Blocks.STONE.defaultBlockState():Blocks.WATER.defaultBlockState();
                level.setBlock(origin.offset(x,dy,z),state,2);
            }
        }
        level.setBlock(origin.offset(111,-17,111),Blocks.DIAMOND_BLOCK.defaultBlockState(),2);
        level.setBlock(origin.offset(0,11,0),Blocks.EMERALD_BLOCK.defaultBlockState(),2);
        List<ChunkPos> chunks=new ArrayList<>();
        for(int x=origin.getX()>>4;x<=(origin.getX()+111)>>4;x++)for(int z=origin.getZ()>>4;z<=(origin.getZ()+111)>>4;z++)chunks.add(new ChunkPos(x,z));
        Collections.reverse(chunks);
        for(var cp:chunks) {
            BoundingBox box=new BoundingBox(cp.getMinBlockX(),level.getMinY(),cp.getMinBlockZ(),cp.getMaxBlockX(),level.getMaxY(),cp.getMaxBlockZ());
            St03TerrainCorrectionPiece.correct(level,box,origin,fy-16,fy+10,(x,z)->fy+10);
        }
        for(int x=0;x<112;x++)for(int z=0;z<112;z++) {
            require(level.getBlockState(origin.offset(x,0,z)).isSolidRender(),"Foundation missing");
            for(int dy=1;dy<=16;dy++)require(level.getBlockState(origin.offset(x,-dy,z)).isSolidRender(),"Water/air in allowed foundation fill");
            for(int dy=1;dy<=9;dy++)require(level.getBlockState(origin.offset(x,dy,z)).isAir(),"Natural hill or water left above foundation");
        }
        int checked=0;
        for(int i=-1;i<=112;i++)for(int dy=-16;dy<=9;dy++) {
            require(level.getBlockState(origin.offset(-1,dy,i)).is(Blocks.STONE),"West footprint boundary modified");
            require(level.getBlockState(origin.offset(112,dy,i)).is(Blocks.WATER),"East footprint boundary modified");
            var expected=i<40?Blocks.STONE:Blocks.WATER;
            require(level.getBlockState(origin.offset(i,dy,-1)).is(expected),"North footprint boundary modified");
            require(level.getBlockState(origin.offset(i,dy,112)).is(expected),"South footprint boundary modified");checked+=4;
        }
        require(level.getBlockState(origin.offset(111,-17,111)).is(Blocks.DIAMOND_BLOCK),"Fill exceeded 16 blocks");
        require(level.getBlockState(origin.offset(0,11,0)).is(Blocks.EMERALD_BLOCK),"Cut exceeded 10 blocks");
        return java.util.Map.of("status","PASS","generator",level.getChunkSource().getGenerator().getClass().getName(),
                "origin",List.of(origin.getX(),fy,origin.getZ()),"columns",12544,"outside_checks",checked,"cut_limit",10,"fill_limit",16);
    }
    private static void require(boolean condition,String message){if(!condition)throw new AssertionError(message);}
    @GameTest public void approvedTemplateBoxesStayInsideFootprintInEveryRotation(GameTestHelper helper) {
        var templates=helper.getLevel().getStructureTemplateManager();
        ChunkPos start=new ChunkPos(-25003,25007);int farthest=0;
        for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++) {
        BlockPos origin=new BlockPos(start.getMinBlockX()-48+dx*16,80,start.getMinBlockZ()-48+dz*16);
        for(var rotation:net.minecraft.world.level.block.Rotation.values()) {
            var builder=new net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder();
            St03HeadquartersStructure.addPieces(builder,templates,origin,rotation);
            var pieces=builder.build().pieces();
            helper.assertTrue(pieces.size()==34,"34 unchanged modules required");
            for(var piece:pieces) {
                var box=piece.getBoundingBox();
                helper.assertTrue(box.minX()>=origin.getX()&&box.maxX()<=origin.getX()+111
                        &&box.minZ()>=origin.getZ()&&box.maxZ()<=origin.getZ()+111,
                        "Template extends outside approved footprint: "+rotation+" "+box);
                int reach=Math.max(Math.max(Math.abs((box.minX()>>4)-start.x()),Math.abs((box.maxX()>>4)-start.x())),
                        Math.max(Math.abs((box.minZ()>>4)-start.z()),Math.abs((box.maxZ()>>4)-start.z())));
                farthest=Math.max(farthest,reach);
                helper.assertTrue(reach<=5,"N=2 template exceeds the proven five-chunk reach: "+box);
            }
        }
        }
        helper.assertTrue(farthest==5,"All 25 offsets and four rotations must exercise the five-chunk boundary");
        helper.succeed();
    }
    @GameTest(maxTicks = 400)
    public void consecutiveLocateEvaluationsAndDecisionMemoPresenceCheck(GameTestHelper helper) {
        var level = helper.getLevel();
        var access = level.registryAccess();
        var biomeSource = net.minecraft.world.level.biome.MultiNoiseBiomeSource.createFromPreset(
                access.lookupOrThrow(net.minecraft.core.registries.Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST)
                        .getOrThrow(net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterLists.OVERWORLD));
        var settings = access.lookupOrThrow(net.minecraft.core.registries.Registries.NOISE_SETTINGS)
                .getOrThrow(net.minecraft.world.level.levelgen.NoiseGeneratorSettings.OVERWORLD);
        var generator = new net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator(biomeSource, settings);
        long seed = 10079L;
        var randomState = net.minecraft.world.level.levelgen.RandomState.create(
                access.lookupOrThrow(net.minecraft.core.registries.Registries.NOISE), seed, settings.value());
        var sampler = randomState.createClimateSampler(
                net.minecraft.world.level.levelgen.densityfunction.SamplerContext.builder().enableCaches().build());
        var st03 = access.lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).getValue(St03Worldgen.STRUCTURE_ID);
        var placement = new net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement(
                St03PlacementConfig.SPACING_CHUNKS, St03PlacementConfig.SEPARATION_CHUNKS,
                net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType.TRIANGULAR, St03PlacementConfig.SALT);
        var height = net.minecraft.world.level.LevelHeightAccessor.create(-64, 384);

        long totalNs = 0, maxCandidateNs = 0;
        int evaluated = 0, found = 0;
        // Simulate consecutive /locate ring evaluations across 16 region cells (4x4 ring around origin)
        for (int rx = -2; rx < 2; rx++) {
            for (int rz = -2; rz < 2; rz++) {
                ChunkPos cp = placement.getPotentialStructureChunk(seed, rx * 66, rz * 66);
                long t0 = System.nanoTime();
                var ctx = new net.minecraft.world.level.levelgen.structure.Structure.GenerationContext(
                        access, generator, biomeSource, sampler, randomState, level.getStructureTemplateManager(),
                        seed, cp, height, h -> st03.biomes().contains(h));
                var stub = st03.findValidGenerationPoint(ctx);
                long dt = System.nanoTime() - t0;
                totalNs += dt;
                maxCandidateNs = Math.max(maxCandidateNs, dt);
                evaluated++;
                if (stub.isPresent()) found++;
            }
        }
        // Check whether repeating the exact same candidate evaluation hits a decision memo or re-runs dense checks
        ChunkPos probeChunk = placement.getPotentialStructureChunk(seed, -23 * 66, -4 * 66); // known valid savanna start on 10079
        long beforeDense = St03HeadquartersStructure.ACTUAL_COLUMN_COUNTS.values().stream().mapToLong(java.util.concurrent.atomic.AtomicLong::get).sum();
        var ctx1 = new net.minecraft.world.level.levelgen.structure.Structure.GenerationContext(
                access, generator, biomeSource, sampler, randomState, level.getStructureTemplateManager(),
                seed, probeChunk, height, h -> st03.biomes().contains(h));
        var stub1 = st03.findValidGenerationPoint(ctx1);
        long midDense = St03HeadquartersStructure.ACTUAL_COLUMN_COUNTS.values().stream().mapToLong(java.util.concurrent.atomic.AtomicLong::get).sum();
        var ctx2 = new net.minecraft.world.level.levelgen.structure.Structure.GenerationContext(
                access, generator, biomeSource, sampler, randomState, level.getStructureTemplateManager(),
                seed, probeChunk, height, h -> st03.biomes().contains(h));
        var stub2 = st03.findValidGenerationPoint(ctx2);
        long afterDense = St03HeadquartersStructure.ACTUAL_COLUMN_COUNTS.values().stream().mapToLong(java.util.concurrent.atomic.AtomicLong::get).sum();

        long firstCallDenseChecks = midDense - beforeDense;
        long secondCallDenseChecks = afterDense - midDense;
        boolean hasDecisionMemo = (secondCallDenseChecks == 0 && firstCallDenseChecks > 0);
        org.slf4j.LoggerFactory.getLogger("st03-locate-gametest").info(
                "ST03_LOCATE_GAMETEST evaluated={} found={} total_ms={} mean_ms={} max_candidate_ms={} first_call_dense_checks={} second_call_dense_checks={} has_decision_memo={}",
                evaluated, found, totalNs / 1e6, (totalNs / 1e6) / evaluated, maxCandidateNs / 1e6,
                firstCallDenseChecks, secondCallDenseChecks, hasDecisionMemo);

        helper.assertTrue(evaluated == 16, "Expected 16 consecutive candidate evaluations");
        helper.assertTrue(stub1.isPresent() && stub2.isPresent() && stub1.get().position().equals(stub2.get().position()),
                "Repeated evaluation of the same candidate must be deterministic");
        helper.assertTrue(!hasDecisionMemo && firstCallDenseChecks == secondCallDenseChecks,
                "ST-03 currently has no cross-context decision memo (unlike ST-01 St01DecisionMemo)");
        helper.succeed();
    }

    private static List<ChunkPos> forceLoadFixtureChunks(net.minecraft.server.level.ServerLevel level, BlockPos origin) {
        List<ChunkPos> forced = new ArrayList<>();
        for (int cx = (origin.getX() - 16) >> 4; cx <= (origin.getX() + 128) >> 4; cx++) {
            for (int cz = (origin.getZ() - 16) >> 4; cz <= (origin.getZ() + 128) >> 4; cz++) {
                level.setChunkForced(cx, cz, true);
                level.getChunk(cx, cz);
                forced.add(new ChunkPos(cx, cz));
            }
        }
        return forced;
    }

    private static void unforceFixtureChunks(net.minecraft.server.level.ServerLevel level, List<ChunkPos> forced) {
        for (var cp : forced) {
            level.setChunkForced(cp.x(), cp.z(), false);
        }
    }

    private static void placeContainedPerimeterWaterRing(net.minecraft.server.level.ServerLevel level, BlockPos origin, int waterDy) {
        // Solid stone floor beneath the ring and 1-block outer retaining curb so water presses inward in the flat GameTest world.
        for (int i = -2; i <= 113; i++) {
            level.setBlock(origin.offset(-1, waterDy - 1, i), Blocks.STONE.defaultBlockState(), 2);
            level.setBlock(origin.offset(112, waterDy - 1, i), Blocks.STONE.defaultBlockState(), 2);
            level.setBlock(origin.offset(i, waterDy - 1, -1), Blocks.STONE.defaultBlockState(), 2);
            level.setBlock(origin.offset(i, waterDy - 1, 112), Blocks.STONE.defaultBlockState(), 2);

            level.setBlock(origin.offset(-2, waterDy - 1, i), Blocks.STONE.defaultBlockState(), 2);
            level.setBlock(origin.offset(113, waterDy - 1, i), Blocks.STONE.defaultBlockState(), 2);
            level.setBlock(origin.offset(i, waterDy - 1, -2), Blocks.STONE.defaultBlockState(), 2);
            level.setBlock(origin.offset(i, waterDy - 1, 113), Blocks.STONE.defaultBlockState(), 2);

            level.setBlock(origin.offset(-2, waterDy, i), Blocks.STONE.defaultBlockState(), 2);
            level.setBlock(origin.offset(113, waterDy, i), Blocks.STONE.defaultBlockState(), 2);
            level.setBlock(origin.offset(i, waterDy, -2), Blocks.STONE.defaultBlockState(), 2);
            level.setBlock(origin.offset(i, waterDy, 113), Blocks.STONE.defaultBlockState(), 2);
        }
        for (int i = -1; i <= 112; i++) {
            level.setBlock(origin.offset(-1, waterDy, i), Blocks.WATER.defaultBlockState(), 3);
            level.setBlock(origin.offset(112, waterDy, i), Blocks.WATER.defaultBlockState(), 3);
            level.setBlock(origin.offset(i, waterDy, -1), Blocks.WATER.defaultBlockState(), 3);
            level.setBlock(origin.offset(i, waterDy, 112), Blocks.WATER.defaultBlockState(), 3);
        }
    }

    @GameTest(maxTicks = 650)
    public void verifyNoWaterFloodsInteriorEmptySpaceOver400Ticks(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos origin = new BlockPos(420000, 62, 420000);
        int fy = origin.getY();

        List<ChunkPos> forced = forceLoadFixtureChunks(level, origin);

        List<ChunkPos> chunks = new ArrayList<>();
        for (int x = origin.getX() >> 4; x <= (origin.getX() + 111) >> 4; x++) {
            for (int z = origin.getZ() >> 4; z <= (origin.getZ() + 111) >> 4; z++) {
                chunks.add(new ChunkPos(x, z));
            }
        }
        for (var cp : chunks) {
            BoundingBox box = new BoundingBox(cp.getMinBlockX(), level.getMinY(), cp.getMinBlockZ(),
                    cp.getMaxBlockX(), level.getMaxY(), cp.getMaxBlockZ());
            St03TerrainCorrectionPiece.correct(level, box, origin, fy - 16, fy + 10, (x, z) -> fy + 10);
        }

        var templates = level.getStructureTemplateManager();
        var builder = new net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder();
        St03HeadquartersStructure.addPieces(builder, templates, origin, net.minecraft.world.level.block.Rotation.NONE);
        BoundingBox totalBox = new BoundingBox(origin.getX() - 16, level.getMinY(), origin.getZ() - 16,
                origin.getX() + 128, level.getMaxY(), origin.getZ() + 128);
        for (var piece : builder.build().pieces()) {
            piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(),
                    level.getRandom(), totalBox, new ChunkPos(origin.getX() >> 4, origin.getZ() >> 4), origin);
        }

        placeContainedPerimeterWaterRing(level, origin, 1);

        List<BlockPos> interiorAirCells = new ArrayList<>();
        for (int x = 14; x <= 98; x++) {
            for (int z = 14; z <= 98; z++) {
                for (int dy = 0; dy <= 8; dy++) {
                    BlockPos p = origin.offset(x, dy, z);
                    if (level.getBlockState(p).isAir()) {
                        interiorAirCells.add(p);
                    }
                }
            }
        }
        helper.assertTrue(!interiorAirCells.isEmpty(), "Interior must contain air cells to monitor");

        helper.runAfterDelay(400, () -> {
            try {
                int floodedCount = 0;
                List<BlockPos> floodedPositions = new ArrayList<>();
                for (BlockPos p : interiorAirCells) {
                    var state = level.getBlockState(p);
                    if (state.is(Blocks.WATER) || !state.getFluidState().isEmpty()) {
                        floodedCount++;
                        if (floodedPositions.size() < 10) floodedPositions.add(p);
                    }
                }
                helper.assertTrue(floodedCount == 0,
                        "Expected 0 water blocks in interior empty space after 400 ticks, but found " + floodedCount + " at " + floodedPositions);
                helper.succeed();
            } finally {
                unforceFixtureChunks(level, forced);
            }
        });
    }

    /**
     * Real-generation 400-tick water gate:
     * Generates a complete natural headquarters structure, surrounds the perimeter with water at foundation level,
     * monitors all interior empty space (including courtyard, rooms, and gatehouse corridor z in [100..111]),
     * and asserts 0 water blocks penetrate interior space after 400 game ticks.
     */
    @GameTest(maxTicks = 650)
    public void verifyRealGeneration400TicksWaterGate(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos origin = new BlockPos(440000, 62, 440000);
        int fy = origin.getY();

        List<ChunkPos> forced = forceLoadFixtureChunks(level, origin);

        List<ChunkPos> chunks = new ArrayList<>();
        for (int x = origin.getX() >> 4; x <= (origin.getX() + 111) >> 4; x++) {
            for (int z = origin.getZ() >> 4; z <= (origin.getZ() + 111) >> 4; z++) {
                chunks.add(new ChunkPos(x, z));
            }
        }
        for (var cp : chunks) {
            BoundingBox box = new BoundingBox(cp.getMinBlockX(), level.getMinY(), cp.getMinBlockZ(),
                    cp.getMaxBlockX(), level.getMaxY(), cp.getMaxBlockZ());
            St03TerrainCorrectionPiece.correct(level, box, origin, fy - 16, fy + 10, (x, z) -> fy + 10);
        }

        var templates = level.getStructureTemplateManager();
        var builder = new net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder();
        St03HeadquartersStructure.addPieces(builder, templates, origin, net.minecraft.world.level.block.Rotation.NONE);
        BoundingBox totalBox = new BoundingBox(origin.getX() - 16, level.getMinY(), origin.getZ() - 16,
                origin.getX() + 128, level.getMaxY(), origin.getZ() + 128);
        for (var piece : builder.build().pieces()) {
            piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(),
                    level.getRandom(), totalBox, new ChunkPos(origin.getX() >> 4, origin.getZ() >> 4), origin);
        }

        // Place contained perimeter water ring at foundation level (dy = 0, highest level permitted by hasBoundaryWaterCutContact)
        placeContainedPerimeterWaterRing(level, origin, 0);

        // Monitor all interior empty space (including gatehouse corridor at z 100..111)
        List<BlockPos> interiorAirCells = new ArrayList<>();
        for (int x = 7; x <= 104; x++) {
            for (int z = 7; z <= 104; z++) {
                for (int dy = 0; dy <= 8; dy++) {
                    BlockPos p = origin.offset(x, dy, z);
                    if (level.getBlockState(p).isAir()) {
                        interiorAirCells.add(p);
                    }
                }
            }
        }
        // Also explicitly include gatehouse corridor passage [48..63, dy 0..4, 100..111]
        for (int x = 48; x <= 63; x++) {
            for (int z = 100; z <= 111; z++) {
                for (int dy = 0; dy <= 4; dy++) {
                    BlockPos p = origin.offset(x, dy, z);
                    if (level.getBlockState(p).isAir() && !interiorAirCells.contains(p)) {
                        interiorAirCells.add(p);
                    }
                }
            }
        }
        helper.assertTrue(!interiorAirCells.isEmpty(), "Interior must contain air cells to monitor");

        helper.runAfterDelay(400, () -> {
            try {
                int floodedCount = 0;
                List<BlockPos> floodedPositions = new ArrayList<>();
                for (BlockPos p : interiorAirCells) {
                    var state = level.getBlockState(p);
                    if (state.is(Blocks.WATER) || !state.getFluidState().isEmpty()) {
                        floodedCount++;
                        if (floodedPositions.size() < 10) floodedPositions.add(p);
                    }
                }
                helper.assertTrue(floodedCount == 0,
                        "Expected 0 water blocks in interior empty space after 400 ticks, but found " + floodedCount + " at " + floodedPositions);
                helper.succeed();
            } finally {
                unforceFixtureChunks(level, forced);
            }
        });
    }

    /**
     * Mandatory Positive Control:
     * Deliberately breaches the gatehouse wall/threshold and places water right outside.
     * Asserts that the water gate MUST FAIL (flooding occurs in the interior monitored space within 400 ticks).
     * If this control does not fail, the water gate monitoring is proven invalid.
     */
    @GameTest(maxTicks = 650)
    public void verifyPositiveControlBreachedGatehouseFloodsOver400Ticks(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos origin = new BlockPos(430000, 62, 430000);
        int fy = origin.getY();

        List<ChunkPos> forced = forceLoadFixtureChunks(level, origin);

        List<ChunkPos> chunks = new ArrayList<>();
        for (int x = origin.getX() >> 4; x <= (origin.getX() + 111) >> 4; x++) {
            for (int z = origin.getZ() >> 4; z <= (origin.getZ() + 111) >> 4; z++) {
                chunks.add(new ChunkPos(x, z));
            }
        }
        for (var cp : chunks) {
            BoundingBox box = new BoundingBox(cp.getMinBlockX(), level.getMinY(), cp.getMinBlockZ(),
                    cp.getMaxBlockX(), level.getMaxY(), cp.getMaxBlockZ());
            St03TerrainCorrectionPiece.correct(level, box, origin, fy - 16, fy + 10, (x, z) -> fy + 10);
        }

        var templates = level.getStructureTemplateManager();
        var builder = new net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder();
        St03HeadquartersStructure.addPieces(builder, templates, origin, net.minecraft.world.level.block.Rotation.NONE);
        BoundingBox totalBox = new BoundingBox(origin.getX() - 16, level.getMinY(), origin.getZ() - 16,
                origin.getX() + 128, level.getMaxY(), origin.getZ() + 128);
        for (var piece : builder.build().pieces()) {
            piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(),
                    level.getRandom(), totalBox, new ChunkPos(origin.getX() >> 4, origin.getZ() >> 4), origin);
        }

        // Intentionally breach the gatehouse entry portal (clear wall and threshold to air)
        for (int x = 52; x <= 59; x++) {
            for (int z = 100; z <= 112; z++) {
                for (int dy = 0; dy <= 4; dy++) {
                    level.setBlock(origin.offset(x, dy, z), Blocks.AIR.defaultBlockState(), 3);
                }
            }
        }

        // Solid exterior floor and containment basin around the breach water source so fluid flows north into the corridor
        for (int x = 51; x <= 60; x++) {
            for (int z = 112; z <= 114; z++) {
                level.setBlock(origin.offset(x, -1, z), Blocks.STONE.defaultBlockState(), 2);
            }
            for (int dy = 0; dy <= 1; dy++) {
                level.setBlock(origin.offset(x, dy, 114), Blocks.STONE.defaultBlockState(), 2);
            }
        }
        for (int z = 112; z <= 114; z++) {
            for (int dy = 0; dy <= 1; dy++) {
                level.setBlock(origin.offset(51, dy, z), Blocks.STONE.defaultBlockState(), 2);
                level.setBlock(origin.offset(60, dy, z), Blocks.STONE.defaultBlockState(), 2);
            }
        }

        // Place water source directly outside the breach
        for (int x = 52; x <= 59; x++) {
            level.setBlock(origin.offset(x, 0, 113), Blocks.WATER.defaultBlockState(), 3);
            level.setBlock(origin.offset(x, 1, 113), Blocks.WATER.defaultBlockState(), 3);
        }

        // Target corridor position inside the gatehouse passage that must be reached by the flooding water
        List<BlockPos> corridorCells = new ArrayList<>();
        for (int x = 53; x <= 58; x++) {
            for (int z = 102; z <= 108; z++) {
                corridorCells.add(origin.offset(x, 0, z));
            }
        }

        helper.runAfterDelay(400, () -> {
            try {
                int floodCount = 0;
                for (BlockPos p : corridorCells) {
                    var state = level.getBlockState(p);
                    if (state.is(Blocks.WATER) || !state.getFluidState().isEmpty()) {
                        floodCount++;
                    }
                }
                // Positive control MUST detect water ingress!
                helper.assertTrue(floodCount > 0,
                        "POSITIVE CONTROL FAILED: Water did not flood into breached gatehouse corridor! Gate monitoring would be blind.");
                helper.succeed();
            } finally {
                unforceFixtureChunks(level, forced);
            }
        });
    }
}
