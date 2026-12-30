package com.cobbletowers.cue;

import com.cobbletowers.definition.MilestoneDefinition;
import com.cobbletowers.definition.TowerDefinitionRegistry;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Collection;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/**
 * A boss phase (P58) as a moment, not only a line in the battle log: when tower-fx.js announces one, the party hears the boss and reads the
 * phase's name and what it changes in the middle of the screen. A phase is known by its announcement, the one text both halves share, so
 * a relic's phase or any other battle note shows nothing. Server thread only.
 */
public final class BossPhaseCue {

    private static final int SECONDS = 6;

    private BossPhaseCue() {}

    /** Called with every note tower-fx.js writes to a battle; does nothing unless it announces a boss phase. */
    public static void onNote(Iterable<ServerPlayer> players, String note) {
        Optional<String> name = phaseName(TowerDefinitionRegistry.content().milestones().values(), note);
        if (name.isEmpty()) return;
        var cue = TowerCues.callout("BOSS PHASE", TowerCues.RED, name.get(), note, "", SECONDS);
        for (ServerPlayer player : players) {
            player.playNotifySound(SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 0.5f, 1.2f);
            // A client without cues already has the announcement in its battle log.
            if (TowerCues.canCue(player)) TowerCues.show(player, cue, true, true);
        }
    }

    /** Pure: the name of the boss phase that {@code note} announces, if it announces one. */
    static Optional<String> phaseName(Collection<MilestoneDefinition> milestones, String note) {
        if (note == null || note.isEmpty()) return Optional.empty();
        for (MilestoneDefinition milestone : milestones) {
            for (JsonElement element : milestone.phases()) {
                JsonObject phase = element.getAsJsonObject();
                if (phase.has("announce") && phase.has("name") && note.equals(phase.get("announce").getAsString())) {
                    return Optional.of(phase.get("name").getAsString());
                }
            }
        }
        return Optional.empty();
    }
}
