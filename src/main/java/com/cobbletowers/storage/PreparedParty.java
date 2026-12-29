package com.cobbletowers.storage;

import com.cobbletowers.rental.RentalDraft;
import java.util.List;
import java.util.UUID;

/**
 * A party that is written down in the journal but not moved yet.
 *
 * @param chosen the player's own Pokemon that make up the party; empty when a team is lent
 * @param lent   the team to lend, or null
 */
public record PreparedParty(UUID player, UUID runId, PartyArrangement.Plan plan, List<UUID> chosen, RentalDraft.Team lent) {}
