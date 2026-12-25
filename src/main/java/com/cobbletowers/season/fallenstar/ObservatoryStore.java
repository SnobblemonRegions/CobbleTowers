package com.cobbletowers.season.fallenstar;

import com.cobbletowers.persistence.TowerStore;
import java.util.Collection;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;

/** Whether the Observatory stands, where, which file holds the blocks it replaced, and which lamps have had their lighting. */
public final class ObservatoryStore extends TowerStore {

    /** PLACING and REMOVING survive a crash: the command goes on from there, and the first backup is never written over. */
    public enum Stage { NONE, PLACING, PLACED, REMOVING }

    private Stage stage = Stage.NONE;
    private String dimension = "";
    private BlockPos corner = BlockPos.ZERO;
    private int[] at = {};
    private String backup = "";
    private final Set<Integer> shown = new TreeSet<>();

    public static ObservatoryStore get(MinecraftServer server) {
        return open(server, ObservatoryStore::new, ObservatoryStore::load, "cobbletowers_observatory");
    }

    private static ObservatoryStore load(CompoundTag tag, HolderLookup.Provider registries) {
        ObservatoryStore s = new ObservatoryStore();
        s.stage = Stage.valueOf(tag.getString("stage"));
        s.dimension = tag.getString("dimension");
        s.corner = new BlockPos(tag.getInt("x"), tag.getInt("y"), tag.getInt("z"));
        s.at = tag.getIntArray("at");
        s.backup = tag.getString("backup");
        for (int n : tag.getIntArray("shown")) s.shown.add(n);
        return s;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putString("stage", stage.name());
        tag.putString("dimension", dimension);
        tag.putInt("x", corner.getX());
        tag.putInt("y", corner.getY());
        tag.putInt("z", corner.getZ());
        tag.putIntArray("at", at);
        tag.putString("backup", backup);
        tag.putIntArray("shown", shown.stream().mapToInt(Integer::intValue).toArray());
        return tag;
    }

    public Stage stage() {
        return stage;
    }

    /** The world the Observatory was built in; still known after it was taken away, as long as its backup is. */
    public Optional<ResourceLocation> dimension() {
        return backup.isEmpty() ? Optional.empty() : Optional.ofNullable(ResourceLocation.tryParse(dimension));
    }

    /** The point every place in {@link HubPlan} is counted from: the hub's corner, or where that corner would be. */
    public BlockPos corner() {
        return corner;
    }

    /** What the backup's cells are counted from, in blocks from {@link #corner}: a later version of the mod may have another plan. */
    int[] at() {
        return at.length == 3 ? at.clone() : HubPlan.load().at();
    }

    public String backup() {
        return backup;
    }

    void begin(ResourceLocation where, BlockPos from, int[] offset, String file) {
        at = offset.clone();
        dimension = where.toString();
        corner = from.immutable();
        backup = file;
        stage(Stage.PLACING);
    }

    void backup(String file) {
        backup = file;
        setDirty();
    }

    private static java.nio.file.Path file(MinecraftServer server) {
        return net.minecraft.world.level.dimension.DimensionType.getStorageFolder(net.minecraft.world.level.Level.OVERWORLD,
                server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT)).resolve("data").resolve("cobbletowers_observatory.dat");
    }

    /**
     * Writes this file only. The usual checkpoint writes what every mod has unsaved, and after ten thousand set blocks that is a list of
     * placed blocks of several megabytes: the server stood still for three seconds.
     */
    @Override
    public void checkpoint(MinecraftServer server) {
        save(file(server).toFile(), server.registryAccess());
    }

    /** Writes it down now and reads it back: the game itself only logs a write that failed. */
    boolean kept(MinecraftServer server) {
        setDirty();
        checkpoint(server);
        java.nio.file.Path file = file(server);
        try {
            CompoundTag read = net.minecraft.nbt.NbtIo.readCompressed(file, net.minecraft.nbt.NbtAccounter.unlimitedHeap()).getCompound("data");
            return read.getString("stage").equals(stage.name()) && read.getString("backup").equals(backup);
        } catch (java.io.IOException | RuntimeException ex) {
            return false;
        }
    }

    void stage(Stage next) {
        stage = next;
        setDirty();
    }

    public Set<Integer> shown() {
        return Set.copyOf(shown);
    }

    void shown(Collection<Integer> add, Collection<Integer> remove) {
        if (shown.removeAll(remove) | shown.addAll(add)) setDirty();
    }
}
