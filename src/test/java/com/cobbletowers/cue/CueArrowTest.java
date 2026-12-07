package com.cobbletowers.cue;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The tower cues' edge arrow (3 Dec 2026): which side of the screen points at a goal, for Minecraft's yaw (0 south, growing to the right). */
class CueArrowTest {

    @Test
    @DisplayName("a goal straight ahead is on screen: no arrow")
    void ahead() {
        assertEquals("", CueArrow.sideOf(0f, 0, 10));          // looking south, the goal south
        assertEquals("", CueArrow.sideOf(90f, -10, 0));        // looking west, the goal west
        assertEquals("", CueArrow.sideOf(0f, 3, 10));          // a little off to one side is still in view
    }

    @Test
    @DisplayName("looking south, a goal to the west is on the right and one to the east on the left")
    void sides() {
        assertEquals("right", CueArrow.sideOf(0f, -10, 0));
        assertEquals("left", CueArrow.sideOf(0f, 10, 0));
    }

    @Test
    @DisplayName("a goal behind gets the arrow of the shorter turn, and yaw wraps cleanly")
    void behindAndWrap() {
        assertEquals("right", CueArrow.sideOf(0f, -1, -10));    // behind and a little west: turn right
        assertEquals("left", CueArrow.sideOf(0f, 1, -10));      // behind and a little east: turn left
        assertEquals("right", CueArrow.sideOf(360f - 1f, -10, 0));
        assertEquals("left", CueArrow.sideOf(-720f, 10, 0));
    }
}
