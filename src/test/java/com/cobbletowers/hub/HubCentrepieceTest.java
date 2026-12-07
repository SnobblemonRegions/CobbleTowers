package com.cobbletowers.hub;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class HubCentrepieceTest {

    @Test
    void theFountainGivesWayToTheTreeAndComesBack() {
        assertEquals(HubCentrepiece.Swap.TO_TREE, HubCentrepiece.swap(true, false), "Tinselpeak opens: the tree's plaza goes in");
        assertEquals(HubCentrepiece.Swap.NONE, HubCentrepiece.swap(true, true), "the tree already stands: nothing to do");
        assertEquals(HubCentrepiece.Swap.TO_FOUNTAIN, HubCentrepiece.swap(false, true), "Tinselpeak closes: the fountain comes back");
        assertEquals(HubCentrepiece.Swap.NONE, HubCentrepiece.swap(false, false), "out of season: the fountain stays");
    }

    @Test
    void theBoxHoldsTheTreeAndTheArch() {
        HubLayout layout = HubLayout.load();
        HubLayout.Centrepiece c = layout.centrepiece().orElseThrow();
        HubLayout.Cell lo = c.min(), hi = c.max(), m = c.marker();
        assertTrue(lo.x() <= m.x() && m.x() <= hi.x() && lo.y() <= m.y() && m.y() <= hi.y() && lo.z() <= m.z() && m.z() <= hi.z(),
                "the marker is inside the box");
        int midX = layout.sizeX() / 2, midZ = layout.sizeZ() / 2;
        assertEquals(midX, m.x(), "the marker is on the tree's axis");
        assertEquals(midZ, m.z(), "the marker is on the tree's axis");
        assertTrue(lo.y() < layout.pad().y() && hi.y() > layout.pad().y() + 31, "the box spans the floor to the tree's top");
        HubLayout.Portal arch = layout.events().get(0).portal();
        assertTrue(lo.x() <= arch.minX() - 3 && arch.maxX() + 3 <= hi.x() && arch.maxZ() + 1 <= hi.z(),
                "the arch's pillars, either side of its opening, are inside the box");
        for (String piece : new String[] {c.fountain().getPath(), c.tree().getPath()}) {
            assertNotNull(HubCentrepieceTest.class.getResource("/data/cobbletowers/structure/" + piece + ".nbt"), piece + " is in the jar");
        }
    }
}
