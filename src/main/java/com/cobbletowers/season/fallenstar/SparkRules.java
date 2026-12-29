package com.cobbletowers.season.fallenstar;

import java.util.List;
import java.util.Set;
import java.util.function.DoubleSupplier;
import net.minecraft.world.phys.Vec3;

/** The rules of the sparks: where the next one falls, when one is picked up, and which lamp takes it. In blocks. */
final class SparkRules {

    /** So many lie about for each player; the next one falls a little later. */
    static final int LYING = 3, FALL = 26, NEXT = 30;
    /** AscensionLib may say "too soon"; the spark is kept and offered again. */
    static final int AGAIN = 10;
    private static final double TAKE = 1.7, GIVE = 5;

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

    /** The nearest lamp within reach of somebody, counted from its foot, or -1. */
    static int lamp(List<double[]> lamps, double x, double y, double z) {
        int best = -1;
        double least = GIVE;
        for (int i = 0; i < lamps.size(); i++) {
            double[] l = lamps.get(i);
            double d = Math.hypot(l[0] - x, l[2] - z);
            if (d <= least && Math.abs(l[1] - y) < 3.5) {
                least = d;
                best = i;
            }
        }
        return best;
    }

    /** How fast somebody runs, in blocks a tick, smoothed; a jump up is left out, and a warp is no speed. */
    static Vec3 speed(Vec3 before, Vec3 now) {
        double fast = Math.hypot(now.x, now.z);
        if (fast > 1.2) return Vec3.ZERO;
        if (fast < 0.01) return Vec3.ZERO;                    // who stands has it at once where it belongs
        return new Vec3((before.x + now.x) / 2, 0, (before.z + now.z) / 2);
    }

    /** For how many ticks to look ahead. @param own what the drawing itself takes @param latency there and back, in thousandths of a second */
    static double lead(int own, int latency) {
        return own + Math.clamp(latency, 0, 250) / 50.0;
    }
}
