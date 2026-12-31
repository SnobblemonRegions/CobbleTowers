package com.cobbletowers.route;

import com.cobbletowers.route.RouteMap.Stop;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/** The room only one tower has (P62), by the tower id's path. The names are the same in {@link Stop} and {@link RouteGraph.Kind}. Pure. */
public final class SignatureRooms {

    public static final Set<Stop> STOPS = java.util.Collections.unmodifiableSet(
            EnumSet.of(Stop.PROVING_GROUND, Stop.ELDER_TREE, Stop.SUNKEN_WRECK, Stop.DARK_MIRROR));

    private SignatureRooms() {}

    public static Optional<Stop> of(ResourceLocation tower) {
        return switch (tower.getPath()) {
            case "neutral" -> Optional.of(Stop.PROVING_GROUND);
            case "rootvale" -> Optional.of(Stop.ELDER_TREE);
            case "tideforge" -> Optional.of(Stop.SUNKEN_WRECK);
            case "duskvale" -> Optional.of(Stop.DARK_MIRROR);
            default -> Optional.empty();
        };
    }

    /** Whether a kind is one tower's own room; the per-step draw, which knows no tower, never offers one. */
    public static boolean is(RouteGraph.Kind kind) {
        return STOPS.stream().anyMatch(stop -> stop.name().equals(kind.name()));
    }
}
