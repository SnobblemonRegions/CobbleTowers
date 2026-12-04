package com.cobbletowers.cue;

import java.util.Locale;
import java.util.Optional;

/**
 * How much of the tower cues a player wants (owner, 4 Dec 2026: experienced players can turn the hints down). Set with
 * {@code /tower cues}, kept per player.
 *
 * <ul>
 *   <li>{@link #FULL}: everything (the default).</li>
 *   <li>{@link #ESSENTIALS}: what is time-critical only. The tracker, the Black Market's callout and its gold "!", the LAST CHANCE
 *       warning. No guiding callouts (floor start, door open) and no edge arrow.</li>
 *   <li>{@link #OFF}: no cues at all, not even the "!".</li>
 * </ul>
 */
public enum CueLevel {
    FULL("Full", "every cue: callouts, the tracker, the arrow"),
    ESSENTIALS("Essentials", "time-critical cues only: the tracker, the Black Market and its LAST CHANCE warning"),
    OFF("Off", "no cues");

    private final String label;
    private final String blurb;

    CueLevel(String label, String blurb) {
        this.label = label;
        this.blurb = blurb;
    }

    public String label() {
        return label;
    }

    public String blurb() {
        return blurb;
    }

    /** The command word for this level. */
    public String word() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Whether a callout is shown: an essential one unless cues are off, a guiding one only at full. */
    public boolean showsCallout(boolean essential) {
        return this == FULL || (this == ESSENTIALS && essential);
    }

    /** Whether the intermission tracker is shown. */
    public boolean showsTracker() {
        return this != OFF;
    }

    /** Whether the edge arrow is shown: it only guides. */
    public boolean showsArrow() {
        return this == FULL;
    }

    /** Whether the gold "!" over the Gilded Merchant is shown. */
    public boolean showsBeacon() {
        return this != OFF;
    }

    public static Optional<CueLevel> parse(String word) {
        for (CueLevel level : values()) {
            if (level.word().equalsIgnoreCase(word)) return Optional.of(level);
        }
        return Optional.empty();
    }
}
