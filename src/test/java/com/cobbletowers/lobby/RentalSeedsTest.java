package com.cobbletowers.lobby;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.time.LocalDate;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** A non-trial Rental Draft is dealt from one seed per player, tower and day, so a redraw cannot fish for a God Pack. */
class RentalSeedsTest {

    private static final UUID PLAYER = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID OTHER = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final ResourceLocation NEUTRAL = ResourceLocation.fromNamespaceAndPath("cobbletowers", "neutral");
    private static final ResourceLocation TIDEFORGE = ResourceLocation.fromNamespaceAndPath("cobbletowers", "tideforge");
    private static final LocalDate DAY = LocalDate.of(2026, 12, 1);

    @Test
    @DisplayName("the same player, tower and day always get the same seed")
    void stable() {
        assertEquals(RentalSeeds.of(42L, PLAYER, NEUTRAL, DAY), RentalSeeds.of(42L, PLAYER, NEUTRAL, DAY));
    }

    @Test
    @DisplayName("another player, tower, day or server deals different packs")
    void apart() {
        long seed = RentalSeeds.of(42L, PLAYER, NEUTRAL, DAY);
        assertNotEquals(seed, RentalSeeds.of(42L, OTHER, NEUTRAL, DAY));
        assertNotEquals(seed, RentalSeeds.of(42L, PLAYER, TIDEFORGE, DAY));
        assertNotEquals(seed, RentalSeeds.of(42L, PLAYER, NEUTRAL, DAY.plusDays(1)));
        assertNotEquals(seed, RentalSeeds.of(43L, PLAYER, NEUTRAL, DAY));
    }
}
