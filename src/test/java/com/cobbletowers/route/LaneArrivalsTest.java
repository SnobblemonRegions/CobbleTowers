package com.cobbletowers.route;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.cobbletowers.definition.FloorAnchor;
import com.cobbletowers.definition.FloorBox;
import com.cobbletowers.definition.FloorDoor;
import com.cobbletowers.definition.FloorLayout;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Where a lane's stair lands when the floor above may be another tower's hall (the trial void bug, 4 Dec 2026). */
class LaneArrivalsTest {

    private static final FloorBox BOX = new FloorBox(0, 0, 0, 1, 1, 1);

    private static FloorLayout hall(String structure, FloorAnchor entry, FloorAnchor... arrivals) {
        List<FloorDoor> doors = java.util.Arrays.stream(arrivals)
                .map(a -> new FloorDoor(BOX, BOX, entry, Optional.of(BOX), Optional.of(a))).toList();
        return new FloorLayout(ResourceLocation.fromNamespaceAndPath("cobbletowers", structure), entry, entry, entry, entry,
                Optional.of(BOX), Optional.empty(), doors);
    }

    private static final FloorLayout ROOT_1 = hall("rootvale_hall1", new FloorAnchor(74, 6, 109, 180),
            new FloorAnchor(58, 74, 153, 200), new FloorAnchor(74, 74, 153, 180), new FloorAnchor(90, 74, 153, 160));
    private static final FloorLayout ROOT_2 = hall("rootvale_hall1", new FloorAnchor(74, 74, 109, 180),
            new FloorAnchor(58, 6, 153, 200), new FloorAnchor(74, 6, 153, 180), new FloorAnchor(90, 6, 153, 160));
    private static final FloorLayout DUSK_1 = hall("duskvale_hall1", new FloorAnchor(74, 17, 108, 180),
            new FloorAnchor(58, 101, 153, 200), new FloorAnchor(74, 101, 153, 180), new FloorAnchor(90, 101, 153, 160));
    private static final FloorLayout DUSK_2 = hall("duskvale_hall1", new FloorAnchor(74, 101, 108, 180),
            new FloorAnchor(58, 17, 153, 200), new FloorAnchor(74, 17, 153, 180), new FloorAnchor(90, 17, 153, 160));

    private static final List<LaneArrivals.Climb> FLOOR_1 = List.of(new LaneArrivals.Climb(ROOT_1, ROOT_2), new LaneArrivals.Climb(DUSK_1, DUSK_2));

    @Test
    @DisplayName("inside one tower the door's own arrival is used")
    void sameTowerKeepsTheDoorsArrival() {
        assertEquals(new FloorAnchor(74, 74, 153, 180), LaneArrivals.resolve(ROOT_1, ROOT_2, 1, FLOOR_1));
    }

    @Test
    @DisplayName("climbing from Rootvale into Duskvale's hall lands on Duskvale's own arrival for that lane, not Rootvale's spot in its air")
    void crossingTowersBorrowsTheNextTowersArrival() {
        assertEquals(new FloorAnchor(58, 101, 153, 200), LaneArrivals.resolve(ROOT_1, DUSK_2, 0, FLOOR_1));
        assertEquals(new FloorAnchor(90, 101, 153, 160), LaneArrivals.resolve(ROOT_1, DUSK_2, 2, FLOOR_1));
    }

    @Test
    @DisplayName("a hall no tower climbs into, or a lane it lacks, lands on that floor's entry")
    void unknownHallFallsBackToItsEntry() {
        FloorLayout odd = hall("odd_hall", new FloorAnchor(10, 20, 30, 0));
        assertEquals(odd.entry(), LaneArrivals.resolve(ROOT_1, odd, 1, FLOOR_1));
        assertEquals(DUSK_2.entry(), LaneArrivals.resolve(ROOT_1, DUSK_2, 5, FLOOR_1));
    }
}
