package com.cobbletowers.season.fallenstar;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** What the treats decide, without the game: whom the fire may heal, and when the hub's hour of fireworks strikes. */
final class TreatRules {

    static final int SNOWBALL = 2, BONFIRE = 3, BEAM = 4, GOLDEN = 5;
    /** Once a minute at most, and only after a moment by the fire. In ticks. */
    static final int HEAL_EVERY = 1200, WARM = 40;
    static final double NEAR = 6;

    /** Snowballs from the pile, for one player in an hour: enough to play, too few to store. */
    static final int SNOW = 64, SNOW_HOUR = 72_000;

    private record Snow(int since, int taken) {}

    private final Map<UUID, Snow> snow = new HashMap<>();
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

    /** Whoever left the hub has to warm up again when they come back. */
    void keep(Set<UUID> here) {
        came.keySet().retainAll(here);
    }

    /** How many of the wanted snowballs somebody may still have; their hour begins with the first one. */
    int snowballs(UUID player, int want, int tick) {
        snow.values().removeIf(s -> tick - s.since >= SNOW_HOUR);
        Snow s = snow.get(player);
        return Math.clamp(SNOW - (s == null ? 0 : s.taken), 0, Math.max(0, want));
    }

    void took(UUID player, int count, int tick) {
        if (count > 0) snow.merge(player, new Snow(tick, count), (a, b) -> new Snow(a.since, a.taken + b.taken));
    }

    /** Minutes until there are snowballs again, at least one. */
    int snowIn(UUID player, int tick) {
        Snow s = snow.get(player);
        return s == null ? 1 : Math.max(1, (SNOW_HOUR - (tick - s.since) + 1199) / 1200);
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
