package com.cobbletowers.battle.cobblemon;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.pokemon.Pokemon;
import java.util.List;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * The only way to a player's party and boxes. Once a player's connection has closed, Cobblemon queues a task for the server thread that hands their
 * storage to its save thread and forgets it; as the server begins to stop it does so for everybody, their connections still open. Whoever asks after
 * that makes it read the file again, perhaps the one from before that save, and keep it: the player then comes back to old storage, which is later
 * saved over the good one. So nothing here is read or moved for a player who is leaving. A party swap on the server thread is always whole, as
 * Cobblemon's task comes before or after it.
 */
public final class StorageGate {

    private static final ResourceLocation BEFORE_COBBLEMON = ResourceLocation.fromNamespaceAndPath("cobbletowers", "before_storage_unload");
    private static volatile boolean stopping;

    private StorageGate() {}

    public static void install() {
        ServerLifecycleEvents.SERVER_STARTING.register(server -> stopping = false);
        ServerLifecycleEvents.SERVER_STOPPING.addPhaseOrdering(BEFORE_COBBLEMON, Event.DEFAULT_PHASE);
        ServerLifecycleEvents.SERVER_STOPPING.register(BEFORE_COBBLEMON, server -> stopping = true);
    }

    /** Whether the player is leaving, though the player list may still show them. */
    public static boolean gone(ServerPlayer player) {
        return stopping || player.hasDisconnected() || player.connection == null || !player.connection.isAcceptingMessages();
    }

    /** Runs {@code work} on the player's storage; {@code otherwise} if they are leaving. On the server thread, and in one go. */
    public static <T> T with(ServerPlayer player, T otherwise, Supplier<T> work) {
        return gone(player) ? otherwise : work.get();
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
