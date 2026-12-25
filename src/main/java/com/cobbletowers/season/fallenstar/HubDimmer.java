package com.cobbletowers.season.fallenstar;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.protocol.game.ClientboundLightUpdatePacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Lights out: the people in the hub are told a dimmer light for its chunks, spreading out from the Observatory, and the true light afterwards. No block
 * and no light in the world changes, so there is nothing to put right after a crash; a chunk somebody loads again comes with its true light and is dimmed
 * again. A few chunks a tick, and each is worked out once for everybody.
 */
final class HubDimmer {

    private static final int CHUNKS_A_TICK = 1, WORK_A_TICK = 2;

    private final ServerLevel level;
    private final Vec3 middle;
    private final List<ChunkPos> chunks = new ArrayList<>();
    private final Map<Long, ClientboundLightUpdatePacket> dimmed = new HashMap<>();
    private final Map<UUID, Told> told = new HashMap<>();
    private double lights = 1;

    private static final class Told {
        final ServerPlayer player;
        final LongOpenHashSet dark = new LongOpenHashSet();
        boolean leaving;

        Told(ServerPlayer player) {
            this.player = player;
        }
    }

    HubDimmer(ServerLevel level, AABB hub, Vec3 middle) {
        this.level = level;
        this.middle = middle;
        for (int x = (int) Math.floor(hub.minX) >> 4; x <= (int) Math.floor(hub.maxX) >> 4; x++) {
            for (int z = (int) Math.floor(hub.minZ) >> 4; z <= (int) Math.floor(hub.maxZ) >> 4; z++) chunks.add(new ChunkPos(x, z));
        }
        chunks.sort(Comparator.comparingDouble(c -> Math.hypot(c.getMiddleBlockX() - middle.x, c.getMiddleBlockZ() - middle.z)));
    }

    boolean of(ServerLevel other) {
        return level == other;
    }

    /** Once a second: who is in the hub, and how bright its lights are. Everybody else gets the true light back. */
    void show(double want, List<ServerPlayer> here) {
        if (want != lights) {
            lights = want;
            dimmed.clear();
        }
        for (Told t : told.values()) t.leaving = lights >= 1 || !here.contains(t.player);
        if (lights < 1) for (ServerPlayer p : here) {
            if (p.serverLevel() == level && (!told.containsKey(p.getUUID()) || told.get(p.getUUID()).player != p)) told.put(p.getUUID(), new Told(p));
        }
    }

    boolean busy() {
        return !told.isEmpty();
    }

    void tick() {
        int work = WORK_A_TICK;
        for (Iterator<Told> it = told.values().iterator(); it.hasNext();) {
            Told t = it.next();
            if (t.player.hasDisconnected() || t.player.serverLevel() != level) {
                it.remove();
                continue;
            }
            int sent = 0;
            for (ChunkPos c : chunks) {
                long key = c.toLong();
                boolean has = t.player.getChunkTrackingView().contains(c) && !t.player.connection.chunkSender.isPending(key);
                if (!has) {
                    t.dark.remove(key);
                    continue;
                }
                if (sent >= CHUNKS_A_TICK || t.dark.contains(key) != t.leaving) continue;
                if (t.leaving) {
                    t.player.connection.send(bright(c));
                    t.dark.remove(key);
                } else {
                    ClientboundLightUpdatePacket packet = dimmed.get(key);
                    if (packet == null) {
                        if (work-- <= 0) break;
                        packet = dark(c);
                        if (packet == null) continue;
                        dimmed.put(key, packet);
                    }
                    t.player.connection.send(packet);
                    t.dark.add(key);
                }
                sent++;
            }
            if (t.leaving && t.dark.isEmpty()) it.remove();
        }
    }

    /** Everybody's true light at once: for a stop in the middle of a show. */
    void clear() {
        Map<Long, ClientboundLightUpdatePacket> once = new HashMap<>();
        for (Told t : told.values()) {
            if (t.player.hasDisconnected() || t.player.serverLevel() != level) continue;
            for (ChunkPos c : chunks) if (t.dark.contains(c.toLong()) && t.player.getChunkTrackingView().contains(c)) t.player.connection.send(once.computeIfAbsent(c.toLong(), k -> bright(c)));
        }
        told.clear();
        dimmed.clear();
    }

    private ClientboundLightUpdatePacket bright(ChunkPos c) {
        return new ClientboundLightUpdatePacket(c, level.getLightEngine(), new BitSet(), null);
    }

    /** The packet holds its own copy of the light, so it may be changed here. */
    private ClientboundLightUpdatePacket dark(ChunkPos c) {
        LevelChunk chunk = level.getChunkSource().getChunkNow(c.x, c.z);
        if (chunk == null) return null;
        ClientboundLightUpdatePacket packet = bright(c);
        double[] away = new double[256];
        for (int i = 0; i < 256; i++) away[i] = Math.hypot(c.getMinBlockX() + (i & 15) + 0.5 - middle.x, c.getMinBlockZ() + (i >> 4) + 0.5 - middle.z);
        int[][] table = new int[256][];                     // by column: what each of the sixteen lights becomes
        for (int i = 0; i < 256; i++) {
            table[i] = new int[16];
            for (int l = 0; l < 16; l++) table[i][l] = StagePlan.dim(l, lights, away[i]);
        }
        for (byte[] light : packet.getLightData().getBlockUpdates()) {
            for (int b = 0; b < light.length; b++) {
                int pair = light[b] & 0xFF;
                if (pair == 0) continue;
                int column = (b * 2) & 255;                 // two cells side by side in x share a byte
                light[b] = (byte) (table[column][pair & 15] | table[column + 1][pair >> 4] << 4);
            }
        }
        return packet;
    }
}
