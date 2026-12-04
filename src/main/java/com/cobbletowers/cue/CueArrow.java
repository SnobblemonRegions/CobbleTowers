package com.cobbletowers.cue;

/** The tower cues' edge arrow (3 Dec 2026), pure so it is tested without the game. */
public final class CueArrow {

    /** The arrow hides when the goal is within this many degrees of where the player looks. */
    public static final double ON_SCREEN_DEGREES = 40;

    private CueArrow() {}

    /**
     * Which edge an arrow toward (dx, dz) sits on for a player looking along {@code yaw} (Minecraft's: 0 is south, growing clockwise seen from
     * above, so a larger yaw is a turn to the right): empty when it is already in view.
     */
    public static String sideOf(float yaw, double dx, double dz) {
        double toward = Math.toDegrees(Math.atan2(-dx, dz));
        double delta = ((toward - yaw) % 360 + 540) % 360 - 180;
        if (Math.abs(delta) <= ON_SCREEN_DEGREES) return "";
        return delta > 0 ? "right" : "left";
    }
}
