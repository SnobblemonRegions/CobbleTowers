package com.cobbletowers.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Optional;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

/** Contract progress and rerolls survive a save and load. */
class TowerContractStoreTest {

    @Test
    void slotsAndRerollsSurviveASaveAndLoad() {
        TowerContractStore store = new TowerContractStore();
        UUID player = new UUID(3, 1);
        TowerContractStore.Progress first = new TowerContractStore.Progress("cobbletowers:clear_floors", 4, false);
        TowerContractStore.Progress second = new TowerContractStore.Progress("cobbletowers:win_boss", 1, true);
        store.set(player, "daily:2026-10-05:0", first);
        store.set(player, "weekly:2026-41:2", second);
        store.markReroll(player, "daily:2026-10-05", 1);

        TowerContractStore restored = TowerContractStore.load(store.save(new CompoundTag(), null), null);
        assertEquals(Optional.of(first), restored.progressOf(player, "daily:2026-10-05:0"));
        assertEquals(Optional.of(second), restored.progressOf(player, "weekly:2026-41:2"));
        assertEquals(Optional.empty(), restored.progressOf(player, "daily:2026-10-05:1"));
        assertEquals(1, restored.rerolledSlot(player, "daily:2026-10-05"));
        assertEquals(-1, restored.rerolledSlot(player, "weekly:2026-41"));
        assertEquals(-1, restored.rerolledSlot(new UUID(9, 9), "daily:2026-10-05"));
    }

    @Test
    void pruningAfterALoadDropsOnlyStalePeriods() {
        TowerContractStore store = new TowerContractStore();
        UUID player = new UUID(3, 2);
        store.set(player, "daily:2026-10-04:0", new TowerContractStore.Progress("a", 1, false));
        store.set(player, "daily:2026-10-05:0", new TowerContractStore.Progress("b", 2, false));
        store.markReroll(player, "daily:2026-10-04", 0);
        TowerContractStore restored = TowerContractStore.load(store.save(new CompoundTag(), null), null);
        restored.prune("daily:2026-10-04"::equals);
        assertEquals(Optional.empty(), restored.progressOf(player, "daily:2026-10-04:0"));
        assertEquals(-1, restored.rerolledSlot(player, "daily:2026-10-04"));
        assertEquals(Optional.of(new TowerContractStore.Progress("b", 2, false)), restored.progressOf(player, "daily:2026-10-05:0"));
    }
}
