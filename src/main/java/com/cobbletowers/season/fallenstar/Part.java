package com.cobbletowers.season.fallenstar;

import com.cobbletowers.TowerLog;

/** One part of the season's hub. When it fails it is logged once, taken down and left off until the next start; the other parts do not notice. */
final class Part {

    private final String name;
    private final Runnable takeDown;
    private boolean broken;

    Part(String name, Runnable takeDown) {
        this.name = name;
        this.takeDown = takeDown;
    }

    void run(Runnable work) {
        if (broken) return;
        try {
            work.run();
        } catch (RuntimeException | LinkageError ex) {
            broken = true;
            TowerLog.error("The season's hub: {} failed and stays off until the next restart", name, ex);
            takeDown();
        }
    }

    void takeDown() {
        try {
            takeDown.run();
        } catch (RuntimeException | LinkageError ex) {
            TowerLog.errorOnce("season-down-" + name, "The season's hub: {} could not be taken down cleanly", name, ex);
        }
    }

    boolean broken() {
        return broken;
    }

    void reset() {
        broken = false;
    }
}
