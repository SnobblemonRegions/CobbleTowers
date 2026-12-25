package com.cobbletowers.season.fallenstar;

/**
 * What the hub wears in which week (the story's list of world changes). The weather of a chapter is not shown to a player who has finished that
 * chapter; the mushrooms and the clock are things, not weather, and stay for everybody.
 */
public record HubLooks(boolean mushrooms, boolean frost, boolean embers, boolean fog, boolean beam, boolean clock) {

    public static final HubLooks NONE = new HubLooks(false, false, false, false, false, false);
    static final String WINTER = "chapter2", FIRE = "chapter3", LIGHT = "chapter4";

    /** Everything that stands in the hub this week, before any one player's own chapters are looked at. */
    public static HubLooks of(SeasonDay day, boolean firstLampLit) {
        if (!day.on()) return NONE;
        int w = day.week();
        return new HubLooks(firstLampLit, w == 4 || w == 5, w == 6, w == 7 || w == 8, w == 7 || w == 8, w >= 9);
    }

    /** The same, for one player. */
    public HubLooks seenBy(SeasonView view) {
        boolean light = !view.finished().contains(LIGHT);
        return new HubLooks(mushrooms, frost && !view.finished().contains(WINTER), embers && !view.finished().contains(FIRE), fog && light, beam && light, clock);
    }
}
