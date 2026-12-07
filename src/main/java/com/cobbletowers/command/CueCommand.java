package com.cobbletowers.command;

import com.cobbletowers.cue.CueLevel;
import com.cobbletowers.cue.TowerCues;
import com.cobbletowers.intermission.IntermissionCues;
import com.cobbletowers.persistence.TowerCueLevelStore;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;

/**
 * {@code /tower cues [full|essentials|off]} (owner, 4 Dec 2026): how much of the tower cues a player sees, so experienced players can
 * turn the hints down. With no word it says the current level and offers the three as buttons.
 */
public final class CueCommand {

    private CueCommand() {}

    /** Hung off the /tower node and open to players (see {@link PlayCommand}). */
    public static List<LiteralArgumentBuilder<CommandSourceStack>> playerCommands() {
        return List.of(Commands.literal("cues")
                .executes(CueCommand::show)
                .then(Commands.argument("level", StringArgumentType.word())
                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(
                                java.util.Arrays.stream(CueLevel.values()).map(CueLevel::word), builder))
                        .executes(CueCommand::set)));
    }

    private static int show(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        CueLevel now = TowerCues.level(player);
        player.sendSystemMessage(Component.literal("Tower cues: ").withColor(0xDCE0EC)
                .append(Component.literal(now.label()).withColor(0xF6D270))
                .append(Component.literal("  ·  " + now.blurb()).withColor(0x9AA0B4)));
        MutableComponent line = Component.literal("Set: ").withColor(0x9AA0B4);
        for (CueLevel level : CueLevel.values()) {
            line.append(button(level, level == now)).append(Component.literal(" "));
        }
        player.sendSystemMessage(line);
        return 1;
    }

    private static Component button(CueLevel level, boolean current) {
        String command = "/tower cues " + level.word();
        return Component.literal("[" + level.label() + "]").withStyle(style -> style
                .withColor(current ? 0xF6D270 : 0x6FC3C8)
                .withUnderlined(current)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal(level.blurb()))));
    }

    private static int set(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        String word = StringArgumentType.getString(context, "level");
        var level = CueLevel.parse(word);
        if (level.isEmpty()) {
            player.sendSystemMessage(Component.literal("Tower cues are full, essentials or off.").withColor(0xF0A03C));
            return 0;
        }
        TowerCueLevelStore.get(context.getSource().getServer()).set(player.getUUID(), level.get());
        IntermissionCues.levelChanged(player);
        player.sendSystemMessage(Component.literal("Tower cues set to ").withColor(0xDCE0EC)
                .append(Component.literal(level.get().label()).withColor(0xF6D270))
                .append(Component.literal("  ·  " + level.get().blurb()).withColor(0x9AA0B4)));
        return 1;
    }
}
