package dev.itzgamesgd.moreminecrafts.worldgenprobe.stage0f;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** A corridor cell must not carve the air box over a floor tile that another cell of the same route needs (seeds 7266 and 7407 ended QUARANTINED because of it). */
class CorridorSelfOverlapTest {
    // heading 3 (west, cross-section along z) and heading 1 (east); widthAt(s > 4) = 5, heightAt(s > 6) = 5

    @Test
    void doubledBackLaneAtAnotherHeightConflicts() {
        // seed 7266: cell 10 at (172,191) floor -43 heading west; the hairpin returns east on z=192 with floor -45 two levels lower: its air box (-44..-40) contains the floor -43
        assertTrue(Corridors.crossSectionsConflict(172, 191, -43, 3, 10, 172, 192, -45, 1, 17));
        assertTrue(Corridors.crossSectionsConflict(172, 192, -45, 1, 17, 172, 191, -43, 3, 10), "symmetric");
    }

    @Test
    void neighbouringCellsOfAStraightRunDoNotConflict() {
        assertFalse(Corridors.crossSectionsConflict(180, 191, -35, 3, 2, 179, 191, -36, 3, 3));
        assertFalse(Corridors.crossSectionsConflict(172, 191, -43, 3, 10, 171, 191, -44, 3, 11));
    }

    @Test
    void sameFloorHeightAtACornerIsAllowed() {
        // the corner rule keeps the cells around a turn on one floor height: the shared floor row is not inside either air box
        assertFalse(Corridors.crossSectionsConflict(170, 238, -35, 3, 14, 169, 239, -35, 2, 15));
    }

    @Test
    void farApartCellsDoNotConflict() {
        assertFalse(Corridors.crossSectionsConflict(172, 191, -43, 3, 10, 172, 200, -45, 1, 17));
    }

    @Test
    void floorAboveTheAirBoxIsNotAConflict() {
        // y2 = y1 + 6 is above the air box of height 5
        assertFalse(Corridors.crossSectionsConflict(172, 191, -43, 3, 10, 172, 191, -37, 1, 17));
    }
}
