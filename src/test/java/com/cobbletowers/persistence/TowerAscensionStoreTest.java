package com.cobbletowers.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** Each player's best Ascension per tower survives a save and load, and only ever rises. */
class TowerAscensionStoreTest {

    private static final ResourceLocation NEUTRAL = ResourceLocation.fromNamespaceAndPath("cobbletowers", "neutral");
    private static final ResourceLocation TIDEFORGE = ResourceLocation.fromNamespaceAndPath("cobbletowers", "tideforge");

    @Test
    void recordsSurviveASaveAndLoad() {
        TowerAscensionStore store = new TowerAscensionStore();
        UUID player = new UUID(7, 1);
        assertTrue(store.record(player, NEUTRAL, 3));
        assertFalse(store.record(player, NEUTRAL, 2), "a lower Ascension is not a record");
        assertTrue(store.record(player, TIDEFORGE, 1));

        TowerAscensionStore restored = TowerAscensionStore.load(store.save(new CompoundTag(), null), null);
        assertTrue(restored.knows(player));
        assertFalse(restored.knows(new UUID(9, 9)));
        assertEquals(3, restored.recordOf(player, NEUTRAL));
        assertEquals(1, restored.recordOf(player, TIDEFORGE));
        assertEquals(0, restored.recordOf(player, ResourceLocation.fromNamespaceAndPath("cobbletowers", "duskvale")));
        assertFalse(restored.record(player, NEUTRAL, 3), "the loaded record still holds");
    }
}
