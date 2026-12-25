package com.cobbletowers.season.fallenstar;

/** The time of day one player sees, going smoothly to another one the short way round. In game ticks; the day it counts from stays the world's. */
final class SkyClock {

    static final long DAY = 24_000, SUNSET = 12_400, MIDNIGHT = 18_000;
    /** How many steps a change takes. */
    static final int STEPS = 30;

    private double shown, speed;

    SkyClock(long now) {
        shown = Math.floorMod(now, DAY);
    }

    /** Begins a change to another time of day; its length sets the speed, so every change takes the same time. */
    void aim(double to) {
        speed = Math.max(20, Math.abs(way(shown, to)) / STEPS);
    }

    /** One step towards that time, which may itself be moving on; true once it is there. */
    boolean step(double to) {
        double way = way(shown, to);
        boolean there = Math.abs(way) <= speed;
        shown = there ? floor(to) : floor(shown + Math.signum(way) * speed);
        return there;
    }

    /** What to send: that time on the world's own day, so the moon keeps its shape. */
    long on(long worldTime) {
        return Math.floorDiv(worldTime, DAY) * DAY + (long) shown;
    }

    /** From one time of day to another the short way, forwards or backwards. */
    static double way(double from, double to) {
        double d = floor(to - from);
        return d > DAY / 2.0 ? d - DAY : d;
    }

    private static double floor(double v) {
        return v - Math.floor(v / DAY) * DAY;
    }
}
