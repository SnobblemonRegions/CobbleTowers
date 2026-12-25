package com.cobbletowers.season.fallenstar;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class KeeperPassTest {

    private static final SeasonDay WEEK_12 = new SeasonDay(SeasonDay.Phase.QUIET, 12, 1);

    /** Day 7 of April 2027 is a Wednesday, in summer time; 6 January 2027 is one in winter time. */
    private static long newYork(int month, int day, int hour, int minute) {
        return ZonedDateTime.of(2027, month, day, hour, minute, 0, 0, ZoneId.of("America/New_York")).toInstant().toEpochMilli();
    }

    @Test
    void onlyOnTheWednesdayEveningOfWeekTwelve() {
        List<Integer> lit = List.of(3, 1);
        for (int[] d : new int[][] {{4, 7}, {1, 6}}) {
            assertTrue(KeeperPass.evening(WEEK_12, lit, newYork(d[0], d[1], 20, 0)).on(newYork(d[0], d[1], 20, 0)));
            assertTrue(KeeperPass.evening(WEEK_12, lit, newYork(d[0], d[1], 20, 59)).on(newYork(d[0], d[1], 20, 59)));
            for (int[] t : new int[][] {{0, 19, 59}, {0, 21, 0}, {1, 20, 10}, {-1, 20, 10}}) {
                long now = newYork(d[0], d[1] + t[0], t[1], t[2]);
                assertFalse(KeeperPass.evening(WEEK_12, lit, now).on(now));
            }
        }
        long now = newYork(4, 7, 20, 5);
        assertFalse(KeeperPass.evening(new SeasonDay(SeasonDay.Phase.RUNNING, 11, 1), lit, now).on(now));
        assertFalse(KeeperPass.evening(SeasonDay.NONE, lit, now).on(now));
        assertFalse(KeeperPass.evening(WEEK_12, List.of(), now).on(now), "no lamp burns");
    }

    @Test
    void theLitOnesPassOneAfterAnotherSlowlyAndAgain() {
        long from = newYork(4, 7, 20, 0);
        KeeperPass pass = KeeperPass.evening(WEEK_12, List.of(5, 1, 3), from);
        Set<Integer> seen = new HashSet<>();
        StagePlan.Keeper before = null;
        for (long t = from; t < pass.until(); t += 250) {
            List<StagePlan.Keeper> now = pass.at(t);
            assertTrue(now.size() <= 1);
            StagePlan.Keeper k = now.isEmpty() ? null : now.get(0);
            if (k != null) {
                seen.add(k.n());
                assertTrue(k.height() > 45);
                if (before == null || before.n() != k.n()) assertTrue(k.alpha() < 0.05, "appears at once");
                else assertTrue(Math.abs(k.turn() - before.turn()) < 1 && Math.abs(k.alpha() - before.alpha()) < 0.1, "jumps");
            } else if (before != null) {
                assertTrue(before.alpha() < 0.05, "vanishes at once");
            }
            before = k;
        }
        assertEquals(Set.of(1, 3, 5), seen);
        assertEquals(1, pass.at(from + 30_000).get(0).n());
        assertEquals(3, pass.at(from + KeeperPass.PASS + 30_000).get(0).n());
        assertTrue(pass.at(from + 5 * 60_000).isEmpty(), "a pause until the next round");
        assertEquals(1, pass.at(from + KeeperPass.ROUND + 30_000).get(0).n());
    }

    @Test
    void staffSeeOneRound() {
        KeeperPass pass = KeeperPass.once(List.of(1, 2, 3, 4, 5, 6), 1000);
        assertFalse(pass.on(999));
        assertEquals(6, pass.at(1000 + 5 * KeeperPass.PASS + 30_000).get(0).n());
        assertFalse(pass.on(1000 + 6 * KeeperPass.PASS));
    }
}
