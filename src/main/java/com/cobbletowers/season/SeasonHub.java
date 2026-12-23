package com.cobbletowers.season;

import com.cobbletowers.season.fallenstar.FallenStar;

/** Where the season's places in the hub are. Other mods ask by reflection, on the server thread; nothing here throws. */
public final class SeasonHub {

    private SeasonHub() {}

    /**
     * Where a player's feet stand at one of these places: observatory (its door), tamsin, telescope, lamps (the middle of the hall), crater (the
     * middle of the bowl), roof. Null while the Observatory does not stand, or for another name. Also lantern_neutral, lantern_tideforge,
     * lantern_duskvale and lantern_rootvale, under the lantern at each tower's gate: these need only the hub.
     */
    public static double[] place(String id) {
        return FallenStar.place(id);
    }

    /** The world of those places, such as {@code minecraft:overworld}; null without a hub and without an Observatory. */
    public static String placeWorld() {
        return FallenStar.placeWorld();
    }
}
