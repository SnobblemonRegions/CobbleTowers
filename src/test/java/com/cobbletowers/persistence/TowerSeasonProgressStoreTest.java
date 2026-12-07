package com.cobbletowers.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cobbletowers.season.SeasonPoints.Progress;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The operator's season clear keeps what is permanent. */
class TowerSeasonProgressStoreTest {

    private static final UUID PLAYER = UUID.fromString("aaaaaaaa-0000-0000-0000-00000000000a");

    @Test
    @DisplayName("a season clear forgets points and season-track claims but keeps mastery claims, cosmetics and titles")
    void clearKeepsPermanentState() {
        TowerSeasonProgressStore store = new TowerSeasonProgressStore();
        store.put(PLAYER, 3, new Progress(120, 4, "", 0, java.util.Map.of(), Set.of()));
        store.markClaimed(PLAYER, "s3:5");
        store.markClaimed(PLAYER, "s12:1");
        store.markClaimed(PLAYER, "m:cobbletowers:tideforge:10");
        store.addCosmetics(PLAYER, Set.of("s3:banner_1"));
        store.selectTitle(PLAYER, "s3:title_1");

        store.clear();

        assertFalse(store.knows(PLAYER));
        assertFalse(store.claimed(PLAYER, "s3:5"));
        assertFalse(store.claimed(PLAYER, "s12:1"));
        assertTrue(store.claimed(PLAYER, "m:cobbletowers:tideforge:10"), "a mastery claim cannot be made twice");
        assertEquals(Set.of("s3:banner_1"), store.cosmeticsOf(PLAYER));
        assertEquals("s3:title_1", store.selectedTitle(PLAYER));
    }
}
