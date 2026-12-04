package com.cobbletowers.route;

import com.cobbletowers.definition.FloorAnchor;
import com.cobbletowers.definition.FloorDefinition;
import com.cobbletowers.definition.FloorDoor;
import com.cobbletowers.definition.FloorLayout;
import com.cobbletowers.definition.TowerContent;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

/**
 * Where a lane's stair lands on the next floor, in that floor's own building.
 *
 * <p>A door's {@code arrival} is written for its own tower: it points into the hall that tower builds next. A daily or weekly trial joins
 * segments of different towers, and a detour can send one floor to another building, so the floor above may be another tower's hall with
 * another shape. Its origin plus this door's arrival was then a spot in the air or under the floor, and the party fell into the void
 * (4 Dec 2026). The arrival is therefore taken from a real tower that climbs from the same floor into the same hall the party is going to,
 * and when none does, the next floor's own entry. Pure: no Minecraft server.
 */
public final class LaneArrivals {

    private LaneArrivals() {}

    /** One climb a real tower makes: its floor {@code n} and the floor {@code n + 1} its stairs lead to. */
    public record Climb(FloorLayout from, FloorLayout to) {}

    /** Every climb from floor {@code floorIndex} in the towers players can pick (rotating trials only copy these, so they add nothing). */
    public static List<Climb> climbs(TowerContent content, int floorIndex) {
        List<Climb> climbs = new ArrayList<>();
        for (ResourceLocation towerId : content.towers().keySet()) {
            if (TowerContent.isRotating(towerId)) continue;
            Optional<FloorLayout> from = content.floorAt(towerId, floorIndex).flatMap(FloorDefinition::layout);
            Optional<FloorLayout> to = content.floorAt(towerId, floorIndex + 1).flatMap(FloorDefinition::layout);
            if (from.isPresent() && to.isPresent()) climbs.add(new Climb(from.get(), to.get()));
        }
        return climbs;
    }

    /**
     * The arrival of {@code lane} on {@code next}, the floor above {@code current}:
     * <ol>
     *   <li>the door's own arrival, when some tower climbs from {@code current} into {@code next} (the stair was built for this hall);</li>
     *   <li>else that lane's arrival in a tower that climbs into {@code next} from any floor (the party is crossing into another building);</li>
     *   <li>else {@code next}'s entry, which is always on its own floor.</li>
     * </ol>
     */
    public static FloorAnchor resolve(FloorLayout current, FloorLayout next, int lane, List<Climb> climbs) {
        Optional<FloorAnchor> own = arrivalOf(current, lane);
        if (own.isPresent() && climbs.stream().anyMatch(c -> c.from().equals(current) && c.to().equals(next))) return own.get();
        for (Climb climb : climbs) {
            if (!climb.to().equals(next)) continue;
            Optional<FloorAnchor> borrowed = arrivalOf(climb.from(), lane);
            if (borrowed.isPresent()) return borrowed.get();
        }
        return next.entry();
    }

    private static Optional<FloorAnchor> arrivalOf(FloorLayout layout, int lane) {
        if (lane < 0 || lane >= layout.doors().size()) return Optional.empty();
        FloorDoor door = layout.doors().get(lane);
        return door.arrival();
    }
}
