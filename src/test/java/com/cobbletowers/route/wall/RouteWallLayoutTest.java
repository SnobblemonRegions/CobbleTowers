package com.cobbletowers.route.wall;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cobbletowers.route.RouteBookMapPages.StopState;
import com.cobbletowers.route.RouteMap;
import com.cobbletowers.route.RouteMap.Stop;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The route-map wall's layout: everything on the board, left to right and Left lane on top, nothing told about a hidden stop. */
class RouteWallLayoutTest {

    /** The prep room's panel and a hall board over the doors. */
    private static final double[][] SIZES = {{24, 7}, {40.36, 3.36}};

    private static RouteMap.Map map(long seed) {
        return RouteMap.generate(seed, 10, false, row -> row == 5 || row == 10, RouteMap.PLAYABLE);
    }

    private static List<Integer> walk(RouteMap.Map map, int at) {
        List<Integer> trail = new ArrayList<>(List.of(RouteMap.MIDDLE));
        for (int row = 0; row < at; row++) trail.add(map.next(row, trail.get(row)).get(0));
        return trail;
    }

    @Test
    void everythingStaysOnTheBoard() {
        for (long seed = 1; seed <= 40; seed++) {
            RouteMap.Map map = map(seed);
            for (int at = 0; at <= 9; at++) {
                for (double[] size : SIZES) {
                    var b = RouteWallLayout.layout(map, walk(map, at), at + 2, 0, size[0], size[1]);
                    for (var t : b.tiles()) corners(t.u(), t.v(), t.size(), size, "tile");
                    for (var r : b.rings()) corners(r.u(), r.v(), r.size(), size, "ring");
                    for (var l : b.links()) {
                        inside(l.u0(), l.v0(), size, "link");
                        inside(l.u1(), l.v1(), size, "link");
                    }
                    for (var l : b.labels()) inside(l.u(), l.v() - l.height(), size, "label " + l.text());
                }
            }
        }
    }

    /** All four corners of a square of side {@code side} centred on (u, v). */
    private static void corners(double u, double v, double side, double[] size, String what) {
        for (int du = -1; du <= 1; du += 2) {
            for (int dv = -1; dv <= 1; dv += 2) inside(u + du * side / 2, v + dv * side / 2, size, what);
        }
    }

    private static void inside(double u, double v, double[] size, String what) {
        assertTrue(u >= 0 && u <= size[0] && v >= 0 && v <= size[1], what + " at " + u + ", " + v + " is off a " + size[0] + " x " + size[1] + " board");
    }

    @Test
    void readsLeftToRightWithTheLeftLaneOnTop() {
        RouteMap.Map map = map(7);
        var b = RouteWallLayout.layout(map, walk(map, 3), 5, 0, 40, 3.4);
        var start = b.tiles().stream().filter(t -> t.stop() == Stop.START).findFirst().orElseThrow();
        for (var t : b.tiles()) assertTrue(t.stop() == Stop.START || t.u() > start.u(), "the start is the leftmost stop");
        double[] laneV = new double[RouteMap.LANES];
        for (RouteMap.Node n : map.nodes()) {
            var t = b.tiles().stream().filter(x -> x.stop() == n.stop() && Math.abs(x.u() - RouteWallLayout.u(n.row(), Math.min(0.5, 40 * 0.02),
                    (40 - 2 * Math.min(0.5, 40 * 0.02)) / 11)) < 1e-9).findFirst().orElseThrow();
            laneV[n.lane()] = t.v();
        }
        assertTrue(laneV[0] > laneV[1] && laneV[1] > laneV[2], "Left on top, Right at the bottom");
        List<String> numbers = b.labels().stream().filter(l -> l.text().matches("\\d+")).map(RouteWallLayout.Label::text).toList();
        assertEquals(List.of("1", "2", "3", "4", "5", "6", "7", "8", "9", "10"), numbers);
    }

    @Test
    void aHiddenStopHasNoNameAndTheBossesShow() {
        RouteMap.Map map = map(11);
        var b = RouteWallLayout.layout(map, walk(map, 0), 2, 0, 24, 7);
        long hidden = b.tiles().stream().filter(t -> t.state() == StopState.HIDDEN).count();
        long named = b.labels().stream().filter(l -> !l.text().matches("\\d+")).count();
        assertTrue(hidden > 0, "from the start, floors beyond the scouted two are fog");
        assertEquals(b.tiles().size() - hidden, named, "every stop the party can see is named, and no hidden one is");
        assertTrue(b.tiles().stream().filter(t -> t.stop() == Stop.BOSS).allMatch(t -> t.state() != StopState.HIDDEN), "a boss always shows");
        assertEquals(1, b.rings().stream().filter(r -> r.rgb() == RouteWallLayout.WALKED).count(), "one ring marks where the party stands");
    }

    @Test
    void aSecondCycleNumbersOnFromEleven() {
        RouteMap.Map map = map(3);
        var b = RouteWallLayout.layout(map, walk(map, 0), 2, 10, 24, 7);
        assertTrue(b.labels().stream().anyMatch(l -> l.text().equals("11")) && b.labels().stream().anyMatch(l -> l.text().equals("20")));
    }

    @Test
    void theWalkedLinksAreGold() {
        RouteMap.Map map = map(5);
        var b = RouteWallLayout.layout(map, walk(map, 4), 6, 0, 40, 3.4);
        assertEquals(4, b.links().stream().filter(l -> l.rgb() == RouteWallLayout.WALKED).count(), "one gold link per floor climbed");
        assertTrue(b.links().stream().anyMatch(l -> l.rgb() == RouteWallLayout.NEXT), "the ways on from here are lit");
    }

    @Test
    void theEndOfACycleBoardSaysTheTowerIsBeatenAndWhatComesNext() {
        for (double[] size : new double[][] {{41, 3}, {41, 4}, {24, 7}}) {
            RouteWallLayout.Board board = RouteWallLayout.banner(2, size[0], size[1]);
            assertTrue(board.tiles().isEmpty() && board.links().isEmpty() && board.rings().isEmpty());
            java.util.List<String> lines = board.labels().stream().map(RouteWallLayout.Label::text).toList();
            assertEquals(java.util.List.of("TOWER CONQUERED", "ASCENSION 2 AHEAD", "STRONGER FOES · RICHER LOOT"), lines);
            double above = Double.MAX_VALUE;
            for (RouteWallLayout.Label l : board.labels()) {
                assertTrue(l.v() + l.height() <= size[1] && l.v() - l.height() >= 0, "a line leaves the board: " + l);
                assertTrue(l.v() < above, "the lines read top to bottom");
                above = l.v();
                // the draft face's capitals are about 6/7 as wide as tall, with a pixel between letters
                assertTrue(l.text().length() * l.height() * 0.95 < size[0], "a line is wider than the board: " + l);
            }
        }
    }
}
