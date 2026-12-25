package com.cobbletowers.season.fallenstar;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class TreatRulesTest {

    @Test
    void theFireHealsOnceAMinuteAndOnlyWhoStays() {
        TreatRules r = new TreatRules();
        UUID a = new UUID(0, 1), b = new UUID(0, 2);
        assertFalse(r.mayHeal(a, 2, true, 0), "not in passing");
        assertFalse(r.mayHeal(a, 2, true, 20));
        assertTrue(r.mayHeal(a, 2, true, 40));
        r.healed(a, 40);
        assertFalse(r.mayHeal(a, 2, true, 1239));
        assertFalse(r.mayHeal(a, 2, true, 60));
        assertTrue(r.mayHeal(a, 2, true, 1240));
        assertFalse(r.mayHeal(b, 2, false, 1240), "not in a battle");
        assertFalse(r.mayHeal(b, 2, true, 1260), "the time in a battle is no time by the fire");
        assertTrue(r.mayHeal(b, 2, true, 1300));
        assertFalse(r.mayHeal(b, 7, true, 1320));
        assertFalse(r.mayHeal(b, 2, true, 1340), "whoever walks away begins again");
    }

    @Test
    void leavingAndComingBackDoesNotResetTheMinute() {
        TreatRules r = new TreatRules();
        UUID a = new UUID(0, 1);
        r.mayHeal(a, 1, true, 0);
        r.healed(a, 40);
        r.gone(a);
        r.mayHeal(a, 1, true, 100);
        assertFalse(r.mayHeal(a, 1, true, 200));
    }

    @Test
    void theHourStrikesOnce() {
        TreatRules r = new TreatRules();
        long h = 3_600_000L;
        assertFalse(r.strikes(5 * h + 10));
        assertFalse(r.strikes(5 * h + 2000));
        assertTrue(r.strikes(6 * h));
        assertFalse(r.strikes(6 * h + 1000));
    }

    @Test
    void theSkyGoesTheShortWayAndArrives() {
        assertEquals(-400, SkyClock.way(200, 23_800));
        assertEquals(400, SkyClock.way(23_800, 200));
        for (long from : new long[] {0, 5000, 12_000, 18_000, 23_999}) {
            SkyClock c = new SkyClock(3 * SkyClock.DAY + from);
            c.aim(SkyClock.SUNSET);
            int steps = 0;
            while (!c.step(SkyClock.SUNSET)) assertTrue(++steps <= SkyClock.STEPS + 1, "from " + from);
            assertEquals(3 * SkyClock.DAY + SkyClock.SUNSET, c.on(3 * SkyClock.DAY + 77), "the day, and with it the moon, stays the world's");
        }
    }

    @Test
    void theWayBackCatchesAMovingClock() {
        SkyClock c = new SkyClock(SkyClock.MIDNIGHT);
        long world = 6000;
        c.aim(world);
        int steps = 0;
        while (!c.step(world += 2)) assertTrue(++steps < 40);
        assertEquals(world, c.on(world));
    }

    @Test
    void aLettersSizeIsItsPictures() throws IOException {
        for (String name : StarModels.LETTERS) {
            BufferedImage im = ImageIO.read(TreatRulesTest.class.getResource("/assets/cobbletowers/textures/item/fallen_star/" + name + ".png"));
            assertArrayEquals(new int[] {im.getWidth(), im.getHeight()}, StarModels.dots(name), name);
            boolean ends = false;
            for (int y = 0; y < im.getHeight(); y++) ends |= (im.getRGB(im.getWidth() - 1, y) >>> 24) != 0;
            assertTrue(ends, name + ": the game cuts empty columns off a letter's end, and it would hang beside its place");
        }
    }

    @Test
    void warpingAwayAndBackDoesNotKeepSomebodyWarm() {
        TreatRules rules = new TreatRules();
        java.util.UUID a = new java.util.UUID(0, 1);
        assertFalse(rules.mayHeal(a, 1, true, 100));
        rules.keep(java.util.Set.of(a));
        assertTrue(rules.mayHeal(a, 1, true, 100 + TreatRules.WARM));
        rules.keep(java.util.Set.of());
        assertFalse(rules.mayHeal(a, 1, true, 5000), "they have to warm up again");
    }

    @Test
    void sixtyFourSnowballsInAnHour() {
        TreatRules rules = new TreatRules();
        java.util.UUID a = new java.util.UUID(0, 1), b = new java.util.UUID(0, 2);
        int got = 0;
        for (int tick = 1000; tick < 1000 + 72_000; tick += 100) {
            int may = rules.snowballs(a, 16, tick);
            rules.took(a, may, tick);
            got += may;
        }
        assertEquals(TreatRules.SNOW, got);
        assertEquals(0, rules.snowballs(a, 16, 1000 + 71_999));
        assertEquals(1, rules.snowIn(a, 1000 + 71_999));
        assertEquals(60, rules.snowIn(a, 1000));
        assertEquals(16, rules.snowballs(b, 16, 2000), "each has their own");
        assertEquals(16, rules.snowballs(a, 16, 1000 + 72_000), "a new hour");
    }
}
