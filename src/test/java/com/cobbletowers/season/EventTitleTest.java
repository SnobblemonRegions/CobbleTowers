package com.cobbletowers.season;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** Event titles (P60): e<year>:title_<name>, worn as the plain name, listed with the event they came from. */
class EventTitleTest {

    @Test
    void theChristmasStarIsAnEventTitleWornAsItsName() {
        Cosmetics.Parsed star = Cosmetics.parse("e2026:title_christmas_star").orElseThrow();
        assertTrue(star.event());
        assertEquals(Cosmetics.Kind.TITLE, star.kind());
        assertEquals(2026, star.season());
        assertEquals(Optional.of("Christmas Star"), Cosmetics.shortTitle(star));
        assertEquals("Tinselpeak 2026", Cosmetics.eventName(star));
        assertEquals("Christmas Star (Tinselpeak 2026)", Cosmetics.fullName(star, Cosmetics.eventName(star)));
    }

    @Test
    void onlyTitlesCanBeEventCosmeticsAndSeasonOnesAreUnchanged() {
        assertEquals(Optional.empty(), Cosmetics.parse("e2026:badge"));
        assertEquals(Optional.empty(), Cosmetics.parse("e26:title_x"));
        assertEquals(Optional.empty(), Cosmetics.parse("e2026:title_"));
        Cosmetics.Parsed champion = Cosmetics.parse("s1:title_champion").orElseThrow();
        assertEquals(false, champion.event());
        assertEquals(Optional.of("Champion S1"), Cosmetics.shortTitle(champion));
    }

    @Test
    void anEventTitleCanBeWornLikeAnyOther() {
        List<String> owned = List.of("s1:title_champion", "e2026:title_christmas_star", "s1:badge");
        assertEquals(2, Cosmetics.titlesOf(owned).size());
        assertEquals(Optional.of("e2026:title_christmas_star"), Cosmetics.validSelection("e2026:title_christmas_star", owned));
    }
}
