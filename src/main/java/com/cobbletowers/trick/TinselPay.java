package com.cobbletowers.trick;

import com.cobbletowers.TowerLog;
import com.cobbletowers.definition.TowerDefinition;
import com.cobbletowers.persistence.PendingTowerReward;
import com.cobbletowers.persistence.PersistedParticipant;
import com.cobbletowers.persistence.PersistedRun;
import com.cobbletowers.persistence.TowerCandyCornStore;
import com.cobbletowers.persistence.TowerPendingRewardStore;
import com.cobbletowers.reward.PracticeTrialReward;
import com.cobbletowers.trial.TrialClock;
import com.cobbletowers.trial.TrialService;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Queues Tinsel for the members of a Tinselpeak run (P60). The stack is AscensionLib's own loot form, handed over by the usual reward delivery
 * (held for /tower claim when the inventory is full), so the library absorbs it into the wallet. Each payout has an id made from the run, the floor
 * and the reason, so the same payout is never queued twice; each player's share is cut to what is left of the daily cap and counted against it at
 * once. Pays nothing outside Tinselpeak, outside its window (plus a short grace for a run still finishing), or in a practice trial.
 */
public final class TinselPay {

    private TinselPay() {}

    /**
     * The Daily Gift Box (P60): the first floor-10 clear of the day in Tinselpeak opens a box under the tree for each member who has not had one
     * today, 5 to 15 Tinsel ({@link TinselRules#gift}), counted against the daily cap. Bound to the player: it is opened on the spot, so there is no
     * box to trade. A practice trial or a run outside the window gets none.
     */
    public static void gift(MinecraftServer server, PersistedRun run, TowerDefinition tower, int floorIndex) {
        long now = System.currentTimeMillis();
        if (!pays(run, tower, now)) return;
        var queue = TowerPendingRewardStore.get(server);
        var ledger = TowerCandyCornStore.tinsel(server);
        var boxes = TowerCandyCornStore.tinselGifts(server);
        var climbs = TowerCandyCornStore.tinselClimbs(server);
        String year = Integer.toString(TinselRules.EVENT_YEAR);
        String day = TrialClock.dayKey(TrialService.today());
        UUID payout = UUID.nameUUIDFromBytes(("tinsel-gift|" + run.runId() + "|" + floorIndex).getBytes(StandardCharsets.UTF_8));
        for (PersistedParticipant participant : run.participants()) {
            if (!participant.state().isInRun()) continue;
            UUID id = participant.playerId();
            if (climbs.paidOn(id, year) == 0) climbs.record(id, year, 1);   // the Records Hall line, whatever the box does
            com.cobbletowers.hub.CommunityTree.hang(server, id, day);          // the Community Tree's ornament, one a day
            if (boxes.paidOn(id, day) > 0) continue;            // one box a day
            boxes.record(id, day, 1);                           // counted as opened before anything is paid: a crash never gives two
            int share = TinselRules.payable(TinselRules.gift(id, day), ledger.paidOn(id, day));
            ServerPlayer online = server.getPlayerList().getPlayer(id);
            if (share > 0) {
                ledger.record(id, day, share);
                queue.addIfAbsent(id, new PendingTowerReward(payout, Math.max(1, floorIndex), TinselRules.ITEM, share, now));
            }
            if (online != null) online.sendSystemMessage(Component.literal(share > 0
                    ? "A Gift Box waits under the great tree: " + share + " Tinsel! (one a day)"
                    : "A Gift Box waits under the great tree, but you have reached today's " + TinselRules.DAILY_CAP + " Tinsel."));
        }
        climbs.checkpoint(server);
        boxes.checkpoint(server);
        ledger.checkpoint(server);
        queue.checkpoint(server);
    }

    /** Whether this run's tower pays Tinsel right now. */
    public static boolean pays(PersistedRun run, TowerDefinition tower, long now) {
        if (tower == null || tower.window().isEmpty()) return false;
        if (EventRoom.of(run.towerId(), true).filter(room -> room == EventRoom.TINSELPEAK).isEmpty()) return false;
        if (PracticeTrialReward.isPractice(run.options())) return false;
        return TinselRules.paysAt(tower.window().get(), now);
    }

    /**
     * Queues {@code amount} Tinsel for every member still in the run. Returns what a player under the cap gets (0 when the run does not pay).
     * @param reason a short word for the log and the payout id: "milestone", "treat"
     */
    public static int queue(MinecraftServer server, PersistedRun run, TowerDefinition tower, int floorIndex, int amount, String reason) {
        long now = System.currentTimeMillis();
        if (amount <= 0 || !pays(run, tower, now)) return 0;
        var queue = TowerPendingRewardStore.get(server);
        var ledger = TowerCandyCornStore.tinsel(server);
        String day = TrialClock.dayKey(TrialService.today());
        UUID payout = UUID.nameUUIDFromBytes(("tinsel|" + run.runId() + "|" + floorIndex + "|" + reason).getBytes(StandardCharsets.UTF_8));
        for (PersistedParticipant participant : run.participants()) {
            if (!participant.state().isInRun()) continue;   // a player who left the run is not paid by it
            UUID id = participant.playerId();
            int share = TinselRules.payable(amount, ledger.paidOn(id, day));
            ServerPlayer online = server.getPlayerList().getPlayer(id);
            if (share <= 0) {
                if (online != null) online.sendSystemMessage(Component.literal("You have already earned " + TinselRules.DAILY_CAP
                        + " Tinsel from Tinselpeak today. More comes tomorrow."));
                continue;
            }
            ledger.record(id, day, share);
            queue.addIfAbsent(id, new PendingTowerReward(payout, Math.max(1, floorIndex), TinselRules.ITEM, share, now));
            if (online != null) online.sendSystemMessage(Component.literal("+" + share + " Tinsel"
                    + (share < amount ? " (today's limit of " + TinselRules.DAILY_CAP + " is reached)" : "")));
        }
        ledger.checkpoint(server);
        queue.checkpoint(server);
        TowerLog.info("Run {} {} on floor {}: {} Tinsel each", run.runId(), reason, floorIndex, amount);
        return amount;
    }

    /**
     * The intermission tracker's "Tinsel today" line for one player of a run that pays Tinsel (owner, 4 Dec 2026: the HUD shows how much of the
     * day's 60 is earned), or empty. The mark is {@code tinsel}, or {@code tinsel_full} once the cap is reached (the HUD dims it).
     */
    public static java.util.Optional<com.cobbletowers.network.TowerCuePayload.Row> todayRow(MinecraftServer server, PersistedRun run, TowerDefinition tower,
                                                                                         UUID player) {
        if (!pays(run, tower, System.currentTimeMillis())) return java.util.Optional.empty();
        int paid = TowerCandyCornStore.tinsel(server).paidOn(player, TrialClock.dayKey(TrialService.today()));
        return java.util.Optional.of(todayRow(paid));
    }

    /** Pure: the line for a player paid {@code paid} Tinsel today. */
    public static com.cobbletowers.network.TowerCuePayload.Row todayRow(int paid) {
        int shown = Math.max(0, Math.min(paid, TinselRules.DAILY_CAP));
        boolean full = shown >= TinselRules.DAILY_CAP;
        return new com.cobbletowers.network.TowerCuePayload.Row(full ? "tinsel_full" : "tinsel",
                "Tinsel today  " + shown + " / " + TinselRules.DAILY_CAP + (full ? "  ·  more tomorrow" : ""));
    }

    /** The Christmas Star (P60, owner 4 Dec 2026): a title for beating the Christmas Day champion, once. No power. */
    public static final String CHRISTMAS_STAR = "e" + TinselRules.EVENT_YEAR + ":title_christmas_star";

    /**
     * Awards the Christmas Star to every member still in the run when the champion beaten is its seasonal stand-in (Santa Snorlax, who holds the
     * floor 24 to 26 Dec Eastern). Once per player: the cosmetics store keeps what is owned, so a second clear says nothing.
     */
    public static void christmasStar(MinecraftServer server, PersistedRun run, TowerDefinition tower, int floorIndex,
                                     com.cobbletowers.definition.MilestoneDefinition milestone, net.minecraft.resources.ResourceLocation beaten) {
        long now = System.currentTimeMillis();
        if (!earnsStar(pays(run, tower, now), tower.contentFloor(floorIndex) == tower.floorCount(), milestone, beaten)) return;
        for (PersistedParticipant participant : run.participants()) {
            if (!participant.state().isInRun()) continue;
            com.cobbletowers.season.CosmeticsService.award(server, participant.playerId(), java.util.Set.of(CHRISTMAS_STAR));
        }
        TowerLog.info("Run {} beat the Christmas Day champion on floor {}: the Christmas Star", run.runId(), floorIndex);
    }

    /** Pure: a paying Tinselpeak run, at its champion's floor, where the boss beaten was a seasonal stand-in. */
    static boolean earnsStar(boolean pays, boolean championFloor, com.cobbletowers.definition.MilestoneDefinition milestone,
                             net.minecraft.resources.ResourceLocation beaten) {
        return pays && championFloor && milestone != null
                && milestone.seasonal().stream().anyMatch(entry -> entry.raidDefinition().equals(beaten));
    }

    /** The Records Hall line for a player who climbed Tinselpeak to a champion this event year, if they did. */
    public static java.util.Optional<String> climbedLine(MinecraftServer server, UUID player) {
        return climbedLine(TowerCandyCornStore.tinselClimbs(server).paidOn(player, Integer.toString(TinselRules.EVENT_YEAR)) > 0);
    }

    /** Pure: "Climbed Tinselpeak 2026" once climbed, else nothing. */
    static java.util.Optional<String> climbedLine(boolean climbed) {
        return climbed ? java.util.Optional.of("Climbed Tinselpeak " + TinselRules.EVENT_YEAR) : java.util.Optional.empty();
    }
}
