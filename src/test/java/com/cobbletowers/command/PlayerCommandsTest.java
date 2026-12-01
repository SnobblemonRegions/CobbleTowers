package com.cobbletowers.command;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The /tower subcommands players can type, and the run report's share cooldown (audit 1.0.18, items 7 and 40). */
class PlayerCommandsTest {

    @Test
    @DisplayName("the run report is lastrun, so it no longer merges with the bug report's /tower report")
    void noReportClash() {
        Set<String> trial = new HashSet<>();
        TrialCommand.playerCommands().forEach(command -> trial.add(command.getLiteral()));
        assertTrue(trial.contains("lastrun"));
        ReportCommand.playerCommands().forEach(command -> assertTrue(!trial.contains(command.getLiteral()), command.getLiteral()));
    }

    @Test
    @DisplayName("players can type lastrun, and the chat buttons' rare and route")
    void openToPlayers() {
        assertTrue(PlayCommand.PLAYER_COMMANDS.containsAll(Set.of("lastrun", "rare", "route", "report", "help")));
    }

    @Test
    @DisplayName("sharing waits a minute between posts")
    void shareCooldown() {
        assertEquals(0, TrialCommand.shareWaitSeconds(null, 1_000_000L));
        assertEquals(60, TrialCommand.shareWaitSeconds(1_000_000L, 1_000_000L));
        assertEquals(1, TrialCommand.shareWaitSeconds(1_000_000L, 1_000_000L + TrialCommand.SHARE_COOLDOWN_MS - 1));
        assertEquals(0, TrialCommand.shareWaitSeconds(1_000_000L, 1_000_000L + TrialCommand.SHARE_COOLDOWN_MS));
    }
}
