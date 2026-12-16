package com.cobbletowers.cue;

import com.cobbletowers.network.ClientUi;
import com.cobbletowers.network.TowerCuePayload;
import com.cobbletowers.network.TowerCuePayload.Arrow;
import com.cobbletowers.network.TowerCuePayload.Callout;
import com.cobbletowers.network.TowerCuePayload.Tracker;
import com.cobbletowers.persistence.PersistedParticipant;
import com.cobbletowers.persistence.PersistedRun;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Tower cues (owner, 3 Dec 2026): what a player must know now is shown near the middle of the screen, not in chat. A callout is a headline
 * and a line in the upper middle for a few seconds; the tracker is the intermission's "what now" strip at the top; the arrow points along the
 * screen's edge at something that matters now. Chat keeps the record (rewards, summaries).
 *
 * <p>A player whose client cannot show cues (no Snobblemon GUI) gets a callout as a chat line instead, as before, and no tracker or arrow.
 * Each player's {@link CueLevel} (owner, 4 Dec 2026) filters what they get: a callout is either essential (time-critical) or guiding.
 * Server thread only.
 */
public final class TowerCues {

    /** The player's cue level ({@code /tower cues}). */
    public static CueLevel level(ServerPlayer player) {
        return com.cobbletowers.persistence.TowerCueLevelStore.get(player.server).level(player.getUUID());
    }

    /** Callout colours by kind. */
    public static final String GOLD = "#c48c28", AMBER = "#f0a03c", RED = "#b2362e", TEAL = "#2f8f94";

    private record Live(Tracker tracker, Arrow arrow, boolean battle) {
        static final Live NONE = new Live(Tracker.NONE, Arrow.NONE, false);
    }

    /** What each player's cue layer shows apart from callouts, as last sent: sent again only when it changes. */
    private static final Map<UUID, Live> LIVE = new ConcurrentHashMap<>();
    private static final AtomicLong KEYS = new AtomicLong();

    private TowerCues() {}

    public static void install() {
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> LIVE.remove(handler.getPlayer().getUUID()));
    }

    /** Whether this player's client draws cues. */
    public static boolean canCue(ServerPlayer player) {
        return ClientUi.canShow(player, TowerCuePayload.TYPE);
    }

    /** A new callout: each gets its own key, so the HUD knows it from a resend. */
    public static Callout callout(String kind, String colour, String title, String detail, String icon, int seconds) {
        return new Callout("c" + KEYS.incrementAndGet(), kind, colour, title, detail, icon, seconds);
    }

    /**
     * Shows a callout to one player, if their cue level wants it ({@code essential}: time-critical, kept at Essentials); a client without
     * cues gets it as a chat line. {@code battle} null means "as last known".
     */
    public static void show(ServerPlayer player, Callout callout, Boolean battle, boolean essential) {
        if (!level(player).showsCallout(essential)) return;
        if (!canCue(player)) {
            player.sendSystemMessage(Component.literal(callout.title()).withStyle(style -> style.withColor(TextColor.parseColor(callout.colour())
                    .result().orElse(TextColor.fromRgb(0xF2C744))))
                    .append(Component.literal(callout.detail().isEmpty() ? "" : "  " + callout.detail()).withColor(0xDCE0EC)));
            return;
        }
        Live live = LIVE.getOrDefault(player.getUUID(), Live.NONE);
        boolean inBattle = battle != null ? battle : live.battle();
        ClientUi.send(player, new TowerCuePayload(callout, live.tracker(), live.arrow(), inBattle));
    }

    /** Shows a callout to everyone still in the run. */
    public static void show(MinecraftServer server, PersistedRun run, Callout callout, Boolean battle, boolean essential) {
        for (PersistedParticipant participant : run.participants()) {
            if (!participant.state().isInRun()) continue;
            ServerPlayer player = server.getPlayerList().getPlayer(participant.playerId());
            if (player != null) show(player, callout, battle, essential);
        }
    }

    /**
     * Sets what the player's cue layer shows besides callouts, less what their cue level leaves out; sends only on a change, and nothing to
     * a client without cues. A changed level takes effect on the next call (the intermission works its cues out every half second).
     */
    public static void live(ServerPlayer player, Tracker tracker, Arrow arrow, boolean battle) {
        if (!canCue(player)) return;
        CueLevel level = level(player);
        if (!level.showsTracker()) tracker = Tracker.NONE;
        if (!level.showsArrow()) arrow = Arrow.NONE;
        Live next = new Live(tracker, arrow, battle);
        Live last = LIVE.get(player.getUUID());
        if (next.equals(last)) return;
        if (last == null && next.equals(Live.NONE)) return;          // nothing up, nothing to take down
        if (next.equals(Live.NONE)) LIVE.remove(player.getUUID());
        else LIVE.put(player.getUUID(), next);
        ClientUi.send(player, new TowerCuePayload(Callout.NONE, tracker, arrow, battle));
    }

    /** Takes the tracker and the arrow down. */
    public static void clear(ServerPlayer player) {
        live(player, Tracker.NONE, Arrow.NONE, false);
    }

    /** Whether anyone has a tracker or an arrow up. */
    public static boolean anyShowing() {
        return !LIVE.isEmpty();
    }

    /** Whether the player has a tracker or an arrow up. */
    public static boolean showing(UUID player) {
        return LIVE.containsKey(player);
    }
}
