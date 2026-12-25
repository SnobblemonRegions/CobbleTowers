package com.cobbletowers.season.fallenstar;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class SparkRulesTest {

    private static final List<double[]> PLACES = HubPlan.load().treats().sparks();

    @Test
    void sparksFallNearButNotOnThePlayerAndNeverTwiceOnOnePlace() {
        Random random = new Random(4);
        int near = 0;
        for (int run = 0; run < 300; run++) {
            double[] at = PLACES.get(random.nextInt(PLACES.size()));
            Set<Integer> taken = new HashSet<>();
            for (int i = 0; i < SparkRules.LYING; i++) {
                int n = SparkRules.next(PLACES, taken, at[0], at[2], random::nextDouble);
                assertTrue(taken.add(n));
                double d = Math.hypot(PLACES.get(n)[0] - at[0], PLACES.get(n)[2] - at[2]);
                assertTrue(d >= 7, "at the player's feet");
                if (d <= 26) near++;
            }
        }
        assertTrue(near > 850, "only " + near + " of 900 are near");
    }

    @Test
    void aFullPlazaDropsNothing() {
        Set<Integer> all = new HashSet<>();
        for (int i = 0; i < PLACES.size(); i++) all.add(i);
        assertEquals(-1, SparkRules.next(PLACES, all, 0, 0, () -> 0.5));
    }

    @Test
    void takenByWalkingOverItAndGivenAtALamp() {
        double[] s = {10, 48, 10};
        assertTrue(SparkRules.takes(s, 11, 48, 11));
        assertFalse(SparkRules.takes(s, 12, 48, 11));
        assertFalse(SparkRules.takes(s, 10, 55, 10), "from a roof");
        List<double[]> lamps = List.of(new double[] {0, 48, 0}, new double[] {20, 48, 0});
        assertEquals(1, SparkRules.lamp(lamps, 17.5, 48, 1));
        assertEquals(-1, SparkRules.lamp(lamps, 10, 48, 0));
        assertEquals(-1, SparkRules.lamp(lamps, 0, 61, 0), "from the roof walk");
    }

    @Test
    void theMoonLampTakesASparkFromRightBeforeIt() {
        assertEquals(0, SparkRules.lamp(List.of(new double[] {-886.5, 3, -2432.5}), -883.5, 3, -2434.5));
        assertEquals(1, SparkRules.lamp(List.of(new double[] {4, 0, 0}, new double[] {-2, 0, 0}), 0, 0, 0), "the nearer of two");
    }

    @Test
    void aCarriedSparkIsSentAheadOfARunnerOnly() {
        Vec3 run = new Vec3(0.28, 0.4, 0), v = Vec3.ZERO;
        for (int i = 0; i < 12; i++) v = SparkRules.speed(v, run);
        assertEquals(0.28, v.x, 0.001);
        assertEquals(0, v.y, "a jump is not followed ahead");
        assertEquals(Vec3.ZERO, SparkRules.speed(v, Vec3.ZERO), "back at once when they stop");
        assertEquals(Vec3.ZERO, SparkRules.speed(v, new Vec3(40, 0, 3)), "a warp");
        assertEquals(7, SparkRules.lead(5, 100));
        assertEquals(10, SparkRules.lead(5, 9000), "a bad line does not throw it away");
    }

    @Test
    void readsTheShowAndNeverThrows() {
        FinaleShow s = FinaleShow.parse("{\"beat\":\"round\",\"round\":2,\"since\":1000,\"endsAt\":5000,\"bar\":0.62,\"lit\":[4,1,2],\"ending\":\"caught\"}");
        assertTrue(s.on() && s.dark() && s.caught());
        assertEquals(List.of(1, 2, 4), s.lit());
        assertEquals(0.25, s.part(2000));
        assertEquals(1, s.part(9000));
        assertEquals(0, s.part(0));
        for (String off : new String[] {"{}", "", "null", "[]", "{\"beat\":\"done\"}", "{\"beat\":\"round\"}"}) assertFalse(FinaleShow.parse(off).on(), off);
    }
}
