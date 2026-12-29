package com.cobbletowers.persistence;

import static org.junit.jupiter.api.Assertions.*;

import com.cobbletowers.TestRuns;
import com.cobbletowers.api.tower.RunState;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;

/** Finished runs live in a file of their own, and a world whose one file still holds them loads as it did. */
class FinishedRunStoreTest {

    private static final UUID LIVE = new UUID(1, 1), OVER = new UUID(2, 2);
    private static final long DAY = 24L * 60 * 60 * 1000;

    private static int count(CompoundTag tag) {
        return tag.getList("runs", Tag.TAG_COMPOUND).size();
    }

    @Test
    void aRunMovesOutOfTheHotFileWhenItIsOver() {
        TowerRunStore store = new TowerRunStore();
        FinishedRunStore finished = new FinishedRunStore();
        store.attach(finished);
        store.put(TestRuns.fresh(LIVE));
        store.put(TestRuns.at(OVER, RunState.INTERMISSION, TestRuns.NOW));
        assertEquals(2, count(store.save(new CompoundTag(), null)));
        assertFalse(finished.isDirty());

        store.put(TestRuns.at(OVER, RunState.COMPLETED, TestRuns.NOW + 1));
        assertEquals(1, count(store.save(new CompoundTag(), null)));
        assertTrue(finished.isDirty() && store.isDirty(), "both files go in the same checkpoint");
        assertEquals(1, count(finished.unchanging().get()));
        assertEquals(RunState.COMPLETED, store.get(OVER).state());
        assertEquals(2, store.runs().size());
    }

    @Test
    void anOldFileIsSplitOnce() {
        CompoundTag old = TowerRunStore.write(new CompoundTag(), java.util.List.of(TestRuns.fresh(LIVE), TestRuns.at(OVER, RunState.COMPLETED, TestRuns.NOW)));
        TowerRunStore store = TowerRunStore.load(old, null);
        FinishedRunStore finished = new FinishedRunStore();
        store.attach(finished);
        assertEquals(java.util.Set.of(LIVE), store.runsHere());
        assertEquals(java.util.Set.of(OVER), finished.runs.keySet());
        assertTrue(store.isDirty() && finished.isDirty());
        FinishedRunStore again = FinishedRunStore.load(finished.save(new CompoundTag(), null), null);
        assertEquals(store.get(OVER), again.runs.get(OVER));
    }

    @Test
    void theLaterRecordWinsIfBothFilesHaveOne() {
        TowerRunStore store = TowerRunStore.load(TowerRunStore.write(new CompoundTag(),
                java.util.List.of(TestRuns.at(OVER, RunState.COMPLETED, TestRuns.NOW))), null);
        FinishedRunStore finished = new FinishedRunStore();
        finished.runs.put(OVER, TestRuns.at(OVER, RunState.COMPLETED, TestRuns.NOW + 5));
        store.attach(finished);
        assertEquals(TestRuns.NOW + 5, store.get(OVER).updatedAt());
        assertEquals(1, store.runs().size());
    }

    @Test
    void aWeekLaterItIsGone() {
        TowerRunStore store = new TowerRunStore();
        FinishedRunStore finished = new FinishedRunStore();
        store.attach(finished);
        store.put(TestRuns.at(OVER, RunState.COMPLETED, TestRuns.NOW));
        store.put(TestRuns.fresh(LIVE));
        store.setDirty(false);
        finished.setDirty(false);
        assertEquals(0, store.retireOldRuns(TestRuns.NOW + 6 * DAY));
        assertFalse(finished.isDirty());
        assertEquals(1, store.retireOldRuns(TestRuns.NOW + 8 * DAY));
        assertTrue(finished.isDirty());
        assertFalse(store.isDirty(), "the runs being played are not rewritten for it");
        assertNull(store.get(OVER));
        assertNotNull(store.get(LIVE));
    }
}
