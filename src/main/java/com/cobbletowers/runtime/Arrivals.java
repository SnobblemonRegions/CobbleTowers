package com.cobbletowers.runtime;

import java.util.Comparator;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;

/** Keeps a change of place from loading a chunk while the server waits. */
public final class Arrivals {

    /** Ends by itself unless asked for again, so nothing has to remember to give it back. */
    static final int HELD_TICKS = 60;
    /** The chunk stood in and those next to it. */
    private static final int AROUND = 1;
    private static final TicketType<ChunkPos> ARRIVAL =
            TicketType.create("cobbletowers_arrival", Comparator.comparingLong(ChunkPos::toLong), HELD_TICKS);

    private Arrivals() {}

    static void install() {
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) -> forgetOldFloor(player));
    }

    /**
     * The game remembers the block a player stands on and keeps it through a change of world. In the player's next tick it looks at that block, at
     * its old coordinates in the new world: a chunk nobody has loaded, which held the server for 200 to 500 ms at every way into the tower
     * (load test, 26 Dec 2026). A player who is not on the ground has no such block; their next movement finds the new one.
     */
    static void forgetOldFloor(ServerPlayer player) {
        player.setOnGround(false);
    }

    /** Asks for the chunks around a place somebody will be sent to, and keeps them for {@link #HELD_TICKS}. Never waits. */
    static void expect(ServerLevel level, double x, double z) {
        ChunkPos chunk = new ChunkPos(BlockPos.containing(x, 0, z));
        level.getChunkSource().addRegionTicket(ARRIVAL, chunk, AROUND, chunk);
    }

    /** Whether somebody can be sent there without the server waiting for a chunk. */
    static boolean ready(ServerLevel level, double x, double z) {
        ChunkPos chunk = new ChunkPos(BlockPos.containing(x, 0, z));
        for (int dx = -AROUND; dx <= AROUND; dx++) {
            for (int dz = -AROUND; dz <= AROUND; dz++) {
                if (level.getChunkSource().getChunkNow(chunk.x + dx, chunk.z + dz) == null) return false;
            }
        }
        return true;
    }
}
