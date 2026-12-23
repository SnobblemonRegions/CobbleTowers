package com.cobbletowers.season.fallenstar;

import java.util.List;
import java.util.Locale;

/** What the signs of the Observatory say: a lamp's own sign, and the big board over the shelves. */
public final class LampText {

    private static final String[] NAMES = {"Moon", "Winter", "Fire", "Light", "Hours", "Star"};
    private static final String[] TITLES = {"The Moon Keeper", "The Winter Keeper", "The Fire Keeper", "The Light Keeper", "The Keeper of Hours", "The Star Keeper"};
    private static final long DAY = 86_400_000L;

    private LampText() {}

    public static String name(int lamp) {
        return NAMES[lamp - 1] + " Lamp";
    }

    public static String keeper(int lamp) {
        return TITLES[lamp - 1];
    }

    /** The line under a lamp's name. */
    public static String count(SeasonView.Lamp lamp, int week) {
        if (lamp.lit()) return "Lit";
        if (lamp.goal() <= 0) return week < lamp.opensWeek() ? "Opens in week " + lamp.opensWeek() : "Tamsin is still measuring";
        return number(lamp.light()) + " of " + number(lamp.goal());
    }

    /** How a lamp is doing, in the three fixed words; empty while there is nothing to say. */
    public static String pace(SeasonView.Lamp lamp) {
        if (lamp.lit() || lamp.goal() <= 0) return "";
        return switch (lamp.pace()) {
            case "ahead" -> "Ahead";
            case "close" -> "Close";
            case "behind" -> "Behind";
            default -> "";
        };
    }

    /** The board's three lines: lamps lit, light still needed, and the pace of the lamp that is filling (or the days left, from week 10). */
    public static List<String> board(List<SeasonView.Lamp> lamps, SeasonDay day, long now) {
        long lit = lamps.stream().filter(SeasonView.Lamp::lit).count();
        String first = lit == 6 ? "All six lamps are lit" : lit + " of 6 lamps lit";
        long needed = lamps.stream().filter(l -> !l.lit() && l.goal() > 0).mapToLong(l -> Math.max(0, l.goal() - l.light())).sum();
        boolean unknown = lamps.stream().anyMatch(l -> !l.lit() && l.goal() <= 0);
        String second = lit == 6 ? "Thank you, everyone" : needed > 0 ? number(needed) + " Starlight to go" + (unknown ? " so far" : "") : "Tamsin is still measuring";
        String pace = lamps.stream().filter(l -> !l.lit()).map(LampText::pace).filter(p -> !p.isEmpty()).findFirst().orElse("");
        String left = countdown(day, now);
        String third = left.isEmpty() ? pace : pace.isEmpty() ? left : pace + ". " + left;
        return List.of(first, second, third);
    }

    /** From week 10: how long until the star arrives. */
    public static String countdown(SeasonDay day, long now) {
        if (!day.on() || day.week() < 10 || day.finaleAt() <= 0) return "";
        long left = day.finaleAt() - now;
        if (left <= 0) return "The star is here";
        long days = left / DAY;
        return days > 1 ? days + " days left" : days == 1 ? "1 day left" : "Today";
    }

    /** Week 11 shows the board very big. */
    public static float boardScale(SeasonDay day) {
        return day.on() && day.week() >= 11 ? 1.5f : 1f;
    }

    static String number(long n) {
        return String.format(Locale.ROOT, "%,d", n);
    }
}
