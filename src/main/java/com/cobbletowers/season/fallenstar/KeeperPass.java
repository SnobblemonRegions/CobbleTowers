package com.cobbletowers.season.fallenstar;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Three days before the finale the Keepers come to look: on the Wednesday of week 12, from 8 to 9 pm in New York, their outlines pass over the hub one
 * after another, and every ten minutes again. Worked out from the clock alone, so everybody sees the same and a restart changes nothing.
 */
record KeeperPass(long from, long until, long every, List<Integer> who) {

    /** One pass, and the time from one round to the next, in thousandths of a second. */
    static final long PASS = 75_000, ROUND = 600_000;
    static final KeeperPass NONE = new KeeperPass(0, 0, ROUND, List.of());
    private static final ZoneId NEW_YORK = ZoneId.of("America/New_York");
    private static final double WAY = 60, HEIGHT = 50, SIZE = 58;

    /** The evening of the calendar. @param lit the lamps that burn: only their Keepers come */
    static KeeperPass evening(SeasonDay day, List<Integer> lit, long now) {
        if (!day.on() || day.week() != 12 || lit.isEmpty()) return NONE;
        ZonedDateTime t = Instant.ofEpochMilli(now).atZone(NEW_YORK);
        if (t.getDayOfWeek() != DayOfWeek.WEDNESDAY || t.getHour() != 20) return NONE;
        long from = t.withMinute(0).withSecond(0).withNano(0).toInstant().toEpochMilli();
        return new KeeperPass(from, from + 3_600_000, ROUND, lit.stream().distinct().sorted().toList());
    }

    /** One round at once, for staff. */
    static KeeperPass once(List<Integer> who, long now) {
        return new KeeperPass(now, now + PASS * who.size(), Long.MAX_VALUE, List.copyOf(who));
    }

    boolean on(long now) {
        return now >= from && now < until && !who.isEmpty();
    }

    /** The one who passes now, or nobody: out of the dark on the left, slowly over the roofs, and away on the right. */
    List<StagePlan.Keeper> at(long now) {
        List<StagePlan.Keeper> out = new ArrayList<>();
        if (!on(now)) return out;
        long since = (now - from) % every;
        int i = (int) Math.min(Integer.MAX_VALUE, since / PASS);
        if (i >= who.size()) return out;
        double p = (since - i * PASS) / (double) PASS, alpha = StagePlan.ease(0, 0.14, p) * (1 - StagePlan.ease(0.86, 1, p));
        if (alpha <= 0) return out;
        out.add(new StagePlan.Keeper(who.get(i), StagePlan.TURN + WAY * (1 - 2 * p), HEIGHT + 5 * Math.sin(Math.PI * p), SIZE, 0, alpha));
        return out;
    }
}
