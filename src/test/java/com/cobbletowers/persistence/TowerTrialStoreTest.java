package com.cobbletowers.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cobbletowers.trial.StreakRules;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

/** Trial attempts, streaks and the quiet flag survive a save and load. */
class TowerTrialStoreTest {

    @Test
    void attemptsStreakAndQuietSurviveASaveAndLoad() {
        TowerTrialStore store = new TowerTrialStore();
        UUID player = new UUID(1, 1);
        UUID runA = new UUID(2, 1);
        UUID runB = new UUID(2, 2);
        assertTrue(store.recordLaunch(player, "daily:2026-10-05", runA));
        assertFalse(store.recordLaunch(player, "daily:2026-10-05", runB), "one attempt per instance");
        store.recordResult(player, "daily:2026-10-05", runA, 1234, 7);
        assertTrue(store.recordLaunch(player, "weekly:2026-41", runB));
        StreakRules.State streak = new StreakRules.State(20_366L, 4, 1, 9, 3);
        store.setStreak(player, streak);
        store.setQuiet(player, true);

        TowerTrialStore restored = TowerTrialStore.load(store.save(new CompoundTag(), null), null);
        assertEquals(Optional.of(new TowerTrialStore.Attempt("daily:2026-10-05", runA, true, 1234, 7)),
                restored.attemptOf(player, "daily:2026-10-05"));
        assertEquals(Optional.of(new TowerTrialStore.Attempt("weekly:2026-41", runB, false, 0, 0)),
                restored.attemptOf(player, "weekly:2026-41"));
        assertEquals(store.allAttempts(), restored.allAttempts(), "same attempts, same order");
        assertEquals(streak, restored.streakOf(player));
        assertTrue(restored.isQuiet(player));
        assertEquals(StreakRules.State.NEW, restored.streakOf(new UUID(9, 9)));
        assertFalse(restored.isQuiet(new UUID(9, 9)));
    }

    @Test
    void anEmptyStoreLoadsEmpty() {
        TowerTrialStore restored = TowerTrialStore.load(new TowerTrialStore().save(new CompoundTag(), null), null);
        assertEquals(0, restored.allAttempts().size());
    }
}
