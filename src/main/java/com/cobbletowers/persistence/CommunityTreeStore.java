package com.cobbletowers.persistence;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;

/**
 * The Community Tree's count (Tinselpeak, P60): every ornament hung on it this event, the last day each player hung one (one a day), who has
 * had their Christmas Day Gift Box, and the last lighting stage announced. One file per event year.
 */
public final class CommunityTreeStore extends TowerStore {

    private int ornaments;
    private int announced;
    private boolean christmasGiven;
    private final Map<UUID, String> lastDay = new LinkedHashMap<>();
    private final Set<UUID> gifted = new LinkedHashSet<>();

    public static CommunityTreeStore get(MinecraftServer server, int eventYear) {
        return open(server, CommunityTreeStore::new, CommunityTreeStore::load, "cobbletowers_community_tree_" + eventYear);
    }

    public int ornaments() {
        return ornaments;
    }

    /** Hangs this player's ornament for the day; false (and nothing counted) when they already hung one on that day. */
    public boolean hang(UUID player, String dayKey) {
        if (dayKey.equals(lastDay.get(player))) return false;
        lastDay.put(player, dayKey);
        ornaments = (int) Math.min(Integer.MAX_VALUE, ornaments + 1L);
        setDirty();
        return true;
    }

    /** Everyone who has hung at least one ornament. */
    public Set<UUID> contributors() {
        return Set.copyOf(lastDay.keySet());
    }

    public boolean gifted(UUID player) {
        return gifted.contains(player);
    }

    public void markGifted(UUID player) {
        if (gifted.add(player)) setDirty();
    }

    /** Whether the Christmas boxes have been given out at least once. */
    public boolean christmasGiven() {
        return christmasGiven;
    }

    public void markChristmasGiven() {
        if (!christmasGiven) {
            christmasGiven = true;
            setDirty();
        }
    }

    public int announced() {
        return announced;
    }

    public void announce(int stage) {
        if (stage > announced) {
            announced = stage;
            setDirty();
        }
    }

    static CommunityTreeStore load(CompoundTag tag, HolderLookup.Provider registries) {
        CommunityTreeStore store = new CommunityTreeStore();
        store.ornaments = tag.getInt("ornaments");
        store.announced = tag.getInt("announced");
        store.christmasGiven = tag.getBoolean("christmas_given");
        ListTag days = tag.getList("days", Tag.TAG_COMPOUND);
        for (int i = 0; i < days.size(); i++) {
            CompoundTag item = days.getCompound(i);
            store.lastDay.put(item.getUUID("player"), item.getString("day"));
        }
        ListTag given = tag.getList("gifted", Tag.TAG_STRING);
        for (int i = 0; i < given.size(); i++) {
            try {
                store.gifted.add(UUID.fromString(given.getString(i)));
            } catch (IllegalArgumentException ignored) {
                // a damaged entry: that player is simply not marked, and the payout id still stops a second box
            }
        }
        return store;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("ornaments", ornaments);
        tag.putInt("announced", announced);
        tag.putBoolean("christmas_given", christmasGiven);
        ListTag days = new ListTag();
        for (Map.Entry<UUID, String> e : lastDay.entrySet()) {
            CompoundTag item = new CompoundTag();
            item.putUUID("player", e.getKey());
            item.putString("day", e.getValue());
            days.add(item);
        }
        tag.put("days", days);
        ListTag given = new ListTag();
        for (UUID id : gifted) given.add(StringTag.valueOf(id.toString()));
        tag.put("gifted", given);
        return tag;
    }
}
