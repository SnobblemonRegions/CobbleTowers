package com.cobbletowers.trick;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cobbletowers.definition.TowerWindow;
import com.cobbletowers.economy.AscensionMaterials;
import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** P60: what Tinselpeak pays in Tinsel, the daily cap, and when it stops. */
class TinselRulesTest {

    @Test
    @DisplayName("floor 5 pays 4, the champion 10 and 3 more each later cycle up to 19, other floors nothing")
    void milestones() {
        assertEquals(4, TinselRules.milestone(5, 10, 0));
        assertEquals(4, TinselRules.milestone(5, 10, 3), "every cycle's floor-5 boss pays the same");
        assertEquals(10, TinselRules.milestone(10, 10, 0));
        assertEquals(13, TinselRules.milestone(10, 10, 1));
        assertEquals(16, TinselRules.milestone(10, 10, 2));
        assertEquals(19, TinselRules.milestone(10, 10, 3));
        assertEquals(19, TinselRules.milestone(10, 10, 40), "never past 19");
        assertEquals(0, TinselRules.milestone(4, 10, 0));
        assertEquals(0, TinselRules.milestone(7, 10, 2));
    }

    @Test
    @DisplayName("at most 60 a day: a payout is cut to what is left and nothing past it")
    void dailyCap() {
        assertEquals(10, TinselRules.payable(10, 0));
        assertEquals(10, TinselRules.payable(10, 50));
        assertEquals(3, TinselRules.payable(10, 57));
        assertEquals(0, TinselRules.payable(10, 60));
        assertEquals(0, TinselRules.payable(10, 999));
        assertEquals(0, TinselRules.payable(0, 0));
    }

    @Test
    @DisplayName("pays from the window's start to six hours past its end, never before or after")
    void window() {
        TowerWindow w = new TowerWindow(Instant.parse("2026-12-18T05:00:00Z").toEpochMilli(), Instant.parse("2027-01-04T05:00:00Z").toEpochMilli());
        assertFalse(TinselRules.paysAt(w, Instant.parse("2026-12-18T04:59:59Z").toEpochMilli()));
        assertTrue(TinselRules.paysAt(w, Instant.parse("2026-12-18T05:00:00Z").toEpochMilli()));
        assertTrue(TinselRules.paysAt(w, Instant.parse("2027-01-04T10:59:59Z").toEpochMilli()), "a run still finishing");
        assertFalse(TinselRules.paysAt(w, Instant.parse("2027-01-04T11:00:00Z").toEpochMilli()));
    }

    @Test
    @DisplayName("the Gift Box holds 5 to 15, the same for a player all day, and both ends come up")
    void gift() {
        java.util.Set<Integer> seen = new java.util.HashSet<>();
        for (int i = 0; i < 2000; i++) {
            java.util.UUID player = new java.util.UUID(i * 31L, i * 7L + 1);
            int g = TinselRules.gift(player, "2026-12-20");
            assertTrue(g >= 5 && g <= 15, "" + g);
            assertEquals(g, TinselRules.gift(player, "2026-12-20"), "fixed for the day");
            seen.add(g);
        }
        assertEquals(11, seen.size(), "every amount from 5 to 15: " + seen);
    }

    @Test
    @DisplayName("Tinsel is AscensionLib's loot-form stack, delivered like the other materials")
    void material() {
        var tinsel = AscensionMaterials.of(TinselRules.ITEM).orElseThrow();
        assertEquals("Tinsel", tinsel.label());
        assertTrue(tinsel.stack().contains("material:\"tinsel\"") && tinsel.stack().contains("8115") && tinsel.stack().contains("firework_star"), tinsel.stack());
    }
}
