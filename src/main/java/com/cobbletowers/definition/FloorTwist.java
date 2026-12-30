package com.cobbletowers.definition;

import com.cobbletowers.showdown.TowerBattleFx;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/**
 * A floor rule (30 Dec 2026): a named change to one ordinary floor's fight, such as Rootvale's Thick Bark. A boss pool lists them and each
 * floor that uses the pool gets one, so two climbs of the same tower play differently. Every rule cuts both ways or opens a weakness.
 * @param text what the rule does, in the player's words
 * @param ops battle operations in their logical form: side foe is the boss, side self every player's side
 */
public record FloorTwist(String id, String name, String text, JsonArray ops) {

    /** The first floor of a tower teaches the fight itself, so it has no rule in the base cycle. */
    static final int FIRST_FLOOR = 1;

    public FloorTwist {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(text, "text");
        ops = ops.deepCopy();
        if (ops.isEmpty()) throw new IllegalArgumentException("twist " + id + " does nothing");
    }

    /** Whether the rule opens the fight in a weather or terrain of its own. */
    public boolean setsField() {
        for (JsonElement op : ops) {
            String name = op.getAsJsonObject().get("op").getAsString();
            if (name.equals("weather") || name.equals("terrain")) return true;
        }
        return false;
    }

    /**
     * The rule of one floor of one run, from the run seed, so a restart or a run code gives the same one. The list is shuffled once a cycle
     * and dealt by floor, so no rule comes up twice in a cycle while the pool has at least as many rules as floors.
     * @param fieldTaken whether the run or the floor already brings a weather or terrain; a rule that would replace it is left out
     */
    public static Optional<FloorTwist> forFloor(List<FloorTwist> twists, long runSeed, int cycle, int contentFloor, boolean fieldTaken) {
        if (twists.isEmpty() || (cycle == 0 && contentFloor == FIRST_FLOOR)) return Optional.empty();
        List<FloorTwist> dealt = new ArrayList<>(twists);
        Collections.shuffle(dealt, new Random(runSeed * 31L + cycle * 0x9E3779B97F4A7C15L));
        FloorTwist twist = dealt.get(Math.floorMod(contentFloor, dealt.size()));
        return fieldTaken && twist.setsField() ? Optional.empty() : Optional.of(twist);
    }

    /** A pool's {@code twists} list. One that is not valid refuses the file rather than silently doing nothing. */
    static List<FloorTwist> listOf(ResourceLocation pool, JsonObject root) {
        JsonElement raw = root.get("twists");
        if (raw == null) return List.of();
        if (!raw.isJsonArray()) throw new IllegalArgumentException("field 'twists' must be a list");
        List<FloorTwist> out = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        for (JsonElement element : raw.getAsJsonArray()) {
            JsonObject twist = element.getAsJsonObject();
            String id = TowerJson.requireString(twist, "id");
            if (!ids.add(id)) throw new IllegalArgumentException(pool + " lists twist " + id + " twice");
            JsonElement ops = twist.get("ops");
            if (ops == null || !ops.isJsonArray()) throw new IllegalArgumentException("twist " + id + " needs an 'ops' list");
            JsonArray valid = new JsonArray();
            for (JsonElement op : ops.getAsJsonArray()) {
                valid.add(TowerBattleFx.validate(op).orElseThrow(() ->
                        new IllegalArgumentException("twist " + id + " has a battle operation that is not valid: " + op)));
            }
            out.add(new FloorTwist(id, TowerJson.requireString(twist, "name"), TowerJson.requireString(twist, "text"), valid));
        }
        return List.copyOf(out);
    }
}
