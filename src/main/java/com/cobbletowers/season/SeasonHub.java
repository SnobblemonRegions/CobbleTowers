package com.cobbletowers.season;

import com.cobbletowers.season.fallenstar.FallenStar;

/** Where the season's places in the hub are. Other mods ask by reflection, on the server thread; nothing here throws. */
public final class SeasonHub {

    private SeasonHub() {}

    /**
     * Where a player's feet stand at one of these places: observatory (its door), tamsin, telescope, lamps (the middle of the hall), crater (the
     * middle of the bowl), roof. Null while the Observatory does not stand, or for another name.
     */
    public static double[] place(String id) {
        return FallenStar.place(id);
    }

    /** The world the Observatory stands in, such as {@code minecraft:overworld}; null while it does not stand. */
    public static String placeWorld() {
        return FallenStar.placeWorld();
    }
}
