package com.cobbletowers.trick;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cobbletowers.definition.MilestoneDefinition;
import com.cobbletowers.api.tower.MilestoneKind;
import com.cobbletowers.definition.TowerWindow;
import com.google.gson.JsonArray;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** The Christmas Star: only for beating Santa Snorlax on the champion's floor of a paying Tinselpeak run. */
class ChristmasStarTest {

    private static final long START = Instant.parse("2026-12-24T05:00:00Z").toEpochMilli();
    private static final long END = Instant.parse("2026-12-27T05:00:00Z").toEpochMilli();
    private static final MilestoneDefinition CHAMPION = new MilestoneDefinition(ResourceLocation.fromNamespaceAndPath("cobbletowers", "christmas/champion_10"),
            10, MilestoneKind.CHAMPION, Optional.of(ResourceLocation.fromNamespaceAndPath("cobbleraids", "christmas_articuno")), true, new JsonArray(),
            List.of(new MilestoneDefinition.Seasonal(ResourceLocation.fromNamespaceAndPath("cobbleraids", "christmas_snorlax"), new TowerWindow(START, END))));

    private static final ResourceLocation SNORLAX = ResourceLocation.fromNamespaceAndPath("cobbleraids", "christmas_snorlax");
    private static final ResourceLocation ARTICUNO = ResourceLocation.fromNamespaceAndPath("cobbleraids", "christmas_articuno");

    @Test
    void earnedByBeatingSantaSnorlaxAtTheChampionFloor() {
        assertTrue(TinselPay.earnsStar(true, true, CHAMPION, SNORLAX));
    }

    @Test
    void notForTheUsualChampionNorAtAnotherFloorNorOutsideAPayingRun() {
        assertFalse(TinselPay.earnsStar(true, true, CHAMPION, ARTICUNO));
        assertFalse(TinselPay.earnsStar(true, false, CHAMPION, SNORLAX));
        assertFalse(TinselPay.earnsStar(false, true, CHAMPION, SNORLAX));
        assertFalse(TinselPay.earnsStar(true, true, null, SNORLAX));
    }
}
