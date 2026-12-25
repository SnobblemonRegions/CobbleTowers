package com.cobbletowers.season.fallenstar;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameRules;

/**
 * A sky of their own for people in the hub: a sunset all week, or night while the finale runs. Only what these players are told about the time changes;
 * the world's time does not. The game's own word about the time, once a second, is given to each of them as their own ({@link #tells}). Server thread
 * only.
 */
public final class HubSky {

    static final int STEP = 2;

    private static final Map<UUID, Own> OWN = new HashMap<>();

    private static final class Own {
        final ServerPlayer player;
        final ServerLevel level;
        final SkyClock clock;
        long want;                                          // below 0: on the way back to the world's time
        boolean there;

        Own(ServerPlayer player) {
            this.player = player;
            this.level = player.serverLevel();
            this.clock = new SkyClock(level.getDayTime());
        }

        void aim(long to) {
            want = to;
            there = false;
            clock.aim(goal());
        }

        double goal() {
            return want < 0 ? Math.floorMod(level.getDayTime(), SkyClock.DAY) : want;
        }

        boolean gone() {
            return player.hasDisconnected() || player.serverLevel() != level;
        }
    }

    private HubSky() {}

    /** @param to a time of day, or below 0 for the world's own */
    static void want(ServerPlayer player, long to) {
        Own own = OWN.get(player.getUUID());
        if (own != null && (own.player != player || own.gone())) {
            OWN.remove(player.getUUID());                   // whoever comes into a world is told its time
            own = null;
        }
        if (own == null) {
            if (to < 0) return;
            own = new Own(player);
            OWN.put(player.getUUID(), own);
            own.aim(to);
        } else if (own.want != to) {
            own.aim(to);
        }
    }

    /** Everybody not among these goes back to the world's time. */
    static void keep(Set<UUID> stay) {
        for (Own own : List.copyOf(OWN.values())) if (!stay.contains(own.player.getUUID())) want(own.player, -1);
    }

    static boolean any() {
        return !OWN.isEmpty();
    }

    /** The time of day this player sees. */
    static long seen(ServerPlayer player) {
        Own own = OWN.get(player.getUUID());
        return own == null || own.level != player.serverLevel() ? player.serverLevel().getDayTime() : own.clock.on(own.level.getDayTime());
    }

    /** Every {@link #STEP} ticks: those whose sky is still moving. */
    static void tick() {
        for (Iterator<Own> it = OWN.values().iterator(); it.hasNext();) {
            Own own = it.next();
            if (own.gone()) {
                it.remove();
                continue;
            }
            if (own.there) continue;
            own.there = own.clock.step(own.goal());
            if (own.there && own.want < 0) {
                it.remove();
                world(own.player, own.level);
            } else {
                send(own);
            }
        }
    }

    /** Gives everybody the world's time back at once. */
    static void clear() {
        for (Own own : OWN.values()) if (!own.gone()) world(own.player, own.level);
        OWN.clear();
    }

    /** After a stop: nobody is left to tell. */
    static void forget() {
        OWN.clear();
    }

    /**
     * The game is about to tell a world's players the time. When some of them have their own, everybody is told here, each their own.
     *
     * @return true when that was done
     */
    public static boolean tells(ServerLevel level) {
        if (OWN.isEmpty() || OWN.values().stream().noneMatch(o -> o.level == level)) return false;
        for (ServerPlayer p : level.players()) {
            Own own = OWN.get(p.getUUID());
            if (own != null && own.player == p && own.level == level) send(own);
            else world(p, level);
        }
        return true;
    }

    private static void send(Own own) {
        own.player.connection.send(new ClientboundSetTimePacket(own.level.getGameTime(), own.clock.on(own.level.getDayTime()), false));
    }

    private static void world(ServerPlayer p, ServerLevel level) {
        p.connection.send(new ClientboundSetTimePacket(level.getGameTime(), level.getDayTime(), level.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT)));
    }
}
