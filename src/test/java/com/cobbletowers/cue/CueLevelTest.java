package com.cobbletowers.cue;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The cue levels (4 Dec 2026): what each of full, essentials and off keeps on screen. */
class CueLevelTest {

    @Test
    @DisplayName("full shows everything")
    void full() {
        assertTrue(CueLevel.FULL.showsCallout(true));
        assertTrue(CueLevel.FULL.showsCallout(false));
        assertTrue(CueLevel.FULL.showsTracker());
        assertTrue(CueLevel.FULL.showsArrow());
        assertTrue(CueLevel.FULL.showsBeacon());
    }

    @Test
    @DisplayName("essentials keeps the time-critical cues and drops the guiding ones")
    void essentials() {
        assertTrue(CueLevel.ESSENTIALS.showsCallout(true));
        assertFalse(CueLevel.ESSENTIALS.showsCallout(false));
        assertTrue(CueLevel.ESSENTIALS.showsTracker());
        assertFalse(CueLevel.ESSENTIALS.showsArrow());
        assertTrue(CueLevel.ESSENTIALS.showsBeacon());
    }

    @Test
    @DisplayName("off shows nothing, not even an essential callout")
    void off() {
        assertFalse(CueLevel.OFF.showsCallout(true));
        assertFalse(CueLevel.OFF.showsCallout(false));
        assertFalse(CueLevel.OFF.showsTracker());
        assertFalse(CueLevel.OFF.showsArrow());
        assertFalse(CueLevel.OFF.showsBeacon());
    }

    @Test
    @DisplayName("the command words parse in any case; anything else does not")
    void parse() {
        assertEquals(Optional.of(CueLevel.ESSENTIALS), CueLevel.parse("Essentials"));
        assertEquals(Optional.of(CueLevel.OFF), CueLevel.parse("off"));
        assertEquals(Optional.empty(), CueLevel.parse("some"));
        assertEquals("essentials", CueLevel.ESSENTIALS.word());
    }
}
