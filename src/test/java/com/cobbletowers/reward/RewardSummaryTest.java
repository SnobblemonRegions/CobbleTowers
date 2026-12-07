package com.cobbletowers.reward;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.cobbletowers.persistence.PendingTowerReward;
import java.util.List;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The "Tower rewards delivered" line: item names, never registry ids, and one entry per reward. */
class RewardSummaryTest {

    private static final UUID RUN = UUID.fromString("00000000-0000-0000-0000-000000000001");

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static PendingTowerReward plain(String item, int amount) {
        return new PendingTowerReward(RUN, 1, ResourceLocation.parse(item), amount, 0L);
    }

    private static PendingTowerReward labelled(String item, int amount, String label) {
        return new PendingTowerReward(RUN, 1, ResourceLocation.parse(item), amount, 0L, "", label);
    }

    @Test
    @DisplayName("an unlabelled vanilla item reads as its name")
    void vanillaName() {
        assertEquals("Diamond x4", RewardDelivery.summarize(List.of(plain("minecraft:diamond", 4))));
        assertEquals("Emerald", RewardDelivery.summarize(List.of(plain("minecraft:emerald", 1))));
    }

    @Test
    @DisplayName("an id no loaded item has reads as words, not as the id")
    void unknownId() {
        assertEquals("Exp Candy L x2", RewardDelivery.summarize(List.of(plain("cobblemon:exp_candy_l", 2))));
    }

    @Test
    @DisplayName("repeats are added up, in the order first given")
    void merged() {
        String line = RewardDelivery.summarize(List.of(
                labelled("cobbletowers:cobble_dollar", 38, "Tower Tokens"),
                plain("minecraft:diamond", 2),
                labelled("cobbletowers:cobble_dollar", 97, "Tower Tokens"),
                plain("minecraft:diamond", 2)));
        assertEquals("Tower Tokens x135, Diamond x4", line);
    }
}
