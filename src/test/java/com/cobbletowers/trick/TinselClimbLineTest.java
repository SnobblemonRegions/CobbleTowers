package com.cobbletowers.trick;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import org.junit.jupiter.api.Test;

/** The Records Hall line for a Tinselpeak climb (P60). */
class TinselClimbLineTest {

    @Test
    void aClimberIsNamedWithTheEventYear() {
        assertEquals(Optional.of("Climbed Tinselpeak 2026"), TinselPay.climbedLine(true));
    }

    @Test
    void someoneWhoNeverClimbedGetsNoLine() {
        assertTrue(TinselPay.climbedLine(false).isEmpty());
    }

    @Test
    void theTitleAndTheLineShareTheYear() {
        assertEquals("e2026:title_christmas_star", TinselPay.CHRISTMAS_STAR);
    }
}
