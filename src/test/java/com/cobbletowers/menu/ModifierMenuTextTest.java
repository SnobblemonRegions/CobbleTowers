package com.cobbletowers.menu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cobbletowers.TestRuns;
import com.cobbletowers.definition.ModifierDefinition;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ModifierMenuTextTest {

    private static List<String> lines(String effect) {
        return lines("enemy", effect);
    }

    private static List<String> lines(String type, String effect) {
        ModifierDefinition m = TestRuns.modifier("probe", type, effect, "\"risk\":\"moderate\"");
        return ModifierMenuText.lines(m);
    }

    private static boolean has(List<String> lines, String marker, String text) {
        return lines.stream().anyMatch(line -> line.startsWith(marker) && line.contains(text));
    }

    @Test
    @DisplayName("what helps the player is marked good and what hurts is marked bad")
    void directions() {
        List<String> lines = lines("\"boss_level_offset\":3,\"boss_health_percent\":80,\"reward_percent\":125,\"allow_items\":false,\"scouting_bonus\":1");
        assertTrue(has(lines, ModifierMenuText.BAD, "The champion stands 3 levels taller"), lines.toString());
        assertTrue(has(lines, ModifierMenuText.GOOD, "frail: only 80%"), lines.toString());
        assertTrue(has(lines, ModifierMenuText.GOOD, "Loot swells"), lines.toString());
        assertTrue(has(lines, ModifierMenuText.BAD, "No items in battle"), lines.toString());
        assertTrue(has(lines, ModifierMenuText.GOOD, "scouts see 1 floors"), lines.toString());
    }

    @Test
    @DisplayName("the opposite effect flips the colour")
    void flipped() {
        List<String> lines = lines("\"boss_level_offset\":-2,\"boss_health_percent\":150,\"reward_percent\":60");
        assertTrue(has(lines, ModifierMenuText.GOOD, "The champion is weakened by 2 levels"), lines.toString());
        assertTrue(has(lines, ModifierMenuText.BAD, "The boss endures: 150%"), lines.toString());
        assertTrue(has(lines, ModifierMenuText.BAD, "Loot shrinks"), lines.toString());
    }

    @Test
    @DisplayName("a mixed custom modifier says its benefit and its cost on separate lines")
    void mixed() {
        List<String> lines = lines("custom", "\"custom\":\"glass_cannon\"");
        assertTrue(has(lines, ModifierMenuText.GOOD, "40% more damage"), lines.toString());
        assertTrue(has(lines, ModifierMenuText.BAD, "60% HP"), lines.toString());
    }

    @Test
    @DisplayName("information that is neither is left unmarked, and the marker can be stripped")
    void neutralAndPlain() {
        List<String> lines = lines("field", "\"weather\":\"raindance\"");
        assertTrue(lines.stream().anyMatch(line -> line.startsWith("The sky turns")), lines.toString());
        assertEquals("Foes rise", ModifierMenuText.plain(ModifierMenuText.BAD + "Foes rise"));
        assertEquals("Plain", ModifierMenuText.plain("Plain"));
    }

    @Test
    @DisplayName("a phase, a heal, a cure and item suppression each read as a sentence, coloured by who it helps")
    void newerOps() {
        List<String> lines = lines("custom", "\"battle\":["
                + "{\"op\":\"phase\",\"side\":\"foe\",\"when\":{\"hp_below\":30},\"tone\":\"good\",\"do\":[{\"op\":\"damage\",\"side\":\"self\",\"percent\":130}]},"
                + "{\"op\":\"phase\",\"side\":\"self\",\"when\":{\"turn\":3},\"do\":[{\"op\":\"heal\",\"side\":\"self\",\"to_percent\":70},{\"op\":\"cure\",\"side\":\"self\"}]},"
                + "{\"op\":\"suppress_items\",\"side\":\"foe\"},"
                + "{\"op\":\"drain\",\"side\":\"self\",\"percent\":10},"
                + "{\"op\":\"resist\",\"side\":\"self\",\"percent\":75,\"text\":\"You take 25% less damage for the first 3 turns\"},"
                + "{\"op\":\"clear\",\"tag\":\"x\",\"text\":\"\"}]");
        assertTrue(has(lines, ModifierMenuText.GOOD, "When the opposing lead drops below 30% HP: your moves deal 30% more damage"), lines.toString());
        assertTrue(has(lines, ModifierMenuText.GOOD, "On turn 3: your lead recovers to 70% HP; your lead shakes off its stat drops"), lines.toString());
        assertTrue(has(lines, ModifierMenuText.GOOD, "The opposing side's held items do nothing"), lines.toString());
        assertTrue(has(lines, ModifierMenuText.GOOD, "Your moves heal you for 10% of the damage they deal"), lines.toString());
        assertTrue(has(lines, ModifierMenuText.GOOD, "for the first 3 turns"), lines.toString());
        assertTrue(lines.stream().noneMatch(line -> ModifierMenuText.plain(line).equals(".")), "an empty text says nothing: " + lines);
    }

    @Test
    @DisplayName("every shipped relic's battle effects are put in words, never the bare operation name")
    void shippedRelicsAreWorded() throws Exception {
        java.nio.file.Path folder = java.nio.file.Paths.get("src/main/resources/data/cobbletowers/cobbletowers/modifiers");
        java.util.Set<String> bare = java.util.Set.of("Drain", "Evs", "Heal", "Cure", "Phase", "Clear", "Suppress Items", "Suppress_items");
        int checked = 0;
        try (var files = java.nio.file.Files.list(folder)) {
            for (var file : files.filter(f -> f.toString().endsWith(".json")).toList()) {
                var json = com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(file)).getAsJsonObject();
                if (!json.has("effect") || !json.getAsJsonObject("effect").has("battle")) continue;
                for (var op : json.getAsJsonObject("effect").getAsJsonArray("battle")) {
                    String line = com.cobbletowers.armor.SetBonusDescriber.effectLine(op.getAsJsonObject());
                    assertTrue(!bare.contains(line), file.getFileName() + " shows a bare operation name: " + line);
                    checked++;
                }
            }
        }
        assertTrue(checked >= 30, "only " + checked + " operations found");
    }
}
