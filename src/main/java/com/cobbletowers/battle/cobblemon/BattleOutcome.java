package com.cobbletowers.battle.cobblemon;

import java.util.Collection;
import java.util.UUID;

/** Who a finished exhibition battle belongs to. Cobblemon-free so the rule is tested. */
final class BattleOutcome {

    private BattleOutcome() {}

    /**
     * The player won outright. A tie (no winners: both sides fainted together) is not a win: an exhibition pays out on a
     * win, and a double KO from Perish Song or residual damage must not earn it.
     */
    static boolean playerWon(Collection<UUID> winners, UUID player) {
        return winners.contains(player);
    }
}
