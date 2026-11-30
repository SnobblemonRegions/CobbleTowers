package com.cobbletowers.route.wall;

import com.cobbletowers.route.RouteBookMapPages;
import com.cobbletowers.route.RouteBookMapPages.StopState;
import com.cobbletowers.route.RouteBookPages;
import com.cobbletowers.route.RouteMap;
import com.cobbletowers.route.RouteMap.Stop;
import java.util.ArrayList;
import java.util.List;

/**
 * Where everything on a route-map wall goes (owner, 29 Nov 2026): the run's map laid out on a board of a given size, in board units (blocks), u to the
 * right and v up from the bottom-left corner. The start stands at the left and the last floor at the right, the lanes run Left, Middle, Right from the
 * top down, the floor numbers sit along the top (a boss floor in gold), and under each stop the party can see is its name. Pure: the same snapshot and
 * size always give the same pieces, so a wall is redrawn only when this list changes.
 *
 * <p>What a stop shows, and the colour of each link, are the route book's own rules ({@link RouteBookMapPages#stateOf}), so the wall, the book and the
 * route screen never disagree: a stop beyond what the party has scouted is fog, and nothing about its kind is placed on the wall.
 */
public final class RouteWallLayout {

    /** A stop's icon (or the fog, when it is hidden), centred at (u, v), {@code size} across. */
    public record Tile(Stop stop, StopState state, double u, double v, double size) {}

    /** A ring round the stop where the party stands, or one it can step to next. */
    public record Ring(double u, double v, double size, int rgb) {}

    /** A line of text centred at (u, v): a stop's name or a floor number. {@code height} is its cap height in blocks. */
    public record Label(String text, double u, double v, double height, int rgb) {}

    /** A link from (u0, v0) to (u1, v1), {@code width} thick. */
    public record Link(double u0, double v0, double u1, double v1, double width, int rgb) {}

    public record Board(List<Tile> tiles, List<Ring> rings, List<Label> labels, List<Link> links) {}

    static final int INK = 0xE8DCC0, DIM_INK = 0xA89B80, GOLD = 0xE8B830;
    /** A link on the way the party came, one it can take next, and any other. */
    static final int WALKED = RouteBookPages.TRAIL, NEXT = RouteBookPages.OPEN, OTHER = 0x6E7380;

    private RouteWallLayout() {}

    /**
     * The board for the party's map.
     * @param trail the lane taken at each row from the start (row 0) to where the party stands
     * @param reveal the highest row whose stops the party can see (a boss always shows)
     * @param floorOffset the number of the floor before the cycle's first (0, or 10 on the second cycle of an ascending tower)
     */
    public static Board layout(RouteMap.Map map, List<Integer> trail, int reveal, int floorOffset, double width, double height) {
        int columns = map.rows() + 1;
        double margin = Math.min(0.5, width * 0.02);
        double colW = (width - 2 * margin) / columns;
        double header = Math.min(0.55, height * 0.1);                         // the floor numbers' strip: thin, so a low board keeps its lanes big
        double pitch = (height - header - height * 0.03) / RouteMap.LANES;
        double icon = Math.min(pitch * 0.6, colW * 0.42);
        double nameH = Math.min(pitch * 0.19, colW * 0.12);
        double numberH = Math.min(header * 0.6, pitch * 0.2);
        double ringR = icon * 1.35 / 2;                                       // a name sits clear of the ring round its icon
        double lift = (ringR - icon / 2 + nameH * 1.05) / 2;                  // an icon and its name, centred together in their lane

        int here = trail.size() - 1;
        List<Integer> open = here >= 0 ? map.next(here, trail.get(here)) : List.of();

        List<Tile> tiles = new ArrayList<>();
        List<Ring> rings = new ArrayList<>();
        List<Label> labels = new ArrayList<>();
        List<Link> links = new ArrayList<>();

        for (int row = 1; row < columns; row++) {
            int floor = floorOffset + row;
            boolean boss = map.stopAt(row, RouteMap.MIDDLE) == Stop.BOSS;
            labels.add(new Label(Integer.toString(floor), u(row, margin, colW), height - header / 2, numberH, boss ? GOLD : DIM_INK));
        }
        for (RouteMap.Edge e : map.edges()) {
            boolean walked = e.row() + 1 <= here && trail.get(e.row()) == e.fromLane() && trail.get(e.row() + 1) == e.toLane();
            boolean next = e.row() == here && trail.get(here) == e.fromLane() && open.contains(e.toLane());
            double u0 = u(e.row(), margin, colW), v0 = v(e.fromLane(), height, header, pitch) + lift;
            double u1 = u(e.row() + 1, margin, colW), v1 = v(e.toLane(), height, header, pitch) + lift;
            // from the edge of one icon to the edge of the next, so no line runs under an icon
            double len = Math.hypot(u1 - u0, v1 - v0), gap = icon * 0.62;
            double du = (u1 - u0) / len * gap, dv = (v1 - v0) / len * gap;
            links.add(new Link(u0 + du, v0 + dv, u1 - du, v1 - dv, walked || next ? icon * 0.11 : icon * 0.07,
                    walked ? WALKED : next ? NEXT : OTHER));
        }
        for (RouteMap.Node n : map.nodes()) {
            double u = u(n.row(), margin, colW), v = v(n.lane(), height, header, pitch) + lift;
            StopState state = RouteBookMapPages.stateOf(n.row(), n.lane(), trail, open, reveal, n.stop());
            tiles.add(new Tile(n.stop(), state, u, v, icon));
            if (state == StopState.HERE) rings.add(new Ring(u, v, ringR * 2, WALKED));
            if (state == StopState.OPEN) rings.add(new Ring(u, v, ringR * 2, NEXT));
            if (state != StopState.HIDDEN) {
                int rgb = state == StopState.HERE || state == StopState.OPEN ? INK : DIM_INK;
                labels.add(new Label(RouteBookPages.nameOf(n.stop()), u, v - ringR - nameH * 0.55, nameH, rgb));
            }
        }
        return new Board(List.copyOf(tiles), List.copyOf(rings), List.copyOf(labels), List.copyOf(links));
    }

    /**
     * The board at the end of a cycle (owner, 29 Nov 2026): the party has walked the whole route, so the board over the doors tells them they beat
     * the tower and that the doors climb on into Ascension {@code next}, harder and richer. Three centred lines, the first the largest.
     */
    public static Board banner(int next, double width, double height) {
        double title = Math.min(height * 0.26, width * 0.045);
        List<Label> labels = List.of(
                new Label("TOWER CONQUERED", width / 2, height * 0.70, title, GOLD),
                new Label("ASCENSION " + next + " AHEAD", width / 2, height * 0.41, title * 0.55, INK),
                new Label("STRONGER FOES · RICHER LOOT", width / 2, height * 0.18, title * 0.42, DIM_INK));
        return new Board(List.of(), List.of(), labels, List.of());
    }

    static double u(int row, double margin, double colW) {
        return margin + (row + 0.5) * colW;
    }

    /** Lane 0 (Left) on top. */
    static double v(int lane, double height, double header, double pitch) {
        return height - header - (lane + 0.5) * pitch;
    }
}
