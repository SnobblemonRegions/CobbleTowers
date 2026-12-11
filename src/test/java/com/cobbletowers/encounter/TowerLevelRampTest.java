package com.cobbletowers.encounter;

import static com.cobbletowers.encounter.TowerLevelPolicy.Experience.LEARNING;
import static com.cobbletowers.encounter.TowerLevelPolicy.Experience.NEWCOMER;
import static com.cobbletowers.encounter.TowerLevelPolicy.Experience.VETERAN;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cobbletowers.encounter.TowerLevelPolicy.Experience;
import org.junit.jupiter.api.Test;

class TowerLevelRampTest {

    @Test
    void learningKeepsTheRampEveryRunHadBefore() {
        // The old constants: floor 1 ten levels under, two closed a floor; health 50% climbing 10 a floor.
        for (int floor = 1; floor <= 12; floor++) {
            int oldOffset = floor <= 6 ? -10 + 2 * (floor - 1) : floor - 6;
            int oldHealth = Math.min(100, 50 + 10 * (floor - 1));
            assertEquals(oldOffset, TowerLevelPolicy.floorOffset(floor, LEARNING), "offset on floor " + floor);
            assertEquals(oldHealth, TowerLevelPolicy.bossHealthPercent(floor, LEARNING), "health on floor " + floor);
            assertEquals(oldOffset, TowerLevelPolicy.floorOffset(floor));
            assertEquals(oldHealth, TowerLevelPolicy.bossHealthPercent(floor));
        }
    }

    @Test
    void floorOneGetsHarderWithExperience() {
        assertEquals(-14, TowerLevelPolicy.floorOffset(1, NEWCOMER));
        assertEquals(-5, TowerLevelPolicy.floorOffset(1, VETERAN));
        assertEquals(35, TowerLevelPolicy.bossHealthPercent(1, NEWCOMER));
        assertEquals(70, TowerLevelPolicy.bossHealthPercent(1, VETERAN));
    }

    @Test
    void everyRampMeetsAtFloorSixAndRisesSteadily() {
        for (Experience experience : Experience.values()) {
            assertEquals(0, TowerLevelPolicy.floorOffset(6, experience));
            assertEquals(100, TowerLevelPolicy.bossHealthPercent(6, experience));
            assertEquals(4, TowerLevelPolicy.floorOffset(10, experience));
            for (int floor = 2; floor <= 6; floor++) {
                assertTrue(TowerLevelPolicy.floorOffset(floor, experience) >= TowerLevelPolicy.floorOffset(floor - 1, experience));
                assertTrue(TowerLevelPolicy.bossHealthPercent(floor, experience) >= TowerLevelPolicy.bossHealthPercent(floor - 1, experience));
            }
        }
    }

    @Test
    void bandsFollowClears() {
        assertEquals(NEWCOMER, Experience.ofClears(0));
        assertEquals(LEARNING, Experience.ofClears(1));
        assertEquals(LEARNING, Experience.ofClears(4));
        assertEquals(VETERAN, Experience.ofClears(5));
        assertEquals(VETERAN, Experience.ofClears(200));
    }

    @Test
    void aPartyMeetsPartway() {
        assertEquals(LEARNING, Experience.ofParty(java.util.List.of(VETERAN, NEWCOMER)));
        assertEquals(NEWCOMER, Experience.ofParty(java.util.List.of(LEARNING, NEWCOMER, NEWCOMER)));
        assertEquals(VETERAN, Experience.ofParty(java.util.List.of(VETERAN, VETERAN)));
        assertEquals(LEARNING, Experience.ofParty(java.util.List.of()));
    }

    @Test
    void aThreatBandNeverGetsTheHarderStart() {
        assertEquals(LEARNING, RunExperience.forRun(VETERAN, true));
        assertEquals(NEWCOMER, RunExperience.forRun(NEWCOMER, true));
        assertEquals(VETERAN, RunExperience.forRun(VETERAN, false));
    }
}
