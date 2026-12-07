package com.cobbletowers.persistence;

import com.cobbletowers.ServerState;
import com.cobbletowers.TowerLog;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiFunction;
import java.util.function.Supplier;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;

/** Base of the tower's per-world stores: opens the file in the overworld's data storage and can flush it at once. */
public abstract class TowerStore extends SavedData {

    /** The files already opened on this server; only a first open can find a file that failed to load. */
    private static final Set<String> OPENED = ConcurrentHashMap.newKeySet();

    static {
        ServerState.onStop(OPENED::clear);
    }

    /**
     * Opens a store. The data-fix type is null: mod data has no vanilla fixes, and Fabric API skips the fixer for a
     * null type (its PersistentStateManagerMixin).
     */
    protected static <T extends TowerStore> T open(MinecraftServer server, Supplier<T> create,
            BiFunction<CompoundTag, HolderLookup.Provider, T> load, String fileId) {
        if (!OPENED.add(fileId)) {
            return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(create, load::apply, null), fileId);
        }
        boolean[] loaded = {false};
        T store = server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(create, (tag, registries) -> {
            T read = load.apply(tag, registries);
            loaded[0] = true;
            return read;
        }, null), fileId);
        if (!loaded[0]) keepUnreadable(server, fileId);
        return store;
    }

    /**
     * Vanilla logs a file that fails to load and hands back an empty store, which the next save writes over. Copy the
     * file aside first, so a truncated save (a crash mid-checkpoint) can still be recovered by hand.
     */
    private static void keepUnreadable(MinecraftServer server, String fileId) {
        Path data = DimensionType.getStorageFolder(Level.OVERWORLD, server.getWorldPath(LevelResource.ROOT)).resolve("data");
        Path file = data.resolve(fileId + ".dat");
        if (!Files.exists(file)) return;
        Path backup = data.resolve(fileId + ".dat.corrupt-" + System.currentTimeMillis());
        try {
            Files.copy(file, backup);
            TowerLog.error("CobbleTowers could not read {} and started it EMPTY. The unreadable file was copied to {}; "
                    + "stop the server and restore it by hand, or the data in it is lost at the next save.", file, backup);
        } catch (IOException ex) {
            TowerLog.error("CobbleTowers could not read {} and started it EMPTY, and could not copy it aside to {}. "
                    + "Stop the server and back the file up before the next save overwrites it.", file, backup, ex);
        }
    }

    /** Writes to disk now instead of at the next autosave, for changes a crash must not lose. */
    public void checkpoint(MinecraftServer server) {
        server.overworld().getDataStorage().save();
    }
}
