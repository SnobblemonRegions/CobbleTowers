package com.cobbletowers.vendor;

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
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The Gilded Merchant's wagon as data ({@code cobbletowers/merchant_wagon/wagon.json}, written by tools/merchant_wagon/build.py), and where its
 * parts and goods go. Units of 1/16 block: x to the customer's right, y up, z toward the customer. No Minecraft classes, so it is unit-tested.
 */
public final class WagonModel {

    /** {@code curios}: what dresses the relics' shelf while he has no relics out. */
    public record Part(String model, boolean glow, boolean curios) {}

    private final List<Part> parts = new ArrayList<>();
    private final List<Vector3f> relics;
    private final List<Vector3f> supplies;
    private final List<String> relicModels = new ArrayList<>();
    private final float scale;
    private final Vector3f middle;

    private static WagonModel instance;

    private WagonModel(JsonObject json) {
        scale = json.get("model_scale").getAsFloat();
        middle = vector(json.getAsJsonArray("middle"));
        for (JsonElement e : json.getAsJsonArray("parts")) {
            JsonObject p = e.getAsJsonObject();
            parts.add(new Part(p.get("model").getAsString(), p.get("glow").getAsBoolean(), p.get("curios").getAsBoolean()));
        }
        relics = vectors(json.getAsJsonArray("relics"));
        supplies = vectors(json.getAsJsonArray("supplies"));
        for (JsonElement e : json.getAsJsonArray("relic_models")) relicModels.add(e.getAsString());
    }

    public static synchronized WagonModel get() {
        if (instance == null) {
            try (InputStream in = WagonModel.class.getResourceAsStream("/cobbletowers/merchant_wagon/wagon.json")) {
                if (in == null) throw new IllegalStateException("cobbletowers/merchant_wagon/wagon.json is missing from the jar");
                instance = new WagonModel(JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject());
            } catch (IOException ex) {
                throw new UncheckedIOException(ex);
            }
        }
        return instance;
    }

    private static Vector3f vector(JsonArray a) {
        return new Vector3f(a.get(0).getAsFloat(), a.get(1).getAsFloat(), a.get(2).getAsFloat());
    }

    private static List<Vector3f> vectors(JsonArray a) {
        List<Vector3f> out = new ArrayList<>();
        for (JsonElement e : a) out.add(vector(e.getAsJsonArray()));
        return List.copyOf(out);
    }

    public List<Part> parts() {
        return parts;
    }

    /** The foot of each relic's place, left to right as the customer sees them. */
    public List<Vector3f> relics() {
        return relics;
    }

    /** The foot of each supply's place. */
    public List<Vector3f> supplies() {
        return supplies;
    }

    /** The relics that have a model to put on the shelf, by their id's path. */
    public List<String> relicModels() {
        return relicModels;
    }

    /** The transformation of every wagon part, for a wagon whose open side faces {@code yaw} (0 = south). */
    public Matrix4f part(float yaw) {
        return base(yaw).translate(middle).scale(16 * scale).rotateY((float) Math.PI);
    }

    /** An item model whose foot is at the bottom of its block, standing on {@code foot} at {@code size} times its size. */
    public Matrix4f good(Vector3f foot, float size, float yaw) {
        return base(yaw).translate(foot.x, foot.y + size * 8, foot.z).scale(16 * size).rotateY((float) Math.PI);
    }

    // the client turns every item half round before drawing it (as in MerchantRig), hence the last half turn above
    private static Matrix4f base(float yaw) {
        return new Matrix4f().rotateY((float) Math.toRadians(-yaw)).scale(1 / 16f);
    }
}
