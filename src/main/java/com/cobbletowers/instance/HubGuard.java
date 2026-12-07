package com.cobbletowers.instance;

import com.cobbletowers.ServerState;
import com.cobbletowers.hub.HubLayout;
import com.cobbletowers.hub.HubStore;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;

/**
 * The world's own forces kept out of the Tower Hub: an explosion, a piston, a fluid, fire or a projectile set off just
 * outside the box must not change what is inside it (audit 1 Dec 2026; before, only a player's own click was checked).
 * The mixins in {@code com.cobbletowers.mixin.Hub*} ask {@link #inHub}. It is asked on every fluid spread, so the box is
 * read from the store at most once a second and then compared as numbers. Server thread only.
 */
public final class HubGuard {

    private record Box(ResourceLocation dimension, int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {}

    private static final int REFRESH_TICKS = 20;
    private static Box box;
    private static boolean placed;
    private static int readAt = Integer.MIN_VALUE;

    static {
        ServerState.onStop(() -> {
            box = null;
            placed = false;
            readAt = Integer.MIN_VALUE;
        });
    }

    private HubGuard() {}

    /** Whether {@code pos} lies inside the built Tower Hub, in {@code level}'s world. False off the server or before it is built. */
    public static boolean inHub(BlockGetter level, BlockPos pos) {
        if (!(level instanceof ServerLevel server)) return false;
        int tick = server.getServer().getTickCount();
        if (tick - readAt >= REFRESH_TICKS || tick < readAt) refresh(server, tick);
        Box b = box;
        if (!placed || b == null || !b.dimension().equals(server.dimension().location())) return false;
        return pos.getX() >= b.minX() && pos.getX() <= b.maxX() && pos.getY() >= b.minY() && pos.getY() <= b.maxY()
                && pos.getZ() >= b.minZ() && pos.getZ() <= b.maxZ();
    }

    /** Whether a change reaching {@code to} from {@code from} crosses into the hub from outside it. */
    public static boolean entersHub(BlockGetter level, BlockPos from, BlockPos to) {
        return inHub(level, to) && !inHub(level, from);
    }

    private static void refresh(ServerLevel level, int tick) {
        readAt = tick;
        var found = HubStore.get(level.getServer()).placed();
        placed = found.isPresent();
        if (!placed) {
            box = null;
            return;
        }
        HubLayout layout = HubLayout.load();
        BlockPos o = found.get().origin();
        box = new Box(found.get().dimension(), o.getX(), o.getY(), o.getZ(),
                o.getX() + layout.sizeX() - 1, o.getY() + layout.sizeY() - 1, o.getZ() + layout.sizeZ() - 1);
    }
}
