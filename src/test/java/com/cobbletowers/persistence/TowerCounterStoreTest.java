package com.cobbletowers.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

/** The server-wide counters survive a save and load. */
class TowerCounterStoreTest {

    @Test
    void countsSurviveASaveAndLoad() {
        TowerCounterStore store = new TowerCounterStore();
        store.add("runs.started", 3);
        store.add("runs.started", 2);
        store.add("candy.paid", 5_000_000_000L);
        store.add("", 9);
        store.add("nothing", 0);

        TowerCounterStore restored = TowerCounterStore.load(store.save(new CompoundTag(), null), null);
        assertEquals(Map.of("runs.started", 5L, "candy.paid", 5_000_000_000L), restored.all());
        assertEquals(0, restored.count("nothing"));
    }

    @Test
    void theKeyCapHoldsAfterALoad() {
        TowerCounterStore store = new TowerCounterStore();
        for (int i = 0; i < TowerCounterStore.MAX_KEYS; i++) store.add("k" + i, 1);
        TowerCounterStore restored = TowerCounterStore.load(store.save(new CompoundTag(), null), null);
        restored.add("one.more", 1);
        assertEquals(0, restored.count("one.more"), "no new key past the cap");
        restored.add("k0", 1);
        assertEquals(2, restored.count("k0"), "an existing key still counts");
    }
}
