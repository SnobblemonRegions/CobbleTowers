package com.cobbletowers.blackmarket;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashSet;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class BlackMarketAgreeTest {

    private static final BlackMarket.Pending WAITING = new BlackMarket.Pending(3, 2, UUID.randomUUID(), new LinkedHashSet<>());

    @Test
    @DisplayName("an agreement for the card waiting now counts")
    void sameCard() {
        assertTrue(BlackMarket.agreesTo(WAITING, 2));
    }

    @Test
    @DisplayName("an agreement sent for a card the buyer has since replaced is refused")
    void replacedCard() {
        assertFalse(BlackMarket.agreesTo(WAITING, 0));
        assertFalse(BlackMarket.agreesTo(WAITING, 3));
    }

    @Test
    @DisplayName("an agreement that names no card (the operator command, an old page) is not checked")
    void unchecked() {
        assertTrue(BlackMarket.agreesTo(WAITING, -1));
    }
}
