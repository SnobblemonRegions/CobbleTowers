package com.cobbletowers.season.fallenstar;

import com.cobbletowers.TowerLog;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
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
                .then(Commands.literal("dryrun").executes(c -> run(c, ObservatoryCommand::dryrun)))
                .then(Commands.literal("place").executes(c -> run(c, s -> place(s, false)))
                        .then(Commands.literal("force").executes(c -> run(c, s -> place(s, true)))))
                .then(Commands.literal("undo").executes(c -> run(c, s -> undo(s, false)))
                        .then(Commands.literal("force").executes(c -> run(c, s -> undo(s, true)))))
                .then(Commands.literal("status").executes(c -> run(c, ObservatoryCommand::status)))
                .then(Commands.literal("lanterns").executes(c -> run(c, s -> {
                    String lines = FallenStar.lanternLines(s.getServer());
                    if (lines == null) throw new IOException("The Tower Hub has not been built here.");
                    TowerLog.info("For config/ascensionlib-season.json: {}", lines);
                    s.sendSuccess(() -> Component.literal("For config/ascensionlib-season.json (click to copy, also in the log): " + lines).withStyle(st -> st.withClickEvent(
                            new net.minecraft.network.chat.ClickEvent(net.minecraft.network.chat.ClickEvent.Action.COPY_TO_CLIPBOARD, lines))), false);
                    return 1;
                })))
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

    private static void say(CommandSourceStack source, String text) {
        source.sendSuccess(() -> Component.literal(text), false);
    }

    private static ObservatoryStore.Stage stage(CommandSourceStack source) {
        return ObservatoryStore.get(source.getServer()).stage();
    }

    private static UUID who(CommandSourceStack source) {
        return source.getPlayer() == null ? null : source.getPlayer().getUUID();
    }

    private static int dryrun(CommandSourceStack source) throws IOException {
        if (stage(source) != ObservatoryStore.Stage.NONE) throw new IOException("The Observatory already stands or is half built. See status.");
        var site = ObservatoryBuilder.site(source.getServer(), FallenStar.config());
        var survey = ObservatoryBuilder.survey(source.getServer(), site);
        report(source, site, survey);
        say(source, "The whole list: " + ObservatoryBuilder.writeSurvey(source.getServer(), site, survey));
        return 1;
    }

    private static void report(CommandSourceStack source, ObservatoryBuilder.Site site, ObservatoryBuilder.Survey s) {
        var box = ObservatoryBuilder.box(site);
        say(source, "Observatory: " + (int) box.minX + " " + (int) box.minY + " " + (int) box.minZ + " to " + ((int) box.maxX - 1) + " " + ((int) box.maxY - 1)
                + " " + ((int) box.maxZ - 1) + " in " + site.level().dimension().location() + ". " + s.change() + " blocks would change.");
        say(source, "Most replaced: " + s.replaced().entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed()).limit(12)
                .map(e -> e.getValue() + " " + e.getKey().replace("minecraft:", "")).collect(Collectors.joining(", ")));
        if (!s.data().isEmpty()) say(source, "Blocks with something inside: " + first(s.data()));
        if (s.foreign() > 0) say(source, s.foreign() + " blocks are not as the hub was built: " + first(s.foreignAt()));
        if (!s.entities().isEmpty()) say(source, "Standing there (they are not moved): " + s.entities());
    }

    private static String first(List<String> all) {
        return String.join(", ", all.subList(0, Math.min(6, all.size()))) + (all.size() > 6 ? " and " + (all.size() - 6) + " more" : "");
    }

    private static int place(CommandSourceStack source, boolean force) throws IOException {
        if (ObservatoryBuilder.busy()) throw new IOException("It is being worked on: " + ObservatoryBuilder.percent() + "%.");
        ObservatoryBuilder.Site site = null;
        if (stage(source) == ObservatoryStore.Stage.NONE) {
            site = ObservatoryBuilder.site(source.getServer(), FallenStar.config());
            var survey = ObservatoryBuilder.survey(source.getServer(), site);
            if (!survey.clean() && !force) {
                report(source, site, survey);
                throw new IOException("Nothing was changed. Look at the list, then use: /cobbletowers observatory place force");
            }
        }
        ObservatoryBuilder.place(source.getServer(), site, FallenStar.config(), who(source));
        say(source, "Building. The old blocks are saved in the world folder: cobbletowers/observatory/" + ObservatoryStore.get(source.getServer()).backup());
        BlockPos corner = ObservatoryStore.get(source.getServer()).corner();
        int[] atlas = HubPlan.load().atlas();
        say(source, "Set the Charting Atlas by hand at " + corner.offset(atlas[0], atlas[1], atlas[2]).toShortString() + " when it stands.");
        return 1;
    }

    private static int undo(CommandSourceStack source, boolean force) throws IOException {
        if (ObservatoryBuilder.busy()) throw new IOException("It is being worked on: " + ObservatoryBuilder.percent() + "%.");
        if (stage(source) == ObservatoryStore.Stage.NONE) throw new IOException("The Observatory does not stand.");
        List<String> added = ObservatoryBuilder.added(source.getServer());
        if (!added.isEmpty() && !force) {
            throw new IOException("Set there since, and lost with an undo: " + first(added) + ". Take them out first, or use: /cobbletowers observatory undo force");
        }
        FallenStar.clear();
        ObservatoryBuilder.undo(source.getServer(), FallenStar.config(), who(source));
        say(source, "Putting the old blocks back.");
        return 1;
    }

    private static int status(CommandSourceStack source) {
        ObservatoryStore store = ObservatoryStore.get(source.getServer());
        String at = store.stage() == ObservatoryStore.Stage.NONE ? "" : " at " + store.corner().toShortString() + " in " + store.dimension().orElse(null)
                + ", backup " + store.backup();
        String work = ObservatoryBuilder.busy() ? ", working: " + ObservatoryBuilder.percent() + "%"
                : store.stage() == ObservatoryStore.Stage.PLACING || store.stage() == ObservatoryStore.Stage.REMOVING ? ", stopped half way: run place or undo" : "";
        say(source, "Observatory: " + store.stage().name().toLowerCase(java.util.Locale.ROOT) + at + work + ". Season " + (SeasonBridge.enabled() ? "on, " + SeasonBridge.day() : "off")
                + ". " + FallenStar.drawn() + " things drawn.");
        return 1;
    }
}
