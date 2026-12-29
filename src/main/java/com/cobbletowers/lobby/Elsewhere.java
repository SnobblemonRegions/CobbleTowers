package com.cobbletowers.lobby;

import com.cobbletowers.battle.cobblemon.PartyStorage;
import java.lang.reflect.Method;
import java.util.UUID;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** What a player may be in the middle of when their team starts a tower: a start would tear them out of it. */
final class Elsewhere {

    /** Answers for raids; only a CobbleRaids that has it is asked. */
    private static final String RAIDS = "com.cobbleraids.api.RaidPresence";

    private static Method raids;
    private static boolean looked;

    private Elsewhere() {}

    /** Why the player cannot be taken along now, to follow their name; null when nothing keeps them. */
    static String reason(ServerPlayer player) {
        return reason(PartyStorage.inBattle(player), player.level().dimension().location(), inRaid(player.getUUID()));
    }

    static String reason(boolean battle, ResourceLocation world, boolean raid) {
        if (battle) return "is in a battle";
        if (world.getNamespace().equals("ascensionlib") && world.getPath().startsWith("atlas")) return "is on a Charter island";
        if (raid) return "is in a raid or a raid lobby";
        return null;
    }

    private static boolean inRaid(UUID player) {
        if (!looked) {
            looked = true;
            try {
                if (FabricLoader.getInstance().isModLoaded("cobbleraids")) raids = Class.forName(RAIDS).getMethod("isBusy", UUID.class);
            } catch (ReflectiveOperationException | LinkageError older) {
                // a CobbleRaids without the call: no check
            }
        }
        if (raids == null) return false;
        try {
            return Boolean.TRUE.equals(raids.invoke(null, player));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
            raids = null;
            return false;
        }
    }
}
