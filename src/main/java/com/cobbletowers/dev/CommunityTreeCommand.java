package com.cobbletowers.dev;

import com.cobbletowers.hub.CommunityTree;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/**
 * {@code /cobbletowers tree hang <count>}: hangs that many ornaments for made-up players, so the Community Tree's stages can be seen on the
 * test rig without that many champion clears. Dev build only.
 */
public final class CommunityTreeCommand {

    private CommunityTreeCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("cobbletowers")
                .then(Commands.literal("tree")
                        .requires(source -> source.hasPermission(2))
                        .then(Commands.literal("hang")
                                .then(Commands.argument("count", IntegerArgumentType.integer(1, 2000)).executes(context -> {
                                    int count = IntegerArgumentType.getInteger(context, "count");
                                    for (int i = 0; i < count; i++) {
                                        CommunityTree.hang(context.getSource().getServer(), UUID.randomUUID(), "dev");
                                    }
                                    context.getSource().sendSuccess(() -> Component.literal("Hung " + count + " test ornaments."), false);
                                    return count;
                                })))));
    }
}
