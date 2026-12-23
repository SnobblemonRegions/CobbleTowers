package com.cobbletowers.season.fallenstar;

/**
 * How the comet over the hub looks. The model names are files of {@code tools/fallen_star/art.py}; the scale is for a picture 96 blocks away.
 * LARGE, CAUGHT and SHATTERED belong to the finale: they are named here so that the finale has its places ready, and nothing chooses them yet.
 */
public enum CometLook {
    HIDDEN("", 0),
    /** Weeks 1 and 2, at night: no bigger than a bright star. */
    STAR("comet_spark", 24),
    /** From week 3, at night: it has a tail. */
    TAIL("comet_tail", 22),
    /** From week 8, at night. */
    BIG("comet_big", 30),
    /** From week 8, by day: the same comet, pale. */
    DAY("comet_day", 30),
    LARGE("comet_big", 75),
    CAUGHT("comet_big", 75),
    SHATTERED("comet_spark", 40);

    private final String model;
    private final float scale;

    CometLook(String model, float scale) {
        this.model = model;
        this.scale = scale;
    }

    public String model() {
        return model;
    }

    public float scale() {
        return scale;
    }

    public static CometLook of(SeasonDay day, boolean night) {
        if (!day.on()) return HIDDEN;
        if (day.week() >= 8) return night ? BIG : DAY;
        if (!night) return HIDDEN;
        return day.week() >= 3 ? TAIL : STAR;
    }

    /** Displays are drawn only over chunks the player has, so the picture hangs inside them and its size makes up for the distance. */
    public static double distance(int chunks) {
        return Math.clamp(chunks * 16 - 32, 32, 96);
    }
}
