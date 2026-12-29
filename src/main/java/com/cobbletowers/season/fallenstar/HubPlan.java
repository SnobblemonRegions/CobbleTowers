package com.cobbletowers.season.fallenstar;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Where {@code tools/fallen_star/observatory.py} put everything, in blocks from the hub's corner: plain data, tested without a server.
 *
 * @param lanterns by tower, the lantern of the hub's own at its gate that chapter 4 asks for
 */
public record HubPlan(String structure, int[] at, int[] size, double[] centre, double[] door, double[] tamsin, float tamsinYaw, int[] atlas,
                      double[] telescope, double[] eyepiece, double[] bench, double[] crater, double[] craterMiddle, double[] board, float boardYaw,
                      double[] clock, float clockYaw, List<Lamp> lamps, List<Piece> mushrooms, List<Piece> drifts, List<Piece> icicles, java.util.Map<String, int[]> lanterns, Treats treats) {

    /** @param core the lower of the two cells inside the glass; @param face which way its sign looks, as (x, z) */
    public record Lamp(int n, int[] core, String glass, int[] roof, String roofCore, int[] face, double[] plaque, float plaqueYaw) {}

    /**
     * The places of the lamps' treats and of the finale.
     * @param beam over the dome; @param home where the caught star floats, under it; @param middle of the plaza
     * @param sparks where a spark may land; @param paper where a paper lantern waits
     */
    public record Treats(double[] fire, double[] snow, double[] beam, double[] home, double[] middle, List<double[]> sparks, List<double[]> paper) {}

    public record Piece(String model, double[] at, float turn, float scale) {}

    private static final String FILE = "/data/cobbletowers/cobbletowers/hub/fallen_star.json";

    private static final class Cache {
        private static HubPlan loaded;
    }

    public static HubPlan load() {
        if (Cache.loaded != null) return Cache.loaded;
        try (InputStream in = HubPlan.class.getResourceAsStream(FILE)) {
            if (in == null) throw new IllegalStateException(FILE + " is missing from the jar");
            JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            List<Lamp> lamps = new ArrayList<>();
            for (JsonElement e : o.getAsJsonArray("lamps")) {
                JsonObject l = e.getAsJsonObject();
                lamps.add(new Lamp(l.get("n").getAsInt(), ints(l, "core"), l.get("glass").getAsString(), ints(l, "roof"), l.get("roof_core").getAsString(),
                        ints(l, "face"), doubles(l, "plaque"), l.get("plaque_yaw").getAsFloat()));
            }
            java.util.Map<String, int[]> lanterns = new java.util.TreeMap<>();
            for (String tower : o.getAsJsonObject("lanterns").keySet()) lanterns.put(tower, ints(o.getAsJsonObject("lanterns"), tower));
            JsonObject looks = o.getAsJsonObject("looks");
            Cache.loaded = new HubPlan(o.get("structure").getAsString(), ints(o, "at"), ints(o, "size"), doubles(o, "centre"), doubles(o, "door"),
                    doubles(o, "tamsin"), o.get("tamsin_yaw").getAsFloat(), ints(o, "atlas"), doubles(o, "telescope"), doubles(o, "eyepiece"),
                    doubles(o, "bench"), doubles(o, "crater"), doubles(o, "crater_middle"), doubles(o, "board"), o.get("board_yaw").getAsFloat(),
                    doubles(o, "clock"), o.get("clock_yaw").getAsFloat(), List.copyOf(lamps),
                    pieces(looks, "mushrooms"), pieces(looks, "drifts"), pieces(looks, "icicles"), java.util.Collections.unmodifiableMap(lanterns), treats(o.getAsJsonObject("treats")));
            return Cache.loaded;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static Treats treats(JsonObject t) {
        return new Treats(doubles(t, "fire"), doubles(t, "snow"), doubles(t, "beam"), doubles(t, "home"), doubles(t, "middle"), points(t, "sparks"), points(t, "paper"));
    }

    private static List<double[]> points(JsonObject o, String key) {
        List<double[]> out = new ArrayList<>();
        for (JsonElement e : o.getAsJsonArray(key)) {
            JsonArray a = e.getAsJsonArray();
            out.add(new double[] {a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble()});
        }
        return List.copyOf(out);
    }

    private static List<Piece> pieces(JsonObject looks, String key) {
        List<Piece> out = new ArrayList<>();
        for (JsonElement e : looks.getAsJsonArray(key)) {
            JsonObject p = e.getAsJsonObject();
            out.add(new Piece(p.get("model").getAsString(), doubles(p, "at"), p.get("turn").getAsFloat(), p.get("scale").getAsFloat()));
        }
        return List.copyOf(out);
    }

    private static double[] doubles(JsonObject o, String key) {
        JsonArray a = o.getAsJsonArray(key);
        return new double[] {a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble()};
    }

    private static int[] ints(JsonObject o, String key) {
        JsonArray a = o.getAsJsonArray(key);
        int[] out = new int[a.size()];
        for (int i = 0; i < out.length; i++) out[i] = a.get(i).getAsInt();
        return out;
    }
}
