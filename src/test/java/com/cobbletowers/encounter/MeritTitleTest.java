package com.cobbletowers.encounter;

import static com.cobbletowers.encounter.TowerLevelPolicy.Experience.LEARNING;
import static com.cobbletowers.encounter.TowerLevelPolicy.Experience.NEWCOMER;
import static com.cobbletowers.encounter.TowerLevelPolicy.Experience.VETERAN;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class MeritTitleTest {

    @Test
    void eachBandHasItsOwnAwareness() {
        assertEquals("The bosses underestimate you", MeritTitle.words(NEWCOMER, false).title());
        assertEquals("The bosses have heard of you", MeritTitle.words(LEARNING, false).title());
        assertEquals("The bosses know your name", MeritTitle.words(VETERAN, false).title());
    }

    @Test
    void pipsFillWithTheBand() {
        assertEquals("◆◇◇", MeritTitle.words(NEWCOMER, false).pips());
        assertEquals("◆◆◇", MeritTitle.words(LEARNING, false).pips());
        assertEquals("◆◆◆", MeritTitle.words(VETERAN, false).pips());
    }

    @Test
    void theDetailIsTheRampItself() {
        assertEquals("floor 1 starts 14 levels under your party", MeritTitle.words(NEWCOMER, false).detail());
        assertEquals("floor 1 starts 10 levels under your party", MeritTitle.words(LEARNING, false).detail());
        assertEquals("floor 1 starts 5 levels under your party", MeritTitle.words(VETERAN, false).detail());
    }

    @Test
    void eachLineIsShortEnoughForItsTextSize() {
        for (var experience : TowerLevelPolicy.Experience.values()) {
            for (boolean threat : new boolean[] {false, true}) {
                var words = MeritTitle.words(experience, threat);
                // drawn at 4x, 2x and 1x: longer lines run off both sides of the screen
                assertTrue((words.band() + " " + words.pips()).length() <= 12, words.band());
                assertTrue(words.title().length() <= 30, words.title());
                assertTrue(words.detail().length() <= 45, words.detail());
            }
        }
    }

    @Test
    void aThreatRunNamesTheBandAsThePace() {
        var words = MeritTitle.words(LEARNING, true);
        assertEquals("The Threat band sets the pace", words.title());
        assertEquals("Learning", words.band());
    }
}
