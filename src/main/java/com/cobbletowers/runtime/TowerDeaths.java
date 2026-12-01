package com.cobbletowers.runtime;

import com.cobbletowers.ServerState;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;

/**
 * Players who died in the tower and have not respawned yet. Their inventory was kept, not dropped
 * ({@code PlayerKeepInventoryMixin}), so the respawn must copy it over even if the dead body was moved out of the tower
 * meanwhile. Without this, the respawn read the old player's dimension only, and a body moved home on the death screen
 * respawned empty-handed (audit 1 Dec 2026). In memory: a restart leaves the body where it died, which the dimension
 * check still covers.
 */
public final class TowerDeaths {

    private static final Set<UUID> DIED_IN_TOWER = ConcurrentHashMap.newKeySet();

    static {
        ServerState.onStop(DIED_IN_TOWER::clear);
    }

    private TowerDeaths() {}

    public static void install() {
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> DIED_IN_TOWER.remove(newPlayer.getUUID()));
    }

    /** Recorded when a death in the tower keeps the inventory. */
    public static void mark(UUID player) {
        DIED_IN_TOWER.add(player);
    }

    public static boolean diedInTower(UUID player) {
        return DIED_IN_TOWER.contains(player);
    }
}
