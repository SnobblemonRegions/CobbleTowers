package com.cobbletowers.season.fallenstar;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/** What may happen to one block of the plot. Nothing here may ever lose what somebody put there: it is saved first, or left alone. */
final class CellRules {

    enum Do {NOTHING, SET, SAVE_THEN_SET, LEAVE}

    /**
     * @param right it is already what it should become
     * @param ours  it is what the building has in this place (a lit lamp's blocks too), with nothing inside
     * @param saved it is, with all that is inside, what the backup holds for this place
     * @param empty air
     * @param holds it has something of its own inside or on it (a block entity)
     */
    record Cell(boolean right, boolean ours, boolean saved, boolean empty, boolean holds) {}

    private CellRules() {}

    /**
     * Building again over a building that has begun.
     *
     * @param building the plan has a block here, not air
     * @param halfway  the building never got finished, so blocks from before it are still to be replaced
     */
    static Do repair(Cell c, boolean building, boolean halfway) {
        if (c.right || c.ours && !building) return Do.NOTHING;
        if (c.empty || c.saved && halfway) return Do.SET;
        if (c.holds || !building) return Do.LEAVE;
        return Do.SAVE_THEN_SET;
    }

    /** @param again the building was taken away before: only what is left of it goes */
    static Do undo(Cell c, boolean again) {
        if (c.right) return Do.NOTHING;
        if (c.ours) return Do.SET;
        if (again) return Do.LEAVE;
        return c.empty ? Do.SET : Do.SAVE_THEN_SET;
    }

    /** Whether saved block data has an item in it anywhere, however deep: an item is written with its id and its count. */
    static boolean items(Tag data) {
        if (data instanceof ListTag list) return list.stream().anyMatch(CellRules::items);
        if (!(data instanceof CompoundTag tag)) return false;
        return tag.contains("id") && (tag.contains("count") || tag.contains("Count")) || tag.getAllKeys().stream().anyMatch(k -> items(tag.get(k)));
    }
}
