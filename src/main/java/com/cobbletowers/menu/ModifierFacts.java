package com.cobbletowers.menu;

import com.cobbletowers.definition.ModifierDefinition;
import com.cobbletowers.definition.TowerDefinitionRegistry;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;

/**
 * What a modifier or relic does, as the pages draw it (owner's pick, 30 Dec 2026: "Big numbers"): one {@link Fact} per effect, an icon, a number and
 * what the number is about. {@link ModifierMenuText} keeps the sentences for anything that only has text.
 */
public final class ModifierFacts {
    private ModifierFacts() {}

    public static final String GOOD = "good", BAD = "bad", INFO = "info";

    /** @param tone good or bad for the player, or info for something that touches both sides alike */
    public record Fact(String tone, String icon, String value, String label) {
        /** "+3 boss levels": for a line of text. */
        public String text() { return value.isEmpty() ? label : value + " " + label; }
    }

    private static final Map<String, String> STATS = Map.of("atk", "Attack", "def", "Defense", "spa", "Sp. Atk", "spd", "Sp. Def", "spe", "Speed",
            "accuracy", "Accuracy", "evasion", "Evasion");
    private static final Map<String, String> STATUS = Map.of("brn", "Burned", "par", "Paralyzed", "psn", "Poisoned", "tox", "Badly poisoned",
            "slp", "Asleep", "frz", "Frozen");

    public static List<Fact> of(ModifierDefinition m) {
        List<Fact> out = new ArrayList<>();
        var e = m.effect();
        int levels = e.bossLevelOffset(), health = e.bossHealthPercent(), loot = e.rewardPercent();
        if (levels != 0) out.add(new Fact(levels > 0 ? BAD : GOOD, "level", signed(levels), Math.abs(levels) == 1 ? "boss level" : "boss levels"));
        if (health != 100) out.add(new Fact(health > 100 ? BAD : GOOD, "heart", percent(health), "boss health"));
        if (loot != 100) out.add(new Fact(loot > 100 ? GOOD : BAD, "loot", percent(loot), "loot on every floor"));
        if (!e.allowSwitching()) out.add(new Fact(BAD, "stop", "No", "switching in battle"));
        if (!e.allowItems()) out.add(new Fact(BAD, "stop", "No", "items in battle"));
        if (!e.bannedMoves().isEmpty()) out.add(new Fact(BAD, "stop", Integer.toString(e.bannedMoves().size()), e.bannedMoves().size() == 1 ? "banned move" : "banned moves"));
        e.weather().ifPresent(id -> field(out, id));
        e.terrain().ifPresent(id -> field(out, id));
        if (e.scoutingBonus() != 0) out.add(new Fact(e.scoutingBonus() > 0 ? GOOD : BAD, "eye", signed(e.scoutingBonus()), Math.abs(e.scoutingBonus()) == 1 ? "floor scouted ahead" : "floors scouted ahead"));
        e.custom().ifPresent(id -> custom(out, id));
        out.addAll(battle(e.battle()));
        return List.copyOf(out);
    }

    /** What the fight itself changes, stages of the same size on the same side joined: "+1 Attack and Sp. Atk". */
    private static List<Fact> battle(Iterable<? extends JsonElement> ops) {
        List<Fact> out = new ArrayList<>();
        Map<String, List<String>> stats = new LinkedHashMap<>();
        for (JsonElement el : ops) {
            if (!el.isJsonObject()) continue;
            JsonObject op = el.getAsJsonObject();
            if (string(op, "op").equals("boost")) {
                stats.computeIfAbsent(string(op, "side") + "|" + integer(op, "stages"), k -> new ArrayList<>()).add(STATS.getOrDefault(string(op, "stat"), "every stat"));
            } else {
                Fact f = fact(op);
                if (f != null) out.add(f);
            }
        }
        int at = 0;
        for (var s : stats.entrySet()) {
            String side = s.getKey().substring(0, s.getKey().indexOf('|'));
            int stages = Integer.parseInt(s.getKey().substring(side.length() + 1));
            String tone = side.equals("self") ? stages > 0 ? GOOD : BAD : side.equals("foe") ? stages > 0 ? BAD : GOOD : INFO;
            out.add(at++, new Fact(tone, stages > 0 ? "level" : "down", signed(stages), (side.equals("foe") ? "foe " : "") + and(s.getValue())));
        }
        return out;
    }

    private static Fact fact(JsonObject op) {
        String side = string(op, "side"), name = string(op, "op"), type = string(op, "type");
        boolean mine = side.equals("self"), foe = side.equals("foe");
        int percent = integer(op, "percent");
        String kind = type.isEmpty() || type.equals("any") ? "" : type + " ";
        return switch (name) {
            case "damage" -> new Fact(mine ? percent > 100 ? GOOD : BAD : foe ? percent > 100 ? BAD : GOOD : INFO, icon(type), percent(percent),
                    foe ? "foe " + kind + "damage" : mine ? "your " + kind + "damage" : kind.isEmpty() ? "all damage" : kind + "damage");
            case "resist" -> new Fact(mine ? percent < 100 ? GOOD : BAD : foe ? percent < 100 ? BAD : GOOD : INFO, "shield", percent(percent),
                    kind + "damage " + (mine ? "you take" : foe ? "foes take" : "taken") + first(op));
            case "hp" -> new Fact(mine ? percent < 100 ? BAD : GOOD : foe ? percent < 100 ? GOOD : BAD : INFO, "heart", percent(percent),
                    (foe ? "foe " : "") + "health at the start");
            case "drain" -> new Fact(mine ? GOOD : foe ? BAD : INFO, "drop", percent + "%", foe ? "of damage heals foes" : "of damage heals you");
            case "evs" -> new Fact(foe ? BAD : GOOD, "level", "+" + integer(op, "amount"), "EVs in "
                    + (string(op, "stat").isEmpty() || string(op, "stat").equals("all") ? "every stat" : STATS.getOrDefault(string(op, "stat"), "a stat")));
            case "suppress_items" -> new Fact(foe ? GOOD : mine ? BAD : INFO, "stop", "No", foe ? "foe held items" : "held items");
            case "status" -> new Fact(foe ? GOOD : mine ? BAD : INFO, "status", STATUS.getOrDefault(string(op, "status"), "Afflicted"),
                    foe ? "foe at the start" : "your lead at the start");
            case "enrage" -> new Fact(mine ? GOOD : foe ? BAD : INFO, "clock", "+1", (foe ? "foe " : "") + "Attack and Sp. Atk every " + integer(op, "every") + " turns");
            case "heal" -> new Fact(foe ? BAD : GOOD, "heart", "Heal", (foe ? "foe " : "") + "to " + integer(op, "to_percent") + "% health");
            case "cure" -> new Fact(foe ? BAD : GOOD, "heart", "Clear", (foe ? "foe " : "") + "stat drops");
            case "sidecondition" -> side(op, foe);
            case "weather", "terrain" -> new Fact(INFO, icon(string(op, "id")), fieldName(string(op, "id")),
                    integer(op, "duration") > 0 ? "for the first " + integer(op, "duration") + " turns" : "at the start");
            case "phase" -> phase(op);
            case "clear", "cap" -> null;      // the end of an earlier effect, which says its own length
            default -> {
                String line = com.cobbletowers.armor.SetBonusDescriber.effectLine(op);
                yield line.isEmpty() ? null : new Fact(INFO, "star", "", line);
            }
        };
    }

    private static Fact side(JsonObject op, boolean foe) {
        String id = string(op, "id"), turns = integer(op, "duration") > 0 ? " for " + integer(op, "duration") + " turns" : "";
        String who = foe ? "foe " : "your ";
        return new Fact(foe ? BAD : GOOD, id.equals("tailwind") ? "wind" : "shield", switch (id) {
            case "lightscreen" -> "Light Screen"; case "auroraveil" -> "Aurora Veil";
            default -> id.isEmpty() ? "" : Character.toUpperCase(id.charAt(0)) + id.substring(1);
        }, switch (id) {
            case "tailwind" -> "doubles " + who + "Speed" + turns;
            case "reflect" -> "weakens physical hits on " + (foe ? "foes" : "you") + turns;
            case "lightscreen" -> "weakens special hits on " + (foe ? "foes" : "you") + turns;
            case "auroraveil" -> "weakens all hits on " + (foe ? "foes" : "you") + turns;
            case "safeguard" -> "blocks status on " + (foe ? "foes" : "you") + turns;
            case "mist" -> "blocks stat drops on " + (foe ? "foes" : "you") + turns;
            default -> "on " + who + "side" + turns;
        });
    }

    /** "Turn 4" / "Below 40%", then what it sets off. One whose effects say nothing (it only ends an earlier one) is left out. */
    private static Fact phase(JsonObject op) {
        if (!op.has("do") || !op.get("do").isJsonArray()) return null;
        List<Fact> then = battle(op.getAsJsonArray("do"));
        if (then.isEmpty()) return null;
        JsonObject when = op.has("when") && op.get("when").isJsonObject() ? op.getAsJsonObject("when") : new JsonObject();
        boolean health = when.has("hp_below");
        String what = String.join(", ", then.stream().map(f -> f.value().equals("Heal") ? "heal " + f.label() : f.value().equals("Clear") ? "clear " + f.label() : f.text()).toList());
        if (string(op, "side").equals("foe")) what = what.replace("damage foes take", "damage taken").replace("foe ", "");      // "foe health:" already says whose
        String tone = string(op, "tone");
        if (!tone.equals(GOOD) && !tone.equals(BAD)) tone = then.get(0).tone();
        if (!health) return new Fact(tone, "clock", "Turn " + integer(when, "turn"), what);
        return new Fact(tone, "heart", "Below " + integer(when, "hp_below") + "%", (string(op, "side").equals("foe") ? "foe health: " : "health: ") + what);
    }

    /** A weather or terrain that lasts the whole battle, as what it does to it. */
    private static void field(List<Fact> out, String id) {
        String all = " damage for all";
        switch (id.toLowerCase(Locale.ROOT)) {
            case "sunnyday" -> { out.add(new Fact(INFO, "fire", "+50%", "Fire" + all)); out.add(new Fact(INFO, "drop", "-50%", "Water" + all)); }
            case "raindance" -> { out.add(new Fact(INFO, "drop", "+50%", "Water" + all)); out.add(new Fact(INFO, "fire", "-50%", "Fire" + all)); }
            case "sandstorm" -> {
                out.add(new Fact(INFO, "wind", "-6%", "health each turn, except Rock, Ground and Steel"));
                out.add(new Fact(INFO, "shield", "+50%", "Sp. Def for Rock types"));
            }
            case "electricterrain" -> out.add(new Fact(INFO, "bolt", "+30%", "Electric damage for all on the ground"));
            case "grassyterrain" -> { out.add(new Fact(INFO, "leaf", "+30%", "Grass damage for all on the ground")); out.add(new Fact(INFO, "heart", "+6%", "health each turn on the ground")); }
            case "psychicterrain" -> out.add(new Fact(INFO, "star", "+30%", "Psychic damage for all on the ground"));
            default -> out.add(new Fact(INFO, icon(id), fieldName(id), "in every battle"));
        }
    }

    private static void custom(List<Fact> out, String id) {
        switch (id) {
            case "glass_cannon" -> { out.add(new Fact(GOOD, "sword", "+40%", "your damage")); out.add(new Fact(BAD, "heart", "-40%", "health at the start")); }
            case "field_hospital" -> out.add(new Fact(GOOD, "heart", "Heal", "your party between floors"));
            case "fortunes_wheel" -> { out.add(new Fact(GOOD, "loot", "x4", "rewards, 30% of the time")); out.add(new Fact(BAD, "loot", "x0.5", "rewards the rest of the time")); }
            case "black_market" -> out.add(new Fact(GOOD, "coin", "-50%", "vendor prices this run"));
            case "swift_start" -> out.add(new Fact(GOOD, "level", "+1", "Speed"));
            case "iron_hide" -> out.add(new Fact(GOOD, "shield", "-8%", "damage you take"));
            case "war_banner" -> out.add(new Fact(GOOD, "sword", "+10%", "your damage"));
            default -> out.add(new Fact(INFO, "star", "", SetName.title(id)));
        }
    }

    /** The small print: what it cannot go with, how often it stacks, which sets it counts for. */
    public static List<String> notes(ModifierDefinition m) {
        List<String> out = new ArrayList<>();
        var e = m.effect();
        e.weather().ifPresent(id -> out.add(fieldName(id) + " in every battle"));
        e.terrain().ifPresent(id -> out.add(fieldName(id) + " in every battle"));
        if (!e.bannedMoves().isEmpty()) out.add("Banned: " + String.join(", ", e.bannedMoves()));      // move ids: the page names them
        m.tagBonus().ifPresent(b -> out.add("While you hold " + b.count() + " or more " + SetName.title(b.tag()) + " relics"));
        if (m.stackLimit() > 1) out.add("Stacks up to " + m.stackLimit() + " times");
        if (!m.requires().isEmpty()) out.add("Needs " + and(m.requires().stream().map(ModifierFacts::name).toList()));
        if (!m.excludes().isEmpty()) out.add("Can't be taken with " + or(m.excludes().stream().map(ModifierFacts::name).toList()));
        if (m.relic() && !m.tags().isEmpty()) out.add(and(m.tags().stream().map(SetName::title).toList()) + (m.tags().size() == 1 ? " set" : " sets"));
        return List.copyOf(out);
    }

    /** Whether it pays a risk bonus: a challenge does, a relic or a set bonus does not. */
    public static boolean pays(ModifierDefinition m) { return !m.relic() && m.tagBonus().isEmpty(); }

    /** All of it for a page: {@code {tier, pay, facts:[{tone, icon, value, label}], notes:[..]}}. */
    public static JsonObject json(ModifierDefinition m) {
        JsonObject o = new JsonObject();
        o.addProperty("tier", m.relic() ? "Relic" : m.tagBonus().isPresent() ? "Set bonus" : SetName.title(m.risk().name().toLowerCase(Locale.ROOT)));
        o.addProperty("pay", pays(m) ? "+" + com.cobbletowers.reward.RiskReward.percentOf(m.risk()) + "%" : "");
        o.addProperty("theme", ModifierArt.theme(m));
        JsonArray facts = new JsonArray(), notes = new JsonArray();
        for (Fact f : of(m)) {
            JsonObject j = new JsonObject();
            j.addProperty("tone", f.tone());
            j.addProperty("icon", f.icon());
            j.addProperty("value", f.value());
            j.addProperty("label", f.label());
            facts.add(j);
        }
        notes(m).forEach(notes::add);
        o.add("facts", facts);
        o.add("notes", notes);
        return o;
    }

    /** Adds {@code fx} to everything in a page's message that stands for a modifier: draft cards, codex and run entries, the market's relics, a relic gained. */
    public static void attach(JsonElement data) {
        if (data == null || data.isJsonNull()) return;
        if (data.isJsonArray()) { data.getAsJsonArray().forEach(ModifierFacts::attach); return; }
        if (!data.isJsonObject()) return;
        JsonObject o = data.getAsJsonObject();
        for (var e : List.copyOf(o.entrySet())) if (e.getValue().isJsonArray() || e.getValue().isJsonObject()) attach(e.getValue());
        if (!o.has("lines") && !o.has("about")) return;
        ModifierDefinition m = named(string(o, "id"));
        if (m != null) o.add("fx", json(m));
    }

    /** The modifier an id stands for: its own, or the run page's "mod:id", "relic:id:2" and "bonus:id". */
    static ModifierDefinition named(String id) {
        String at = id.replaceFirst("^(mod|relic|bonus):(?=[a-z0-9_.-]+:)", "");
        if (id.startsWith("relic:")) at = at.replaceFirst(":\\d+$", "");
        ResourceLocation key = at.indexOf(':') < 0 ? null : ResourceLocation.tryParse(at);
        return key == null ? null : TowerDefinitionRegistry.content().modifiers().get(key);
    }

    // ---- words

    private static final class SetName {
        static String title(String id) {
            StringBuilder b = new StringBuilder();
            for (String w : id.split("[_ ]+")) if (!w.isEmpty()) b.append(b.isEmpty() ? "" : " ").append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
            return b.toString();
        }
    }

    private static String name(ResourceLocation id) {
        ModifierDefinition m = TowerDefinitionRegistry.content().modifiers().get(id);
        return m == null ? SetName.title(id.getPath()) : m.displayName();
    }

    private static String fieldName(String id) {
        return switch (id.toLowerCase(Locale.ROOT)) {
            case "raindance" -> "Rain"; case "sunnyday" -> "Harsh sun"; case "sandstorm" -> "Sandstorm"; case "hail" -> "Hail"; case "snowscape" -> "Snow";
            case "electricterrain" -> "Electric Terrain"; case "grassyterrain" -> "Grassy Terrain"; case "mistyterrain" -> "Misty Terrain"; case "psychicterrain" -> "Psychic Terrain";
            default -> SetName.title(id);
        };
    }

    private static String icon(String of) {
        return switch (of.toLowerCase(Locale.ROOT)) {
            case "fire", "sunnyday" -> "fire"; case "water", "raindance" -> "drop"; case "grass", "grassyterrain" -> "leaf"; case "electric", "electricterrain" -> "bolt";
            case "sandstorm", "hail", "snowscape" -> "wind"; case "mistyterrain", "psychicterrain" -> "star"; default -> "sword";
        };
    }

    private static final java.util.regex.Pattern FIRST = java.util.regex.Pattern.compile("for the first \\d+ turns?");

    /** An effect a later one takes back says how long it lasts only in its own words. */
    private static String first(JsonObject op) {
        var m = FIRST.matcher(string(op, "text"));
        return m.find() ? " " + m.group() : "";
    }

    private static String percent(int of100) { return signed(of100 - 100) + "%"; }
    private static String signed(int n) { return (n > 0 ? "+" : "") + n; }
    private static String and(List<String> w) { return join(w, " and "); }
    private static String or(List<String> w) { return join(w, " or "); }
    private static String join(List<String> w, String last) {
        return w.size() < 2 ? String.join("", w) : String.join(", ", w.subList(0, w.size() - 1)) + last + w.get(w.size() - 1);
    }
    private static String string(JsonObject o, String k) { JsonElement v = o.get(k); return v != null && v.isJsonPrimitive() ? v.getAsString() : ""; }
    private static int integer(JsonObject o, String k) {
        JsonElement v = o.get(k);
        return v != null && v.isJsonPrimitive() && v.getAsJsonPrimitive().isNumber() ? v.getAsInt() : 0;
    }
}
