package com.cobbletowers.season.fallenstar;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.List;

/**
 * The finale's running show as AscensionLib tells it ({@code AscensionSeason.finaleShow()}). It alone keeps the clock; here a beat is only looked at
 * as a part of its own length.
 */
public record FinaleShow(Beat beat, int round, long since, long endsAt, double bar, List<Integer> lit, boolean caught) {

    public enum Beat { NONE, DOORS, GATHER, KEEPERS, ROUND, STILL, ENDING, PARTY }

    public static final FinaleShow NONE = new FinaleShow(Beat.NONE, 0, 0, 0, 1, List.of(), false);

    public static FinaleShow parse(String json) {
        try {
            JsonObject o = JsonParser.parseString(json).getAsJsonObject();
            if (!o.has("beat")) return NONE;
            Beat beat = switch (o.get("beat").getAsString()) {
                case "doors" -> Beat.DOORS;
                case "gather" -> Beat.GATHER;
                case "keepers" -> Beat.KEEPERS;
                case "round" -> Beat.ROUND;
                case "still" -> Beat.STILL;
                case "ending" -> Beat.ENDING;
                case "party" -> Beat.PARTY;
                default -> Beat.NONE;
            };
            if (beat == Beat.NONE) return NONE;
            List<Integer> lit = new ArrayList<>();
            if (o.has("lit")) for (JsonElement e : o.getAsJsonArray("lit")) if (e.getAsInt() >= 1 && e.getAsInt() <= 6) lit.add(e.getAsInt());
            lit.sort(null);
            return new FinaleShow(beat, o.has("round") ? o.get("round").getAsInt() : 0, o.get("since").getAsLong(), o.get("endsAt").getAsLong(),
                    o.has("bar") ? Math.clamp(o.get("bar").getAsDouble(), 0, 1) : 1, List.copyOf(lit), o.has("ending") && "caught".equals(o.get("ending").getAsString()));
        } catch (RuntimeException ex) {
            return NONE;
        }
    }

    public boolean on() {
        return beat != Beat.NONE;
    }

    /** From the doors on people wait under the usual sky; from the gathering on the hub is dark. */
    public boolean dark() {
        return beat.ordinal() >= Beat.GATHER.ordinal();
    }

    /** How much of the running beat is over, 0 to 1. */
    public double part(long now) {
        return endsAt <= since ? 1 : Math.clamp((now - since) / (double) (endsAt - since), 0, 1);
    }

    /** Whether this is another beat, or another round, than that one. */
    public boolean newer(FinaleShow before) {
        return beat != before.beat || round != before.round || since != before.since;
    }
}
