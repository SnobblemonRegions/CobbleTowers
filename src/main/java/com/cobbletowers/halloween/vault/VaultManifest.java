package com.cobbletowers.halloween.vault;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Loads the vault's animation and event manifests from the jar. Pure; no Minecraft types. */
public final class VaultManifest {

    public static final String ID = VaultSkin.JACK_O_LANTERN.id;

    private final JsonObject animation;
    private final JsonObject events;
    private final VaultTimeline timeline;

    private VaultManifest(JsonObject animation, JsonObject events) {
        this.animation = animation;
        this.events = events;
        this.timeline = VaultTimeline.parse(animation);
    }

    public static VaultManifest load() {
        return load(VaultSkin.JACK_O_LANTERN);
    }

    public static VaultManifest load(VaultSkin skin) {
        String base = "/data/cobbletowers/" + skin.id + "/";
        return new VaultManifest(read(base + "animation.json"), read(base + "events.json"));
    }

    private static JsonObject read(String path) {
        try (InputStream in = VaultManifest.class.getResourceAsStream(path)) {
            if (in == null) throw new IOException("missing resource " + path);
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException ex) {
            throw new IllegalStateException("Cannot load the vault manifest " + path, ex);
        }
    }

    public JsonObject animation() {
        return animation;
    }

    public JsonObject eventsJson() {
        return events;
    }

    public VaultTimeline timeline() {
        return timeline;
    }

    public List<VaultEvent> events() {
        List<VaultEvent> out = new ArrayList<>();
        events.getAsJsonArray("events").forEach(e -> out.add(VaultEvent.parse(e.getAsJsonObject())));
        return out;
    }

    public VaultMachine newMachine() {
        return new VaultMachine(timeline, animation, events());
    }

    /** An event anchor (model units, vault space) such as "plate" or "pile". */
    public double[] anchor(String name) {
        var a = events.getAsJsonObject("anchors").getAsJsonArray(name);
        return new double[] {a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble()};
    }
}
