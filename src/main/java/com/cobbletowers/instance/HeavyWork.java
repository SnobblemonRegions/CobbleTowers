package com.cobbletowers.instance;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Admission control for heavy work (docs/design/cell-allocation-async.md, option A): pasting or clearing a cell costs
 * 0.3 to 0.9 s of a tick. At most {@link #MAX_PER_WINDOW} operations are admitted per {@link #WINDOW_MILLIS}; the
 * refused wait. Unavoidable work is {@link #note noted} so the rest backs off. Server thread only; time is passed in.
 */
public final class HeavyWork {

    public static final long WINDOW_MILLIS = 1_200L;
    public static final int MAX_PER_WINDOW = 1;

    /**
     * The shortest time between two run starts. A start only leases a cell and queues its floor, which {@link RunBuildJobs} builds a slice per
     * tick, so it does not take one of the slots above: with those, the 25th party of a launch evening waited half a minute for its turn alone.
     */
    public static final long LAUNCH_GAP_MILLIS = 400L;

    private static long lastLaunch = Long.MIN_VALUE;

    private static final Deque<Long> RECENT = new ArrayDeque<>();
    private static long refused;

    private HeavyWork() {}

    /** Takes a slot if one is free. False means: try again later. */
    public static boolean tryAcquire(long now) {
        purge(now);
        if (RECENT.size() >= MAX_PER_WINDOW) {
            refused++;
            return false;
        }
        RECENT.addLast(now);
        return true;
    }

    /** Whether a run may start now; true counts as that start. False means: try again after {@link #LAUNCH_GAP_MILLIS}. */
    public static boolean tryLaunch(long now) {
        // A clock that went backwards must not close the tower.
        if (lastLaunch != Long.MIN_VALUE && now >= lastLaunch && now - lastLaunch < LAUNCH_GAP_MILLIS) {
            refused++;
            return false;
        }
        lastLaunch = now;
        return true;
    }

    /** Whether a slot is free right now, without taking it. */
    public static boolean free(long now) {
        purge(now);
        return RECENT.size() < MAX_PER_WINDOW;
    }

    /** Records heavy work that happened without asking (it could not wait), so the next request backs off. */
    public static void note(long now) {
        purge(now);
        RECENT.addLast(now);
    }

    /** How many requests have been refused since the server started: a diagnostic, never a rule. */
    public static long refusedCount() {
        return refused;
    }

    private static void purge(long now) {
        // A clock that went backwards must not leave a slot taken for ever.
        if (!RECENT.isEmpty() && RECENT.peekFirst() > now) RECENT.clear();
        while (!RECENT.isEmpty() && now - RECENT.peekFirst() >= WINDOW_MILLIS) RECENT.removeFirst();
    }

    /** Server stop, and a test seam. */
    public static void reset() {
        RECENT.clear();
        lastLaunch = Long.MIN_VALUE;
        refused = 0;
    }
}
