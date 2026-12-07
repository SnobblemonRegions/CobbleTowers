package com.cobbletowers.hub;

import java.time.LocalDate;

/**
 * The Community Tree's rules (Tinselpeak, P60, design doc item 7): one ornament per player per day for a Tinselpeak champion clear, the tree
 * lighting in stages at {@value #LOW_LIGHTS}, {@value #HIGH_LIGHTS} and {@value #STAR} ornaments, and a Gift Box on Christmas Day for everyone who
 * hung one. Pure, so it is tested without the game.
 */
public final class CommunityTreeRules {

    public static final int LOW_LIGHTS = 250, HIGH_LIGHTS = 750, STAR = 1500;
    /** The trial day the Christmas Day Gift Boxes are given on. */
    public static final LocalDate CHRISTMAS_DAY = LocalDate.of(com.cobbletowers.trick.TinselRules.EVENT_YEAR, 12, 25);

    private CommunityTreeRules() {}

    /** 0 dark, 1 lower lights, 2 all lights, 3 the star lit too. */
    public static int stage(int ornaments) {
        if (ornaments >= STAR) return 3;
        if (ornaments >= HIGH_LIGHTS) return 2;
        if (ornaments >= LOW_LIGHTS) return 1;
        return 0;
    }

    /** How many of the tree's {@code slots} baubles show: the first clear hangs one, and the tree is full at the star. */
    public static int shown(int ornaments, int slots) {
        if (ornaments <= 0 || slots <= 0) return 0;
        return (int) Math.min(slots, (long) Math.ceil(ornaments * (double) slots / STAR));
    }

    /** The ornaments still to go to the next stage, or 0 once the star is lit. */
    public static int toNext(int ornaments) {
        int s = stage(ornaments);
        int next = s == 0 ? LOW_LIGHTS : s == 1 ? HIGH_LIGHTS : s == 2 ? STAR : 0;
        return next == 0 ? 0 : Math.max(0, next - ornaments);
    }

    /** The server message when the tree reaches a stage. */
    public static String announcement(int stage) {
        return switch (stage) {
            case 1 -> "The Community Tree's lower lights are on! " + LOW_LIGHTS + " ornaments hung by Tinselpeak champions.";
            case 2 -> "The Community Tree is lit from top to bottom! " + HIGH_LIGHTS + " ornaments hung.";
            case 3 -> "The star on the Community Tree shines! " + STAR + " ornaments: thank you, champions.";
            default -> "";
        };
    }

    /** The line a player reads when their ornament goes on the tree. */
    public static String hungLine(int ornaments) {
        int next = toNext(ornaments);
        String after = next == 0 ? "The star is lit." : next + " more until " + (stage(ornaments) == 0 ? "the lower lights"
                : stage(ornaments) == 1 ? "the upper lights" : "the star") + ".";
        return "You hung an ornament on the Community Tree in the Tower Hub (" + ornaments + " so far). " + after;
    }
}
