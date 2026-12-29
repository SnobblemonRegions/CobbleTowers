package com.cobbletowers.season.fallenstar;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** The parts of {@code AscensionSeason.view} the hub shows: the six lamps, the chapters this player finished and the Keepers they have met. */
public record SeasonView(List<Lamp> lamps, Set<String> finished, Set<String> met) {

    /** The Keepers' ids in the order of their lamps. */
    public static final List<String> KEEPERS = List.of("moon", "winter", "fire", "light", "hours", "star");
    public static final SeasonView EMPTY = new SeasonView(List.of(), Set.of(), Set.of());

    public record Lamp(int n, long goal, long light, boolean lit, long litAt, int opensWeek, String pace) {}

    public static SeasonView parse(String json) {
        try {
            JsonObject o = JsonParser.parseString(json).getAsJsonObject();
            List<Lamp> lamps = new ArrayList<>();
            for (JsonElement e : array(o, "lamps")) {
                JsonObject l = e.getAsJsonObject();
                int n = l.get("n").getAsInt();
                if (n < 1 || n > 6) continue;
                lamps.add(new Lamp(n, number(l, "goal"), number(l, "light"), l.has("lit") && l.get("lit").getAsBoolean(), number(l, "litAt"),
                        (int) number(l, "opensWeek"), l.has("pace") ? l.get("pace").getAsString() : ""));
            }
            Set<String> finished = new HashSet<>(), met = new HashSet<>();
            for (JsonElement e : array(o, "chapters")) {
                JsonObject c = e.getAsJsonObject();
                if (c.has("done") && c.get("done").getAsBoolean()) finished.add(c.get("id").getAsString());
            }
            for (JsonElement e : array(o, "keepersMet")) met.add(e.getAsString());
            return new SeasonView(List.copyOf(lamps), Set.copyOf(finished), Set.copyOf(met));
        } catch (RuntimeException ex) {
            return EMPTY;
        }
    }

    public boolean metKeeper(int lamp) {
        return lamp >= 1 && lamp <= 6 && met.contains(KEEPERS.get(lamp - 1));
    }

    public boolean lit(int lamp) {
        return lamps.stream().anyMatch(l -> l.n() == lamp && l.lit());
    }

    private static JsonArray array(JsonObject o, String key) {
        return o.has(key) && o.get(key).isJsonArray() ? o.getAsJsonArray(key) : new JsonArray();
    }

    private static long number(JsonObject o, String key) {
        return o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsLong() : 0;
    }
}
