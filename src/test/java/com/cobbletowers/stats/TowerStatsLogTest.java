package com.cobbletowers.stats;

import static org.junit.jupiter.api.Assertions.*;

import com.cobbletowers.events.TowerEvent;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.snobble.stats.StatsConfig;
import com.snobble.stats.StatsSink;
import com.snobble.stats.StatsSnapshot;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TowerStatsLogTest {

    @TempDir Path world;
    private static final UUID RUN = UUID.fromString("00000000-0000-0000-0000-0000000000aa");
    private static final UUID ALEX = UUID.fromString("00000000-0000-0000-0000-00000000a1ec");
    private static final UUID SAM = UUID.fromString("00000000-0000-0000-0000-000000000005");
    private static final ResourceLocation TOWER = ResourceLocation.fromNamespaceAndPath("cobbletowers", "halloween");

    private StatsSink sink;

    private StatsSink open() {
        sink = StatsSink.open("cobbletowers", world, new StatsConfig(true, 90, 300, 1000, 128, Set.of()), System::currentTimeMillis);
        TowerStatsLog.useForTest(sink);
        return sink;
    }

    @AfterEach
    void tearDown() {
        TowerStatsLog.useForTest(StatsSink.inert("cobbletowers"));
        if (sink != null) sink.close();
    }

    @Test
    void aFloorsTurnsBattlesAndFaintsAreWrittenWithItsClear() throws Exception {
        open();
        TowerStatsLog.beginFloor(RUN, 4);
        TowerStatsLog.battleEnded(RUN, List.of(ALEX, SAM), 7, true);
        TowerStatsLog.battleEnded(RUN, List.of(ALEX, SAM), 5, true);
        TowerStatsLog.ownFainted(RUN, ALEX, "pikachu");
        TowerStatsLog.onTowerEvent(new TowerEvent.FloorCleared(RUN, List.of(ALEX, SAM), TOWER, 4, 61_000L, false, false));
        assertNull(TowerStatsLog.floorOf(RUN), "the floor's figures are forgotten once written");

        StatsSnapshot alex = sink.read(ALEX).get(5, TimeUnit.SECONDS);
        assertEquals(12, alex.get("floors.turns"));
        assertEquals(1, alex.get("floors.cleared"));
        assertEquals(61_000, alex.get("floors.fastest_ms"));
        assertEquals(4, alex.get("floors.highest_cleared.cobbletowers_halloween"));
        assertEquals(2, alex.get("battles.won"));
        assertEquals(1, alex.get("battles.own_fainted"));
        assertEquals(0, sink.read(SAM).get(5, TimeUnit.SECONDS).get("battles.own_fainted"));
        sink.close();

        JsonObject clear = Files.readAllLines(world.resolve("cobbletowers").resolve(Files.list(world.resolve("cobbletowers"))
                        .filter(f -> f.getFileName().toString().endsWith(".jsonl")).findFirst().orElseThrow().getFileName()))
                .stream().map(l -> JsonParser.parseString(l).getAsJsonObject())
                .filter(o -> o.get("type").getAsString().equals("floor_clear")).findFirst().orElseThrow();
        assertEquals(12, clear.get("turns").getAsInt());
        assertEquals(2, clear.get("battles").getAsInt());
        assertEquals(1, clear.get("faints").getAsInt());
    }

    @Test
    void aClearForAnotherFloorDoesNotTakeTheseFigures() throws Exception {
        open();
        TowerStatsLog.beginFloor(RUN, 2);
        TowerStatsLog.battleEnded(RUN, List.of(ALEX), 9, true);
        TowerStatsLog.onTowerEvent(new TowerEvent.FloorCleared(RUN, List.of(ALEX), TOWER, 3, 1_000L, true, true));
        assertEquals(0, sink.read(ALEX).get(5, TimeUnit.SECONDS).get("floors.turns"));
    }
}
