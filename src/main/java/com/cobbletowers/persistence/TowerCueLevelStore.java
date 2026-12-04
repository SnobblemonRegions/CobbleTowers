package com.cobbletowers.persistence;

import com.cobbletowers.cue.CueLevel;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;

/** Each player's tower cue level ({@code /tower cues}). Only players who changed it from {@link CueLevel#FULL} are kept. */
public final class TowerCueLevelStore extends TowerStore {

    private static final String FILE_ID = "cobbletowers_cue_levels";
    private static final String ENTRIES = "entries";

    private final Map<UUID, CueLevel> levels = new HashMap<>();

    public static TowerCueLevelStore get(MinecraftServer server) {
        return open(server, TowerCueLevelStore::new, TowerCueLevelStore::load, FILE_ID);
    }

    public CueLevel level(UUID player) {
        return levels.getOrDefault(player, CueLevel.FULL);
    }

    public void set(UUID player, CueLevel level) {
        CueLevel before = level == CueLevel.FULL ? levels.remove(player) : levels.put(player, level);
        if (before != level && !(before == null && level == CueLevel.FULL)) setDirty();
    }

    static TowerCueLevelStore load(CompoundTag tag, HolderLookup.Provider registries) {
        TowerCueLevelStore store = new TowerCueLevelStore();
        ListTag list = tag.getList(ENTRIES, Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            // an unknown word (a level removed later) falls back to full
            CueLevel.parse(entry.getString("l")).filter(level -> level != CueLevel.FULL)
                    .ifPresent(level -> store.levels.put(entry.getUUID("p"), level));
        }
        return store;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Map.Entry<UUID, CueLevel> entry : levels.entrySet()) {
            CompoundTag item = new CompoundTag();
            item.putUUID("p", entry.getKey());
            item.putString("l", entry.getValue().word());
            list.add(item);
        }
        tag.put(ENTRIES, list);
        return tag;
    }
}
