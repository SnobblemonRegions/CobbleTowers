package com.cobbletowers.route.wall;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cobbletowers.definition.FloorAnchor;
import com.cobbletowers.definition.FloorBox;
import com.cobbletowers.definition.FloorDoor;
import java.util.List;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

/**
 * Where a hall's route-map boards go. The walkable Hollow's Eve and Tinselpeak halls are eight rows high with the doors six of them, so a board over
 * the doors never fit and their halls showed no map (5 Dec 2026): they get a pair beside the doors instead.
 */
class RouteWallsHallSpotTest {

    /** Tinselpeak floor 1's three doors: 5 wide, rows 20..25, in the wall at z 51..52. */
    private static final List<FloorDoor> DOORS = List.of(door(63), door(75), door(87));

    private static FloorDoor door(int x) {
        return new FloorDoor(new FloorBox(x, 20, 51, x + 4, 25, 52), new FloorBox(x - 1, 26, 51, x + 5, 27, 52), new FloorAnchor(x + 2, 20, 57, 0));
    }

    /** A hall from x 49 to 105 and z 53 to 64, open from row 20 up to {@code ceiling}, with a pilaster every six columns one block out of the wall. */
    private static RouteWalls.Clear hall(int ceiling) {
        return (x, y, z) -> x >= 49 && x <= 105 && z >= 53 && z <= 64 && y >= 20 && y < ceiling && !(z == 53 && (x - 50) % 6 == 0);
    }

    @Test
    void aTallHallGetsOneBoardOverTheDoors() {
        List<RouteWalls.HallSpot> spots = RouteWalls.hallSpots(hall(31), DOORS, BlockPos.ZERO);
        assertEquals(1, spots.size());
        assertEquals(new BlockPos(61, 26, 52), spots.get(0).key());
        assertEquals(RouteWalls.MAX_ROWS - 2 * RouteWalls.FRAME, spots.get(0).height(), 1e-9);
    }

    @Test
    void aLowHallGetsAPairBesideTheDoorsSymmetricAboutThem() {
        List<RouteWalls.HallSpot> spots = RouteWalls.hallSpots(hall(28), DOORS, BlockPos.ZERO);
        assertEquals(2, spots.size(), "a board each side of the doors");
        RouteWalls.HallSpot west = spots.get(0), east = spots.get(1);
        double middle = (63 + 91 + 1) / 2.0;
        assertEquals(middle - west.corner().x(), east.corner().x() + east.width() - middle, 1e-9, "the pair mirrors about the doors");
        assertTrue(west.corner().x() + west.width() < 63 - 1, "the west board is clear of the west door's frame");
        assertTrue(east.corner().x() > 91 + 1, "the east board is clear of the east door's frame");
        for (RouteWalls.HallSpot s : spots) {
            assertEquals(RouteWalls.SIDE_ROWS - 2 * RouteWalls.FRAME, s.height(), 1e-9);
            assertEquals(21 + RouteWalls.FRAME, s.corner().y(), 1e-9, "from one row above the floor");
            assertEquals(54.06, s.corner().z(), 1e-9, "in front of the pilasters");
        }
    }

    @Test
    void noRoomAnywhereMeansNoBoard() {
        assertTrue(RouteWalls.hallSpots((x, y, z) -> false, DOORS, BlockPos.ZERO).isEmpty());
    }
}
