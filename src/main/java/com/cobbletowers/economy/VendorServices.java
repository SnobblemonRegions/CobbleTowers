package com.cobbletowers.economy;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.cobbletowers.definition.VendorEffect;
import net.minecraft.server.level.ServerPlayer;

/**
 * What a vendor purchase does (TDS #20 C): a recovery of a target's live party, using the same live-party read as {@code recallParties} and
 * {@code TowerEncounters.levelsOf}, or, for the Mystery Bag alone, the item itself ({@link MysteryBagService}; it is opened later, by right-clicking it).
 */
public final class VendorServices {

    private VendorServices() {}

    public static void apply(VendorEffect effect, ServerPlayer target) {
        switch (effect) {
            case FULL_HEAL -> com.cobbletowers.battle.cobblemon.StorageGate.with(target, null, () -> {
                for (Pokemon pokemon : com.cobbletowers.battle.cobblemon.StorageGate.party(target)) {
                    pokemon.setCurrentHealth(pokemon.getMaxHealth());
                }
                return null;
            });
            case CURE_STATUS -> com.cobbletowers.battle.cobblemon.StorageGate.with(target, null, () -> {
                for (Pokemon pokemon : com.cobbletowers.battle.cobblemon.StorageGate.party(target)) {
                    pokemon.setStatus(null);
                }
                return null;
            });
            case MYSTERY_BAG -> MysteryBagService.give(target);
        }
    }
}
