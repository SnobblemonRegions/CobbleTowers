package com.cobbletowers.season.fallenstar;

import com.cobbletowers.TowerLog;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import java.io.IOException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/**
 * {@code /cobbletowers observatory dryrun | place [force] | undo [force] | status | lanterns | reload}, for operators. {@code force} is asked for when something
 * that is not the hub's own would be replaced, or lost on the way back.
 */
final class ObservatoryCommand {

    private interface Step {
        int run(CommandSourceStack source) throws IOException;
    }

    private ObservatoryCommand() {}

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("cobbletowers").then(Commands.literal("observatory")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("dryrun").executes(c -> run(c, s -> begin(s, ObservatoryBuilder.Kind.DRYRUN, false))))
                .then(Commands.literal("place").executes(c -> run(c, s -> begin(s, ObservatoryBuilder.Kind.PLACE, false)))
                        .then(Commands.literal("force").executes(c -> run(c, s -> begin(s, ObservatoryBuilder.Kind.PLACE, true)))))
                .then(Commands.literal("undo").executes(c -> run(c, s -> begin(s, ObservatoryBuilder.Kind.UNDO, false)))
                        .then(Commands.literal("force").executes(c -> run(c, s -> begin(s, ObservatoryBuilder.Kind.UNDO, true)))))
                .then(Commands.literal("status").executes(c -> run(c, ObservatoryCommand::status)))
                .then(Commands.literal("lanterns").executes(c -> run(c, s -> {
                    String lines = FallenStar.lanternLines(s.getServer());
                    if (lines == null) throw new IOException("The Tower Hub has not been built here.");
                    TowerLog.info("For config/ascensionlib-season.json: {}", lines);
                    s.sendSuccess(() -> Component.literal("For config/ascensionlib-season.json (click to copy, also in the log): " + lines).withStyle(st -> st.withClickEvent(
                            new net.minecraft.network.chat.ClickEvent(net.minecraft.network.chat.ClickEvent.Action.COPY_TO_CLIPBOARD, lines))), false);
                    return 1;
                })))
                .then(Commands.literal("keepers").executes(c -> run(c, s -> keepers(s, java.util.List.of(1, 2, 3, 4, 5, 6))))
                        .then(Commands.literal("stop").executes(c -> run(c, s -> keepers(s, java.util.List.of()))))
                        .then(Commands.argument("lamp", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 6))
                                .executes(c -> run(c, s -> keepers(s, java.util.List.of(com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "lamp")))))))
                .then(Commands.literal("reload").executes(c -> run(c, s -> {
                    FallenStar.reload();
                    say(s, "Read again: " + FallenStar.config());
                    return 1;
                })))));
    }

    private static int run(CommandContext<CommandSourceStack> context, Step step) {
        try {
            return step.run(context.getSource());
        } catch (IOException ex) {
            context.getSource().sendFailure(Component.literal(ex.getMessage()));
        } catch (RuntimeException ex) {
            TowerLog.error("The Observatory command failed", ex);
            context.getSource().sendFailure(Component.literal("That failed; the log says why."));
        }
        return 0;
    }

    private static int keepers(CommandSourceStack source, java.util.List<Integer> who) throws IOException {
        String no = FallenStar.askPass(who);
        if (no != null) throw new IOException(no);
        say(source, who.isEmpty() ? "They are gone." : "Look up from the hub, over the Observatory: " + who.size() + " pass by, " + KeeperPass.PASS / 1000 + " seconds each. Lit or not does not matter here.");
        return 1;
    }

    private static void say(CommandSourceStack source, String text) {
        source.sendSuccess(() -> Component.literal(text), false);
    }

    private static int begin(CommandSourceStack source, ObservatoryBuilder.Kind kind, boolean force) throws IOException {
        ObservatoryBuilder.begin(kind, force, FallenStar.config(), source);
        say(source, "Looking at the place first; the answer comes in a few seconds (also in the log and in status).");
        return 1;
    }

    private static int status(CommandSourceStack source) {
        ObservatoryStore store = ObservatoryStore.get(source.getServer());
        String at = store.stage() == ObservatoryStore.Stage.NONE ? store.backup().isEmpty() ? "" : " (taken away; its backup is " + store.backup() + ")" : " at " + store.corner().toShortString() + " in " + store.dimension().orElse(null)
                + ", backup " + store.backup();
        String work = ObservatoryBuilder.busy() ? ", working: " + ObservatoryBuilder.doing()
                : store.stage() == ObservatoryStore.Stage.PLACING || store.stage() == ObservatoryStore.Stage.REMOVING ? ", stopped half way: run place or undo" : "";
        say(source, "Observatory: " + store.stage().name().toLowerCase(java.util.Locale.ROOT) + at + work + ". Season " + (SeasonBridge.enabled() ? "on, " + SeasonBridge.day() : "off")
                + ". " + FallenStar.drawn() + " things drawn." + (ObservatoryBuilder.busy() || ObservatoryBuilder.doing().isEmpty() ? "" : " Last answer: " + ObservatoryBuilder.doing()));
        return 1;
    }
}
