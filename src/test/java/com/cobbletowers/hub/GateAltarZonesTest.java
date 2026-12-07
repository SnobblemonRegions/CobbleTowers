package com.cobbletowers.hub;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

/** The Gate Altar's click zones, in its own frame (its front, +z, faces the fountain: a player there has -x on their left). */
class GateAltarZonesTest {

    private static final double TILE_X = -7.4688;
    private static final java.util.List<Double> TILES = java.util.List.of(3.375, 2.25, 1.125, 0.0, -1.125, -2.25, -3.375);

    private static GateAltar.Part part(double x, double up, double z) {
        GateAltar.Hit hit = AltarZones.hit(x, up, z, TILE_X, TILES);
        return hit == null ? null : hit.part();
    }

    @Test
    void firstFloorIsOnTheLeftAndBestOnTheRightSeenFromTheFountain() {
        assertEquals(GateAltar.Part.FIRST, part(-1.2, 1.12, 0));
        assertEquals(GateAltar.Part.BEST, part(1.2, 1.12, 0));
        assertEquals(GateAltar.Part.THREAT, part(0.2, 1.12, 0.3));
    }

    @Test
    void theFrontPlatesPickTheirSideEvenNearTheMiddle() {
        assertEquals(GateAltar.Part.FIRST, part(-AltarZones.PLATE_X, AltarZones.PLATE_Y, 1.5));
        assertEquals(GateAltar.Part.BEST, part(AltarZones.PLATE_X, AltarZones.PLATE_Y, 1.5));
        assertEquals(GateAltar.Part.FIRST, part(-0.3, 0.95, 1.5));
        assertEquals(GateAltar.Part.BEST, part(0.3, 0.95, 1.5));
        assertEquals(GateAltar.Part.THREAT, part(0.3, 1.12, 1.5));
        assertEquals(GateAltar.Part.THREAT, part(0.3, 0.95, -1.5));       // the back face has no plates      // the top of the front edge is still the runes
    }

    @Test
    void theBoardsAreTilesOnTheLeftAndRulesOnTheRight() {
        GateAltar.Hit tile = AltarZones.hit(TILE_X, 1.5, 2.2, TILE_X, TILES);
        assertEquals(GateAltar.Part.TILE, tile.part());
        assertEquals(1, tile.tile());
        assertEquals(GateAltar.Part.RULES, part(-TILE_X, 1.5, 0));
        assertNull(part(4, 1, 0));
    }

    @Test
    void platesReadOneLine() {
        assertEquals(" First floor ", AltarZones.plateWords(false, 9));
        assertEquals(" Best \u00b7 Asc 12 ", AltarZones.plateWords(true, 12));
        assertEquals(" Best ", AltarZones.plateWords(true, 0));
    }
}
