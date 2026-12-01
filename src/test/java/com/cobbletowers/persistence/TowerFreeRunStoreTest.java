package com.cobbletowers.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Optional;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

/** The day each player last used a free run survives a save and load. */
class TowerFreeRunStoreTest {

    @Test
    void lastFreeDaySurvivesASaveAndLoad() {
        TowerFreeRunStore store = new TowerFreeRunStore();
        UUID a = new UUID(6, 1);
        UUID b = new UUID(6, 2);
        store.markUsed(a, "2026-10-05");
        store.markUsed(b, "2026-10-04");
        store.markUsed(b, "2026-10-05");

        TowerFreeRunStore restored = TowerFreeRunStore.load(store.save(new CompoundTag(), null), null);
        assertEquals(Optional.of("2026-10-05"), restored.lastFreeDay(a));
        assertEquals(Optional.of("2026-10-05"), restored.lastFreeDay(b));
        assertEquals(Optional.empty(), restored.lastFreeDay(new UUID(9, 9)));
        restored.unmark(a, "2026-10-04");
        assertEquals(Optional.of("2026-10-05"), restored.lastFreeDay(a), "unmarking another day changes nothing");
        restored.unmark(a, "2026-10-05");
        assertEquals(Optional.empty(), restored.lastFreeDay(a));
    }
}
