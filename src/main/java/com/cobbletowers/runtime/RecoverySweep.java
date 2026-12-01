package com.cobbletowers.runtime;

import com.cobbletowers.ServerState;
import com.cobbletowers.TowerLog;
import com.cobbletowers.battle.cobblemon.CobblemonBattleAdapter;
import com.cobbletowers.diagnostics.TowerMetrics;
import com.cobbletowers.instance.CellCleanup;
import com.cobbletowers.instance.CellGrid;
import com.cobbletowers.instance.CellTickets;
import com.cobbletowers.instance.TowerDimension;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

/**
 * Cleans up after a crash in the cell the crash left behind. At recovery the tower holds no tickets, so the chunks
 * are unloaded and report no entities; this takes the cell's tickets, waits for chunks and entities to arrive, then
 * sweeps.
 */
public final class RecoverySweep {

    /**
     * How long to wait for a cell's chunks before giving up (30 s). Giving up is logged; the quarantine at release
     * remains the safety net.
     */
    static final int LOAD_TIMEOUT_TICKS = 600;

    /** Ticks to wait after the chunks report loaded: entity sections arrive a tick or two later. */
    static final int SETTLE_TICKS = 40;

    private record Pending(UUID runId, int waited, int settled) {}

    private static final Map<Integer, Pending> PENDING = new LinkedHashMap<>();

    static {
        ServerState.onStop(RecoverySweep::onServerStopped);
    }

    private RecoverySweep() {}

    public static void install() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (PENDING.isEmpty()) return;
            long started = System.nanoTime();
            try {
                tick(server);
            } catch (RuntimeException ex) {
                TowerLog.error("A tower recovery sweep failed", ex);
            } finally {
                TowerMetrics.recordTick(server, "recovery sweep", (System.nanoTime() - started) / 1_000_000);
            }
        });
    }

    /** Asks for this cell to be swept as soon as it can honestly be looked at. */
    public static void schedule(MinecraftServer server, UUID runId, int cell) {
        if (PENDING.containsKey(cell)) return;
        CellTickets.holdRecovery(server, cell, runId);
        PENDING.put(cell, new Pending(runId, 0, 0));
        TowerLog.info("Cell {} of interrupted run {} will be swept once its chunks are loaded", cell, runId);
    }

    private static void tick(MinecraftServer server) {
        for (Map.Entry<Integer, Pending> entry : Map.copyOf(PENDING).entrySet()) {
            int cell = entry.getKey();
            Pending pending = entry.getValue();

            if (com.cobbletowers.instance.InstanceAllocator.runIn(cell).filter(pending.runId()::equals).isEmpty()) {
                finish(server, cell);
                continue;
            }

            if (!chunksLoaded(server, cell)) {
                if (pending.waited() + 1 >= LOAD_TIMEOUT_TICKS) {
                    TowerLog.error("Cell {} of run {} never loaded, so it could not be swept; anything left in it"
                            + " will be found when the run finally releases the cell", cell, pending.runId());
                    finish(server, cell);
                } else {
                    PENDING.put(cell, new Pending(pending.runId(), pending.waited() + 1, 0));
                }
                continue;
            }
            if (pending.settled() < SETTLE_TICKS) {
                PENDING.put(cell, new Pending(pending.runId(), pending.waited(), pending.settled() + 1));
                continue;
            }

            // Only what the crash left behind: by now the party may have rejoined and the next floor started in this
            // very
            // cell, and its opponents and the players' own Pokemon are in a live battle.
            int swept;
            try {
                swept = CellCleanup.sweepEntities(server, cell, CobblemonBattleAdapter::isBattlingPokemon);
            } catch (RuntimeException ex) {
                // Given up on, not retried every tick: the release scans the cell again and quarantines it if need be.
                TowerLog.error("Sweeping cell " + cell + " of run " + pending.runId() + " failed", ex);
                finish(server, cell);
                continue;
            }
            if (swept > 0) {
                TowerLog.info("Cell {} of interrupted run {} had {} entity/entities left in it; removed",
                        cell, pending.runId(), swept);
            }
            finish(server, cell);
        }
    }

    private static void finish(MinecraftServer server, int cell) {
        Pending pending = PENDING.remove(cell);
        // Release only recovery's claim. A resumed run or cell clear may now need the same chunks.
        if (pending != null) CellTickets.dropRecovery(server, cell, pending.runId());
    }

    /** A retiring run no longer needs its pending recovery scan. Cancel before verifying released tickets. */
    public static void cancel(MinecraftServer server, UUID runId, int cell) {
        Pending pending = PENDING.get(cell);
        if (pending != null && pending.runId().equals(runId)) finish(server, cell);
    }

    /** Whether the cell's arena chunks -- the ones the ticket covers -- are actually there. */
    private static boolean chunksLoaded(MinecraftServer server, int cell) {
        ServerLevel level = TowerDimension.level(server);
        if (level == null) return false;
        BlockPos centre = CellGrid.centerOf(cell);
        int centreX = centre.getX() >> 4;
        int centreZ = centre.getZ() >> 4;
        for (int x = centreX - CellTickets.RADIUS_CHUNKS; x <= centreX + CellTickets.RADIUS_CHUNKS; x++) {
            for (int z = centreZ - CellTickets.RADIUS_CHUNKS; z <= centreZ + CellTickets.RADIUS_CHUNKS; z++) {
                if (!level.getChunkSource().hasChunk(x, z)) return false;
            }
        }
        return true;
    }

    public static int pending() {
        return PENDING.size();
    }

    public static void onServerStopped() {
        PENDING.clear();
    }
}
