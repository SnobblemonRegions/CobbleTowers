package com.cobbletowers.season.fallenstar;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

/** The building's file against the places the mod uses in it. */
class ObservatoryPlanTest {

    private static final HubPlan PLAN = HubPlan.load();

    private static BlockPlan design() throws IOException {
        return BlockPlan.read(ObservatoryPlanTest.class.getResourceAsStream("/data/cobbletowers/structure/fallen_star_observatory.nbt"));
    }

    private static Map<List<Integer>, String> cells() throws IOException {
        BlockPlan p = design();
        Map<List<Integer>, String> out = new HashMap<>();
        for (int i = 0; i < p.count(); i++) {
            out.put(List.of(PLAN.at()[0] + p.x(i), PLAN.at()[1] + p.y(i), PLAN.at()[2] + p.z(i)), p.palette().get(p.state(i)).getString("Name").replace("minecraft:", ""));
        }
        return out;
    }

    @Test
    void everyLampsBlocksAreTheDarkOnes() throws IOException {
        var cells = cells();
        assertEquals(6, PLAN.lamps().size());
        for (HubPlan.Lamp l : PLAN.lamps()) {
            int x = l.core()[0], y = l.core()[1], z = l.core()[2];
            for (int up = 0; up < 2; up++) {
                assertEquals("air", cells.get(List.of(x, y + up, z)), "lamp " + l.n());
                for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                    assertEquals("gray_stained_glass", cells.get(List.of(x + d[0], y + up, z + d[1])), "lamp " + l.n());
                }
            }
            assertEquals("lightning_rod", cells.get(List.of(x, y + 3, z)));
            assertEquals("coal_block", cells.get(List.of(l.roof()[0], l.roof()[1], l.roof()[2])));
            assertEquals("gray_stained_glass", cells.get(List.of(l.roof()[0], l.roof()[1] + 1, l.roof()[2])));
        }
    }

    @Test
    void peopleHaveRoomWhereTheModSendsThem() throws IOException {
        var cells = cells();
        Map<String, double[]> feet = Map.of("tamsin", PLAN.tamsin(), "telescope", PLAN.telescope(), "bench", PLAN.bench(), "crater", PLAN.craterMiddle(), "door", PLAN.door());
        feet.forEach((name, p) -> {
            int x = (int) Math.floor(p[0]), y = (int) p[1], z = (int) Math.floor(p[2]);
            for (int up = 0; up < 2; up++) {
                String in = cells.getOrDefault(List.of(x, y + up, z), "air");
                assertTrue(in.equals("air") || in.equals("light") || in.endsWith("carpet") || in.endsWith("slab"), name + " stands in " + in);
            }
            assertFalse(cells.getOrDefault(List.of(x, y - 1, z), "outside").equals("air"), name + " has no floor");
        });
        assertEquals("air", cells.get(List.of(PLAN.atlas()[0], PLAN.atlas()[1], PLAN.atlas()[2])), "the Charting Atlas needs its place");
    }

    @Test
    void everyGateHasItsLanternInTheHubItself() throws IOException {
        BlockPlan hub = BlockPlan.read(ObservatoryPlanTest.class.getResourceAsStream("/data/cobbletowers/structure/tower_hub.nbt"));
        java.util.Set<List<Integer>> lanterns = new java.util.HashSet<>();
        for (int i = 0; i < hub.count(); i++) {
            if (hub.palette().get(hub.state(i)).getString("Name").equals("minecraft:lantern")) lanterns.add(List.of(hub.x(i), hub.y(i), hub.z(i)));
        }
        assertEquals(java.util.Set.of("neutral", "tideforge", "duskvale", "rootvale"), PLAN.lanterns().keySet());
        PLAN.lanterns().forEach((tower, l) -> assertTrue(lanterns.contains(List.of(l[0], l[1], l[2])), tower));
    }

    @Test
    void theFinalesPlacesAreApart() {
        var t = PLAN.treats();
        assertTrue(t.sparks().size() >= 40 && t.paper().size() >= 20);
        for (double[] s : t.sparks()) {
            assertTrue(Math.hypot(s[0] - t.fire()[0], s[2] - t.fire()[2]) > 4, "a spark in the fire");
            assertEquals(48.0, s[1], "on the plaza's floor");
        }
        assertTrue(t.home()[1] > PLAN.centre()[1] + 10 && t.beam()[1] > t.home()[1]);
    }

    @Test
    void everyModelIsInTheJar() throws IOException {
        for (String name : StarModels.names()) assertNotNull(HubPlan.class.getResource("/assets/cobbletowers/models/fallen_star/" + name + ".json"), name);
        for (var list : List.of(PLAN.mushrooms(), PLAN.drifts(), PLAN.icicles())) for (var p : list) assertTrue(StarModels.names().contains(p.model()), p.model());
        for (CometLook look : CometLook.values()) assertTrue(look == CometLook.HIDDEN || StarModels.LETTERS.contains(look.model()));
        String font = new String(HubPlan.class.getResourceAsStream("/assets/cobbletowers/font/fallen_star.json").readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        int at = -1;
        for (String name : StarModels.LETTERS) assertTrue((at = font.indexOf("/" + name + ".png", at + 1)) > 0, name + " is missing in the font, or not in the order of its letter");
    }

    /** The pictures of the Keepers may never be in the pack: nothing in it may even carry their names. */
    @Test
    void noKeeperIsNamed() throws IOException {
        for (String name : StarModels.names()) {
            String text = new String(HubPlan.class.getResourceAsStream("/assets/cobbletowers/models/fallen_star/" + name + ".json").readAllBytes());
            for (String keeper : new String[] {"mycelune", "rimewyrm", "anvilox", "pharolume", "chronubis", "orrowl"}) assertFalse(text.contains(keeper), name);
        }
    }

    @Test
    void cellsAreSetChunkByChunkAndWhatHangsComesLast() throws IOException {
        BlockPlan p = design();
        boolean[] loose = new boolean[p.palette().size()];
        for (int i = 0; i < loose.length; i++) {
            String n = p.palette().get(i).getString("Name");
            loose[i] = n.endsWith("lantern") || n.endsWith("chain");
        }
        int[] order = p.order(-13, 1000, loose);
        assertEquals(p.count(), java.util.Arrays.stream(order).distinct().count());
        java.util.Set<Long> done = new java.util.HashSet<>();
        long chunk = Long.MIN_VALUE;
        boolean hanging = false;
        for (int i : order) {
            long c = ((long) ((-13 + p.x(i)) >> 4) << 32) | (((1000 + p.z(i)) >> 4) & 0xffffffffL);
            if (c != chunk) {
                assertTrue(done.add(c), "a chunk is visited once");
                chunk = c;
                hanging = false;
            }
            if (loose[p.state(i)]) hanging = true;
            else assertFalse(hanging, "a lantern was set before the block it hangs on");
        }
    }

    @Test
    void aBackupReadsBackAsItWas() throws IOException {
        CompoundTag stone = new CompoundTag(), chest = new CompoundTag(), inside = new CompoundTag();
        stone.putString("Name", "minecraft:stone");
        chest.putString("Name", "minecraft:chest");
        inside.putString("CustomName", "mine");
        BlockPlan old = new BlockPlan(List.of(stone, chest), new int[] {1, 2, 3, 0, 4, 5, 6, 1}, Map.of(1, inside));
        BlockPlan back = BlockPlan.parse(old.write(new int[] {7, 7, 7}, 3955));
        assertEquals(2, back.count());
        assertArrayEquals(new int[] {4, 5, 6, 1}, new int[] {back.x(1), back.y(1), back.z(1), back.state(1)});
        assertEquals("mine", back.data(1).getString("CustomName"));
        assertEquals(null, back.data(0));
    }

    /** A name or property the game does not know would silently become air. */
    @Test
    void theGameKnowsEveryBlock() throws IOException {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        BlockPlan p = design();
        for (CompoundTag saved : p.palette()) {
            var state = net.minecraft.nbt.NbtUtils.readBlockState(net.minecraft.core.registries.BuiltInRegistries.BLOCK.asLookup(), saved);
            assertEquals(saved.getString("Name"), net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString());
            CompoundTag want = saved.getCompound("Properties"), got = net.minecraft.nbt.NbtUtils.writeBlockState(state).getCompound("Properties");
            for (String key : want.getAllKeys()) assertEquals(want.getString(key), got.getString(key), saved.toString());
        }
        for (HubPlan.Lamp lamp : PLAN.lamps()) assertEquals(12, LampBlocks.of(lamp).stream().map(LampBlocks.Swap::at).distinct().count());
    }
}
