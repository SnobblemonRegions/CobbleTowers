package com.cobbletowers.economy;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.Optional;

/**
 * The level cap a player needs before they may enter a tower (owner, 14 Dec 2026: every tower mode opens after the Elite Four). The
 * cap stands for progress: the gym ladder raises it one badge at a time, the Elite Four to 85 and the Champion to 100. 0 opens the
 * towers to everyone, and without a level cap mod every player reads as uncapped.
 */
public final class EntryCapPolicy {

    public static final int DEFAULT_CAP = 85;
    private static final int CHAMPION_CAP = 100;

    private EntryCapPolicy() {}

    /** The configured cap, from {@code {"required_level_cap": 85}}; the default when the text says nothing. */
    public static int parse(String json) {
        if (json == null || json.isBlank()) return DEFAULT_CAP;
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
        if (!root.has("required_level_cap")) return DEFAULT_CAP;
        int cap = root.get("required_level_cap").getAsInt();
        if (cap < 0 || cap > CHAMPION_CAP) {
            throw new IllegalArgumentException("required_level_cap must be 0 (open to all) to 100, got " + cap);
        }
        return cap;
    }

    /**
     * Why a player with this cap may not go in, or empty when they may. {@code who} opens the sentence ("You need", "Ash needs") and
     * {@code whose} opens the second ("Yours", "Theirs").
     */
    public static Optional<String> problem(String who, String whose, int cap, int required) {
        if (cap >= required) return Optional.empty();
        String step = required == CHAMPION_CAP ? " (beat the Champion)" : required == DEFAULT_CAP ? " (beat the Elite Four)" : "";
        return Optional.of(who + " a level cap of " + required + step + " for towers. " + whose + " is " + cap + ".");
    }
}
