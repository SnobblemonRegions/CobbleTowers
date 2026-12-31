package com.cobbletowers.route;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cobbletowers.CobbleTowers;
import com.cobbletowers.route.RouteMap.Node;
import com.cobbletowers.route.RouteMap.Stop;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.IntPredicate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The four towers' own rooms (P62). */
class SignatureRoomsTest {

    private static final IntPredicate MILESTONES = row -> row == 5 || row == 10;

    @Test
    @DisplayName("each year-round tower has a room of its own, with a structure in its palette; no other tower has one")
    void oneEach() {
        Set<Stop> seen = new HashSet<>();
        for (String tower : List.of("neutral", "rootvale", "tideforge", "duskvale")) {
            Stop stop = SignatureRooms.of(CobbleTowers.id(tower)).orElseThrow();
            assertTrue(seen.add(stop), stop + " is shared");
            assertEquals(stop.name(), RouteMapView.kindOf(stop).name());
            assertTrue(SignatureRooms.is(RouteMapView.kindOf(stop)));
            assertNotNull(getClass().getResourceAsStream("/data/cobbletowers/structure/room_" + tower + "_" + stop.name().toLowerCase() + ".nbt"));
        }
        assertEquals(SignatureRooms.STOPS, seen);
        for (String tower : List.of("christmas", "halloween", "tutorial", "rotating/daily")) assertEquals(Optional.empty(), SignatureRooms.of(CobbleTowers.id(tower)));
    }

    @Test
    @DisplayName("a tower's map has its own room in most climbs, never on a forced floor, and never another tower's")
    void onTheMap() {
        for (Stop own : SignatureRooms.STOPS) {
            int climbs = 0;
            for (long seed = 0; seed < 1000; seed++) {
                boolean has = false;
                for (Node node : RouteMap.generate(seed, 10, own, MILESTONES, RouteMap.WITH_MARKET).nodes()) {
                    if (!SignatureRooms.STOPS.contains(node.stop())) continue;
                    assertEquals(own, node.stop());
                    assertTrue(!RouteMap.forced(MILESTONES, node.row()));
                    has = true;
                }
                if (has) climbs++;
            }
            assertTrue(climbs > 600, own + " stood on " + climbs + " of 1000 maps");
        }
    }
}
