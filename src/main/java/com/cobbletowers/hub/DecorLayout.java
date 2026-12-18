package com.cobbletowers.hub;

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
import net.minecraft.resources.ResourceLocation;

/** Where {@code tools/tower_gen/hub_decor.py} put Tinselpeak's plaza dressing: plain data, so it can be tested without a server. */
record DecorLayout(ResourceLocation tower, List<Piece> pieces) {

    /** One display: its model, where (hub blocks from the hub's origin), degrees about y, scale, and whether it keeps its own light. */
    record Piece(ResourceLocation model, double x, double y, double z, float turn, float scale, boolean lit) {}

    private static final String LAYOUT = "/data/cobbletowers/cobbletowers/hub/decor.json";

    private static final class Cache {
        private static DecorLayout loaded;
    }

    static DecorLayout load() {
        if (Cache.loaded != null) return Cache.loaded;
        try (InputStream in = DecorLayout.class.getResourceAsStream(LAYOUT)) {
            if (in == null) throw new IllegalStateException(LAYOUT + " is missing from the jar");
            JsonObject root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            List<Piece> pieces = new ArrayList<>();
            for (JsonElement element : root.getAsJsonArray("pieces")) {
                JsonObject o = element.getAsJsonObject();
                var at = o.getAsJsonArray("at");
                pieces.add(new Piece(ResourceLocation.fromNamespaceAndPath("cobbletowers", o.get("model").getAsString()),
                        at.get(0).getAsDouble(), at.get(1).getAsDouble(), at.get(2).getAsDouble(),
                        o.get("turn").getAsFloat(), o.get("scale").getAsFloat(), o.get("lit").getAsBoolean()));
            }
            Cache.loaded = new DecorLayout(ResourceLocation.parse(root.get("tower").getAsString()), List.copyOf(pieces));
            return Cache.loaded;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
