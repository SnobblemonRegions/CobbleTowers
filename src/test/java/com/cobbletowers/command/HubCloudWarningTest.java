package com.cobbletowers.command;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The hub is 152 tall with its pad 48 up: built with the pad above y 88, the overworld's clouds at y 192 cut through the towers. */
class HubCloudWarningTest {

    @Test
    void underTheCloudsIsQuiet() {
        assertTrue(HubCommand.cloudWarning(40, 152, 48).isEmpty(), "pad at y 88: the top is at the cloud layer, not through it");
    }

    @Test
    void throughTheCloudsNamesTheHighestPad() {
        var warning = HubCommand.cloudWarning(102, 152, 48);                 // rig 2: pad at y 150
        assertTrue(warning.isPresent());
        assertTrue(warning.get().contains("y 254") && warning.get().contains("y 88 or lower"), warning.get());
    }
}
