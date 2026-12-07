package com.cobbletowers.trick;

import com.cobbletowers.definition.TowerWindow;
import net.minecraft.resources.ResourceLocation;

/**
 * What Tinselpeak pays in Tinsel, AscensionLib's Snobblemas 2026 event material (P60; owner decisions of 4 Dec 2026). Pure rules; {@link TinselPay}
 * queues the stacks. Amounts: 4 for the floor-5 boss, 10 for the floor-10 champion and 3 more for each later Ascension cycle's champion (19 at most),
 * 3 for a Present Pile treat; at most {@value #DAILY_CAP} a player a day from the towers. A practice trial pays none.
 */
public final class TinselRules {

    /** AscensionLib's material id; delivered as its loot-form stack (AscensionMaterials). */
    public static final ResourceLocation ITEM = ResourceLocation.fromNamespaceAndPath("ascensionlib", "tinsel");
    public static final int FLOOR_FIVE = 4;
    public static final int CHAMPION = 10;
    public static final int LATER_CYCLE_STEP = 3;
    public static final int CHAMPION_MAX = 19;
    public static final int TREAT = 3;
    public static final int DAILY_CAP = 60;
    /** The year this Tinselpeak runs: names the Christmas Star title and the Records Hall line. */
    public static final int EVENT_YEAR = 2026;
    /** A run started in the window may finish after it and still pay; past this, nothing pays, whatever a config says (no late minting). */
    public static final long GRACE_MILLIS = 6L * 60 * 60 * 1000;

    private TinselRules() {}

    /**
     * Tinsel for a cleared milestone: the floor-5 boss and the champion of each cycle, 0 for any other floor.
     * @param contentFloor the floor within the tower (1..floorCount) the run floor is
     * @param cycle        the Ascension cycle, 0 for the base climb
     */
    public static int milestone(int contentFloor, int floorCount, int cycle) {
        if (contentFloor == floorCount) return Math.min(CHAMPION_MAX, CHAMPION + LATER_CYCLE_STEP * Math.max(0, cycle));
        return contentFloor == 5 ? FLOOR_FIVE : 0;
    }

    public static final int GIFT_MIN = 5;
    public static final int GIFT_MAX = 15;

    /**
     * The Daily Gift Box's Tinsel for one player on one day: 5 to 15, fixed by the player and the day so it cannot be re-rolled (one box a day).
     * @param dayKey the trial clock's day key (Eastern)
     */
    public static int gift(java.util.UUID player, String dayKey) {
        long seed = player.getMostSignificantBits() * 0x9E3779B97F4A7C15L ^ player.getLeastSignificantBits() ^ (long) dayKey.hashCode() * 0xC2B2AE3D27D4EB4FL;
        return GIFT_MIN + (int) Math.floorMod(new java.util.SplittableRandom(seed).nextLong(), (long) (GIFT_MAX - GIFT_MIN + 1));
    }

    /** What may still be paid of {@code amount} to a player who has had {@code paidToday} from the towers today. */
    public static int payable(int amount, int paidToday) {
        return Math.max(0, Math.min(amount, DAILY_CAP - Math.max(0, paidToday)));
    }

    /** Whether Tinsel pays now: inside the tower's window, or within the grace after it for a run still finishing. */
    public static boolean paysAt(TowerWindow window, long nowMillis) {
        return nowMillis >= window.startMillis() && nowMillis < window.endMillis() + GRACE_MILLIS;
    }
}
