package com.cobbletowers.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

/** Keys held for a player survive a save and load, and are handed back once. */
class TowerKeyHoldStoreTest {

    @Test
    void heldKeysSurviveASaveAndLoadAndAreTakenOnce() {
        TowerKeyHoldStore store = new TowerKeyHoldStore();
        UUID a = new UUID(4, 1);
        UUID b = new UUID(4, 2);
        store.add(a, 2);
        store.add(a, 3);
        store.add(b, 1);

        TowerKeyHoldStore restored = TowerKeyHoldStore.load(store.save(new CompoundTag(), null), null);
        assertEquals(5, restored.take(a));
        assertEquals(0, restored.take(a), "handed back once");
        assertEquals(1, restored.take(b));
        assertEquals(0, restored.take(new UUID(9, 9)));
    }
}
