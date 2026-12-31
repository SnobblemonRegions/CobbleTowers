package com.cobbletowers.economy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Towers open once a player's level cap says they have beaten the Elite Four. */
class EntryCapPolicyTest {

    @Test
    @DisplayName("towers need a level cap of 85 unless the config says otherwise")
    void eliteFourByDefault() {
        assertEquals(85, EntryCapPolicy.parse(null));
        assertEquals(85, EntryCapPolicy.parse(""));
        assertEquals(85, EntryCapPolicy.parse("{}"));
        assertEquals(70, EntryCapPolicy.parse("{\"required_level_cap\": 70}"));
        assertEquals(0, EntryCapPolicy.parse("{\"required_level_cap\": 0}"));
    }

    @Test
    @DisplayName("a number off the scale is refused, so the last good setting stays")
    void offTheScale() {
        assertThrows(IllegalArgumentException.class, () -> EntryCapPolicy.parse("{\"required_level_cap\": 101}"));
        assertThrows(IllegalArgumentException.class, () -> EntryCapPolicy.parse("{\"required_level_cap\": -1}"));
    }

    @Test
    @DisplayName("a player under the cap is told what to do; one at it, or any with no level cap mod, goes in")
    void whoIsRefused() {
        assertEquals(Optional.empty(), EntryCapPolicy.problem("Ash needs", "Theirs", 85, 85));
        assertEquals(Optional.empty(), EntryCapPolicy.problem("Ash needs", "Theirs", 100, 85));
        assertEquals(Optional.empty(), EntryCapPolicy.problem("Ash needs", "Theirs", 20, 0));
        assertEquals(Optional.of("Ash needs a level cap of 85 (beat the Elite Four) for towers. Theirs is 38."),
                EntryCapPolicy.problem("Ash needs", "Theirs", 38, 85));
        assertEquals(Optional.of("You need a level cap of 100 (beat the Champion) for towers. Yours is 85."),
                EntryCapPolicy.problem("You need", "Yours", 85, 100));
        assertEquals(Optional.of("You need a level cap of 70 for towers. Yours is 38."),
                EntryCapPolicy.problem("You need", "Yours", 38, 70));
    }
}
