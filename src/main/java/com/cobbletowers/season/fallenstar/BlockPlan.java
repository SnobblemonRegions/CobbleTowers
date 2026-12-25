package com.cobbletowers.season.fallenstar;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;

/**
 * A list of blocks to set: each cell's place (blocks from a corner) and its block state as saved. Reads the structure file format, and also writes
 * it, so the backup of what the Observatory replaced is an ordinary structure file that any structure block or editor opens.
 */
public final class BlockPlan {

    private final List<CompoundTag> palette;
    private final int[] cells;                              // x, y, z, palette index, four to a cell
    private final java.util.Map<Integer, CompoundTag> data; // cell number to block entity

    BlockPlan(List<CompoundTag> palette, int[] cells, java.util.Map<Integer, CompoundTag> data) {
        this.palette = List.copyOf(palette);
        this.cells = cells;
        this.data = java.util.Map.copyOf(data);
    }

    public static BlockPlan read(InputStream in) throws IOException {
        return parse(NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap()));
    }

    static BlockPlan parse(CompoundTag tag) throws IOException {
        List<CompoundTag> palette = new ArrayList<>();
        for (Tag t : tag.getList("palette", Tag.TAG_COMPOUND)) palette.add((CompoundTag) t);
        ListTag blocks = tag.getList("blocks", Tag.TAG_COMPOUND);
        if (palette.isEmpty() || blocks.isEmpty()) throw new IOException("no blocks in the file");
        int[] cells = new int[blocks.size() * 4];
        java.util.Map<Integer, CompoundTag> data = new java.util.HashMap<>();
        for (int i = 0; i < blocks.size(); i++) {
            CompoundTag b = blocks.getCompound(i);
            ListTag pos = b.getList("pos", Tag.TAG_INT);
            for (int k = 0; k < 3; k++) cells[i * 4 + k] = pos.getInt(k);
            cells[i * 4 + 3] = b.getInt("state");
            if (cells[i * 4 + 3] < 0 || cells[i * 4 + 3] >= palette.size()) throw new IOException("a block outside the palette");
            if (b.contains("nbt", Tag.TAG_COMPOUND)) data.put(i, b.getCompound("nbt"));
        }
        return new BlockPlan(palette, cells, data);
    }

    /** This plan and more cells after it, all counted from the same corner. */
    BlockPlan and(BlockPlan more) {
        List<CompoundTag> states = new ArrayList<>(palette);
        states.addAll(more.palette);
        int[] all = java.util.Arrays.copyOf(cells, cells.length + more.cells.length);
        for (int i = 0; i < more.cells.length; i++) all[cells.length + i] = more.cells[i] + (i % 4 == 3 ? palette.size() : 0);
        java.util.Map<Integer, CompoundTag> held = new java.util.HashMap<>(data);
        more.data.forEach((i, t) -> held.put(count() + i, t));
        return new BlockPlan(states, all, held);
    }

    CompoundTag write(int[] size, int dataVersion) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("DataVersion", dataVersion);
        tag.put("size", list(size));
        ListTag states = new ListTag();
        states.addAll(palette);
        tag.put("palette", states);
        ListTag blocks = new ListTag();
        for (int i = 0; i < count(); i++) {
            CompoundTag b = new CompoundTag();
            b.put("pos", list(x(i), y(i), z(i)));
            b.putInt("state", state(i));
            if (data.containsKey(i)) b.put("nbt", data.get(i));
            blocks.add(b);
        }
        tag.put("blocks", blocks);
        tag.put("entities", new ListTag());
        return tag;
    }

    private static ListTag list(int... values) {
        ListTag out = new ListTag();
        for (int v : values) out.add(net.minecraft.nbt.IntTag.valueOf(v));
        return out;
    }

    public int count() {
        return cells.length / 4;
    }

    public int x(int i) {
        return cells[i * 4];
    }

    public int y(int i) {
        return cells[i * 4 + 1];
    }

    public int z(int i) {
        return cells[i * 4 + 2];
    }

    /** Which palette entry a cell holds. */
    public int state(int i) {
        return cells[i * 4 + 3];
    }

    public List<CompoundTag> palette() {
        return palette;
    }

    public CompoundTag data(int i) {
        return data.get(i);
    }

    /**
     * The order to set the cells in: chunk by chunk (one chunk loaded at a time), and in each chunk first what stands by itself from the ground up,
     * then what leans or hangs on it. {@code loose} says which palette entries need a neighbour.
     */
    public int[] order(int cornerX, int cornerZ, boolean[] loose) {
        List<Integer> all = new ArrayList<>(count());
        for (int i = 0; i < count(); i++) all.add(i);
        all.sort(java.util.Comparator.<Integer>comparingInt(i -> (cornerX + x(i)) >> 4).thenComparingInt(i -> (cornerZ + z(i)) >> 4)
                .thenComparing(i -> loose[state(i)]).thenComparingInt(this::y).thenComparingInt(i -> i));
        return all.stream().mapToInt(Integer::intValue).toArray();
    }
}
