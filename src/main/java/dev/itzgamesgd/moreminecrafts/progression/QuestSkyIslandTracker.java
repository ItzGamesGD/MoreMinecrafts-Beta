package dev.itzgamesgd.moreminecrafts.progression;

import dev.itzgamesgd.moreminecrafts.mob.sky.SkyIslandHabitat;
import dev.itzgamesgd.moreminecrafts.mob.sky.SkyIslandRegion;
import dev.itzgamesgd.moreminecrafts.skytower.SkyTowerVaultRewards;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.regex.Pattern;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;

/**
 * Chapter 5 Sky Island exploration trackers (OWNER_DECISIONS section Z12):
 * <ul>
 *   <li>S1 ({@code xpq.exp.sky_landing}): player is on the ground (not mid-air/gliding) and a generated
 *       sky-island structure piece lies within 2 chunks (32 blocks).</li>
 *   <li>S2 ({@code xpq.exp.floating_ruins}): standing inside a floating ruins sky-island piece.</li>
 *   <li>S3 ({@code xpq.exp.sky_temple}): standing inside a sky temple piece.</li>
 *   <li>S4 ({@code xpq.exp.sky_tower_enter}): standing inside a Sky Tower piece or registered tower site.</li>
 * </ul>
 */
public final class QuestSkyIslandTracker {
    static final String SKY_LANDING_COUNTER = "sky_island_landed";
    static final String FLOATING_RUINS_SUBSTRUCTURE = "moreminecrafts:sky_islands/floating_ruins";
    static final String SKY_TEMPLE_SUBSTRUCTURE = "moreminecrafts:sky_islands/sky_temple";
    static final String SKY_TOWER_SUBSTRUCTURE = "moreminecrafts:sky_islands/sky_tower";
    static final int LANDING_RADIUS_BLOCKS = 32; // 2 chunks

    private static final Pattern RUINS_PATTERN = Pattern.compile(
            "sky_islands/((snowy|meadow|forest|badlands|desert|rocky)/ruins|ruins_[a-d])");
    private static final Pattern TEMPLE_PATTERN = Pattern.compile(
            "sky_islands/((snowy|meadow|forest|badlands|desert|rocky)/temple|temple)");
    private static final Pattern TOWER_PATTERN = Pattern.compile(
            "sky_islands/((snowy|meadow|forest|badlands|desert|rocky)/tower|tower_[5-7])|sky_tower/full_01");

    private QuestSkyIslandTracker() {}

    static ResearchProgressState observe(ServerPlayer player, ResearchProgressState state) {
        if (player == null || !player.isAlive() || player.isSpectator() || player.hasDisconnected()) return state;
        if (!(player.level() instanceof ServerLevel level)) return state;

        BlockPos pos = player.blockPosition();
        ResearchProgressState next = state;

        // S4: also check SkyIslandRegion / registered Sky Tower site bounds directly.
        if (SkyIslandRegion.inSkyTower(level, pos) || SkyTowerVaultRewards.findSite(level, pos) != null) {
            next = QuestRules.observeDistinct(next, QuestStructureEntry.SUBSTRUCTURES, SKY_TOWER_SUBSTRUCTURE);
        }

        var registry = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        boolean grounded = player.onGround() && !player.isFallFlying();
        boolean nearSkyIsland = false;

        int minCx = (pos.getX() - LANDING_RADIUS_BLOCKS) >> 4;
        int maxCx = (pos.getX() + LANDING_RADIUS_BLOCKS) >> 4;
        int minCz = (pos.getZ() - LANDING_RADIUS_BLOCKS) >> 4;
        int maxCz = (pos.getZ() + LANDING_RADIUS_BLOCKS) >> 4;

        for (var entry : registry.entrySet()) {
            Identifier structureId = entry.getKey().identifier();
            if (!SkyIslandHabitat.isSkyStructure(structureId)) continue;
            Structure structure = entry.getValue();
            LongOpenHashSet refs = new LongOpenHashSet();
            for (int cx = minCx; cx <= maxCx; cx++) {
                for (int cz = minCz; cz <= maxCz; cz++) {
                    LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                    if (chunk != null) refs.addAll(chunk.getReferencesForStructure(structure));
                }
            }
            if (refs.isEmpty()) continue;

            java.util.List<StructureStart> starts = new java.util.ArrayList<>();
            level.structureManager().fillStartsForStructure(structure, refs, start -> {
                if (start.isValid()) starts.add(start);
            });
            for (StructureStart start : starts) {
                for (var raw : start.getPieces()) {
                    if (!(raw instanceof PoolElementStructurePiece piece)
                            || !(piece.getElement() instanceof SinglePoolElement single)) continue;
                    Identifier template = single.getTemplateLocation();
                    if (template == null || !"moreminecrafts".equals(template.getNamespace())) continue;
                    String path = template.getPath();
                    if (!path.startsWith("sky_islands/") && !path.equals("sky_tower/full_01")) continue;

                    if (grounded && !nearSkyIsland
                            && piece.getBoundingBox().inflatedBy(LANDING_RADIUS_BLOCKS).isInside(pos)) {
                        nearSkyIsland = true;
                    }
                    if (piece.getBoundingBox().isInside(pos)) {
                        if (RUINS_PATTERN.matcher(path).matches()) {
                            next = QuestRules.observeDistinct(next, QuestStructureEntry.SUBSTRUCTURES, FLOATING_RUINS_SUBSTRUCTURE);
                        } else if (TEMPLE_PATTERN.matcher(path).matches()) {
                            next = QuestRules.observeDistinct(next, QuestStructureEntry.SUBSTRUCTURES, SKY_TEMPLE_SUBSTRUCTURE);
                        } else if (TOWER_PATTERN.matcher(path).matches()) {
                            next = QuestRules.observeDistinct(next, QuestStructureEntry.SUBSTRUCTURES, SKY_TOWER_SUBSTRUCTURE);
                        }
                    }
                }
            }
        }

        if (grounded && nearSkyIsland) {
            next = QuestRules.seedCounter(next, SKY_LANDING_COUNTER, 1);
        }
        return next;
    }
}
