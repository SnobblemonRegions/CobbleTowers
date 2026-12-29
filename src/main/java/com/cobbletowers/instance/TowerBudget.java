package com.cobbletowers.instance;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

/**
 * The time all building and clearing of tower floors shares in one tick: what the tick has left to 40 ms, never under 4 (or a full queue would
 * stand still) and never over 25. A quiet server builds a floor in a second or two; a busy one is not pushed over its 50 ms by us.
 */
final class TowerBudget {

    private static final long MS = 1_000_000L, WANTED = 40 * MS, LEAST = 4 * MS, MOST = 25 * MS;
    /** Two ticks starting further apart than this mean that the server cannot keep up. */
    private static final long LATE = 55 * MS;

    private static long began, gap;

    private TowerBudget() {}

    static void install() {
        ServerTickEvents.START_SERVER_TICK.register(server -> {
            long now = System.nanoTime();
            gap = began == 0 ? 0 : now - began;
            began = now;
        });
    }

    /** For this tick, at its end. */
    static long now() {
        return of(began == 0 ? WANTED : System.nanoTime() - began, gap);
    }

    /** @param spent what this tick took so far. @param gap from the start of the last tick to the start of this one */
    static long of(long spent, long gap) {
        return gap > LATE ? LEAST : Math.clamp(WANTED - spent, LEAST, MOST);
    }
}
