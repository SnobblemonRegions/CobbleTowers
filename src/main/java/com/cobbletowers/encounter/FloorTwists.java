package com.cobbletowers.encounter;

import com.cobbletowers.cue.TowerCues;
import com.cobbletowers.definition.BossPoolDefinition;
import com.cobbletowers.definition.FloorTwist;
import com.cobbletowers.modifier.DraftService;
import com.cobbletowers.modifier.ModifierEffects;
import com.google.gson.JsonArray;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** The rule of the floor a run stands on ({@link FloorTwist}): what the boss battle carries and what the party is told. */
final class FloorTwists {

    private FloorTwists() {}

    static Optional<FloorTwist> of(FloorSetup setup) {
        if (setup.floor().milestone().isPresent()) return Optional.empty();   // a milestone boss has phases of its own
        BossPoolDefinition pool = setup.floor().bossPoolId().map(id -> setup.content().bossPools().get(id)).orElse(null);
        if (pool == null) return Optional.empty();
        ModifierEffects drafted = DraftService.effects(setup.run());
        boolean fieldTaken = setup.floor().weather().isPresent() || drafted.weather().isPresent() || drafted.terrain().isPresent();
        int floor = setup.run().floorIndex();
        return FloorTwist.forFloor(pool.twists(), setup.run().seed(), setup.tower().ascensionOf(floor), setup.tower().contentFloor(floor), fieldTaken);
    }

    static JsonArray ops(FloorSetup setup) {
        return of(setup).map(FloorTwist::ops).orElseGet(JsonArray::new);
    }

    /** Puts the rule in chat, where it can be read again during the fight; the floor's callout shows it too. */
    static void tell(FloorTwist twist, List<ServerPlayer> fighters) {
        for (ServerPlayer player : fighters) {
            player.sendSystemMessage(Component.literal("Floor rule: " + twist.name() + ". ").withStyle(ChatFormatting.GOLD)
                    .append(Component.literal(twist.text()).withStyle(ChatFormatting.GRAY)));
        }
    }
}
