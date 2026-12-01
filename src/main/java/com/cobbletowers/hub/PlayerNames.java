package com.cobbletowers.hub;

import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** A player's name for display: the online player's, else the server's profile cache. Each caller picks its own fallback. */
public final class PlayerNames {

    private PlayerNames() {}

    public static Optional<String> of(MinecraftServer server, UUID id) {
        ServerPlayer online = server.getPlayerList().getPlayer(id);
        if (online != null) return Optional.of(online.getGameProfile().getName());
        var cache = server.getProfileCache();
        return cache == null ? Optional.empty() : cache.get(id).map(com.mojang.authlib.GameProfile::getName);
    }

    /** {@link #of}, or {@code fallback}. */
    public static String orElse(MinecraftServer server, UUID id, String fallback) {
        return of(server, id).orElse(fallback);
    }
}
