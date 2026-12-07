package com.cobbletowers.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

/** Today's completion count survives a save and load; another day starts at nothing. */
class TowerDailyCompletionStoreTest {

    @Test
    void todaysCountSurvivesASaveAndLoad() {
        TowerDailyCompletionStore store = new TowerDailyCompletionStore();
        UUID player = new UUID(5, 1);
        assertEquals(1, store.record(player, "2026-10-05"));
        assertEquals(2, store.record(player, "2026-10-05"));

        TowerDailyCompletionStore restored = TowerDailyCompletionStore.load(store.save(new CompoundTag(), null), null);
        assertEquals(2, restored.countOn(player, "2026-10-05"));
        assertEquals(0, restored.countOn(player, "2026-10-06"));
        assertEquals(3, restored.record(player, "2026-10-05"), "counting carries on after a load");
        assertEquals(1, restored.record(player, "2026-10-06"));
        assertEquals(0, restored.countOn(player, "2026-10-05"), "only the current day is kept");
    }
}
