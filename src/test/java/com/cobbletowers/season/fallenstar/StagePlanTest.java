package com.cobbletowers.season.fallenstar;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cobbletowers.season.fallenstar.FinaleShow.Beat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class StagePlanTest {

    private static FinaleShow show(Beat beat, int round, double bar, boolean caught, Integer... lit) {
        return new FinaleShow(beat, round, 0, 10_000, bar, List.of(lit), caught);
    }

    private static StagePlan.Sky sky(FinaleShow s, long now) {
        return StagePlan.sky(s, now, StagePlan.depth(s, now));
    }

    /** All beats in their order, each ten seconds. */
    private static List<FinaleShow> night(boolean caught, Integer... lit) {
        List<FinaleShow> out = new ArrayList<>(List.of(show(Beat.GATHER, 0, 1, caught, lit), show(Beat.KEEPERS, 0, 1, caught, lit)));
        for (int r = 1; r <= 3; r++) out.add(show(Beat.ROUND, r, 1 - r * 0.2, caught, lit));
        out.add(show(Beat.STILL, 3, 0, caught, lit));
        out.add(show(Beat.ENDING, 3, 0, caught, lit));
        out.add(show(Beat.PARTY, 3, 0, caught, lit));
        return out;
    }

    @Test
    void theLastKeeperAlwaysComesAndDarkLampsStayAway() {
        assertEquals(List.of(6), StagePlan.guests(show(Beat.KEEPERS, 0, 1, false)));
        assertEquals(List.of(1, 4, 6), StagePlan.guests(show(Beat.KEEPERS, 0, 1, false, 1, 4, 6)));
        FinaleShow s = show(Beat.KEEPERS, 0, 1, false, 1, 4);
        assertEquals(0, sky(s, 0).keepers().size());
        assertEquals(1, sky(s, 3000).keepers().size());
        assertEquals(2, sky(s, 3600).keepers().size());
        assertEquals(3, sky(s, 9999).keepers().size());
    }

    /** Within a beat, and from one to the next, nothing jumps or blinks; a beat's end is the next one's beginning. */
    @Test
    void nothingJumps() {
        for (boolean caught : new boolean[] {true, false}) for (Integer[] lit : new Integer[][] {{}, {2}, {1, 2, 3, 4, 5, 6}}) {
            Map<Integer, StagePlan.Keeper> last = new HashMap<>();
            StagePlan.Star star = null;
            double depth = 0;
            for (FinaleShow s : night(caught, lit)) for (long t = 0; t <= 10_000; t += 20) {
                double want = StagePlan.depth(s, t);
                depth += Math.clamp(want - depth, -0.006, 0.006);                        // as the stage does it
                StagePlan.Sky k = StagePlan.sky(s, t, depth);
                Map<Integer, StagePlan.Keeper> now = new HashMap<>();
                for (StagePlan.Keeper q : k.keepers()) {
                    now.put(q.n(), q);
                    StagePlan.Keeper b = last.get(q.n());
                    String where = s.beat() + " " + t + " Keeper " + q.n();
                    if (b == null) {
                        assertTrue(q.alpha() < 0.05, where + " appears");
                    } else {
                        assertTrue(Math.abs(q.alpha() - b.alpha()) < 0.08 && Math.abs(q.height() - b.height()) < 2.5 && Math.abs(q.size() - b.size()) < 2.5, where + " jumps");
                    }
                }
                for (StagePlan.Keeper b : last.values()) assertTrue(now.containsKey(b.n()) || b.alpha() < 0.08, s.beat() + " " + t + ": a Keeper vanishes");
                last = now;
                if (star != null && k.star() != null) assertTrue(Math.abs(star.size() - k.star().size()) < 3 && Math.abs(star.height() - k.star().height()) < 1.5, s.beat() + " " + t + " the star jumps");
                star = k.star();
            }
            assertTrue(last.isEmpty(), "Keepers are left at the party's end");
            assertNull(star);
        }
    }

    @Test
    void nothingSinksBehindTheRoofs() {
        for (FinaleShow s : night(false, 1, 2, 3, 4, 5)) for (long t = 0; t <= 10_000; t += 100) {
            if (s.beat() != Beat.GATHER && sky(s, t).star() != null) assertTrue(sky(s, t).star().height() >= 45);
            for (StagePlan.Keeper q : sky(s, t).keepers()) if (q.alpha() > 0.9) assertTrue(q.height() > 42 && q.height() < 88, s.beat() + " " + t + " " + q);
        }
    }

    @Test
    void theStarDivesWithTheBarAndTheRounds() {
        assertTrue(StagePlan.depth(show(Beat.ROUND, 1, 1, false), 0) < 0.15);
        assertTrue(StagePlan.depth(show(Beat.ROUND, 1, 0.3, false), 0) > 0.7);
        assertTrue(StagePlan.depth(show(Beat.ROUND, 3, 1, false), 10_000) > 0.9);
        assertEquals(1, StagePlan.depth(show(Beat.ROUND, 1, 0, false), 0), 1e-9);
    }

    @Test
    void eachEndingHasItsOwnPieces() {
        FinaleShow caught = show(Beat.ENDING, 3, 0, true, 1, 2), broken = show(Beat.ENDING, 3, 0, false, 1, 2);
        assertEquals(6, sky(caught, 3000).rays().size());
        assertEquals(2, sky(broken, 2000).rays().size(), "from hand to hand");
        assertEquals(0, sky(caught, 5500).points().size());
        assertEquals(5, sky(broken, 5500).points().size());
        assertNotNull(sky(caught, 4300).star());
        assertNull(sky(caught, 4500).star(), "the real one has taken over");
        assertTrue(StagePlan.homeStar(caught, 4401) > 0.99);
        assertEquals(0, StagePlan.homeStar(caught, 5500), 1e-9);
        assertEquals(-1, StagePlan.homeStar(broken, 9000));
        assertTrue(StagePlan.shards(broken, 5300) && !StagePlan.shards(caught, 5300));
        assertEquals(1, StagePlan.lampBeam(caught, 8000, 3), 1e-9);
    }

    @Test
    void nothingIsLeftWhenNothingRuns() {
        FinaleShow off = FinaleShow.NONE;
        StagePlan.Sky k = sky(off, 5);
        assertTrue(k.star() == null && k.keepers().isEmpty() && k.rays().isEmpty() && k.points().isEmpty());
        assertFalse(StagePlan.lanterns(off) || StagePlan.shards(off, 5) || StagePlan.ownShard(off, 5));
        assertEquals(1, StagePlan.lights(off));
        assertEquals(1, StagePlan.lights(show(Beat.DOORS, 0, 1, false)));
        assertEquals(1, StagePlan.lights(show(Beat.PARTY, 0, 1, false)));
    }

    @Test
    void dimmedLightKeepsTheObservatoryBrightAndNeverGoesOut() {
        assertEquals(14, StagePlan.dim(14, 0.34, 5));
        assertEquals(5, StagePlan.dim(14, 0.34, 60));
        assertEquals(1, StagePlan.dim(1, 0.34, 60));
        assertEquals(0, StagePlan.dim(0, 0.34, 60));
        for (int l = 1; l < 16; l++) assertEquals(l, StagePlan.dim(l, 1, 60));
    }

    @Test
    void theLanternsTakeTurns() {
        for (int every : new int[] {10, 40}) {
            int[] moved = new int[28];
            for (int tick = 0; tick < every; tick++) {
                int now = 0;
                for (int i = 0; i < 28; i++) if (StagePlan.turn(i, tick, every)) {
                    now++;
                    moved[i]++;
                }
                assertTrue(now <= 3, now + " in one tick");
            }
            for (int m : moved) assertEquals(1, m);
        }
    }
}
