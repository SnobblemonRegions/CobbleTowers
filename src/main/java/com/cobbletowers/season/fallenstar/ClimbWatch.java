package com.cobbletowers.season.fallenstar;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Who is in a tower run, looked at once a second: says each going in and coming out once, whatever way it happened. */
final class ClimbWatch {

    enum Change {NONE, ENTERED, LEFT}

    private Set<UUID> inside;
    private final Set<UUID> away = new HashSet<>();

    /** The first look after a start: whoever is in a run that was saved went in before the restart, not now. */
    void begin(Collection<UUID> climbing) {
        if (inside == null) inside = new HashSet<>(climbing);
    }

    boolean begun() {
        return inside != null;
    }

    /** Once a look, before {@link #see}: whoever is in a run and not here has lost the connection. */
    void online(Set<UUID> here) {
        inside.stream().filter(id -> !here.contains(id)).forEach(away::add);
    }

    /** Only for players who are online: a lost connection is neither a way out nor, on coming back, a way in. */
    Change see(UUID player, boolean climbing) {
        boolean back = away.remove(player);
        if (climbing) return inside.add(player) ? Change.ENTERED : Change.NONE;
        return inside.remove(player) && !back ? Change.LEFT : Change.NONE;
    }

    void reset() {
        inside = null;
        away.clear();
    }
}
