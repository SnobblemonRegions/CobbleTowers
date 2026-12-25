package com.cobbletowers.season.fallenstar;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** What the treats decide, without the game: whom the fire may heal, and when the hub's hour of fireworks strikes. */
final class TreatRules {

    static final int SNOWBALL = 2, BONFIRE = 3, BEAM = 4, GOLDEN = 5;
    /** Once a minute at most, and only after a moment by the fire. In ticks. */
    static final int HEAL_EVERY = 1200, WARM = 40;
    static final double NEAR = 6;

    private final Map<UUID, Integer> healed = new HashMap<>(), came = new HashMap<>();
    private long hour = -1;

    /** Asked once a second about everybody in the hub. @param free not in a battle and not in a run */
    boolean mayHeal(UUID player, double distance, boolean free, int tick) {
        if (distance > NEAR || !free) {
            came.remove(player);
            return false;
        }
        int since = came.computeIfAbsent(player, id -> tick);
        Integer last = healed.get(player);
        return tick - since >= WARM && (last == null || tick - last >= HEAL_EVERY);
    }

    void healed(UUID player, int tick) {
        healed.values().removeIf(t -> tick - t >= HEAL_EVERY);
        healed.put(player, tick);
    }

    void gone(UUID player) {
        came.remove(player);
    }

    /** True once at each full hour, never for the hour it was first asked in. */
    boolean strikes(long now) {
        long h = now / 3_600_000L;
        boolean yes = hour >= 0 && h > hour;
        hour = h;
        return yes;
    }

    /** The ten corners of a star, as (right, up) in blocks. */
    static double[][] star(double size) {
        double[][] out = new double[10][];
        for (int k = 0; k < 10; k++) {
            double a = Math.PI / 2 + k * Math.PI / 5, r = k % 2 == 0 ? size : size * 0.45;
            out[k] = new double[] {Math.cos(a) * r, Math.sin(a) * r};
        }
        return out;
    }
}
