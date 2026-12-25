package com.cobbletowers.season.fallenstar;

import java.util.List;
import java.util.Set;
import java.util.function.DoubleSupplier;

/** The rules of the sparks: where the next one falls, when one is picked up, and which lamp takes it. Without the game, in blocks. */
final class SparkRules {

    /** So many lie about for each player; the next one falls a little later. */
    static final int LYING = 3, FALL = 26, NEXT = 30;
    /** AscensionLib may say "too soon"; the spark is kept and offered again. */
    static final int AGAIN = 10;
    private static final double TAKE = 1.7, GIVE = 3.6;

    private SparkRules() {}

    /** A free place, not at the player's feet and not across the plaza when there is a nearer one; -1 when every place is taken. */
    static int next(List<double[]> places, Set<Integer> taken, double x, double z, DoubleSupplier random) {
        int best = -1;
        double least = Double.MAX_VALUE;
        for (int i = 0; i < places.size(); i++) {
            if (taken.contains(i)) continue;
            double d = Math.hypot(places.get(i)[0] - x, places.get(i)[2] - z);
            double cost = (d < 7 ? 100 : d > 26 ? 30 + d : 0) + random.getAsDouble() * 30;
            if (cost < least) {
                least = cost;
                best = i;
            }
        }
        return best;
    }

    static boolean takes(double[] spark, double x, double y, double z) {
        return Math.hypot(spark[0] - x, spark[2] - z) <= TAKE && Math.abs(spark[1] - y) < 2.5;
    }

    /** The lamp somebody stands at, counted from its foot, or -1. */
    static int lamp(List<double[]> lamps, double x, double y, double z) {
        for (int i = 0; i < lamps.size(); i++) {
            double[] l = lamps.get(i);
            if (Math.hypot(l[0] - x, l[2] - z) <= GIVE && Math.abs(l[1] - y) < 3.5) return i;
        }
        return -1;
    }

    /** Where a carried spark floats, from the top of the player's head: before the right shoulder, as they look. Minecraft's yaw. */
    static double[] shoulder(float yaw) {
        double a = Math.toRadians(yaw), fx = -Math.sin(a), fz = Math.cos(a);
        return new double[] {fx * 1.05 - fz * 0.55, -0.55, fz * 1.05 + fx * 0.55};
    }
}
