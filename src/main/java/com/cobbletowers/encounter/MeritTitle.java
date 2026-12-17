package com.cobbletowers.encounter;

import com.cobbletowers.encounter.TowerLevelPolicy.Experience;
import com.cobbletowers.persistence.PersistedRun;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * The title a party sees as it arrives on floor 1: how aware the bosses are of the party's merit, which is the experience band
 * {@link RunExperience} pitches floors 1 to 5 at. The numbers come from {@link TowerLevelPolicy}, so the words cannot drift from the
 * difficulty. Shown on the run's first floor only, never on a later cycle's floor 1 (the ramp does not apply there).
 *
 * <p>The game draws a title at four times text size and a subtitle at twice, so only the band name is short enough to be the title: the
 * sentence goes under it and the level detail above the hotbar.
 */
public final class MeritTitle {

    static final int GOLD = 0xF2C744;
    static final int PIPS = 0x55FFFF;
    static final int GREY = 0xAAAAAA;

    private MeritTitle() {}

    /** The words for a band; {@code onThreatBand} swaps the title, because the Threat band chose the difficulty. */
    record Words(String title, String band, String pips, String detail) {}

    static Words words(Experience experience, boolean onThreatBand) {
        String title = onThreatBand ? "The Threat band sets the pace" : switch (experience) {
            case NEWCOMER -> "The bosses underestimate you";
            case LEARNING -> "The bosses have heard of you";
            case VETERAN -> "The bosses know your name";
        };
        String band = switch (experience) {
            case NEWCOMER -> "Newcomer";
            case LEARNING -> "Learning";
            case VETERAN -> "Veteran";
        };
        int filled = experience.ordinal() + 1;
        String pips = "◆".repeat(filled) + "◇".repeat(Experience.values().length - filled);
        int below = -TowerLevelPolicy.floorOffset(1, experience);
        String detail = "floor 1 starts " + below + " levels under your party";
        return new Words(title, band, pips, detail);
    }

    /** Sends the title to the fighters when this is the run's first floor. */
    public static void showOnFirstFloor(MinecraftServer server, PersistedRun run, List<ServerPlayer> fighters) {
        if (run.floorIndex() != 1 || fighters.isEmpty()) return;
        List<UUID> ids = new ArrayList<>(fighters.size());
        for (ServerPlayer player : fighters) ids.add(player.getUUID());
        Experience experience = RunExperience.of(server, run, ids);
        Words words = words(experience, run.options().entryThreat() > 0);
        Component title = Component.empty()
                .append(Component.literal(words.band() + " ").setStyle(Style.EMPTY.withColor(0xFFFFFF).withBold(true)))
                .append(Component.literal(words.pips()).setStyle(Style.EMPTY.withColor(PIPS)));
        Component subtitle = Component.literal(words.title()).setStyle(Style.EMPTY.withColor(GOLD));
        String detail = words.detail();
        Component actionBar = Component.literal(Character.toUpperCase(detail.charAt(0)) + detail.substring(1))
                .setStyle(Style.EMPTY.withColor(GREY));
        for (ServerPlayer player : fighters) {
            player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 70, 20));
            player.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
            player.connection.send(new ClientboundSetTitleTextPacket(title));
            player.connection.send(new ClientboundSetActionBarTextPacket(actionBar));
        }
    }
}
