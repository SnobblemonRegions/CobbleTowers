package com.cobbletowers.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

/** What each run drew, by floor and ordinal, survives a save and load. */
class TowerDrawLogStoreTest {

    @Test
    void drawsSurviveASaveAndLoad() {
        TowerDrawLogStore store = new TowerDrawLogStore();
        UUID run = new UUID(8, 1);
        UUID other = new UUID(8, 2);
        store.record(run, 1, 0, "pikachu");
        store.record(run, 1, 1, "eevee");
        store.record(run, 2, 0, "snorlax");
        store.record(other, 1, 0, "mew");

        TowerDrawLogStore restored = TowerDrawLogStore.load(store.save(new CompoundTag(), null), null);
        assertEquals(Set.of("pikachu", "eevee", "snorlax"), restored.seenBefore(run, 3, 0));
        assertEquals(Set.of("pikachu"), restored.seenBefore(run, 1, 1), "only what came before");
        assertEquals(Set.of("pikachu", "eevee"), restored.seenBefore(run, 2, 0));
        assertEquals(Set.of("mew"), restored.seenBefore(other, 2, 0));
        assertEquals(Set.of(), restored.seenBefore(new UUID(9, 9), 5, 0));
    }
}
