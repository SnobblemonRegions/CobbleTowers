package com.cobbletowers.blackmarket;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class BlackMarketOffersTest {

    private static List<BlackMarketOffers.Candidate> pool() {
        List<BlackMarketOffers.Candidate> pool = new ArrayList<>();
        int[] weights = {70, 60, 55, 45, 40, 40, 35, 30, 20, 6};
        for (int i = 0; i < weights.length; i++) {
            pool.add(new BlackMarketOffers.Candidate(ResourceLocation.fromNamespaceAndPath("cobbletowers", "relic_" + i), weights[i]));
        }
        return pool;
    }

    @Test
    void fourDifferentRelicsWithExactlyOneDeal() {
        for (long seed = 0; seed < 200; seed++) {
            List<BlackMarketOffers.Offer> shelf = BlackMarketOffers.draw(pool(), seed, 3);
            assertEquals(4, shelf.size());
            assertEquals(4, shelf.stream().map(BlackMarketOffers.Offer::id).distinct().count(), "no relic twice");
            assertEquals(1, shelf.stream().filter(BlackMarketOffers.Offer::deal).count(), "one card on sale");
        }
    }

    @Test
    void theSameSeedGivesTheSameShelf() {
        // A golden shelf: if this changes, a shop already open in a live run would restock differently after a restart.
        assertEquals(List.of(
                new BlackMarketOffers.Offer(relic(5), BlackMarketOffers.Rarity.UNCOMMON, 338, 338, false),
                new BlackMarketOffers.Offer(relic(0), BlackMarketOffers.Rarity.COMMON, 281, 281, false),
                new BlackMarketOffers.Offer(relic(1), BlackMarketOffers.Rarity.COMMON, 281, 281, false),
                new BlackMarketOffers.Offer(relic(6), BlackMarketOffers.Rarity.UNCOMMON, 203, 338, true)), BlackMarketOffers.draw(pool(), 42, 5));
        assertEquals(BlackMarketOffers.draw(pool(), 42, 5), BlackMarketOffers.draw(pool(), 42, 5));
    }

    private static ResourceLocation relic(int i) {
        return ResourceLocation.fromNamespaceAndPath("cobbletowers", "relic_" + i);
    }

    @Test
    void rareRelicsTurnUpLessOften() {
        Map<String, Integer> seen = new HashMap<>();
        for (long seed = 0; seed < 4000; seed++) {
            for (BlackMarketOffers.Offer o : BlackMarketOffers.draw(pool(), seed, 3)) seen.merge(o.id().getPath(), 1, Integer::sum);
        }
        assertTrue(seen.getOrDefault("relic_0", 0) > seen.getOrDefault("relic_8", 0), "weight 70 beats weight 20");
        assertTrue(seen.getOrDefault("relic_8", 0) > seen.getOrDefault("relic_9", 0), "weight 20 beats weight 6");
    }

    @Test
    void pricesFollowRarityAndTheDealIsFortyPercentOff() {
        int forge = BlackMarketOffers.forgeCost(4);
        assertEquals(200, forge);
        assertEquals(250, BlackMarketOffers.priceOf(BlackMarketOffers.Rarity.COMMON, 4));
        assertEquals(300, BlackMarketOffers.priceOf(BlackMarketOffers.Rarity.UNCOMMON, 4));
        assertEquals(400, BlackMarketOffers.priceOf(BlackMarketOffers.Rarity.RARE, 4));
        for (BlackMarketOffers.Offer o : BlackMarketOffers.draw(pool(), 7, 4)) {
            assertEquals(BlackMarketOffers.priceOf(o.rarity(), 4), o.fullPrice());
            assertEquals(o.deal() ? Math.round(o.fullPrice() * 0.6) : o.fullPrice(), o.price());
        }
    }

    @Test
    void rarityComesFromDraftWeight() {
        assertEquals(BlackMarketOffers.Rarity.COMMON, BlackMarketOffers.Rarity.of(45));
        assertEquals(BlackMarketOffers.Rarity.UNCOMMON, BlackMarketOffers.Rarity.of(30));
        assertEquals(BlackMarketOffers.Rarity.RARE, BlackMarketOffers.Rarity.of(29));
    }

    @Test
    void aSmallPoolSellsWhatThereIsAndAnEmptyOneNothing() {
        assertEquals(2, BlackMarketOffers.draw(pool().subList(0, 2), 1, 3).size());
        assertTrue(BlackMarketOffers.draw(List.of(), 1, 3).isEmpty());
    }
}
