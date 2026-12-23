package com.cobbletowers.season.fallenstar;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/** What day of the season it is, read from {@code AscensionSeason.calendar()}. {@link #NONE} while there is no season to show. */
public record SeasonDay(Phase phase, int week, long finaleAt) {

    public enum Phase { NONE, BEFORE, RUNNING, QUIET, FINALE, AFTER }

    public static final SeasonDay NONE = new SeasonDay(Phase.NONE, 0, 0);

    public static SeasonDay parse(String json) {
        try {
            JsonObject o = JsonParser.parseString(json).getAsJsonObject();
            if (!o.has("phase")) return NONE;
            Phase phase = switch (o.get("phase").getAsString()) {
                case "before" -> Phase.BEFORE;
                case "running" -> Phase.RUNNING;
                case "quiet" -> Phase.QUIET;
                case "finale" -> Phase.FINALE;
                case "after" -> Phase.AFTER;
                default -> Phase.NONE;
            };
            long finale = o.has("finaleAt") ? o.get("finaleAt").getAsLong() : 0;
            return new SeasonDay(phase, o.has("week") ? o.get("week").getAsInt() : 0, finale);
        } catch (RuntimeException ex) {
            return NONE;
        }
    }

    /** From the first day to the finale. Before it and after it, the hub wears nothing of the season's weather. */
    public boolean on() {
        return week >= 1 && (phase == Phase.RUNNING || phase == Phase.QUIET || phase == Phase.FINALE);
    }
}
