package com.cobbletowers.hub;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** An event gate has no altar: a party goes in from wherever it naturally stands before the arch. */
class EventGateDoorTest {

    private final HubLayout layout = HubLayout.load();

    @Test
    void theForecourtAndTheWholeWarpPadAreBeforeTheDoor() {
        HubLayout.Spot pad = layout.pad();
        double radius = layout.ring().r() + 0.5;
        assertFalse(layout.events().isEmpty());
        for (HubLayout.EventGate event : layout.events()) {
            HubLayout.Portal arch = event.portal();
            assertTrue(arch.gate().isEmpty(), "an arch with an altar would ready by its ring instead");
            assertTrue(arch.atDoor(arch.back().x() + 0.5, arch.back().y(), arch.back().z() + 0.5), "where the portal sets a player down");
            assertTrue(arch.atDoor(arch.host().x() + 0.5, arch.host().y(), arch.host().z() + 0.5), "beside the host");
            for (int degrees = 0; degrees < 360; degrees += 15) {
                double a = Math.toRadians(degrees);
                assertTrue(arch.atDoor(pad.x() + 0.5 + radius * Math.cos(a), pad.y(), pad.z() + 0.5 + radius * Math.sin(a)), "pad at " + degrees);
            }
        }
    }

    @Test
    void theFarGatesAreNot() {
        for (HubLayout.EventGate event : layout.events()) {
            HubLayout.Portal arch = event.portal();
            for (HubLayout.Portal portal : layout.portals()) {
                if (portal.tower().getPath().equals("duskvale")) continue;      // the gate just behind the warp pad
                var altar = portal.gate().orElseThrow().altar();
                assertFalse(arch.atDoor(altar.x() + 0.5, altar.y(), altar.z() + 0.5), portal.tower() + " altar");
            }
            assertFalse(arch.atDoor(arch.back().x() + 0.5, arch.back().y() + 6, arch.back().z() + 0.5), "a floor above");
        }
    }
}
