package com.cobbletowers.encounter;

import com.cobbletowers.encounter.TowerLevelPolicy.Experience;
import com.cobbletowers.persistence.PersistedRun;
import com.cobbletowers.persistence.TowerMasteryStore;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;

/**
 * The experience a floor is pitched at: the average band of the players fighting it, each counted by tower cycles cleared in every tower
 * together, so a veteran who brings a newcomer meets them partway. A run on a Threat band never goes past {@link Experience#LEARNING}: the band
 * is the difficulty the party chose and is paid for, so experience must not stack a harder start on top of it (a newcomer still gets the gentle
 * one). Only floors 1 to 5 use this, and a run's own clears land at floor 10, so it cannot change under a party partway up the ramp.
 */
public final class RunExperience {

    private RunExperience() {}

    /** @param run the run being fought, or null when it cannot be found (treated as no Threat band) */
    public static Experience of(MinecraftServer server, PersistedRun run, Collection<UUID> fighting) {
        TowerMasteryStore mastery = TowerMasteryStore.get(server);
        List<Experience> players = new ArrayList<>(fighting.size());
        for (UUID player : fighting) players.add(Experience.ofClears(mastery.cyclesClearedTotal(player)));
        return forRun(Experience.ofParty(players), run != null && run.options().entryThreat() > 0);
    }

    /** The party's band, held to the normal ramp when the run chose a Threat band. */
    static Experience forRun(Experience party, boolean onThreatBand) {
        return onThreatBand ? party.atMost(Experience.LEARNING) : party;
    }
}
