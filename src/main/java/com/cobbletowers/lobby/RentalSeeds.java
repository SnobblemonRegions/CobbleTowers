package com.cobbletowers.lobby;

import java.time.LocalDate;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;

/**
 * The seed of a non-trial Rental Draft (audit 1.0.18, item 11): fixed per player, tower and trial day, so toggling the
 * mode, leaving and rejoining, or walking between hub gates deals the same packs again instead of a fresh roll at the
 * God Pack. The lobby and the hub gates use the same seed, so a gate draft and a lobby draft agree.
 */
public final class RentalSeeds {

    private RentalSeeds() {}

    /** Today's seed for this player at this tower on this server. */
    public static long of(MinecraftServer server, UUID player, ResourceLocation tower) {
        return of(server.overworld().getSeed(), player, tower, com.cobbletowers.trial.TrialService.today());
    }

    /** Pure form: the same inputs always give the same seed. {@code salt} keeps servers apart (the world seed). */
    public static long of(long salt, UUID player, ResourceLocation tower, LocalDate day) {
        long h = mix(salt ^ 0x52454E54414CL);
        h = mix(h ^ player.getMostSignificantBits());
        h = mix(h ^ player.getLeastSignificantBits());
        h = mix(h ^ tower.toString().hashCode());
        return mix(h ^ day.toEpochDay());
    }

    /** SplitMix64's finaliser. */
    private static long mix(long z) {
        z += 0x9E3779B97F4A7C15L;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }
}
