package com.cobbletowers.hub;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** P60: the Community Tree's stages, how full it looks, and the layout the generator wrote. */
class CommunityTreeTest {

    @Test
    @DisplayName("dark below 250, lower lights at 250, all lights at 750, the star at 1500")
    void stages() {
        assertEquals(0, CommunityTreeRules.stage(0));
        assertEquals(0, CommunityTreeRules.stage(249));
        assertEquals(1, CommunityTreeRules.stage(250));
        assertEquals(2, CommunityTreeRules.stage(750));
        assertEquals(3, CommunityTreeRules.stage(1500));
        assertEquals(3, CommunityTreeRules.stage(9999));
    }

    @Test
    @DisplayName("the first ornament shows one bauble, and the tree is full at the star, never over")
    void shown() {
        assertEquals(0, CommunityTreeRules.shown(0, 48));
        assertEquals(1, CommunityTreeRules.shown(1, 48));
        assertEquals(24, CommunityTreeRules.shown(750, 48));
        assertEquals(48, CommunityTreeRules.shown(1500, 48));
        assertEquals(48, CommunityTreeRules.shown(5000, 48));
    }

    @Test
    @DisplayName("the line counts down to the next stage, and says the star is lit once it is")
    void lines() {
        assertEquals(249, CommunityTreeRules.toNext(1));
        assertEquals(0, CommunityTreeRules.toNext(1500));
        assertTrue(CommunityTreeRules.hungLine(1).contains("249 more until the lower lights"));
        assertTrue(CommunityTreeRules.hungLine(800).contains("700 more until the star"));
        assertTrue(CommunityTreeRules.hungLine(1600).contains("The star is lit."));
        assertTrue(CommunityTreeRules.announcement(3).contains("1500"));
    }

    @Test
    @DisplayName("the shipped layout: two tree halves, two light strings, the star on top, 48 slots in four even colours")
    void layout() {
        CommunityTree.Layout l = CommunityTree.layout();
        assertEquals(2, l.tree().size());
        assertEquals(2, l.lights().size());
        assertEquals(48, l.ornaments().size());
        assertTrue(l.star().y() > l.tree().get(1).y(), "the star stands above the tree");
        Map<String, Long> colours = l.ornaments().stream().collect(Collectors.groupingBy(CommunityTree.Slot::colour, Collectors.counting()));
        assertEquals(Map.of("red", 12L, "gold", 12L, "blue", 12L, "silver", 12L), colours);
        for (CommunityTree.Slot s : l.ornaments()) {
            double r = Math.hypot(s.x(), s.z());
            assertTrue(r > 2.0 && r < 10.0, "a bauble hangs on the tree's brim, not inside the spire or off in the air: " + s);
            assertTrue(s.y() >= 1 && s.y() <= 31, "a bauble hangs within the tree's height (the floor to its top, since 6 Dec 2026): " + s);
        }
    }
}
