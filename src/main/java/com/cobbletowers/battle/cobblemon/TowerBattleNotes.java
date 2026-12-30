package com.cobbletowers.battle.cobblemon;

import com.cobbletowers.TowerLog;
import com.cobblemon.mod.common.battles.ShowdownInterpreter;
import com.cobblemon.mod.common.battles.dispatch.InterpreterInstruction;
import kotlin.Unit;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/**
 * The battle-log lines tower-fx.js writes ("Tower effects are in play.", a boss phase's announcement, an enraged
 * Pokemon) as Showdown {@code |message|} lines. Cobblemon 1.8 has no instruction for {@code message} (nor for
 * {@code -message}), and prints any line it cannot interpret raw and red, so players read
 * "|-message|Tower effects are in play." in every tower fight (found 29 Nov 2026). This gives {@code message} an
 * instruction: the text alone, in gold, in its turn.
 */
public final class TowerBattleNotes {

    static final String INSTRUCTION = "message";
    static final int MAX_LENGTH = 200;

    private TowerBattleNotes() {}

    public static void install() {
        try {
            ShowdownInterpreter.registerUpdateInstructionParser(INSTRUCTION, (battle, instructionSet, message, rest) -> {
                String text = textOf(message.getRawMessage());
                Component line = Component.literal(text).withStyle(ChatFormatting.GOLD);
                return (InterpreterInstruction) pokemonBattle -> pokemonBattle.dispatchGo(() -> {
                    pokemonBattle.broadcastChatMessage(line);
                    try {
                        com.cobbletowers.cue.BossPhaseCue.onNote(pokemonBattle.getPlayers(), text);
                    } catch (RuntimeException ex) {
                        TowerLog.warn("A boss phase's callout failed; the battle goes on: {}", ex.toString());
                    }
                    return Unit.INSTANCE;
                });
            });
        } catch (RuntimeException | LinkageError ex) {
            // An older or newer Cobblemon without this hook: the notes stay raw, nothing else is affected.
            TowerLog.warn("Tower battle notes could not be registered with Cobblemon: {}", ex.toString());
        }
    }

    /** "|message|Tower effects are in play." -> "Tower effects are in play." (the whole rest, so a '|' in it survives). */
    static String textOf(String raw) {
        String text = raw == null ? "" : raw;
        String prefix = "|" + INSTRUCTION + "|";
        int at = text.indexOf(prefix);
        if (at >= 0) text = text.substring(at + prefix.length());
        text = text.strip();
        return text.length() > MAX_LENGTH ? text.substring(0, MAX_LENGTH) : text;
    }
}
