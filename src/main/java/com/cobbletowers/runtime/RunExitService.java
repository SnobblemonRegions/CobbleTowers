package com.cobbletowers.runtime;

import com.cobbletowers.TowerLog;
import com.cobbletowers.api.tower.participant.MembershipState;
import com.cobbletowers.instance.TowerDimension;
import com.cobbletowers.persistence.PersistedParticipant;
import com.cobbletowers.persistence.PersistedRun;
import com.cobbletowers.persistence.ReturnPoint;
import com.cobbletowers.persistence.TowerReturnStore;
import com.cobbletowers.runtime.ExitRules.Standing;
import com.cobbletowers.runtime.ExitRules.Verdict;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

/**
 * Sends players home when they have no live place in a run (P20), and only then lets a finished run's cell be reset.
 * One once-a-second sweep enforces it. See {@code docs/design/P20-leaving-the-tower.md}.
 */
public final class RunExitService {

    private static final int SWEEP_EVERY_TICKS = 20, PRUNE_EVERY_TICKS = 72_000;
    private static int ticks;

    /** Operators in creative or spectator whose own run ended; they go home like anyone else. In memory only. */
    private static final java.util.Set<UUID> LEAVING = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /** Players who logged in where they may not stay, and since when they wait for the chunks of the place they go home to. */
    private static final java.util.Map<UUID, Long> HOMEWARD = new java.util.HashMap<>();

    static {
        com.cobbletowers.ServerState.onStop(HOMEWARD::clear);
    }

    private RunExitService() {}

    public static void install() {
        Arrivals.install();
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (!HOMEWARD.isEmpty()) {
                try {
                    sendWaitingHome(server, System.currentTimeMillis());
                } catch (RuntimeException ex) {
                    TowerLog.error("Sending players home after their login failed", ex);
                }
            }
            if (++ticks % SWEEP_EVERY_TICKS != 0) return;
            try {
                sweep(server, System.currentTimeMillis());
            } catch (RuntimeException ex) {
                TowerLog.error("The tower exit sweep failed", ex);
            }
            if (ticks % PRUNE_EVERY_TICKS == 0) {
                try {
                    TowerRuns.prune(server, System.currentTimeMillis());
                } catch (RuntimeException ex) {
                    TowerLog.error("Old tower runs could not be retired", ex);
                }
            }
        });
    }

    /** An operator in creative or spectator mode, who may be in the tower to look around. */
    private static boolean operatorExploring(ServerPlayer player) {
        return player.hasPermissions(2) && (player.isCreative() || player.isSpectator());
    }

    private static boolean inTower(ServerPlayer player) {
        return player.level().dimension().equals(TowerDimension.LEVEL);
    }

    /**
     * Records where the player stands before the first teleport into the tower. Skipped if already inside; flushed so
     * a crash leaves a way home.
     */
    public static void remember(MinecraftServer server, ServerPlayer player) {
        if (inTower(player)) return;
        TowerReturnStore store = TowerReturnStore.get(server);
        store.put(player.getUUID(), new ReturnPoint(player.level().dimension().location().toString(),
                player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot()));
        store.checkpoint(server);
    }

    /** True when a finished run's cell cannot be reset yet because someone is standing in it. */
    public static boolean mustDefer(MinecraftServer server, PersistedRun run) {
        return run.cell().isPresent() && anyoneInside(server, run);
    }

    /**
     * The player chose to leave their run (or died out of it). An operator in creative or spectator is normally left
     * to explore, but leaving one's own run must still take them home: without this, the next floor clears the old
     * cell around them and they fall into the void (found 28 Nov 2026).
     */
    public static void leftOwnRun(ServerPlayer player) {
        if (operatorExploring(player)) LEAVING.add(player.getUUID());
    }

    /**
     * Someone logged in inside the tower. If their run is over (a restart parks it, and the join just closed it), they
     * go home at once: there is no reward screen to read, and their cell is already being cleared. Waiting for the
     * sweep's beat left them over the void for a couple of seconds (found 28 Nov 2026).
     */
    public static void onLogin(MinecraftServer server, ServerPlayer player) {
        if (!inTower(player) || com.cobbletowers.spectator.Watching.isWatching(player.getUUID())) return;
        Standing standing = standingOf(player.getUUID());
        if (standing.kind() == Standing.Kind.ENDED || standing.kind() == Standing.Kind.NONE && !operatorExploring(player)) {
            // as soon as the place is loaded, usually within a few ticks
            Home home = homeOf(server, player);
            if (home != null) Arrivals.expect(home.level(), home.x(), home.z());
            HOMEWARD.put(player.getUUID(), System.currentTimeMillis());
        }
    }

    private static void sendWaitingHome(MinecraftServer server, long now) {
        for (var waiting : java.util.List.copyOf(HOMEWARD.entrySet())) {
            ServerPlayer player = server.getPlayerList().getPlayer(waiting.getKey());
            if (player == null || !inTower(player) || !player.isAlive()) {
                HOMEWARD.remove(waiting.getKey());
                continue;
            }
            Home home = homeOf(server, player);
            if (!ExitRules.goesHome(home == null || Arrivals.ready(home.level(), home.x(), home.z()), now - waiting.getValue())) continue;
            HOMEWARD.remove(waiting.getKey());
            try {
                evacuate(server, player);
            } catch (RuntimeException ex) {
                TowerLog.error("Could not send " + waiting.getKey() + " out of the tower after their login", ex);
            }
        }
    }

    /** Keeps the places loaded that the players inside go home to, so no way out waits for a chunk. */
    private static void expectReturns(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!inTower(player)) continue;
            Home home = homeOf(server, player);
            if (home != null) Arrivals.expect(home.level(), home.x(), home.z());
        }
    }

    public static void announce(MinecraftServer server, PersistedRun run) {
        for (PersistedParticipant participant : run.participants()) {
            ServerPlayer player = server.getPlayerList().getPlayer(participant.playerId());
            if (player != null && inTower(player)) {
                if (operatorExploring(player)) LEAVING.add(player.getUUID());
                player.sendSystemMessage(Component.literal("The run is over. You will be returned in "
                        + ExitRules.BEAT_MILLIS / 1000 + " seconds."));
            }
        }
    }

    private static void evacuateParticipants(MinecraftServer server, PersistedRun run) {
        for (PersistedParticipant participant : run.participants()) {
            ServerPlayer player = server.getPlayerList().getPlayer(participant.playerId());
            if (player == null || !inTower(player)) continue;
            // Someone already in a new run of their own is not being stranded by this cell: leave them where they
            // are.
            if (!ExitRules.mayEvacuateAtRelease(standingOf(participant.playerId()))) continue;
            try {
                evacuate(server, player);
            } catch (RuntimeException ex) {
                TowerLog.error("Could not send " + participant.playerId() + " out of a cell that is being released", ex);
            }
        }
    }

    private static boolean anyoneInside(MinecraftServer server, PersistedRun run) {
        for (PersistedParticipant participant : run.participants()) {
            ServerPlayer player = server.getPlayerList().getPlayer(participant.playerId());
            // A body on the death screen does not hold the cell: it respawns outside, and the reset cannot hurt it.
            if (player != null && player.isAlive() && inTower(player)) return true;
        }
        return false;
    }

    static void sweep(MinecraftServer server, long now) {
        // Watchers whose run has ended go home before anything is released under them.
        com.cobbletowers.spectator.Watching.sweep(server);
        expectReturns(server);
        // Players first, so a cell is never reset under someone the same pass was about to move.
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (com.cobbletowers.spectator.Watching.isWatching(player.getUUID())) continue;
            if (!inTower(player)) {
                // An external teleport can bypass our exit: do not leave its temporary spectator mode behind.
                // Vanilla's spectator menu can also teleport a following player to anyone online: they are sent home, not left
                // wherever they went (audit 1 Dec 2026).
                try {
                    if (com.cobbletowers.persistence.TowerSpectatorStore.get(server).hasPending(player.getUUID())) {
                        com.cobbletowers.spectator.SpectatorPresentation.stopSpectatingForExit(player);
                        player.setCamera(player);
                        com.cobbletowers.spectator.SpectatorModeService.restore(player);
                        // Only while they still hold a way home: a normal exit has already used and removed it.
                        if (player.isAlive() && TowerReturnStore.get(server).pointFor(player.getUUID()).isPresent()) evacuate(server, player);
                    }
                } catch (RuntimeException ex) {
                    TowerLog.errorOnce("spectator-mode-outside-" + player.getUUID(), "Could not restore an outside player's original mode", ex);
                }
                LEAVING.remove(player.getUUID());
                continue;
            }
            if (HOMEWARD.containsKey(player.getUUID())) continue;       // sendWaitingHome has them
            boolean exempt = ExitRules.exempt(operatorExploring(player), LEAVING.contains(player.getUUID()));
            if (ExitRules.decide(true, exempt, standingOf(player.getUUID()), now) == Verdict.LEAVE) {
                try {
                    evacuate(server, player);
                } catch (RuntimeException ex) {
                    // One player who cannot be moved must not strand everyone after them in the list.
                    TowerLog.error("Could not send " + player.getUUID() + " out of the tower", ex);
                }
            }
        }
        for (PersistedRun run : TowerRuns.all()) {
            if (!run.isRetired() || run.cell().isEmpty()) continue;
            if (ExitRules.releaseDue(anyoneInside(server, run), run.updatedAt(), now)) {
                // One cell per window (HeavyWork); the rest wait for the next sweep. Players are still sent home by
                // the loop above.
                // A cell already cleared in slices releases cheaply and takes no slot.
                if (!com.cobbletowers.instance.CellClearJobs.isClean(run.cell().getAsInt())
                        && !com.cobbletowers.instance.HeavyWork.tryAcquire(now)) break;
                // A run that cannot be released must not hold up the cells behind it.
                try {
                    // A cell is never reset under the people who were in the run: anyone still inside (an operator the
                    // loop above
                    // chose to leave alone, say) goes home first, or they would be left standing in an empty dimension.
                    evacuateParticipants(server, run);
                    RunTransitionService.releaseCell(server, run, now);
                } catch (RuntimeException ex) {
                    TowerLog.errorOnce("release-" + run.runId(), "Could not release the cell of run " + run.runId(), ex);
                }
            }
        }
    }

    /**
     * {@code /tower leave}: sends a player stuck in the tower home now.
     * @return the sentence to show, or null when not in the tower
     */
    public static String leaveNow(MinecraftServer server, ServerPlayer player) {
        if (!inTower(player)) return null;
        if (standingOf(player.getUUID()).kind() == Standing.Kind.ACTIVE) {
            return "Your run is still going. Use the menu (/tower) to cash out, or finish the floor.";
        }
        evacuate(server, player);
        return "Sent home.";
    }

    /**
     * How a player stands with their runs. Scans every run because {@link TowerRuns#forPlayer} drops finished ones.
     */
    static Standing standingOf(UUID playerId) {
        PersistedRun lastEnded = null;
        boolean endedAndLeft = false;
        for (PersistedRun run : TowerRuns.all()) {
            for (PersistedParticipant participant : run.participants()) {
                if (!participant.playerId().equals(playerId)) continue;
                boolean left = participant.state().membership() == MembershipState.VOLUNTARILY_LEFT;
                // A run parked by a restart has no floor to return to: it is over for them, not still going.
                boolean over = run.isRetired() || run.state() == com.cobbletowers.api.tower.RunState.RECOVERY_REQUIRED;
                if (!over && !left) return Standing.active();
                if (over && (lastEnded == null || run.updatedAt() > lastEnded.updatedAt())) {
                    lastEnded = run;
                    endedAndLeft = left;
                }
            }
        }
        if (lastEnded == null || endedAndLeft) return Standing.none();
        return Standing.ended(lastEnded.updatedAt());
    }

    /** Back to where they started, or the overworld's spawn if that is gone or was never recorded. */
    public static void sendHome(MinecraftServer server, ServerPlayer player) {
        evacuate(server, player);
    }

    /** Where a player goes when they leave the tower; {@code recorded} is false for the overworld's spawn. */
    private record Home(ServerLevel level, double x, double y, double z, float yaw, float pitch, boolean recorded) {}

    /** Null only without an overworld. */
    private static Home homeOf(MinecraftServer server, ServerPlayer player) {
        Optional<ReturnPoint> point = TowerReturnStore.get(server).pointFor(player.getUUID());
        if (point.isPresent()) {
            ReturnPoint at = point.get();
            ResourceLocation id = ResourceLocation.tryParse(at.dimension());
            ServerLevel level = id == null ? null : server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
            if (level != null && !level.dimension().equals(TowerDimension.LEVEL)) {
                return new Home(level, at.x(), at.y(), at.z(), at.yaw(), at.pitch(), true);
            }
        }
        ServerLevel overworld = server.getLevel(Level.OVERWORLD);
        if (overworld == null) return null;
        BlockPos spawn = overworld.getSharedSpawnPos();
        return new Home(overworld, spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5, 0.0f, 0.0f, false);
    }

    static void evacuate(MinecraftServer server, ServerPlayer player) {
        // A dead player is not moved: the respawn puts them outside, and moving the body first made the respawn think the
        // death happened outside, so the kept inventory was not copied (audit 1 Dec 2026).
        if (!player.isAlive()) return;
        // Last exit boundary: also covers a missing/retired run with a stale battle HUD.
        com.cobbletowers.battle.cobblemon.CobblemonBattleAdapter.endBattleOf(player);
        com.cobbletowers.spectator.SpectatorPresentation.stopSpectatingForExit(player);
        TowerReturnStore store = TowerReturnStore.get(server);
        Home home = homeOf(server, player);
        if (home == null) return;
        Arrivals.expect(home.level(), home.x(), home.z());         // until the player's own ticket has taken over
        player.teleportTo(home.level(), home.x(), home.y(), home.z(), home.yaw(), home.pitch());
        com.cobbletowers.route.LaneStairs.fadeIn(player);
        if (!home.recorded()) {
            TowerLog.info("Sent {} out of the tower to the overworld spawn ({})", player.getUUID(),
                    store.pointFor(player.getUUID()).isPresent() ? "their starting place was unavailable" : "no starting place was recorded");
        } else {
            TowerLog.info("Sent {} out of the tower back to {} at {}, {}, {}", player.getUUID(), home.level().dimension().location(),
                    Math.round(home.x()), Math.round(home.y()), Math.round(home.z()));
        }
        store.remove(player.getUUID());
        store.checkpoint(server);
        LEAVING.remove(player.getUUID());
        com.cobbletowers.spectator.Watching.restoreMode(player);
        player.sendSystemMessage(Component.literal("You have left the tower."));
    }
}
