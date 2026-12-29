package com.cobbletowers.persistence;

import com.cobbletowers.ServerState;
import com.cobbletowers.TowerLog;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiFunction;
import java.util.function.Supplier;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;

/**
 * Base of the tower's per-world stores: opens the file in the overworld's data storage and can write it at once. The files are the game's own,
 * {@code data/<id>.dat}, but the tower writes them itself, also at the game's autosave: vanilla writes straight over a file, and its
 * {@code DimensionDataStorage.save} takes along whatever every other mod has unsaved (half a second for a long list of placed blocks). See
 * {@link CheckpointFiles} for what a kill can and cannot do.
 */
public abstract class TowerStore extends SavedData {

    /** The stores opened on this server, by file id; a first open is also the only one that can find a file that failed to load. */
    private static final Map<String, TowerStore> OPENED = new ConcurrentHashMap<>();
    private static CheckpointWriter writer;
    private static Path writes;

    /** How long the server may stand still for a disk that does not answer, and at its very end. */
    private static final long PATIENCE = 3_000, LAST_PATIENCE = 120_000, IMPATIENT = 60_000;
    private static long gaveUp;

    static {
        ServerState.onStop(TowerStore::closeAll);            // after the last save of the worlds
    }

    private static Path folder(MinecraftServer server) {
        return DimensionType.getStorageFolder(Level.OVERWORLD, server.getWorldPath(LevelResource.ROOT)).resolve("data");
    }

    /** Before the first store is read, a checkpoint the last server was killed in is finished. */
    private static void begin(MinecraftServer server) {
        Path folder = folder(server);
        if (writer != null && folder.equals(writes)) return;
        if (writer != null) closeAll();
        CheckpointFiles files = new CheckpointFiles(folder, CheckpointFiles.REAL);
        try {
            int finished = files.recover();
            if (finished > 0) TowerLog.warn("The last server stopped in the middle of a checkpoint; {} tower file(s) were completed from its journal", finished);
            if (finished < 0) TowerLog.error("The checkpoint journal in {} could not be read and was kept aside; the tower files are as they were before it", folder);
        } catch (IOException ex) {
            // reading on would lose what the journal holds at the next write
            throw new UncheckedIOException("The tower's last checkpoint could not be completed; its stores stay closed", ex);
        }
        writes = folder;
        writer = new CheckpointWriter(files);
    }

    private static void closeAll() {
        if (writer != null && !writer.close(LAST_PATIENCE)) TowerLog.error("The last tower checkpoint could not be written completely to {}", writes);
        writer = null;
        writes = null;
        OPENED.clear();
    }

    /**
     * Opens a store. The data-fix type is null: mod data has no vanilla fixes, and Fabric API skips the fixer for a
     * null type (its PersistentStateManagerMixin).
     */
    @SuppressWarnings("unchecked")
    protected static <T extends TowerStore> T open(MinecraftServer server, Supplier<T> create,
            BiFunction<CompoundTag, HolderLookup.Provider, T> load, String fileId) {
        begin(server);
        TowerStore known = OPENED.get(fileId);
        if (known != null) return (T) known;
        boolean[] loaded = {false};
        T store = server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(create, (tag, registries) -> {
            T read = load.apply(tag, registries);
            loaded[0] = true;
            return read;
        }, null), fileId);
        OPENED.put(fileId, store);
        if (!loaded[0]) keepUnreadable(server, fileId);
        return store;
    }

    /**
     * Vanilla logs a file that fails to load and hands back an empty store, which the next save writes over. Copy the
     * file aside first, so a truncated save (a crash mid-checkpoint) can still be recovered by hand.
     */
    private static void keepUnreadable(MinecraftServer server, String fileId) {
        Path data = folder(server);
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

    /**
     * Writes what the tower's stores have unsaved now instead of at the next autosave, for changes a crash must not lose: all of them, as one, for
     * some callers rely on several going together. The files are written on another thread, usually within some milliseconds; nothing the game
     * saves of a player overtakes them ({@link #settle}).
     */
    public void checkpoint(MinecraftServer server) {
        begin(server);
        writeAll(server.registryAccess());
    }

    /**
     * A checkpoint to ask about later with {@link #written}: what relies on it goes on once that says KEPT, for then it survives a kill. Before
     * Pokemon are moved, which another mod saves. The server thread never waits for it; checkpoints asked for in the meantime go out together.
     */
    public long checkpointToWaitFor(MinecraftServer server) {
        checkpoint(server);
        return isDirty() ? NOT_ENCODED : writer.last();
    }

    private static final long NOT_ENCODED = -1;

    /** What became of a checkpoint asked for with {@link #checkpointToWaitFor}. */
    public static StartWait.Written written(long checkpoint) {
        return writer == null || checkpoint == NOT_ENCODED ? StartWait.Written.FAILED : writer.written(checkpoint);
    }

    /** A checkpoint whose files can be read back when this returns. */
    protected boolean checkpointPlaced(MinecraftServer server) {
        checkpoint(server);
        return !isDirty() && writer.awaitPlaced(PATIENCE);
    }

    /**
     * Waits for a checkpoint that is still on its way. Called before the game saves a player: a reward is taken off the tower's list before it is
     * handed over, and a kill must never find it in the inventory and on the list.
     */
    public static void settle() {
        long now = System.currentTimeMillis();
        if (writer == null || now - gaveUp < IMPATIENT) return;      // sixty players saved in a row must not each wait for a dead disk
        if (!writer.awaitKept(PATIENCE)) {
            gaveUp = now;
            TowerLog.errorOnce("checkpoint-slow", "A tower checkpoint did not reach the disk in time; the players are saved without it", new IOException("slow or failing disk"));
        }
    }

    /** The game's own autosave comes here, store by store: the first one takes all of them along. */
    @Override
    public void save(File file, HolderLookup.Provider registries) {
        if (writer != null) writer.nudge();
        if (!isDirty()) return;
        if (writer == null || OPENED.get(file.getName().replace(".dat", "")) != this) super.save(file, registries);
        else writeAll(registries);
    }

    private static void writeAll(HolderLookup.Provider registries) {
        Map<String, Supplier<byte[]>> batch = new LinkedHashMap<>();
        OPENED.forEach((id, store) -> {
            if (!store.isDirty()) return;
            try {
                Supplier<CompoundTag> later = store.unchanging();
                if (later != null) {
                    batch.put(id + ".dat", () -> bytes(later.get()));
                } else {
                    byte[] now = bytes(store.save(new CompoundTag(), registries));
                    batch.put(id + ".dat", () -> now);
                }
                store.setDirty(false);
            } catch (RuntimeException ex) {
                TowerLog.errorOnce("checkpoint-" + id, "The tower store " + id + " could not be saved; it stays unsaved", ex);
            }
        });
        writer.submit(batch);
    }

    /** For a store whose content is only values that never change: a copy of it that can be made into a tag on another thread. Null for the others. */
    protected Supplier<CompoundTag> unchanging() {
        return null;
    }

    /** The bytes vanilla would pack for this store. */
    static byte[] bytes(CompoundTag data) {
        CompoundTag root = new CompoundTag();
        root.put("data", data);
        NbtUtils.addCurrentDataVersion(root);
        ByteArrayOutputStream out = new ByteArrayOutputStream(4096);
        try {
            NbtIo.write(root, new DataOutputStream(out));
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
        return out.toByteArray();
    }
}
