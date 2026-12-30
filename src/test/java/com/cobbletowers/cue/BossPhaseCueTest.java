package com.cobbletowers.cue;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cobbletowers.definition.MilestoneDefinition;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The year-round milestone bosses' phases (P58) and the callout each one raises. */
class BossPhaseCueTest {

    private static List<MilestoneDefinition> shipped() throws Exception {
        List<MilestoneDefinition> out = new ArrayList<>();
        for (String tower : List.of("neutral", "rootvale", "tideforge", "duskvale")) {
            for (String file : List.of("boss_05", "champion_10")) {
                String path = "/data/cobbletowers/cobbletowers/milestones/" + tower + "/" + file + ".json";
                try (InputStream in = BossPhaseCueTest.class.getResourceAsStream(path)) {
                    assertNotNull(in, path);
                    JsonObject root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                    out.add(MilestoneDefinition.fromJson(ResourceLocation.fromNamespaceAndPath("cobbletowers", tower + "/" + file), root));
                }
            }
        }
        return out;
    }

    @Test
    @DisplayName("all eight year-round milestone bosses have two phases, each with its own announcement, and lose no effect to validation")
    void everyBossHasPhases() throws Exception {
        List<MilestoneDefinition> milestones = shipped();
        assertEquals(8, milestones.size());
        Set<String> announcements = new HashSet<>();
        for (MilestoneDefinition milestone : milestones) {
            assertEquals(2, milestone.phases().size(), milestone.id().toString());
            for (JsonElement element : milestone.phases()) {
                JsonObject phase = element.getAsJsonObject();
                assertTrue(phase.getAsJsonArray("do").size() >= 2, milestone.id() + ": a strength and a cost");
                assertTrue(announcements.add(phase.get("announce").getAsString()), "two phases share an announcement");
            }
        }
    }

    @Test
    @DisplayName("an announcement names its phase; any other battle note raises no callout")
    void findsThePhase() throws Exception {
        List<MilestoneDefinition> milestones = shipped();
        for (MilestoneDefinition milestone : milestones) {
            for (JsonElement element : milestone.phases()) {
                JsonObject phase = element.getAsJsonObject();
                assertEquals(Optional.of(phase.get("name").getAsString()),
                        BossPhaseCue.phaseName(milestones, phase.get("announce").getAsString()));
            }
        }
        assertEquals(Optional.empty(), BossPhaseCue.phaseName(milestones, "Tower effects are in play."));
        assertEquals(Optional.empty(), BossPhaseCue.phaseName(milestones, ""));
        assertEquals(Optional.empty(), BossPhaseCue.phaseName(milestones, null));
    }
}
