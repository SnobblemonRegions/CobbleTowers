package com.cobbletowers.command;

import com.cobbletowers.trick.HauntedRare;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/**
 * {@code /tower rare}: one throw at the Haunted rare of a treat (P58). The chat line's [Throw] button runs it. Also
 * kept as {@code /cobbletowers rare} for operators.
 */
public final class RareCommand {

    private RareCommand() {}

    /** Hung off the /tower node and open to players (see {@link PlayCommand}). */
    public static List<LiteralArgumentBuilder<CommandSourceStack>> playerCommands() {
        return List.of(Commands.literal("rare").executes(RareCommand::throwOnce));
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("cobbletowers").then(Commands.literal("rare").executes(RareCommand::throwOnce)));
    }

    private static int throwOnce(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        var player = context.getSource().getPlayerOrException();
        String line = HauntedRare.throwBy(context.getSource().getServer(), player);
        if (!line.isEmpty()) player.sendSystemMessage(Component.literal(line));
        return 1;
    }
}
