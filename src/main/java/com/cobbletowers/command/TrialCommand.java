package com.cobbletowers.command;

import com.cobbletowers.definition.TrialPoolDefinition.Kind;
import com.cobbletowers.lobby.LobbyService;
import com.cobbletowers.mastery.LeaderboardRules;
import com.cobbletowers.mastery.LeaderboardRules.Board;
import com.cobbletowers.mastery.LeaderboardRules.Entry;
import com.cobbletowers.mastery.LeaderboardRules.Key;
import com.cobbletowers.mastery.LeaderboardRules.Mode;
import com.cobbletowers.persistence.TowerLeaderboardStore;
import com.cobbletowers.persistence.TowerTrialStore;
import com.cobbletowers.trial.TrialSchedule;
import com.cobbletowers.trial.TrialService;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * Trials in chat (P32): {@code /tower trial} shows today's trials and your standing, {@code /tower trial play
 * daily|weekly} takes one into your lobby, {@code /tower trial board daily|weekly [date]} shows results,
 * {@code /tower lastrun [share]} shows (or posts) your last run's report. Operator
 * tools: {@code /cobbletowers trialadmin}.
 */
public final class TrialCommand {

    private TrialCommand() {}

    /** One {@code /tower lastrun share} per player per minute: it posts to every player on the server. */
    static final long SHARE_COOLDOWN_MS = 60_000L;
    private static final java.util.Map<java.util.UUID, Long> LAST_SHARE = new java.util.concurrent.ConcurrentHashMap<>();

    /** Whole seconds until a player may share again, 0 when they may now. */
    static long shareWaitSeconds(Long lastShare, long now) {
        if (lastShare == null) return 0;
        long left = SHARE_COOLDOWN_MS - (now - lastShare);
        return left <= 0 ? 0 : (left + 999) / 1000;
    }

    public static List<LiteralArgumentBuilder<CommandSourceStack>> playerCommands() {
        LiteralArgumentBuilder<CommandSourceStack> trial = Commands.literal("trial")
                .executes(context -> info(context, null))
                .then(Commands.literal("daily").executes(context -> info(context, Kind.DAILY)))
                .then(Commands.literal("weekly").executes(context -> info(context, Kind.WEEKLY)))
                .then(Commands.literal("play")
                        .then(Commands.literal("daily").executes(context -> play(context, Kind.DAILY)))
                        .then(Commands.literal("weekly").executes(context -> play(context, Kind.WEEKLY))))
                .then(Commands.literal("board")
                        .then(boardFor("daily", Kind.DAILY))
                        .then(boardFor("weekly", Kind.WEEKLY)));
        LiteralArgumentBuilder<CommandSourceStack> contracts = Commands.literal("contracts")
                .executes(TrialCommand::contracts)
                .then(Commands.literal("reroll")
                        .then(Commands.literal("daily").then(Commands.argument("slot", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 3))
                                .executes(context -> reroll(context, com.cobbletowers.definition.ContractTemplateDefinition.Period.DAILY))))
                        .then(Commands.literal("weekly").then(Commands.argument("slot", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 2))
                                .executes(context -> reroll(context, com.cobbletowers.definition.ContractTemplateDefinition.Period.WEEKLY)))));
        // "lastrun", not "report": /tower report is the bug report (ReportCommand), and two literals of one name merge.
        LiteralArgumentBuilder<CommandSourceStack> report = Commands.literal("lastrun")
                .executes(context -> report(context, false))
                .then(Commands.literal("share").executes(context -> report(context, true)));
        LiteralArgumentBuilder<CommandSourceStack> summary = Commands.literal("summary")
                .then(Commands.literal("on").executes(context -> summary(context, false)))
                .then(Commands.literal("off").executes(context -> summary(context, true)));
        return List.of(trial, contracts, report, summary);
    }

    private static int report(CommandContext<CommandSourceStack> context, boolean share) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayerOrException();
        Optional<com.cobbletowers.mastery.RunReport> last = com.cobbletowers.mastery.RunSummaries.lastReportOf(player.getUUID());
        if (last.isEmpty()) {
            source.sendFailure(Component.literal("You have no finished run to report yet."));
            return 0;
        }
        if (share) {
            long now = System.currentTimeMillis();
            long left = shareWaitSeconds(LAST_SHARE.get(player.getUUID()), now);
            if (left > 0) {
                source.sendFailure(Component.literal("You can share your run again in " + left + "s."));
                return 0;
            }
            LAST_SHARE.values().removeIf(at -> now - at >= SHARE_COOLDOWN_MS);
            LAST_SHARE.put(player.getUUID(), now);
            String line = last.get().shareLine(com.cobbletowers.mastery.RunSummaries.lastPlayersOf(player.getUUID()));
            source.getServer().getPlayerList().broadcastSystemMessage(Component.literal(line).withStyle(ChatFormatting.GOLD), false);
            return 1;
        }
        for (String line : last.get().lines()) source.sendSuccess(() -> Component.literal(line), false);
        return 1;
    }

    private static int summary(CommandContext<CommandSourceStack> context, boolean quiet) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        TowerTrialStore store = TowerTrialStore.get(context.getSource().getServer());
        store.setQuiet(player.getUUID(), quiet);
        store.checkpoint(context.getSource().getServer());
        context.getSource().sendSuccess(() -> Component.literal(quiet
                ? "The login summary is off. Turn it back on in the Hall settings."
                : "The login summary is on."), false);
        return 1;
    }

    private static int contracts(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        for (String line : com.cobbletowers.contract.ContractService.describe(source.getServer(), source.getPlayerOrException().getUUID())) {
            source.sendSuccess(() -> Component.literal(line), false);
        }
        return 1;
    }

    private static int reroll(CommandContext<CommandSourceStack> context,
                              com.cobbletowers.definition.ContractTemplateDefinition.Period period) throws CommandSyntaxException {
        int slot = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(context, "slot") - 1;
        String reply = com.cobbletowers.contract.ContractService.reroll(context.getSource().getServer(),
                context.getSource().getPlayerOrException().getUUID(), period, slot);
        context.getSource().sendSuccess(() -> Component.literal(reply), false);
        return 1;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> boardFor(String word, Kind kind) {
        return Commands.literal(word)
                .executes(context -> board(context, kind, ""))
                .then(Commands.argument("period", StringArgumentType.word()).executes(context ->
                        board(context, kind, StringArgumentType.getString(context, "period"))));
    }

    public static void registerAdmin(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("cobbletowers")
                .then(Commands.literal("trialadmin")
                        .requires(source -> source.hasPermission(2))
                        .then(Commands.literal("day")
                                .then(Commands.argument("date", StringArgumentType.word()).executes(TrialCommand::day)))
                        .then(Commands.literal("roll")
                                .then(Commands.argument("date", StringArgumentType.word()).executes(TrialCommand::roll)))
                        .then(Commands.literal("reset")
                                .then(Commands.argument("player", EntityArgument.player()).executes(TrialCommand::reset)))));
    }

    // ---- players
    // ---------------------------------------------------------------------------------------------------

    private static int info(CommandContext<CommandSourceStack> context, Kind only) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayerOrException();
        for (Kind kind : only == null ? List.of(Kind.DAILY, Kind.WEEKLY) : List.of(only)) {
            for (String line : TrialService.describe(source.getServer(), player.getUUID(), kind)) {
                source.sendSuccess(() -> Component.literal(line), false);
            }
        }
        return 1;
    }

    private static int play(CommandContext<CommandSourceStack> context, Kind kind) throws CommandSyntaxException {
        String reply = LobbyService.selectTrial(context.getSource().getServer(), context.getSource().getPlayerOrException(), kind);
        context.getSource().sendSuccess(() -> Component.literal(reply), false);
        return 1;
    }

    private static int board(CommandContext<CommandSourceStack> context, Kind kind, String period) {
        CommandSourceStack source = context.getSource();
        Optional<TrialSchedule.Instance> current = TrialService.current(kind);
        String boardPath;
        if (period.isEmpty()) {
            if (current.isEmpty()) {
                source.sendFailure(Component.literal("There is no " + kind.name().toLowerCase(Locale.ROOT) + " trial on this server."));
                return 0;
            }
            boardPath = kind.name().toLowerCase(Locale.ROOT) + "/" + current.get().periodKey();
        } else {
            if (kind == Kind.DAILY) {
                try {
                    LocalDate.parse(period);
                } catch (DateTimeParseException ex) {
                    source.sendFailure(Component.literal("A daily board is named by date, like 2026-10-05."));
                    return 0;
                }
            }
            boardPath = kind.name().toLowerCase(Locale.ROOT) + "/" + period.toLowerCase(Locale.ROOT);
        }
        ResourceLocation id = ResourceLocation.tryParse("cobbletowers:" + boardPath);
        if (id == null) {
            source.sendFailure(Component.literal("That is not a board."));
            return 0;
        }
        TowerLeaderboardStore store = TowerLeaderboardStore.get(source.getServer());
        source.sendSuccess(() -> Component.literal((kind == Kind.DAILY ? "Daily Trial" : "Weekly Trial") + " " + boardPath.substring(boardPath.indexOf('/') + 1))
                .withStyle(ChatFormatting.GOLD), false);
        int shown = 0;
        for (Mode mode : List.of(Mode.SOLO, Mode.TEAM)) {
            List<Entry> entries = store.top(new Key(Board.TRIAL, id, mode), 10);
            source.sendSuccess(() -> Component.literal("  " + (mode == Mode.SOLO ? "Solo" : "Team")).withStyle(ChatFormatting.AQUA), false);
            if (entries.isEmpty()) source.sendSuccess(() -> Component.literal("    no entries yet").withStyle(ChatFormatting.GRAY), false);
            for (int i = 0; i < entries.size(); i++) {
                String row = TrialService.boardRow(i + 1, entries.get(i));
                source.sendSuccess(() -> Component.literal("    " + row), false);
                shown++;
            }
        }
        return shown;
    }

    // ---- operators
    // -------------------------------------------------------------------------------------------------

    /** Prints the rotating trials a date would hold, without starting anything (P46). */
    private static int roll(CommandContext<CommandSourceStack> context) {
        String raw = StringArgumentType.getString(context, "date");
        LocalDate date;
        try {
            date = LocalDate.parse(raw);
        } catch (DateTimeParseException ex) {
            context.getSource().sendFailure(Component.literal("A date looks like 2026-10-05."));
            return 0;
        }
        int shown = 0;
        for (Kind kind : Kind.values()) {
            var recipe = com.cobbletowers.definition.TrialRecipeRegistry.ofKind(kind);
            if (recipe.isEmpty()) {
                context.getSource().sendSuccess(() -> Component.literal(kind + ": no recipe is loaded."), false);
                continue;
            }
            TrialSchedule.Instance trial = TrialSchedule.of(recipe.get(), date);
            var entry = trial.entry();
            List<String> lines = new java.util.ArrayList<>();
            lines.add(kind + " " + trial.periodKey() + ": " + trial.title() + (trial.roll().isEmpty() ? " (featured)" : "") + ", " + trial.floors() + " floors");
            lines.add("  " + entry.tower().getPath() + ", " + entry.playlist().map(p -> p.getPath()).orElse("no house rule")
                    + ", level " + entry.enemyLevel() + ", mutators " + (entry.modifiers().isEmpty() ? "none"
                    : String.join(" + ", entry.modifiers().stream().map(m -> m.getPath()).toList())));
            for (String part : com.cobbletowers.trial.TrialParts.lines(trial, id -> id.getPath())) lines.add("  " + part);
            for (String line : lines) context.getSource().sendSuccess(() -> Component.literal(line), false);
            shown++;
        }
        return shown;
    }

    private static int day(CommandContext<CommandSourceStack> context) {
        String raw = StringArgumentType.getString(context, "date");
        if (raw.equalsIgnoreCase("off")) {
            TrialService.overrideDay(Optional.empty());
            context.getSource().sendSuccess(() -> Component.literal("The trial day follows the clock again."), true);
            return 1;
        }
        try {
            LocalDate date = LocalDate.parse(raw);
            TrialService.overrideDay(Optional.of(date));
            context.getSource().sendSuccess(() -> Component.literal("The trial day is pinned to " + date), true);
            return 1;
        } catch (DateTimeParseException ex) {
            context.getSource().sendFailure(Component.literal("Use a date like 2026-10-05, or off."));
            return 0;
        }
    }

    private static int reset(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(context, "player");
        TowerTrialStore store = TowerTrialStore.get(context.getSource().getServer());
        store.reset(player.getUUID());
        store.checkpoint(context.getSource().getServer());
        com.cobbletowers.persistence.TowerContractStore contracts = com.cobbletowers.persistence.TowerContractStore.get(context.getSource().getServer());
        contracts.reset(player.getUUID());
        contracts.checkpoint(context.getSource().getServer());
        context.getSource().sendSuccess(() -> Component.literal("Reset " + player.getGameProfile().getName() + "'s trial history and streak"), true);
        return 1;
    }
}
