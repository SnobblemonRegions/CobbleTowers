package com.cobbletowers.persistence;

import com.cobbletowers.TowerLog;
import com.cobbletowers.migration.RunMigrations;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Disk storage for tower runs. {@link #put} marks the data dirty for the next autosave; {@link #checkpoint} writes it
 * now (TDS #5C). A run that is over and holds no cell any more moves to {@link FinishedRunStore}. An unreadable record is dropped with a warning so one bad run cannot stop a server starting.
 */
public final class TowerRunStore extends TowerStore {

    private static final String FILE_ID = "cobbletowers_runs";
    private static final String RUNS = "runs";

    /** How long a finished run is kept. */
    public static final long TERMINAL_RETENTION_MILLIS = 7L * 24 * 60 * 60 * 1000;

    private final Map<UUID, PersistedRun> runs = new LinkedHashMap<>();
    private FinishedRunStore finished = new FinishedRunStore();      // the server's own once attached

    /** The store for this server. Created empty on a world that has never had a run. */
    public static TowerRunStore get(MinecraftServer server) {
        TowerRunStore store = open(server, TowerRunStore::new, TowerRunStore::load, FILE_ID);
        FinishedRunStore finished = FinishedRunStore.get(server);
        if (store.finished != finished) store.attach(finished);
        return store;
    }

    /** Files from before there were two hold the finished runs among the others: they move now. */
    void attach(FinishedRunStore other) {
        finished = other;
        for (PersistedRun run : java.util.List.copyOf(runs.values())) {
            PersistedRun known = finished.runs.get(run.runId());
            if (over(run)) put(known != null && known.updatedAt() > run.updatedAt() ? known : run);
            else if (known != null) {
                finished.runs.remove(run.runId());
                finished.setDirty();
            }
        }
    }

    /** The runs in this file itself. For tests. */
    java.util.Set<UUID> runsHere() {
        return java.util.Set.copyOf(runs.keySet());
    }

    private static boolean over(PersistedRun run) {
        return run.isRetired() && run.cell().isEmpty();
    }

    /** Every stored run, in insertion order. A copy: callers must not mutate the store's map. */
    public Map<UUID, PersistedRun> runs() {
        Map<UUID, PersistedRun> all = new LinkedHashMap<>(finished.runs);
        all.putAll(runs);
        return java.util.Collections.unmodifiableMap(all);
    }

    public PersistedRun get(UUID runId) {
        PersistedRun run = runs.get(runId);
        return run != null ? run : finished.runs.get(runId);
    }

    /** Stores a run and marks the file dirty, to be written at the next autosave. */
    public void put(PersistedRun run) {
        if (over(run)) {
            if (runs.remove(run.runId()) != null) setDirty();
            finished.runs.put(run.runId(), run);
            finished.setDirty();
            return;
        }
        if (finished.runs.remove(run.runId()) != null) finished.setDirty();
        runs.put(run.runId(), run);
        setDirty();
    }

    public void remove(UUID runId) {
        if (runs.remove(runId) != null) setDirty();
        if (finished.runs.remove(runId) != null) finished.setDirty();
    }

    /** Stores a run and writes the file immediately. One small write, a handful of times per floor. */
    public void checkpoint(MinecraftServer server, PersistedRun run) {
        put(run);
        checkpoint(server);
    }

    /**
     * Drops finished runs older than {@link #TERMINAL_RETENTION_MILLIS} and returns how many. Takes the time so a
     * test can age a run.
     */
    public int retireOldRuns(long now) {
        int before = finished.runs.size();
        boolean any = finished.runs.values().removeIf(run -> now - run.updatedAt() > TERMINAL_RETENTION_MILLIS);
        if (any) finished.setDirty();
        return before - finished.runs.size();
    }

    /** Package-private rather than private so a test can round-trip the file without a server. */
    static TowerRunStore load(CompoundTag tag, HolderLookup.Provider registries) {
        TowerRunStore store = new TowerRunStore();
        read(tag, store.runs);
        return store;
    }

    static void read(CompoundTag tag, Map<UUID, PersistedRun> into) {
        ListTag stored = tag.getList(RUNS, Tag.TAG_COMPOUND);
        int dropped = 0;
        for (int i = 0; i < stored.size(); i++) {
            CompoundTag runTag = stored.getCompound(i);
            try {
                PersistedRun run = PersistedRun.fromTag(RunMigrations.toCurrent(runTag));
                into.put(run.runId(), run);
            } catch (RuntimeException ex) {
                dropped++;
                // Named, because a run that vanishes without explanation is indistinguishable from
                // one that was never saved -- and someone was playing it.
                TowerLog.error("Dropping unreadable tower run {}: {}",
                        runTag.hasUUID("run") ? runTag.getUUID("run").toString() : "<no id>", ex.toString());
            }
        }
        if (dropped > 0) {
            TowerLog.error("{} stored tower run(s) could not be read and were discarded.", dropped);
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        return write(tag, runs.values());
    }

    static CompoundTag write(CompoundTag tag, java.util.Collection<PersistedRun> runs) {
        ListTag stored = new ListTag();
        for (PersistedRun run : runs) stored.add(run.toTag());
        tag.put(RUNS, stored);
        return tag;
    }
}
