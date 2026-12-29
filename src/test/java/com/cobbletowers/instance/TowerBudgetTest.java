package com.cobbletowers.instance;

import static org.junit.jupiter.api.Assertions.*;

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
    void tutorialFloorsStandReadyForThoseWhoAreThere() {
        assertEquals(2, CellWarmPool.tutorialTarget(0), "an empty server keeps no more than of any other building");
        assertEquals(2, CellWarmPool.tutorialTarget(1));
        assertEquals(5, CellWarmPool.tutorialTarget(5));
        assertEquals(8, CellWarmPool.tutorialTarget(40));
    }

    @Test
    void aSpareFloorIsGivenBackOnlyAfterAWhile() {
        long start = 1_000;
        assertFalse(CellWarmPool.spare(2, 2, start));
        assertFalse(CellWarmPool.spare(5, 2, start));
        assertFalse(CellWarmPool.spare(5, 2, start + CellWarmPool.SPARE_MILLIS - 1));
        assertTrue(CellWarmPool.spare(5, 2, start + CellWarmPool.SPARE_MILLIS));
        assertFalse(CellWarmPool.spare(4, 5, start + CellWarmPool.SPARE_MILLIS), "somebody came: the wait begins anew");
        assertFalse(CellWarmPool.spare(4, 2, start + CellWarmPool.SPARE_MILLIS + 1));
        CellWarmPool.resetForTests();
    }

    @Test
    void theQueueIsSaidPlainly() {
        assertEquals("Your arena is being built...", RunBuildJobs.waitingLine(1));
        assertEquals("Your arena is number 4 in the queue.", RunBuildJobs.waitingLine(4));
        assertEquals(0, RunBuildJobs.place(new java.util.UUID(1, 2)), "nobody waits");
    }
}
