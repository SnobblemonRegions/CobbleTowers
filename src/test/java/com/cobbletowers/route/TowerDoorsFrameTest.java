package com.cobbletowers.route;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cobbletowers.definition.FloorAnchor;
import com.cobbletowers.definition.FloorBox;
import com.cobbletowers.definition.FloorDoor;
import org.junit.jupiter.api.Test;

class TowerDoorsFrameTest {

    private static FloorDoor door(int halfWidth, int height) {
        FloorBox open = new FloorBox(10 - halfWidth, 1, 40, 10 + halfWidth, 1 + height, 41);
        FloorBox frame = new FloorBox(10 - halfWidth - 1, 2 + height, 40, 10 + halfWidth + 1, 3 + height, 41);
        return new FloorDoor(open, frame, new FloorAnchor(10, 1, 36, 0));
    }

    @Test
    void aRouteDoorwayKeepsItsTrimLintel() {
        // the 5 x 6 doorway every hall generator writes: it takes the seal door, which lights its own slit
        assertFalse(TowerDoors.paintsFrame(door(2, 5)));
    }

    @Test
    void aBarredDoorwayStillShowsItsStateInTheFrame() {
        assertTrue(TowerDoors.paintsFrame(door(1, 3)));
    }
}
