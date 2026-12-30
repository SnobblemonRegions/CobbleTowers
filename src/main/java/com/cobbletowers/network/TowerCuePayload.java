package com.cobbletowers.network;

import com.cobbletowers.CobbleTowers;
import com.google.gson.Gson;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Tower cues (owner, 3 Dec 2026: tower information belongs near the middle of the screen, not in chat), for the HUD's cue layer: a callout in
 * the upper middle, the intermission's "what now" tracker at the top, and an arrow on the screen's edge toward something that matters now.
 * Each send carries the whole state; the HUD keeps a callout up for its seconds even when later sends carry none.
 *
 * @param callout a new callout, or one with an empty key when this send brings none
 * @param tracker the tracker, or one with an empty phase to take it down
 * @param arrow the edge arrow, or one with an empty side to take it down
 * @param battle whether the player is in a battle: the tracker hides and a callout takes the top slot, clear of the battle's own text
 */
public record TowerCuePayload(Callout callout, Tracker tracker, Arrow arrow, boolean battle) implements CustomPacketPayload {

    /**
     * @param key different for every callout, so the HUD knows a new one from a resend
     * @param kind the tag over the headline (BLACK MARKET, FLOOR 3, LAST CHANCE)
     * @param colour the tag's and the edge's colour, {@code #rrggbb}
     * @param icon a relic id whose card art the callout shows, or empty
     * @param seconds how long it stays up
     */
    public record Callout(String key, String kind, String colour, String title, String detail, String icon, int seconds) {
        public static final Callout NONE = new Callout("", "", "", "", "", "", 0);
    }

    /** @param right what the right of the header says: the floor, or a countdown */
    public record Tracker(String phase, String right, List<Row> rows) {
        public static final Tracker NONE = new Tracker("", "", List.of());
    }

    /**
     * The first row not done is the step the bar shows.
     * @param mark {@code done}, or a thing to do and its icon: {@code do} (any), {@code climb}, {@code vote}, {@code market}, {@code door}, {@code duel}
     */
    public record Row(String mark, String text) {}

    /** @param side {@code left} or {@code right}, or empty for none */
    public record Arrow(String side, String label, String distance) {
        public static final Arrow NONE = new Arrow("", "", "");
    }

    public static final CustomPacketPayload.Type<TowerCuePayload> TYPE = new CustomPacketPayload.Type<>(CobbleTowers.id("tower_cue"));

    private static final Gson GSON = new Gson();
    /** Only a client that registers this type is sent it natively; the HUD gets it as page JSON through the bridge. */
    public static final StreamCodec<RegistryFriendlyByteBuf, TowerCuePayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> buf.writeUtf(GSON.toJson(payload), 16_000),
            buf -> GSON.fromJson(buf.readUtf(16_000), TowerCuePayload.class));

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
