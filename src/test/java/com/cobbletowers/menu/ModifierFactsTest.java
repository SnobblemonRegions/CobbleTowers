package com.cobbletowers.menu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cobbletowers.definition.ModifierDefinition;
import com.cobbletowers.network.TowerFeatureState;
import com.cobbletowers.webgui.PayloadJson;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class ModifierFactsTest {
    private static final List<String> ICONS = List.of("level", "down", "heart", "loot", "coin", "stop", "eye", "sword", "shield", "drop", "fire", "leaf", "bolt", "wind",
            "star", "clock", "status");

    private static List<ModifierDefinition> all() throws Exception {
        List<ModifierDefinition> out = new ArrayList<>();
        try (Stream<Path> files = Files.list(Path.of("src/main/resources/data/cobbletowers/cobbletowers/modifiers"))) {
            for (Path f : files.filter(p -> p.toString().endsWith(".json")).sorted().toList()) try (Reader r = Files.newBufferedReader(f)) {
                out.add(ModifierDefinition.fromJson(ResourceLocation.fromNamespaceAndPath("cobbletowers", f.getFileName().toString().replace(".json", "")),
                        JsonParser.parseReader(r).getAsJsonObject()));
            }
        }
        return out;
    }

    private static List<String> of(String id) throws Exception {
        return ModifierFacts.of(all().stream().filter(m -> m.id().getPath().equals(id)).findFirst().orElseThrow()).stream().map(f -> f.tone() + " " + f.text()).toList();
    }

    @Test
    void everyModifierSaysWhatItDoes() throws Exception {
        for (ModifierDefinition m : all()) {
            var facts = ModifierFacts.of(m);
            System.out.println("FACT " + m.displayName() + " | " + String.join(" ; ", facts.stream().map(f -> f.tone().charAt(0) + " " + f.icon() + " [" + f.value() + "] " + f.label()).toList())
                    + " | " + ModifierFacts.notes(m));
            assertFalse(facts.isEmpty(), m.id() + " says nothing");
            assertTrue(facts.size() <= 4, m.id() + " needs " + facts.size() + " tiles; the pages have room for 4");
            for (var f : facts) {
                assertTrue(ICONS.contains(f.icon()), m.id() + ": no picture for " + f.icon());
                assertFalse(f.value().isEmpty(), m.id() + ": no number for " + f.label());
            }
        }
    }

    @Test
    void readsAsWritten() throws Exception {
        assertEquals(List.of("bad +3 boss levels", "bad +75% boss health"), of("colossus"));
        assertEquals(List.of("good 20% of damage heals you", "bad -30% health at the start"), of("blood_pact"));
        assertEquals(List.of("good Turn 4 +1 Attack, Sp. Atk and Speed"), of("clockwork_heart"));
        assertEquals(List.of("good -25% damage you take for the first 3 turns"), of("oaken_buckler"));
        assertEquals(List.of("good Below 30% foe health: +30% your damage"), of("executioners_mark"));
        assertEquals(List.of("bad +5 boss levels", "bad Below 50% foe health: +1 Attack, Sp. Atk and Speed, -20% damage taken"), of("double_trouble"));
        assertEquals(List.of("good Turn 3 heal to 70% health, clear stat drops"), of("spring_flask"));
        assertEquals(List.of("good Below 25% health: heal to 60% health"), of("ember_of_rebirth"));
    }

    /** A page message over 32,000 characters is dropped whole: both codexes must stay clear of it with their effects added. */
    @Test
    void theCodexStillFitsInOneMessage() throws Exception {
        for (boolean relics : new boolean[]{true, false}) {
            List<TowerFeatureState.Entry> entries = new ArrayList<>();
            int extra = 0;
            for (ModifierDefinition m : all()) {
                if (relics != (m.relic() || m.tagBonus().isPresent())) continue;
                entries.add(new TowerFeatureState.Entry(m.id().toString(), m.displayName(), ModifierMenuText.lines(m), List.of()));
                extra += ModifierFacts.json(m).toString().length() + 6;
            }
            int size = extra + PayloadJson.envelope(new TowerFeatureState(1, relics ? "relics" : "modifiers", "Codex", entries, List.of(), "")).toString().length();
            System.out.println("FACT size " + relics + " " + size);
            assertTrue(size < 30_000, "codex with its effects is " + size + " characters");
        }
    }
}
