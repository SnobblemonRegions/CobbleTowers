package com.cobbletowers.definition;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Floor rules: the shipped ones, and how they are dealt to floors. */
class FloorTwistTest {

    private static BossPoolDefinition shipped(String tower, String half) throws Exception {
        String path = "/data/cobbletowers/cobbletowers/boss_pools/" + tower + "/" + half + ".json";
        try (InputStream in = FloorTwistTest.class.getResourceAsStream(path)) {
            assertNotNull(in, path);
            JsonObject root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            return BossPoolDefinition.fromJson(ResourceLocation.fromNamespaceAndPath("cobbletowers", tower + "/" + half), root);
        }
    }

    @Test
    @DisplayName("every year-round pool has ten bosses or more and five floor rules, none dealt twice in a cycle")
    void shippedPools() throws Exception {
        for (String tower : List.of("neutral", "rootvale", "tideforge", "duskvale")) {
            for (String half : List.of("early", "late")) {
                BossPoolDefinition pool = shipped(tower, half);
                assertTrue(pool.entries().size() >= 10, pool.id() + " has " + pool.entries().size() + " bosses");
                assertEquals(5, pool.twists().size(), pool.id().toString());
                int first = half.equals("early") ? 1 : 6;
                for (long seed = 0; seed < 200; seed++) {
                    Set<String> dealt = new HashSet<>();
                    for (int floor = first; floor < first + 4; floor++) {
                        dealt.add(FloorTwist.forFloor(pool.twists(), seed, 1, floor, false).orElseThrow().id());
                    }
                    assertEquals(4, dealt.size(), pool.id() + " repeats a rule within a cycle at seed " + seed);
                }
            }
        }
    }

    @Test
    @DisplayName("the same run and floor always get the same rule, and seeds differ")
    void deterministic() throws Exception {
        List<FloorTwist> twists = shipped("rootvale", "early").twists();
        Set<String> seen = new HashSet<>();
        for (long seed = 0; seed < 100; seed++) {
            Optional<FloorTwist> first = FloorTwist.forFloor(twists, seed, 0, 3, false);
            assertEquals(first.orElseThrow().id(), FloorTwist.forFloor(twists, seed, 0, 3, false).orElseThrow().id());
            seen.add(first.get().id());
        }
        assertEquals(5, seen.size(), "every rule can come up");
    }

    @Test
    @DisplayName("floor 1 of the first cycle is plain, and a drafted weather or terrain is not replaced")
    void exceptions() throws Exception {
        List<FloorTwist> twists = shipped("tideforge", "early").twists();
        for (long seed = 0; seed < 50; seed++) {
            assertTrue(FloorTwist.forFloor(twists, seed, 0, 1, false).isEmpty());
            assertTrue(FloorTwist.forFloor(twists, seed, 1, 1, false).isPresent(), "a later cycle's first floor has one");
            assertTrue(FloorTwist.forFloor(twists, seed, 0, 2, true).stream().noneMatch(FloorTwist::setsField));
        }
        assertTrue(FloorTwist.forFloor(List.of(), 1, 1, 2, false).isEmpty());
    }

    @Test
    @DisplayName("a rule with an operation the game does not know refuses its pool")
    void refusesBadOps() {
        String pool = "{\"schema_version\":1,\"entries\":[{\"definition\":\"a:b\"}],\"twists\":[{\"id\":\"x\",\"name\":\"X\",\"text\":\"x\",\"ops\":[%s]}]}";
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("cobbletowers", "p");
        assertEquals(1, BossPoolDefinition.fromJson(id, JsonParser.parseString(pool.formatted("{\"op\":\"cure\",\"side\":\"foe\"}")).getAsJsonObject()).twists().size());
        assertThrows(IllegalArgumentException.class, () -> BossPoolDefinition.fromJson(id, JsonParser.parseString(pool.formatted("{\"op\":\"nope\"}")).getAsJsonObject()));
        assertThrows(IllegalArgumentException.class, () -> BossPoolDefinition.fromJson(id, JsonParser.parseString(pool.formatted("")).getAsJsonObject()));
    }
}
