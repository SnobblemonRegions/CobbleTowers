package com.cobbletowers.hub;

import java.util.List;

/**
 * Where a click on a Gate Altar and its boards lands, and what its choice plates read (owner, 29 Nov 2026). Pure, so it is tested
 * without a server. Positions are in blocks in the altar's own frame, from its floor centre. Its front (+z) faces the hub's fountain,
 * the way players walk up, so a player at the front has First floor (-x) on their left and Best (+x) on their right, as the plates on
 * the front face read.
 */
final class AltarZones {

    /** The choice plates on the altar's front face: their middle's distance either side, their height, their depth. */
    static final double PLATE_X = 0.66, PLATE_Y = 0.93, PLATE_Z = 1.22;

    private AltarZones() {}

    /**
     * The part a click at ({@code x}, {@code up}, {@code z}) means, or null for none: on the altar, the front plates by their side, the
     * top's left and right edges First floor and Best, its middle Threat; on the left board (at {@code tileX}), the nearest mode tile;
     * on the right board, the rules.
     */
    static GateAltar.Hit hit(double x, double up, double z, double tileX, List<Double> tileZ) {
        if (Math.abs(x) <= 1.6 && Math.abs(z) <= 1.6) {
            if (z > 1.05 && up < 1.1 && Math.abs(x) > 0.1) return new GateAltar.Hit(x < 0 ? GateAltar.Part.FIRST : GateAltar.Part.BEST, -1);
            return new GateAltar.Hit(x < -0.75 ? GateAltar.Part.FIRST : x > 0.75 ? GateAltar.Part.BEST : GateAltar.Part.THREAT, -1);
        }
        if (Math.abs(z) > 4.7 || Math.abs(x) < 6.3 || Math.abs(x) > 8.7) return null;
        if (Math.signum(x) != Math.signum(tileX)) return new GateAltar.Hit(GateAltar.Part.RULES, -1);
        int best = 0;
        for (int i = 1; i < tileZ.size(); i++) {
            if (Math.abs(tileZ.get(i) - z) < Math.abs(tileZ.get(best) - z)) best = i;
        }
        return new GateAltar.Hit(GateAltar.Part.TILE, best);
    }

    /** What a choice plate reads, on one line: First floor, or Best with the party's best Ascension when it has one. */
    static String plateWords(boolean best, int bestAsc) {
        return best ? (bestAsc > 0 ? " Best · Asc " + bestAsc + " " : " Best ") : " First floor ";
    }
}
