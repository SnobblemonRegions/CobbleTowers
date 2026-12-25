package com.cobbletowers.season.fallenstar;

import eu.pb4.polymer.virtualentity.api.ElementHolder;
import eu.pb4.polymer.virtualentity.api.attachment.HolderAttachment;
import java.util.Collection;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.phys.Vec3;

/**
 * Holds a thing that one player alone sees: around their own eyes, or at a fixed place. Polymer's own ManualAttachment cannot be used: it attaches
 * itself inside its constructor, and the holder then asks for the position before the attachment knows it. Whoever makes one ticks and destroys it by
 * hand.
 *
 * @param place null to go along with the player's eyes
 */
record Eyes(ElementHolder holder, ServerPlayer player, ServerLevel level, Vec3 place) implements HolderAttachment {

    /** Attaches the thing and shows it to the player. */
    static void open(ElementHolder holder, ServerPlayer player, Vec3 place) {
        holder.setAttachment(new Eyes(holder, player, player.serverLevel(), place));
        holder.startWatching(player.connection);
    }

    @Override
    public Vec3 getPos() {
        return place != null ? place : player.position().add(0, player.getEyeHeight(), 0);
    }

    @Override
    public ServerLevel getWorld() {
        return level;
    }

    @Override
    public void destroy() {
        if (holder.getAttachment() == this) holder.setAttachment(null);
    }

    @Override
    public void updateCurrentlyTracking(Collection<ServerGamePacketListenerImpl> players) {}

    @Override
    public void updateTracking(ServerGamePacketListenerImpl player) {}
}
