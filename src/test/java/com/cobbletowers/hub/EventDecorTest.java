package com.cobbletowers.hub;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class EventDecorTest {

    @Test
    void everyPieceHasItsModelInTheJar() {
        var decor = DecorLayout.load();
        assertFalse(decor.pieces().isEmpty());
        for (var piece : decor.pieces()) {
            assertNotNull(DecorLayout.class.getResource("/assets/cobbletowers/models/" + piece.model().getPath() + ".json"), piece.model().toString());
        }
    }

    @Test
    void nothingStandsInTheWayOfTheWarpPadOrAPortal() {
        var hub = HubLayout.load();
        var pad = hub.pad();
        for (var piece : DecorLayout.load().pieces()) {
            double dx = piece.x() - (pad.x() + 0.5), dz = piece.z() - (pad.z() + 0.5);
            boolean overhead = piece.y() > pad.y() + 4.0;
            assertTrue(overhead || Math.hypot(dx, dz) > 5.5, "on the warp pad: " + piece);
            for (var portal : hub.portals()) {
                boolean inside = piece.x() >= portal.minX() && piece.x() < portal.maxX() + 1
                        && piece.z() >= portal.minZ() && piece.z() < portal.maxZ() + 1
                        && piece.y() < portal.maxY() + 1;
                assertFalse(inside, "in a portal: " + piece);
            }
        }
    }
}
