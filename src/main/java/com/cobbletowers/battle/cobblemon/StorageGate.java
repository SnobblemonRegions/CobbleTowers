package com.cobbletowers.battle.cobblemon;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.cobbletowers.ServerState;
import java.util.List;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * The only way to a player's party and boxes. When a player leaves, Cobblemon hands their storage to its save thread and forgets it, on the network
 * thread that saw the line close. Whoever asks for it after that makes Cobblemon read the file again, perhaps the one from before that save, and
 * keep it: the player then comes back to old storage, which is saved over the good one. And a party swap half done at that moment would be saved
 * half done. So nothing here is read or moved for a player who has left, and Cobblemon's turn waits until what is being done with them is done.
 */
public final class StorageGate {

    private static final ResourceLocation BEFORE_COBBLEMON = ResourceLocation.fromNamespaceAndPath("cobbletowers", "before_storage_unload");
    private static final LeftPlayers LEFT = new LeftPlayers();

    static {
        ServerState.onStop(LEFT::clear);
    }

    private StorageGate() {}

    public static void install() {
        ServerPlayConnectionEvents.DISCONNECT.addPhaseOrdering(BEFORE_COBBLEMON, Event.DEFAULT_PHASE);
        ServerPlayConnectionEvents.DISCONNECT.register(BEFORE_COBBLEMON, (handler, server) -> LEFT.leave(handler.getPlayer().getId()));
    }

    /** Whether the player has left, though the player list may still show them for a moment. */
    public static boolean gone(ServerPlayer player) {
        return player.hasDisconnected() || LEFT.has(player.getId());
    }

    /** Runs {@code work} with the player's storage at hand and staying so until it returns; {@code otherwise} if they have left. Keep it short. */
    public static <T> T with(ServerPlayer player, T otherwise, Supplier<T> work) {
        if (player.hasDisconnected()) return otherwise;
        return LEFT.whileHere(player.getId(), otherwise, work);
    }

    /** The party in order, empties left out; empty for a player who has left. To change a Pokemon, do it inside {@link #with}. */
    public static List<Pokemon> party(ServerPlayer player) {
        return with(player, List.of(), () -> {
            List<Pokemon> party = new java.util.ArrayList<>();
            for (Pokemon pokemon : Cobblemon.INSTANCE.getStorage().getParty(player)) party.add(pokemon);
            return party;
        });
    }
}
