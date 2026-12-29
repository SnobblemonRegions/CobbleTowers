package com.cobbletowers.season.fallenstar;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Which lamps still owe the hub their lighting. A lamp may be lit while the server is down or the hub is empty: the first people to stand in the
 * Observatory within a day see it, once. After a day it simply burns.
 */
public final class LampMoments {

    static final long FRESH = 24 * 3_600_000L;

    private LampMoments() {}

    /** @param owed lamps to light in front of people, lowest first; @param quiet lamps to mark as seen without a word */
    public record Due(List<Integer> owed, List<Integer> quiet) {}

    public static Due due(List<SeasonView.Lamp> lamps, Collection<Integer> shown, long now) {
        List<Integer> owed = lamps.stream().filter(l -> l.lit() && !shown.contains(l.n()) && now - l.litAt() < FRESH).map(SeasonView.Lamp::n).sorted().toList();
        List<Integer> quiet = lamps.stream().filter(l -> l.lit() && !shown.contains(l.n()) && now - l.litAt() >= FRESH).map(SeasonView.Lamp::n).sorted().toList();
        return new Due(owed, quiet);
    }

    /** Lamps marked as seen that are dark again (a season that was reset): they may have their moment once more. */
    public static Set<Integer> stale(List<SeasonView.Lamp> lamps, Collection<Integer> shown) {
        Set<Integer> out = new HashSet<>();
        for (SeasonView.Lamp l : lamps) if (!l.lit() && shown.contains(l.n())) out.add(l.n());
        return out;
    }
}
