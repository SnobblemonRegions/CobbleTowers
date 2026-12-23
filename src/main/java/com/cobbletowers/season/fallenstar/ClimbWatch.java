package com.cobbletowers.season.fallenstar;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Who is in a tower run, looked at once a second: says each going in and coming out once, whatever way it happened. */
final class ClimbWatch {

    enum Change {NONE, ENTERED, LEFT}

    private Set<UUID> inside;

    /** The first look after a start: whoever is in a run that was saved went in before the restart, not now. */
    void begin(Collection<UUID> climbing) {
        if (inside == null) inside = new HashSet<>(climbing);
    }

    boolean begun() {
        return inside != null;
    }

    /** Only for players who are online: a lost connection is neither a way out nor, on coming back, a way in. */
    Change see(UUID player, boolean climbing) {
        if (climbing) return inside.add(player) ? Change.ENTERED : Change.NONE;
        return inside.remove(player) ? Change.LEFT : Change.NONE;
    }

    void reset() {
        inside = null;
    }
}
