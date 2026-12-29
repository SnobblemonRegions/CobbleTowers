package com.cobbletowers.lobby;

import com.cobbletowers.TowerLog;
import com.cobbletowers.api.tower.RunEvent;
import com.cobbletowers.api.tower.RunState;
import com.cobbletowers.battle.cobblemon.PartyReader;
import com.cobbletowers.battle.cobblemon.PartyStorage;
import com.cobbletowers.definition.PlaylistRegistry;
import com.cobbletowers.definition.RulesetDefinition;
import com.cobbletowers.definition.RulesetResolver;
import com.cobbletowers.definition.TowerContent;
import com.cobbletowers.definition.TowerDefinition;
import com.cobbletowers.definition.TowerDefinitionRegistry;
import com.cobbletowers.economy.TowerKeyPolicy;
import com.cobbletowers.economy.TowerKeys;
import com.cobbletowers.persistence.PersistedRun;
import com.cobbletowers.persistence.TowerFreeRunStore;
import com.cobbletowers.trial.TrialClock;
import com.cobbletowers.persistence.RunOptions;
import com.cobbletowers.persistence.TowerAscensionStore;
import com.cobbletowers.rental.RentalDraft;
import com.cobbletowers.runcode.RunCode;
import com.cobbletowers.runtime.PartyValidation;
import com.cobbletowers.runtime.PartyValidation.PartyMember;
import com.cobbletowers.runtime.PlaylistRules;
import com.cobbletowers.runtime.RunFactory;
import com.cobbletowers.runtime.RunLifecycle;
import com.cobbletowers.runtime.RunTransitionService;
import com.cobbletowers.runtime.TowerRuns;
import com.cobbletowers.persistence.StartWait;
import com.cobbletowers.persistence.TowerStore;
import com.cobbletowers.storage.PartyArrangement;
import com.cobbletowers.storage.PartyJournalService;
import com.cobbletowers.storage.PreparedParty;
import com.cobbletowers.storage.RentalPartyService;
import com.cobbletowers.trial.TrialSchedule;
import com.cobbletowers.trial.TrialService;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * What happens when a lobby's countdown ends: check everyone, create the run, move the parties in, allocate and open
 * floor 1. Everything checkable without touching a player's world is checked first, so a team that cannot start finds
 * out before a run record exists and stays together to retry.
 */
final class LobbyLaunch {

    /** Who is going and what each brings; {@code problems} is why the launch cannot go ahead. */
    private record Plan(List<UUID> players, Map<UUID, List<UUID>> parties, Map<UUID, List<UUID>> locks,
                        Map<UUID, RentalDraft.Team> rentalTeams, boolean rentalRun, List<String> problems) {}

    /** The run record and the numbers it was created with. */
    private record Created(PersistedRun run, long seed, int startAt) {}

    private LobbyLaunch() {}

    static void launch(MinecraftServer server, TowerLobby lobby, long now) {
        lobby.cancelCountdown();
        if (isPreparing(lobby)) {
            LobbyService.broadcast(server, lobby, "Your arena is still being prepared...");
            return;
        }
        TowerContent content = TowerDefinitionRegistry.content();
        TowerDefinition tower = content.towers().get(lobby.tower());
        RulesetDefinition ruleset = RulesetResolver.forTower(content, tower, lobby.playlist());
        if (ruleset == null) {
            LobbyService.broadcast(server, lobby, "That tower is no longer available.");
            return;
        }

        Plan plan = inspect(server, lobby, ruleset);
        checkAscension(server, lobby, plan);
        // The entry item (decided 2026-10-05): one key per player, checked here and again just before floor 1 opens,
        // and taken then, so a launch that fails costs nothing. The second check matters when the arena is built over
        // several seconds: a key moved away during that wait must not start the run.
        Optional<TowerKeys.Kind> keyKind = com.cobbletowers.tutorial.Tutorial.isTutorial(lobby.tower()) ? Optional.empty()     // the tutorial is free
                : TowerKeyPolicy.keyFor(TowerKeys.required(), lobby.trial().isPresent(), plan.rentalRun());
        if (keyKind.isPresent()) plan.problems().addAll(missingKeys(server, plan, null, keyKind.get()));
        if (!plan.problems().isEmpty()) {
            TowerLog.info("The lobby of {} could not start {}: {}", lobby.host(), lobby.tower(),
                    String.join("; ", plan.problems()));
            LobbyService.broadcast(server, lobby, "Cannot start: " + String.join("; ", plan.problems()));
            return;
        }

        Optional<Created> created = create(server, lobby, content, plan, now);
        if (created.isEmpty()) {
            LobbyService.broadcast(server, lobby, "That tower is no longer available.");
            return;
        }
        UUID runId = created.get().run().runId();
        TowerRuns.save(server, created.get().run(), true);
        try {
            if (lobby.trial().isEmpty()) announceCode(server, lobby, plan, created.get());

            List<PreparedParty> toMove = new ArrayList<>();
            if (!prepareParties(server, lobby, plan, runId, now, toMove)) return;
            if (!toMove.isEmpty()) {
                // Goes on in tickSaving: the server thread does not wait for the disk.
                SAVING.put(runId, new SavingLaunch(lobby, plan, keyKind, toMove, PartyJournalService.checkpoint(server), now));
                tell(server, plan, PREPARING);
                return;
            }
        } catch (RuntimeException ex) {
            // The returns above undo themselves; a throw would leave the run registered with nothing started, and the team
            // unable to try again ("already in a run").
            SAVING.remove(runId);
            failAfterThrow(server, lobby, plan, runId, now, ex);
            return;
        }
        goOn(server, lobby, plan, runId, now, keyKind);
    }

    /** The parties are what they should be: the run gets its arena. */
    private static void goOn(MinecraftServer server, TowerLobby lobby, Plan plan, UUID runId, long now, Optional<TowerKeys.Kind> keyKind) {
        Started started;
        try {
            started = setUp(server, lobby, plan, runId, now, keyKind);
        } catch (RuntimeException ex) {
            // Without this the team's Pokemon would stay moved.
            failAfterThrow(server, lobby, plan, runId, now, ex);
            return;
        }
        switch (started) {
            case OPENED -> finishLaunch(server, lobby, plan, runId);
            case BUILDING -> {
                // No ready arena: it is built a slice per tick rather than in one stall, and the launch finishes when it is up.
                PENDING.put(runId, new PendingLaunch(lobby, plan, keyKind));
                LobbyService.broadcast(server, lobby, "Your arena is being prepared...");
            }
            case FAILED -> { }
        }
    }

    /** What setting a run up came to. */
    private enum Started { OPENED, BUILDING, FAILED }

    /** A launch waiting on its arena: what it needs to finish. */
    private record PendingLaunch(TowerLobby lobby, Plan plan, Optional<TowerKeys.Kind> keyKind) {}

    private static final Map<UUID, PendingLaunch> PENDING = new LinkedHashMap<>();

    /** A launch whose party journals are on the way to the disk; no Pokemon has moved yet. */
    private record SavingLaunch(TowerLobby lobby, Plan plan, Optional<TowerKeys.Kind> keyKind, List<PreparedParty> toMove, long checkpoint, long since) {}

    private static final Map<UUID, SavingLaunch> SAVING = new LinkedHashMap<>();
    private static final String PREPARING = "Your run is being prepared...";
    /** Several starts whose journals reach the disk together are spread over ticks: each also places a room and takes a party into it. */
    private static final int MOST_A_TICK = 2;

    static {
        com.cobbletowers.ServerState.onStop(PENDING::clear);
        com.cobbletowers.ServerState.onStop(SAVING::clear);
    }

    /** Whether any launch is waiting on the disk or its arena (the lobby tick keeps running for it even with no lobby open). */
    static boolean hasPending() {
        return !PENDING.isEmpty() || !SAVING.isEmpty();
    }

    /** Whether this lobby is already waiting on the disk or its arena: a second launch would start a second run. */
    static boolean isPreparing(TowerLobby lobby) {
        return PENDING.values().stream().anyMatch(pending -> pending.lobby() == lobby)
                || SAVING.values().stream().anyMatch(saving -> saving.lobby() == lobby);
    }

    /** Every tick: moves the parties of the launches whose journals are safely on the disk, and lets those go on. */
    static void tickSaving(MinecraftServer server, long now) {
        if (SAVING.isEmpty()) return;
        Map<UUID, SavingLaunch> due = new LinkedHashMap<>();
        for (Map.Entry<UUID, SavingLaunch> entry : List.copyOf(SAVING.entrySet())) {
            UUID runId = entry.getKey();
            SavingLaunch saving = entry.getValue();
            if (TowerRuns.get(runId).map(run -> run.state().isTerminal()).orElse(true)) {
                // Ended in the meantime (the team left, an operator abandoned it).
                SAVING.remove(runId);
                restoreParties(server, saving.plan().players());
                continue;
            }
            switch (StartWait.of(TowerStore.written(saving.checkpoint()), now - saving.since())) {
                case WAIT -> {
                    if (server.getTickCount() % 20 == 0) tell(server, saving.plan(), PREPARING);
                }
                case GIVE_UP -> {
                    SAVING.remove(runId);
                    TowerLog.error("The party journal of run {} did not reach the disk in {} ms; nothing was moved and the run does not start",
                            runId, now - saving.since());
                    refuse(server, saving, runId, now, "the server could not save your party");
                }
                case GO -> {
                    if (due.size() < MOST_A_TICK) due.put(runId, saving);
                }
            }
        }
        if (due.isEmpty()) return;
        SAVING.keySet().removeAll(due.keySet());
        Map<UUID, String> refused = new LinkedHashMap<>();
        Map<UUID, RuntimeException> thrown = new LinkedHashMap<>();
        java.util.Set<UUID> moved = new java.util.HashSet<>();       // only these go on: a start that broke in any way counts as failed
        com.cobbletowers.economy.AscensionLibGrants.together(() -> due.forEach((runId, saving) -> {
            try {
                String why = moveParties(server, saving, runId);
                if (why != null) refused.put(runId, why);
                else moved.add(runId);
            } catch (RuntimeException ex) {
                thrown.put(runId, ex);
            } catch (LinkageError ex) {                              // another mod's version does not fit
                thrown.put(runId, new IllegalStateException(ex));
            }
        }));
        due.forEach((runId, saving) -> {
            // One broken start must not strand the others of this tick.
            try {
                if (moved.contains(runId)) goOn(server, saving.lobby(), saving.plan(), runId, now, saving.keyKind());
                else if (refused.containsKey(runId)) refuse(server, saving, runId, now, refused.get(runId));
                else failAfterThrow(server, saving.lobby(), saving.plan(), runId, now,
                        thrown.getOrDefault(runId, new IllegalStateException("its party was not moved")));
            } catch (RuntimeException | LinkageError ex) {
                TowerLog.error("Going on with run " + runId + " failed", ex);
                endStranded(server, saving, runId, now);
            }
        });
    }

    /** After a start broke where nothing else tidies up: ends it if it never got as far as its arena, so its team is free again. */
    private static void endStranded(MinecraftServer server, SavingLaunch saving, UUID runId, long now) {
        if (PENDING.containsKey(runId)) return;                      // its arena is being built; tickPending goes on with it
        boolean before = TowerRuns.get(runId).map(run -> switch (run.state()) {
            case CREATED, VALIDATING_PARTY, ALLOCATING_INSTANCE -> true;
            default -> false;                                        // the team is inside, or the run has ended
        }).orElse(true);
        if (!before) return;
        try {
            endUnstarted(server, runId, null, now);
        } catch (RuntimeException | LinkageError ex) {
            TowerLog.error("Run " + runId + " could not be ended", ex);
        }
        try {
            restoreParties(server, saving.plan().players());
        } catch (RuntimeException | LinkageError ex) {
            TowerLog.error("The parties of run " + runId + " are put back by the journal later", ex);
        }
    }

    /** Looks at everyone again, as time has passed, then moves all parties in this tick. Returns why not, or null when it is done. */
    private static String moveParties(MinecraftServer server, SavingLaunch saving, UUID runId) {
        Optional<PersistedRun> run = TowerRuns.get(runId);
        if (run.isEmpty() || run.get().state() != RunState.CREATED) return "the run has already changed";
        for (UUID id : saving.plan().players()) {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player == null || com.cobbletowers.battle.cobblemon.StorageGate.gone(player)) return "a player went offline";
            if (!com.cobbletowers.runtime.ParticipantService.stateOf(run.get(), id).map(state -> state.isInRun()).orElse(false)) {
                return LobbyService.name(player) + " left the run";
            }
            String busy = player.isAlive() ? Elsewhere.reason(player) : "has just fainted";
            if (busy != null) return LobbyService.name(player) + " " + busy;
        }
        for (PreparedParty party : saving.toMove()) {
            ServerPlayer player = server.getPlayerList().getPlayer(party.player());
            if (!PartyJournalService.stillTrue(server, player, party)) return "the Pokemon of " + LobbyService.name(player) + " were changed in the meantime";
        }
        for (PreparedParty party : saving.toMove()) {
            ServerPlayer player = server.getPlayerList().getPlayer(party.player());
            boolean moved = party.lent() != null ? RentalPartyService.move(server, player, party) == RentalPartyService.Lock.LOCKED
                    : PartyJournalService.move(server, player, party) == PartyJournalService.Lock.LOCKED;
            if (!moved) return LobbyService.name(player) + " could not have their party arranged";
        }
        return null;
    }

    /** Ends a run before it began: what was moved goes back, what was only written down is forgotten. */
    private static void refuse(MinecraftServer server, SavingLaunch saving, UUID runId, long now, String why) {
        endUnstarted(server, runId, null, now);
        restoreParties(server, saving.plan().players());
        LobbyService.broadcast(server, saving.lobby(), "Cannot start: " + why + ". Nothing was taken. Try again.");
    }

    /** Every tick: finishes the launches whose arena is now built. */
    static void tickPending(MinecraftServer server, long now) {
        if (PENDING.isEmpty()) return;
        for (Map.Entry<UUID, PendingLaunch> entry : List.copyOf(PENDING.entrySet())) {
            UUID runId = entry.getKey();
            PendingLaunch pending = entry.getValue();
            try {
                if (TowerRuns.get(runId).map(run -> run.state().isTerminal()).orElse(true)) {
                    // Ended while its arena was being built (the team left, an operator abandoned it): its cell was given back with it.
                    PENDING.remove(runId);
                    continue;
                }
                if (heldBack(server, runId, pending, now)) continue;
                Optional<RunTransitionService.Outcome> allocated = RunLifecycle.pollAllocation(server, runId, now);
                if (allocated.isEmpty()) {
                    if (server.getTickCount() % 40 == 0) tell(server, pending.plan(), com.cobbletowers.instance.RunBuildJobs.waitingLine(runId));
                    continue;
                }
                PENDING.remove(runId);
                if (afterAllocation(server, pending.lobby(), pending.plan(), runId, now, allocated.get(),
                        pending.keyKind()) == Started.OPENED) {
                    finishLaunch(server, pending.lobby(), pending.plan(), runId);
                }
            } catch (RuntimeException ex) {
                PENDING.remove(runId);
                failAfterThrow(server, pending.lobby(), pending.plan(), runId, now, ex);
            }
        }
    }

    /** How long a ready arena waits for a player who began something else in the meantime. */
    private static final long HOLD_MILLIS = 60_000L;
    private static final Map<UUID, Long> HELD = new java.util.HashMap<>();

    static {
        com.cobbletowers.ServerState.onStop(HELD::clear);
    }

    /** The arena is up, but someone started a battle or left for an island while it was built: wait for them a while, then give the start up. */
    private static boolean heldBack(MinecraftServer server, UUID runId, PendingLaunch pending, long now) {
        HELD.keySet().retainAll(PENDING.keySet());
        if (com.cobbletowers.instance.RunBuildJobs.poll(runId).filter(job -> job.state() == com.cobbletowers.instance.RunBuildJobs.State.READY).isEmpty()) return false;
        for (UUID id : pending.plan().players()) {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            String busy = player == null ? null : Elsewhere.reason(player);
            if (busy == null) continue;
            if (now - HELD.computeIfAbsent(runId, first -> now) < HOLD_MILLIS) {
                if (server.getTickCount() % 40 == 0) tell(server, pending.plan(), "The arena is ready. " + LobbyService.name(player) + " " + busy + ".");
                return true;
            }
            PENDING.remove(runId);
            endUnstarted(server, runId, null, now);
            restoreParties(server, pending.plan().players());
            LobbyService.broadcast(server, pending.lobby(), "Cannot start: " + LobbyService.name(player) + " " + busy + ". Nothing was taken.");
            return true;
        }
        return false;
    }

    private static void tell(MinecraftServer server, Plan plan, String line) {
        for (UUID id : plan.players()) {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player != null) player.displayClientMessage(Component.literal(line), true);
        }
    }

    private static void failAfterThrow(MinecraftServer server, TowerLobby lobby, Plan plan, UUID runId, long now, RuntimeException ex) {
        TowerLog.error("Starting run " + runId + " threw; abandoning it", ex);
        com.cobbletowers.report.TowerTelemetry.endCause(runId, "start_failed");
        RunTransitionService.apply(server, runId, RunEvent.ABANDON_REQUESTED, now);
        restoreParties(server, plan.players());
        LobbyService.broadcast(server, lobby, "Cannot start: something went wrong on the server. Try again.");
    }

    /** Once the run has really started (its keys were taken as floor 1 opened): trial notes, and the lobby is done. */
    private static void finishLaunch(MinecraftServer server, TowerLobby lobby, Plan plan, UUID runId) {
        com.cobbletowers.tutorial.Tutorial.onBegun(server, lobby.tower(), plan.players());
        TowerRuns.get(runId).ifPresent(started -> {
            TrialService.recordLaunch(server, started);
            if (started.options().isTrial()) {
                String note = started.options().scored() ? "This is your scored attempt."
                        : "This run is practice and will not post.";
                for (UUID id : plan.players()) {
                    ServerPlayer player = server.getPlayerList().getPlayer(id);
                    if (player != null) player.sendSystemMessage(Component.literal(note));
                }
            }
        });
        LobbyService.dissolve(server, lobby, "");
        TowerLog.info("Lobby of {} started run {} on {}", plan.players().size(), runId, lobby.tower());
    }

    /** Looks at every team member: online, not in a run, and a party (own or drafted) that passes the rules. */
    private static Plan inspect(MinecraftServer server, TowerLobby lobby, RulesetDefinition ruleset) {
        // Starting early: the unanswered are dropped, and so is anyone who has gone offline.
        for (UUID id : lobby.pending()) lobby.remove(id);
        Plan plan = new Plan(new ArrayList<>(), new LinkedHashMap<>(), new LinkedHashMap<>(), new LinkedHashMap<>(),
                RentalDraftService.isRentalLobby(lobby), new ArrayList<>());
        for (UUID id : lobby.team()) {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player == null || com.cobbletowers.battle.cobblemon.StorageGate.gone(player)) {
                if (!id.equals(lobby.host())) lobby.remove(id);
                else plan.problems().add("The host is offline.");
                continue;
            }
            if (LobbyService.inRun(id)) {
                plan.problems().add(LobbyService.name(player) + " is already in a tower run.");
                continue;
            }
            String busy = Elsewhere.reason(player);
            if (busy != null) {
                plan.problems().add(LobbyService.name(player) + " " + busy);
                continue;
            }
            if (plan.rentalRun() && com.cobbletowers.tutorial.Tutorial.isTutorial(lobby.tower())) inspectTutorial(player, plan);
            else if (plan.rentalRun()) inspectRental(player, plan);
            else inspectOwn(player, lobby, ruleset, plan);
        }
        return plan;
    }

    /** The Tutorial Tower (owner, 25 Nov 2026): the party is its fixed lent team, drawn fresh for this run. */
    private static void inspectTutorial(ServerPlayer player, Plan plan) {
        UUID id = player.getUUID();
        Optional<RentalDraft.Team> team = com.cobbletowers.tutorial.Tutorial.team();
        if (team.isEmpty()) {
            plan.problems().add("The tutorial's lent team is not loaded on this server");
            return;
        }
        if (!RentalPartyService.canMakeRoom(player)) {
            plan.problems().add(LobbyService.name(player) + " needs free box space for their own Pokemon while they play");
            return;
        }
        plan.rentalTeams().put(id, team.get());
        plan.players().add(id);
        plan.parties().put(id, team.get().ids());
    }

    /** A rental run (P33): the party is the drafted team, so the player's own Pokemon are not judged at all. */
    private static void inspectRental(ServerPlayer player, Plan plan) {
        UUID id = player.getUUID();
        Optional<RentalDraft> draft = RentalDraftService.draftOf(id).filter(RentalDraft::complete);
        if (draft.isEmpty()) {
            plan.problems().add(LobbyService.name(player) + " has not finished their draft (open the draft on the play screen)");
            return;
        }
        if (!RentalPartyService.canMakeRoom(player)) {
            plan.problems().add(LobbyService.name(player)
                    + " needs free box space for their own Pokemon while they play");
            return;
        }
        RentalDraft.Team team = draft.get().finish(UUID::randomUUID);
        plan.rentalTeams().put(id, team);
        plan.players().add(id);
        plan.parties().put(id, team.ids());
    }

    private static void inspectOwn(ServerPlayer player, TowerLobby lobby, RulesetDefinition ruleset, Plan plan) {
        UUID id = player.getUUID();
        String name = LobbyService.name(player);
        List<UUID> picked = lobby.chosenOf(id);
        List<PartyMember> party;
        if (picked.isEmpty()) {
            party = PartyReader.members(player);
        } else {
            PartyStorage.Snapshot snapshot = PartyStorage.snapshot(player);
            party = new ArrayList<>();
            for (UUID pokemon : picked) snapshot.member(pokemon).ifPresent(party::add);
            if (party.size() != picked.size()) {
                plan.problems().add(name + " chose a Pokemon that is no longer theirs");
                return;
            }
        }
        PartyValidation.Result checked = PartyValidation.validate(party, ruleset);
        checked.problems().forEach(problem -> plan.problems().add(name + " " + problem));
        // The playlist's clauses (P32) apply to what would be registered.
        lobby.playlist().flatMap(PlaylistRegistry::get).ifPresent(playlist ->
                PlaylistRules.problems(
                        party.stream().filter(member -> checked.registered().contains(member.id())).toList(),
                        playlist).forEach(problem -> plan.problems().add(name + ": " + problem)));
        if (!picked.isEmpty()) {
            // Dry-run before anyone is moved: a plan that cannot be carried out is refused up front.
            PartyArrangement.Plan arrangement = PartyJournalService.dryRun(player, checked.registered());
            if (!arrangement.ok()) {
                plan.problems().add(name + " cannot register that party (" + arrangement.failure() + ")");
            }
            plan.locks().put(id, checked.registered());
        }
        plan.players().add(id);
        plan.parties().put(id, checked.registered());
    }

    /** Re-checked at the start: someone who accepted after the host chose may not have reached it. */
    private static void checkAscension(MinecraftServer server, TowerLobby lobby, Plan plan) {
        int startAt = lobby.ascension();
        if (startAt <= 0) return;
        TowerAscensionStore records = TowerAscensionStore.get(server);
        for (UUID id : plan.players()) {
            if (records.recordOf(id, lobby.tower()) < startAt) {
                ServerPlayer shallow = server.getPlayerList().getPlayer(id);
                plan.problems().add((shallow == null ? "A teammate" : LobbyService.name(shallow))
                        + " has not reached Ascension " + startAt);
            }
        }
    }

    /** Whether the player's first ordinary run of the trial day is still free. */
    private static boolean hasFreeRun(MinecraftServer server, UUID id, TowerKeys.Kind kind) {
        return kind == TowerKeys.Kind.TOWER && TowerKeyPolicy.freeRunAvailable(TowerFreeRunStore.get(server).lastFreeDay(id),
                TrialClock.dayKey(TrialService.today()));
    }

    /**
     * Who pays to start: the plan's players who are online and, once the run exists ({@code runId} not null), still in it. A member who
     * left or dropped while the arena was built is neither charged nor a reason to stop the rest.
     */
    private static List<ServerPlayer> payers(MinecraftServer server, Plan plan, UUID runId) {
        Optional<PersistedRun> run = runId == null ? Optional.empty() : TowerRuns.get(runId);
        List<ServerPlayer> out = new ArrayList<>();
        for (UUID id : plan.players()) {
            ServerPlayer keyholder = server.getPlayerList().getPlayer(id);
            if (keyholder == null) continue;
            if (run.isPresent() && !com.cobbletowers.runtime.ParticipantService.stateOf(run.get(), id)
                    .map(state -> state.isInRun()).orElse(false)) continue;
            out.add(keyholder);
        }
        return out;
    }

    /** Who cannot pay to start: no free run and no key in their inventory. Only {@link #payers} are asked. */
    private static List<String> missingKeys(MinecraftServer server, Plan plan, UUID runId, TowerKeys.Kind kind) {
        List<String> missing = new ArrayList<>();
        for (ServerPlayer keyholder : payers(server, plan, runId)) {
            if (hasFreeRun(server, keyholder.getUUID(), kind)) continue;
            if (TowerKeys.count(keyholder, kind) < 1) {
                missing.add(LobbyService.name(keyholder) + " needs a " + kind.label() + " to start (ask a moderator if you have none)");
            }
        }
        return missing;
    }

    /** What one player paid to start: a key, or the day's free run. */
    private record Paid(UUID player, boolean freeRun) {}

    /**
     * Takes each player's key or free run, in the same tick as {@link #missingKeys} found everyone able to pay, so
     * nothing can move in between.
     */
    private static List<Paid> takeKeys(MinecraftServer server, Plan plan, UUID runId, TowerKeys.Kind kind) {
        List<Paid> paid = new ArrayList<>();
        for (ServerPlayer keyholder : payers(server, plan, runId)) {
            UUID id = keyholder.getUUID();
            if (hasFreeRun(server, id, kind)) {
                TowerFreeRunStore.get(server).markUsed(id, TrialClock.dayKey(TrialService.today()));
                keyholder.sendSystemMessage(Component.literal("Today's first run is free. Runs after it use a Tower Key."));
                paid.add(new Paid(id, true));
            } else if (TowerKeys.take(keyholder, kind)) {
                keyholder.sendSystemMessage(Component.literal("Used 1 " + kind.label() + "."));
                paid.add(new Paid(id, false));
            } else {
                TowerLog.warn("Run {}: player {} had no {} to take after the check", runId, id, kind.label());
            }
        }
        return paid;
    }

    /** Gives back what {@link #takeKeys} took, when floor 1 then failed to open. */
    private static void refundKeys(MinecraftServer server, List<Paid> paid, TowerKeys.Kind kind) {
        String today = TrialClock.dayKey(TrialService.today());
        for (Paid each : paid) {
            if (each.freeRun()) {
                TowerFreeRunStore.get(server).unmark(each.player(), today);
                continue;
            }
            ServerPlayer player = server.getPlayerList().getPlayer(each.player());
            if (player != null) {
                TowerKeys.refund(player, kind);
                player.sendSystemMessage(Component.literal("Your " + kind.label() + " was given back."));
            } else {
                TowerLog.warn("Could not give a {} back to offline player {}", kind.label(), each.player());
            }
        }
    }

    /** Creates the run. A trial (P32) fixes the seed, mutators and enemy level for everybody and starts at floor 1. */
    private static Optional<Created> create(MinecraftServer server, TowerLobby lobby, TowerContent content, Plan plan,
                                            long now) {
        long seed = lobby.seed().orElseGet(() -> server.overworld().getRandom().nextLong());
        int startAt = lobby.ascension();
        // Balance phase 2: the band picked at the door rides on the run; with AscensionLib's Threat off the run keeps the floor tiers.
        RunOptions options = RunOptions.of(lobby.playlist())
                .withEntryThreat(com.cobbletowers.economy.AscensionLibScouting.threatEnabled() ? lobby.entryThreat() : 0);
        List<ResourceLocation> trialModifiers = List.of();
        List<ResourceLocation> startingRelics = List.of();
        if (lobby.trial().isPresent()) {
            TrialSchedule.Instance trial = lobby.trial().get();
            boolean scored = TrialService.wouldBeScored(server, plan.players(), trial.id());
            options = new RunOptions(lobby.playlist(), Optional.of(trial.id()), trial.floors(), scored,
                    trial.entry().enemyLevel());
            trialModifiers = trial.entry().modifiers();
            startingRelics = trial.roll().flatMap(com.cobbletowers.trial.RotatingRoll::startingRelic).map(List::of).orElse(List.of());
            seed = trial.seed();
            startAt = 0;
        }
        long chosenSeed = seed;
        int chosenStart = startAt;
        return RunFactory.create(content, lobby.tower(), plan.players(), plan.parties(), startAt, options,
                trialModifiers, startingRelics, seed, now).map(run -> new Created(run, chosenSeed, chosenStart));
    }

    /** Printed for every ordinary run (P35): a friend who enters it plays the same run. */
    private static void announceCode(MinecraftServer server, TowerLobby lobby, Plan plan, Created created) {
        String code = RunCode.encode(lobby.tower(), lobby.playlist(), created.startAt(), created.seed());
        for (UUID id : plan.players()) LobbyService.rememberCode(id, code);
        LobbyService.broadcast(server, lobby,
                "Run code: " + code + " (share it: the same code starts the same run from the play screen)");
        TowerLog.info("Run {} started with code {}", created.run().runId(), code);
    }

    /**
     * Writes down where the Pokemon are that will move; {@code toMove} gets the parties to move once that is on the disk (none when every
     * party is right already).
     * @return false when it failed (the run is abandoned and the team told)
     */
    private static boolean prepareParties(MinecraftServer server, TowerLobby lobby, Plan plan, UUID runId, long now, List<PreparedParty> toMove) {
        for (UUID id : plan.players()) {
            RentalDraft.Team lent = plan.rentalTeams().get(id);
            List<UUID> target = plan.locks().get(id);
            if (target == null && lent == null) continue;
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            // A rental run (P33) lends the drafted team through the same journal; anything else moves the player's
            // own Pokemon.
            Object result = lent != null
                    ? (player == null ? RentalPartyService.Lock.FAILED
                            : RentalPartyService.prepare(server, runId, player, lent, toMove))
                    : (player == null ? PartyJournalService.Lock.FAILED
                            : PartyJournalService.prepare(server, runId, player, target, toMove));
            if (result == PartyJournalService.Lock.FAILED || result == PartyJournalService.Lock.NOT_OWNED
                    || result == PartyJournalService.Lock.NO_ROOM || result == PartyJournalService.Lock.TOO_MANY
                    || result == RentalPartyService.Lock.FAILED || result == RentalPartyService.Lock.NO_ROOM
                    || result == RentalPartyService.Lock.IN_BATTLE) {
                com.cobbletowers.report.TowerTelemetry.endCause(runId, "start_failed");
                RunTransitionService.apply(server, runId, RunEvent.ABANDON_REQUESTED, now);
                restoreParties(server, plan.players());
                LobbyService.broadcast(server, lobby, "Cannot start: " + (player == null ? "a player went offline"
                        : LobbyService.name(player) + " could not have their party arranged (" + result + ")")
                        + ". Try again.");
                return false;
            }
        }
        return true;
    }

    /** Validates the parties, allocates a cell and opens floor 1; on any failure undoes what it can. BUILDING: finished by {@link #tickPending}. */
    private static Started setUp(MinecraftServer server, TowerLobby lobby, Plan plan, UUID runId, long now,
                                 Optional<TowerKeys.Kind> keyKind) {
        RunTransitionService.Outcome validated = RunLifecycle.validateParty(server, runId, now,
                id -> Optional.ofNullable(server.getPlayerList().getPlayer(id)).map(PartyReader::members));
        if (!(validated instanceof RunTransitionService.Move move)
                || move.next().state() != RunState.ALLOCATING_INSTANCE) {
            // Pre-checked above, so this is a party that changed in the gap. The run is abandoned by the rejection (a
            // refusal can leave it in CREATED or VALIDATING_PARTY, so it is ended here then); the team is left to try again.
            endUnstarted(server, runId, null, now);
            restoreParties(server, plan.players());
            LobbyService.broadcast(server, lobby,
                    "Cannot start: a party changed while the run was being set up. Try again.");
            return Started.FAILED;
        }

        RunLifecycle.Allocation allocation = RunLifecycle.beginAllocation(server, runId, now);
        if (allocation instanceof RunLifecycle.Building) return Started.BUILDING;
        return afterAllocation(server, lobby, plan, runId, now, ((RunLifecycle.Allocated) allocation).outcome(), keyKind);
    }

    /** The rest of {@link #setUp} once the run has its cell (or has failed to get one): open floor 1, or undo. */
    private static Started afterAllocation(MinecraftServer server, TowerLobby lobby, Plan plan, UUID runId, long now,
                                           RunTransitionService.Outcome allocated, Optional<TowerKeys.Kind> keyKind) {
        if (!(allocated instanceof RunTransitionService.Move move) || move.next().state() != RunState.PREPARING) {
            // Frees a team held by a run that never got a cell, so they can retry. ALLOCATION_FAILED is a move (to
            // RECOVERY_REQUIRED); a refusal leaves the run in ALLOCATING_INSTANCE, which RECOVERY_ABANDONED cannot end.
            endUnstarted(server, runId, RunEvent.RECOVERY_ABANDONED, now);
            restoreParties(server, plan.players());
            LobbyService.broadcast(server, lobby,
                    "Cannot start: no tower space is free right now. Try again in a moment.");
            return Started.FAILED;
        }

        if (keyKind.isPresent()) {
            List<String> missing = missingKeys(server, plan, runId, keyKind.get());
            if (!missing.isEmpty()) {
                // A key moved away (ender chest, a teammate, a death) while the arena was being prepared.
                com.cobbletowers.report.TowerTelemetry.endCause(runId, "start_failed");
                RunTransitionService.apply(server, runId, RunEvent.ABANDON_REQUESTED, now);
                restoreParties(server, plan.players());
                LobbyService.broadcast(server, lobby, "Cannot start: " + String.join("; ", missing));
                return Started.FAILED;
            }
        }
        // Taken in the same tick as the teleport into the tower (owner, 2026-11-13): into the preparation room for a tower that has one, else floor 1.
        List<Paid> paid = keyKind.map(kind -> takeKeys(server, plan, runId, kind)).orElse(List.of());
        try {
            return openAfterPaying(server, lobby, runId, now, keyKind, paid);
        } catch (RuntimeException ex) {
            // failAfterThrow abandons the run; what was just taken for it goes back first
            keyKind.ifPresent(kind -> refundKeys(server, paid, kind));
            throw ex;
        }
    }

    /** The prep room or floor 1, once the keys are taken; refunds them itself when floor 1 fails to open. */
    private static Started openAfterPaying(MinecraftServer server, TowerLobby lobby, UUID runId, long now,
                                           Optional<TowerKeys.Kind> keyKind, List<Paid> paid) {
        Optional<com.cobbletowers.definition.PrepRoom> prep = Optional.ofNullable(TowerDefinitionRegistry.content().towers().get(lobby.tower()))
                .flatMap(TowerDefinition::prep);
        if (prep.isPresent()) {
            // P59: the party waits in the preparation room; it opens floor 1 itself. Leaving it or timing out gives nothing back, but a floor 1
            // that then fails to open does.
            Runnable refund = () -> keyKind.ifPresent(kind -> refundKeys(server, paid, kind));
            if (com.cobbletowers.prep.PrepRoomService.enter(server, runId, prep.get(), refund, now)) return Started.OPENED;
            TowerLog.warn("Run {}: the preparation room of {} could not be entered; opening floor 1 directly", runId, lobby.tower());
        }

        if (!openFloor(server, runId, now)) {
            // The run is parked by openFloor; floor 1 was never played, so what was paid to start it goes back.
            keyKind.ifPresent(kind -> refundKeys(server, paid, kind));
            LobbyService.dissolve(server, lobby, "The floor could not be opened, so the run has ended and what it cost was given back.");
            return Started.FAILED;
        }
        return Started.OPENED;
    }

    /** Ends a run that never started: {@code first} if given, then ABANDON_REQUESTED if the run is still live. */
    private static void endUnstarted(MinecraftServer server, UUID runId, RunEvent first, long now) {
        if (first != null) RunTransitionService.apply(server, runId, first, now);
        if (TowerRuns.get(runId).map(run -> run.state().isLive()).orElse(false)) {
            com.cobbletowers.report.TowerTelemetry.endCause(runId, "start_failed");
            RunTransitionService.apply(server, runId, RunEvent.ABANDON_REQUESTED, now);
        }
    }

    /** PREPARING -> FLOOR_READY, then the floor itself; parks the run on failure. */
    private static boolean openFloor(MinecraftServer server, UUID runId, long now) {
        if (!(RunTransitionService.apply(server, runId, RunEvent.PREPARATION_COMPLETE, now)
                instanceof RunTransitionService.Move)) {
            RunTransitionService.apply(server, runId, RunEvent.TECHNICAL_FAILURE, now);
            return false;
        }
        return RunLifecycle.beginFloor(server, runId, now);
    }

    /** Puts every listed player's Pokemon back at once, after a start that did not happen. */
    private static void restoreParties(MinecraftServer server, List<UUID> players) {
        for (UUID id : players) {
            if (PartyJournalService.callOff(server, id)) continue;       // nothing of theirs had moved; also right for someone offline
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player != null) PartyJournalService.restoreNow(server, player);
        }
    }
}
