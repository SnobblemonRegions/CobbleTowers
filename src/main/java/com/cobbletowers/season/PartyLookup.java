package com.cobbletowers.season;

import com.cobbletowers.TowerLog;
import com.cobbletowers.hub.Party;
import com.cobbletowers.hub.PartyService;
import com.cobbletowers.persistence.PartyJournalEntry;
import com.cobbletowers.persistence.TowerPartyJournalStore;
import com.cobbletowers.runtime.TowerRuns;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.MinecraftServer;

/** What AscensionLib's season asks about a player's party, by reflection. From memory, on the server thread; never throws. */
public final class PartyLookup {

    private static MinecraftServer server;

    private PartyLookup() {}

    public static void install() {
        ServerLifecycleEvents.SERVER_STARTED.register(s -> server = s);
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> server = null);
    }

    /** Everyone in this player's hub party, the player too; empty when they are in none. */
    public static List<UUID> members(UUID player) {
        try {
            return PartyService.partyOf(player).map(Party::members).map(List::copyOf).orElse(List.of());
        } catch (RuntimeException ex) {
            TowerLog.errorOnce("season-party", "Could not look up a party for the season", ex);
            return List.of();
        }
    }

    /** Whether the player is in a tower now with a team the tower lent them. */
    public static boolean rental(UUID player) {
        try {
            if (server == null || TowerRuns.forPlayer(player).filter(run -> !run.isRetired()).isEmpty()) return false;
            return TowerPartyJournalStore.get(server).entryFor(player).map(PartyJournalEntry::rentals).map(r -> !r.isEmpty()).orElse(false);
        } catch (RuntimeException ex) {
            TowerLog.errorOnce("season-rental", "Could not look up a rental team for the season", ex);
            return false;
        }
    }
}
