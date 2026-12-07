package com.cobbletowers.battle.cobblemon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The text a tower-fx.js note shows: the line without Showdown's "|message|" prefix. */
class TowerBattleNotesTest {

    @Test
    @DisplayName("the prefix goes and the text stays, pipes included")
    void text() {
        assertEquals("Tower effects are in play.", TowerBattleNotes.textOf("|message|Tower effects are in play."));
        assertEquals("Phase two | the floor shakes", TowerBattleNotes.textOf("|message|Phase two | the floor shakes"));
        assertEquals("", TowerBattleNotes.textOf(null));
        assertEquals(TowerBattleNotes.MAX_LENGTH, TowerBattleNotes.textOf("|message|" + "x".repeat(500)).length());
    }

    @Test
    @DisplayName("tower-fx.js writes only the instruction this class registers")
    void scriptUsesTheRegisteredInstruction() throws IOException {
        String script;
        try (InputStream in = TowerBattleNotesTest.class.getResourceAsStream("/assets/cobbletowers/showdown/tower-fx.js")) {
            script = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        assertTrue(script.contains("add('" + TowerBattleNotes.INSTRUCTION + "'"), "tower-fx.js writes its notes as 'message'");
        assertTrue(!script.contains("add('-message'"), "no note is left on '-message', which Cobblemon prints raw");
    }
}
