package com.cobbletowers.instance;

import com.cobbletowers.ServerState;
import com.cobbletowers.TowerLog;
import com.cobbletowers.definition.FloorLayout;
import com.cobbletowers.diagnostics.TowerMetrics;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;

/**
 * Floors a party is waiting on, built a slice per tick (docs/design/cell-allocation-async.md, option B): a run start when the warm pool has no
 * ready cell, and a floor change into another building. Before this both pasted on the server thread and held every player's tick for the whole
 * paste. Each job is keyed by who waits on it and built into a cell its {@code tenant} already leases; the caller polls and takes the cell when it
 * is ready. Jobs live in memory only: after a restart every live run is parked anyway, and a lease that was never written to a run is simply free
 * again (and dirty, so its next build resets it). Server thread only.
 *
 * <p>Also retires cells: a cell a run has moved out of is cleared in slices ({@link CellClearJobs}), swept of anything left, and released.
 */
public final class RunBuildJobs {

    public enum State { BUILDING, READY, FAILED }

    /** Where a job stands: the cell and its tenant, and why it failed. */
    public record Status(State state, int cell, UUID tenant, List<String> problems) {}

    private static final class Job {
        final UUID tenant;
        final int cell;
        final FloorLayout layout;  // null for a cell that came ready from the warm pool
        SlicedBuild build;         // null until its turn is near: from then on its 121 chunks are held
        State state;
        List<String> problems = List.of();

        Job(UUID tenant, int cell, FloorLayout layout, State state) {
            this.tenant = tenant;
            this.cell = cell;
            this.layout = layout;
            this.state = state;
        }
    }

    /** How many of the waiting builds hold their chunks: the one being built, and the next ones so that theirs are loaded in time. */
    private static final int HELD_AHEAD = 3;
    /** With more cells than this still to be cleared, no further build begins: every cell keeps 121 chunks loaded until it is given back. */
    static final int MOST_UNCLEARED = 6;

    private static final Map<UUID, Job> JOBS = new LinkedHashMap<>();
    /** Cells being retired, by the tenant that holds them until the release. */
    private static final Map<Integer, UUID> RETIRING = new LinkedHashMap<>();

    static {
        ServerState.onStop(RunBuildJobs::clear);
    }

    private RunBuildJobs() {}

    /**
     * Starts building {@code layout} into {@code cell}, which {@code tenant} must already lease. False when the structure is not loaded (nothing
     * started; the caller still holds the lease).
     */
    public static boolean start(MinecraftServer server, UUID key, UUID tenant, int cell, FloorLayout layout) {
        if (server.getStructureManager().get(layout.structure()).isEmpty()) {
            TowerLog.error("Floor structure {} is not loaded; cell {} cannot be prepared", layout.structure(), cell);
            return false;
        }
        JOBS.put(key, new Job(tenant, cell, layout, State.BUILDING));
        TowerLog.info("Cell {} is being built for {} a slice at a time, number {} in the queue", cell, layout.structure(), place(key));
        return true;
    }

    /** Records a cell that is already built (taken from the warm pool) as ready for {@code key}. */
    public static void adoptReady(UUID key, UUID tenant, int cell) {
        JOBS.put(key, new Job(tenant, cell, null, State.READY));
    }

    /** Where the job for {@code key} stands, if there is one. */
    public static Optional<Status> poll(UUID key) {
        Job job = JOBS.get(key);
        return job == null ? Optional.empty() : Optional.of(new Status(job.state, job.cell, job.tenant, job.problems));
    }

    /** The place in the queue of the build for {@code key}, from 1; 0 when none is waiting. */
    public static int place(UUID key) {
        int before = 0;
        for (Map.Entry<UUID, Job> e : JOBS.entrySet()) {
            if (e.getValue().state != State.BUILDING) continue;
            before++;
            if (e.getKey().equals(key)) return before;
        }
        return 0;
    }

    /** What a waiting party reads over its hotbar. */
    public static String waitingLine(UUID key) {
        return waitingLine(place(key));
    }

    static String waitingLine(int place) {
        return place <= 1 ? "Your arena is being built..." : "Your arena is number " + place + " in the queue.";
    }

    /** Drops the job once its caller has taken the cell or given it back. */
    public static void forget(UUID key) {
        JOBS.remove(key);
    }

    /**
     * Drops the job for {@code key} (its run ended) and retires its cell, built or not. The run's own first-floor job is skipped once the run has
     * taken the cell: then it is the run's, and the run's release gives it back.
     */
    public static void abandon(UUID key) {
        Job job = JOBS.remove(key);
        if (job == null) return;
        if (InstanceAllocator.runIn(job.cell).filter(job.tenant::equals).isPresent()) retire(job.cell, job.tenant);
    }

    /** Whether a party is waiting on a build: the warm pool steps aside until none is. */
    public static boolean busy() {
        for (Job job : JOBS.values()) if (job.state == State.BUILDING) return true;
        return false;
    }

    /**
     * Retires a cell nobody plays in any more: cleared in slices, swept, then released by {@code tenant}, who must lease it. A cell that does not
     * verify is quarantined by the release as usual.
     */
    public static void retire(int cell, UUID tenant) {
        RETIRING.put(cell, tenant);
    }

    /** Cells that are over but not given back yet. */
    static int uncleared() {
        int cells = CellClearJobs.count();
        for (int cell : RETIRING.keySet()) if (!CellClearJobs.isClearing(cell)) cells++;
        return cells;
    }

    /** Every tick: the oldest waiting build, and the next ones while there is time (the first may be waiting for its chunks). */
    static void advanceBuilds(MinecraftServer server, long deadline) {
        int held = 0;
        for (Job job : JOBS.values()) if (job.state == State.BUILDING && job.build != null) held++;
        boolean worked = false;
        for (Job job : JOBS.values()) {
            if (job.state != State.BUILDING) continue;
            if (job.build == null) {
                if (held >= HELD_AHEAD || uncleared() > MOST_UNCLEARED) return;
                job.build = SlicedBuild.start(server, job.cell, job.layout).orElse(null);
                if (job.build == null) {
                    job.state = State.FAILED;
                    job.problems = List.of("the structure is not loaded any more");
                    continue;
                }
                held++;
            }
            if (worked && System.nanoTime() >= deadline) continue;      // only holding the chunks of the next ones
            worked = true;
            SlicedBuild.Status status;
            try {
                status = job.build.advance(server, deadline);
            } catch (RuntimeException ex) {
                TowerLog.error("Building cell " + job.cell + " for a waiting party threw", ex);
                status = SlicedBuild.Status.FAILED;
            }
            if (status == SlicedBuild.Status.WORKING) continue;
            TowerMetrics.recordAllocation(server, job.build.longestStepMillis());
            if (status == SlicedBuild.Status.DONE && job.build.problems().isEmpty()) {
                job.state = State.READY;
                // Worded like CellPreparer's line ("prepared with"), which the live tests and log readers already look for.
                TowerLog.info("Cell {} prepared with {} in {} ms of slices (longest {} ms)", job.cell, job.build.layout.structure(),
                        job.build.workMillis(), job.build.longestStepMillis());
            } else {
                job.state = State.FAILED;
                job.problems = status == SlicedBuild.Status.DONE ? job.build.problems() : List.of("the structure did not place");
            }
        }
    }

    /** Every tick: one step of the oldest retirement. */
    static void advanceRetirement(MinecraftServer server) {
        if (RETIRING.isEmpty()) return;
        Map.Entry<Integer, UUID> next = RETIRING.entrySet().iterator().next();
        int cell = next.getKey();
        UUID tenant = next.getValue();
        if (InstanceAllocator.runIn(cell).filter(tenant::equals).isEmpty()) {
            RETIRING.remove(cell);   // the lease moved on (or a restart dropped it): not ours to release
            return;
        }
        try {
            if (!CellClearJobs.ensureClear(server, cell, tenant)) return;   // still clearing
            // Whatever the floor left standing (the vendor, pedestals, a sent-out Pokemon) goes, as the old in-place rebuild's sweep took it.
            CellCleanup.sweepEntities(server, cell);
            InstanceAllocator.Release release = InstanceAllocator.release(server, tenant, cell);
            if (release instanceof InstanceAllocator.Quarantined quarantined) {
                TowerLog.warn("Cell {} was left unfit for reuse after its party moved on: {}", cell, quarantined.reason());
            }
        } catch (RuntimeException ex) {
            TowerLog.error("Retiring cell " + cell + " threw", ex);
        }
        RETIRING.remove(cell);
    }

    /** The tenant a floor change builds its next cell under: the run itself holds the cell it plays in until the move. */
    public static UUID nextFloorTenant(UUID runId) {
        return new UUID(runId.getMostSignificantBits() ^ 0x5eedce11L, runId.getLeastSignificantBits());
    }

    /** The tenant a cell is retired under once its run has moved out. */
    public static UUID retiringTenant(UUID runId) {
        return new UUID(runId.getMostSignificantBits() ^ 0x01dce11L, runId.getLeastSignificantBits() ^ 1L);
    }

    static int retiringCount() {
        return RETIRING.size();
    }

    /** Server stop, and a test seam. */
    static void clear() {
        JOBS.clear();
        RETIRING.clear();
    }
}
