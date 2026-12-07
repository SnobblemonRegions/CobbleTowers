package com.cobbletowers.battle.cobblemon;

import com.cobblemon.mod.common.api.Priority;
import com.cobblemon.mod.common.api.events.CobblemonEvents;
import com.cobblemon.mod.common.api.events.pokemon.HeldItemEvent;

/**
 * A rental's held item stays on it. Rentals are built with their set's real item (Life Orb, Leftovers, Focus Sash...), and
 * Cobblemon lets an owner swap a sent-out Pokemon's item by clicking it with another: the real item went to the player's
 * inventory and the rental, with whatever junk it was given, was deleted at the end of the run. That was an item dupe every
 * run (audit 1 Dec 2026). Giving a rental an item is refused too, or the item would be lost with the rental.
 */
public final class RentalHeldItemGuard {

    private RentalHeldItemGuard() {}

    public static void install() {
        CobblemonEvents.HELD_ITEM_PRE.subscribe(Priority.HIGHEST, RentalHeldItemGuard::before);
    }

    private static void before(HeldItemEvent.Pre event) {
        if (RentalStorage.isRental(event.getPokemon())) event.cancel();
    }
}
