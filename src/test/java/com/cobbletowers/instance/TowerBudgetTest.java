package com.cobbletowers.instance;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class TowerBudgetTest {

    private static final long MS = 1_000_000L;

    @Test
    void whatTheTickHasLeftIsShared() {
        assertEquals(25 * MS, TowerBudget.of(5 * MS, 50 * MS), "a quiet server");
        assertEquals(15 * MS, TowerBudget.of(25 * MS, 50 * MS));
        assertEquals(4 * MS, TowerBudget.of(39 * MS, 50 * MS), "never nothing");
        assertEquals(4 * MS, TowerBudget.of(80 * MS, 50 * MS));
    }

    @Test
    void aServerThatFallsBehindIsLeftAlone() {
        assertEquals(4 * MS, TowerBudget.of(5 * MS, 70 * MS));
        assertEquals(25 * MS, TowerBudget.of(5 * MS, 53 * MS), "a timer's jitter is not falling behind");
    }

    @Test
    void theOpeningKeepsTutorialFloorsReady() {
        assertEquals(6, CellWarmPool.tutorialTarget(0, 0), "before the first player comes");
        assertEquals(7, CellWarmPool.tutorialTarget(7, 10));
        assertEquals(8, CellWarmPool.tutorialTarget(40, 10));
        assertEquals(2, CellWarmPool.tutorialTarget(0, 200), "afterwards as many as any other building");
        assertEquals(5, CellWarmPool.tutorialTarget(5, 200));
    }

    @Test
    void theQueueIsSaidPlainly() {
        assertEquals("Your arena is being built...", RunBuildJobs.waitingLine(1));
        assertEquals("Your arena is number 4 in the queue.", RunBuildJobs.waitingLine(4));
        assertEquals(0, RunBuildJobs.place(new java.util.UUID(1, 2)), "nobody waits");
    }
}
