package com.cobbletowers.blackmarket;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceLocation;

/**
 * What the Gilded Merchant lays out at a Black Market stop (owner, 30 Nov 2026): four relics drawn from those the run could still take, by their draft
 * weight, so a rare and strong relic turns up less often; each priced by its rarity against the Forge's price for the floor; and one of the four on
 * sale. Pure: the same relics, seed and floor always give the same shelf, so leaving and rejoining cannot reroll it.
 */
public final class BlackMarketOffers {

    /** How many relics the merchant lays out. */
    public static final int SHELF = 4;
    /** The sale: one card at this share of its price. */
    public static final double DEAL_SHARE = 0.6;

    public enum Rarity {
        COMMON(1.25), UNCOMMON(1.5), RARE(2.0);

        /** The price against the Forge's for the floor. */
        public final double times;

        Rarity(double times) {
            this.times = times;
        }

        /** By draft weight: 45 and up common, 30 to 44 uncommon, below 30 rare. */
        public static Rarity of(int weight) {
            return weight >= 45 ? COMMON : weight >= 30 ? UNCOMMON : RARE;
        }
    }

    /** A relic the run could take, with its draft weight. */
    public record Candidate(ResourceLocation id, int weight) {}

    /**
     * One card on the shelf. {@code price} is what each player pays; {@code fullPrice} is the price before the sale (the same as {@code price} when the
     * card is not the deal).
     */
    public record Offer(ResourceLocation id, Rarity rarity, int price, int fullPrice, boolean deal) {}

    private BlackMarketOffers() {}

    /** The Forge's price per player on a floor (IntermissionEvents.forgeCost), which every Black Market price is measured against. */
    public static int forgeCost(int floorIndex) {
        return 100 + 25 * floorIndex;
    }

    public static int priceOf(Rarity rarity, int floorIndex) {
        return (int) Math.round(forgeCost(floorIndex) * rarity.times);
    }

    /** The shelf: up to {@link #SHELF} different relics, weighted by draft weight, one of them the deal. Empty when there is nothing to sell. */
    public static List<Offer> draw(List<Candidate> pool, long seed, int floorIndex) {
        List<Candidate> left = new ArrayList<>();
        for (Candidate c : pool) if (c.weight() > 0) left.add(c);
        java.util.SplittableRandom random = new java.util.SplittableRandom(seed);
        List<Candidate> picked = new ArrayList<>();
        while (picked.size() < SHELF && !left.isEmpty()) {
            int total = 0;
            for (Candidate c : left) total += c.weight();
            int roll = random.nextInt(total);
            for (int i = 0; i < left.size(); i++) {
                roll -= left.get(i).weight();
                if (roll < 0) {
                    picked.add(left.remove(i));
                    break;
                }
            }
        }
        if (picked.isEmpty()) return List.of();
        int deal = random.nextInt(picked.size());
        List<Offer> shelf = new ArrayList<>();
        for (int i = 0; i < picked.size(); i++) {
            Candidate c = picked.get(i);
            Rarity rarity = Rarity.of(c.weight());
            int full = priceOf(rarity, floorIndex);
            boolean onSale = i == deal;
            shelf.add(new Offer(c.id(), rarity, onSale ? (int) Math.round(full * DEAL_SHARE) : full, full, onSale));
        }
        return List.copyOf(shelf);
    }
}
