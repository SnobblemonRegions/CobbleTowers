package com.cobbletowers.definition;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cobbletowers.modifier.ModifierEffects;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** P60, Tinselpeak: the Christmas Day champion swap, the floor weather, and the shipped tower's own files. */
class TinselpeakDefinitionsTest {

    private static final String DATA = "/data/cobbletowers/cobbletowers/";

    private static JsonObject shipped(String path) {
        var stream = Objects.requireNonNull(TinselpeakDefinitionsTest.class.getResourceAsStream(DATA + path), path);
        return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
    }

    private static long at(String instant) {
        return Instant.parse(instant).toEpochMilli();
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("cobbletowers", path);
    }

    @Test
    @DisplayName("the champion is Articuno except 24 to 26 Dec Eastern, when Santa Snorlax takes the floor")
    void christmasDayChampion() {
        MilestoneDefinition champion = MilestoneDefinition.fromJson(id("christmas/champion_10"), shipped("milestones/christmas/champion_10.json"));
        ResourceLocation articuno = ResourceLocation.parse("cobbleraids:christmas_articuno");
        ResourceLocation snorlax = ResourceLocation.parse("cobbleraids:christmas_snorlax");
        assertEquals(Optional.of(articuno), champion.raidDefinitionAt(at("2026-12-24T04:59:59Z")), "23 Dec, 11:59 PM Eastern");
        assertEquals(Optional.of(snorlax), champion.raidDefinitionAt(at("2026-12-24T05:00:00Z")), "24 Dec, midnight Eastern");
        assertEquals(Optional.of(snorlax), champion.raidDefinitionAt(at("2026-12-27T04:59:59Z")), "26 Dec, 11:59 PM Eastern");
        assertEquals(Optional.of(articuno), champion.raidDefinitionAt(at("2026-12-27T05:00:00Z")), "27 Dec, midnight Eastern");
        assertEquals(articuno, champion.raidDefinitionId().orElseThrow(), "the milestone's own boss is unchanged");
    }

    @Test
    @DisplayName("a milestone without seasonal bosses always fights its own")
    void noSeasonal() {
        MilestoneDefinition boss = MilestoneDefinition.fromJson(id("christmas/boss_05"), shipped("milestones/christmas/boss_05.json"));
        assertTrue(boss.seasonal().isEmpty());
        assertEquals(Optional.of(ResourceLocation.parse("cobbleraids:christmas_abomasnow")), boss.raidDefinitionAt(at("2026-12-25T12:00:00Z")));
    }

    @Test
    @DisplayName("a broken seasonal entry refuses the file instead of being skipped")
    void brokenSeasonal() {
        JsonObject root = JsonParser.parseString("{\"floor\":10,\"kind\":\"champion\",\"raid_definition\":\"cobbleraids:x\","
                + "\"seasonal\":[{\"raid_definition\":\"cobbleraids:y\",\"start\":\"2026-12-27T00:00:00Z\",\"end\":\"2026-12-24T00:00:00Z\"}]}").getAsJsonObject();
        assertThrows(IllegalArgumentException.class, () -> MilestoneDefinition.fromJson(id("bad"), root));
    }

    @Test
    @DisplayName("Snowfall: floors 7 to 10 open in snow, floors 1 to 6 in no weather of their own")
    void snowfallFloors() {
        for (int i = 1; i <= 10; i++) {
            String name = String.format("christmas/floor_%02d", i);
            FloorDefinition floor = FloorDefinition.fromJson(id(name), shipped("floors/" + name + ".json"));
            assertEquals(i >= 7 ? Optional.of("snow") : Optional.empty(), floor.weather(), name);
        }
    }

    @Test
    @DisplayName("a floor weather Showdown does not know is refused")
    void unknownWeather() {
        JsonObject root = JsonParser.parseString("{\"index\":1,\"weather\":\"snowscape\"}").getAsJsonObject();
        assertThrows(IllegalArgumentException.class, () -> FloorDefinition.fromJson(id("bad"), root));
    }

    @Test
    @DisplayName("the floor's weather fills an empty field, a drafted weather keeps the field")
    void floorWeatherYieldsToDraft() {
        assertEquals(Optional.of("snow"), ModifierEffects.NONE.withFloorWeather(Optional.of("snow")).weather());
        ModifierEffects rain = new ModifierEffects(0, 100, 100, List.of(), true, true, Optional.of("raindance"), Optional.empty(), 0);
        assertEquals(Optional.of("raindance"), rain.withFloorWeather(Optional.of("snow")).weather());
        assertTrue(ModifierEffects.NONE.withFloorWeather(Optional.of("snow")).changesBattleRules(), "so the adapter sends it to CobbleRaids");
    }

    @Test
    @DisplayName("Tinselpeak is open 18 Dec to the end of 3 Jan, Eastern")
    void window() {
        TowerDefinition tower = TowerDefinition.fromJson(id("christmas"), shipped("towers/christmas.json"));
        assertEquals("Tinselpeak", tower.displayName());
        assertTrue(!tower.isOpen(at("2026-12-18T04:59:59Z")) && tower.isOpen(at("2026-12-18T05:00:00Z")));
        assertTrue(tower.isOpen(at("2027-01-04T04:59:59Z")) && !tower.isOpen(at("2027-01-04T05:00:00Z")));
    }
}
