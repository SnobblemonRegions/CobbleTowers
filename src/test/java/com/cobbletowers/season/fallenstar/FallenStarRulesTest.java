package com.cobbletowers.season.fallenstar;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class FallenStarRulesTest {

    private static final long DAY = 86_400_000L, NOW = 1_800_000_000_000L;

    private static SeasonDay week(int n) {
        return new SeasonDay(SeasonDay.Phase.RUNNING, n, NOW + 5 * DAY + 1000);
    }

    private static SeasonView.Lamp lamp(int n, long goal, long light, boolean lit, String pace) {
        return new SeasonView.Lamp(n, goal, light, lit, lit ? NOW - 1000 : 0, n * 2, pace);
    }

    @Test
    void anOffSeasonShowsNothing() {
        for (String off : new String[] {"{}", "", "null", "[]", "{\"phase\":\"before\",\"week\":0}", "{\"phase\":\"after\",\"week\":13}"}) {
            SeasonDay day = SeasonDay.parse(off);
            assertFalse(day.on(), off);
            assertEquals(HubLooks.NONE, HubLooks.of(day, true));
            assertEquals(CometLook.HIDDEN, CometLook.of(day, true));
        }
        assertEquals(SeasonView.EMPTY, SeasonView.parse("{}"));
        assertEquals(SeasonView.EMPTY, SeasonView.parse("broken"));
    }

    @Test
    void readsWhatAscensionLibSends() {
        SeasonView v = SeasonView.parse("""
                {"lamps":[{"n":1,"goal":900,"light":900,"lit":true,"litAt":12,"opensWeek":2,"pace":"lit"},{"n":2,"goal":0,"light":40,"lit":false,"litAt":0,"opensWeek":4,"pace":"waiting"}],
                 "chapters":[{"id":"chapter1","open":true,"done":true},{"id":"chapter2","open":true,"done":false}],"keepersMet":["moon","star"]}""");
        assertTrue(v.lit(1));
        assertFalse(v.lit(2));
        assertEquals(Set.of("chapter1"), v.finished());
        assertTrue(v.metKeeper(1) && v.metKeeper(6));
        assertFalse(v.metKeeper(2));
        SeasonDay d = SeasonDay.parse("{\"season\":\"fallen_star\",\"phase\":\"quiet\",\"week\":11,\"day\":2,\"finaleAt\":77}");
        assertTrue(d.on());
        assertEquals(77, d.finaleAt());
    }

    @Test
    void theHubWearsEachWeeksLook() {
        assertEquals(HubLooks.NONE, HubLooks.of(week(2), false), "no mushrooms before the first lamp is lit");
        assertTrue(HubLooks.of(week(2), true).mushrooms());
        assertTrue(HubLooks.of(week(4), true).frost());
        assertTrue(HubLooks.of(week(6), true).embers());
        assertFalse(HubLooks.of(week(6), true).frost());
        assertTrue(HubLooks.of(week(7), true).fog() && HubLooks.of(week(7), true).beam());
        assertFalse(HubLooks.of(week(8), true).clock());
        assertTrue(HubLooks.of(week(9), true).clock());
    }

    @Test
    void afterAChapterItsWeatherIsGoneForThatPlayer() {
        SeasonView done = new SeasonView(List.of(), Set.of("chapter2", "chapter4"), Set.of());
        assertFalse(HubLooks.of(week(4), true).seenBy(done).frost());
        assertTrue(HubLooks.of(week(4), true).seenBy(done).mushrooms());
        assertFalse(HubLooks.of(week(7), true).seenBy(done).fog());
        assertTrue(HubLooks.of(week(6), true).seenBy(done).embers());
    }

    @Test
    void theCometGrows() {
        assertEquals(CometLook.STAR, CometLook.of(week(1), true));
        assertEquals(CometLook.HIDDEN, CometLook.of(week(1), false));
        assertEquals(CometLook.TAIL, CometLook.of(week(3), true));
        assertEquals(CometLook.DAY, CometLook.of(week(8), false));
        assertEquals(CometLook.BIG, CometLook.of(week(12), true));
        for (int w = 1; w <= 12; w++) {
            for (boolean night : new boolean[] {true, false}) {
                assertFalse(Set.of(CometLook.LARGE, CometLook.CAUGHT, CometLook.SHATTERED).contains(CometLook.of(week(w), night)), "the finale's looks wait");
            }
        }
    }

    @Test
    void theSignsSayWhatIsTrue() {
        assertEquals("Opens in week 4", LampText.count(lamp(2, 0, 0, false, "waiting"), 1));
        assertEquals("Tamsin is still measuring", LampText.count(lamp(2, 0, 10, false, "waiting"), 4));
        assertEquals("1,250 of 9,000", LampText.count(lamp(2, 9000, 1250, false, "behind"), 4));
        assertEquals("Behind", LampText.pace(lamp(2, 9000, 1250, false, "behind")));
        assertEquals("", LampText.pace(lamp(2, 9000, 9000, true, "lit")));
        List<SeasonView.Lamp> lamps = List.of(lamp(1, 900, 900, true, "lit"), lamp(2, 9000, 1000, false, "close"), lamp(3, 0, 0, false, "waiting"));
        assertEquals(List.of("1 of 6 lamps lit", "8,000 Starlight to go so far", "Close"), LampText.board(lamps, week(4), NOW));
        assertEquals("Close. 5 days left", LampText.board(lamps, week(10), NOW).get(2));
        assertEquals("", LampText.countdown(week(9), NOW));
        assertTrue(LampText.boardScale(week(11)) > LampText.boardScale(week(10)));
    }

    @Test
    void aLampIsLitOnceInFrontOfPeople() {
        List<SeasonView.Lamp> lamps = List.of(lamp(1, 1, 1, true, "lit"), lamp(2, 1, 0, false, "close"));
        assertEquals(List.of(1), LampMoments.due(lamps, Set.of(), NOW).owed());
        assertEquals(List.of(), LampMoments.due(lamps, Set.of(1), NOW).owed(), "not again after a restart");
        LampMoments.Due late = LampMoments.due(lamps, Set.of(), NOW + 2 * DAY);
        assertEquals(List.of(), late.owed());
        assertEquals(List.of(1), late.quiet(), "two days on it simply burns");
        assertEquals(Set.of(2), LampMoments.stale(lamps, Set.of(1, 2)));
    }

    @Test
    void towerMarksAreTheAgreedOnes() {
        UUID p = new UUID(1, 2);
        long t = java.time.Instant.parse("2027-01-02T23:59:59Z").toEpochMilli();
        assertEquals(new TowerCounts("season-tower-floor/fire/3/2027-01-02/" + p, "tower_floor", "fire/3/2027-01-02"), TowerCounts.floor("fire", 3, p, t));
        assertEquals(new TowerCounts("season-tower-top/fire/2027-01-02/" + p, "tower_top", "fire"), TowerCounts.top("fire", p, t));
    }

    @Test
    void configSaysWhere() {
        assertEquals(FallenStarConfig.STANDARD, FallenStarConfig.parse("{}"));
        FallenStarConfig w = FallenStarConfig.parse("{\"observatory\":{\"from\":\"world\",\"dimension\":\"minecraft:overworld\",\"x\":5,\"y\":64,\"z\":-7},\"blocksPerTick\":999999}");
        assertFalse(w.fromHub());
        assertEquals(-7, w.z());
        assertEquals(2048, w.blocksPerTick());
        assertThrows(IllegalArgumentException.class, () -> FallenStarConfig.parse("{\"observatory\":{\"from\":\"world\",\"x\":5}}"));
        assertThrows(IllegalArgumentException.class, () -> FallenStarConfig.parse("{\"observatory\":{\"from\":\"moon\"}}"));
    }

    @Test
    void theCometHangsInsideTheChunksAPlayerHas() {
        assertEquals(96, CometLook.distance(32));
        assertEquals(96, CometLook.distance(8));
        assertEquals(64, CometLook.distance(6));
        assertEquals(32, CometLook.distance(2));
    }

    @Test
    void goingIntoATowerAndComingOutAreEachSaidOnce() {
        ClimbWatch w = new ClimbWatch();
        UUID saved = UUID.randomUUID(), fresh = UUID.randomUUID();
        w.begin(List.of(saved));
        assertEquals(ClimbWatch.Change.NONE, w.see(saved, true));
        assertEquals(ClimbWatch.Change.LEFT, w.see(saved, false));
        assertEquals(ClimbWatch.Change.NONE, w.see(fresh, false));
        assertEquals(ClimbWatch.Change.ENTERED, w.see(fresh, true));
        w.begin(List.of());
        assertEquals(ClimbWatch.Change.NONE, w.see(fresh, true));
        assertEquals(ClimbWatch.Change.LEFT, w.see(fresh, false));
        assertEquals(ClimbWatch.Change.ENTERED, w.see(fresh, true));
    }
}
