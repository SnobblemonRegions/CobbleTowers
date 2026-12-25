package com.cobbletowers.persistence;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;

/**
 * The runs that are over and have given their cell back, kept for a week. In a file of their own: the runs being played are written some ten times
 * a floor, these only when one more is over. {@link TowerRunStore} looks after both.
 */
public final class FinishedRunStore extends TowerStore {

    private static final String FILE_ID = "cobbletowers_runs_finished";

    final Map<UUID, PersistedRun> runs = new LinkedHashMap<>();

    static FinishedRunStore get(MinecraftServer server) {
        return open(server, FinishedRunStore::new, FinishedRunStore::load, FILE_ID);
    }

    static FinishedRunStore load(CompoundTag tag, HolderLookup.Provider registries) {
        FinishedRunStore store = new FinishedRunStore();
        TowerRunStore.read(tag, store.runs);
        return store;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        return TowerRunStore.write(tag, runs.values());
    }

    /** A run is a record of values, so the tags of a week of them need not be made on the server's thread. */
    @Override
    protected Supplier<CompoundTag> unchanging() {
        List<PersistedRun> now = List.copyOf(runs.values());
        return () -> TowerRunStore.write(new CompoundTag(), now);
    }
}
