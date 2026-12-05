package com.cobbletowers.stats;

import com.cobbletowers.TowerLog;
import com.cobbletowers.api.tower.RunState;
import com.cobbletowers.events.TowerEvent;
import com.cobbletowers.persistence.PersistedParticipant;
import com.cobbletowers.persistence.PersistedRun;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.snobble.stats.Stats;
import com.snobble.stats.StatsSink;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;

/**
 * CobbleTowers' developer statistics, kept by Snobble Stats under {@code <world>/snobblestats/cobbletowers/}: per-player
 * counters and an event log naming players by UUID and name. Players never see these (see {@link StatsCommand}); the
 * mastery boards, region stats and tuning counters keep their own books, which this does not touch.
 *
 * <p>Per-floor figures (battle turns, battles fought, own Pokemon fainted) are gathered in memory for the floor being
 * fought and written with the floor's clear; a restart mid-floor loses that floor's partial figures, never anything
 * already recorded. Every method is a few map writes and one queue hand-over; none reads the disk, none throws.
 */
public final class TowerStatsLog {
    public static final String MOD = "cobbletowers";

    private static volatile StatsSink sink = StatsSink.inert(MOD);
    private static volatile MinecraftServer server;

    /** The floor now being fought, per run: floor index, battle turns, battles, own Pokemon fainted, when it began. */
    static final class Floor {
        int index;
        int turns;
        int battles;
        int faints;
        final long startedAt = System.currentTimeMillis();
    }

    private static final Map<UUID, Floor> FLOORS = new ConcurrentHashMap<>();
    /** When each live run started (epoch ms). A run that spans a restart has no start and logs no length. */
    private static final Map<UUID, Long> STARTED = new ConcurrentHashMap<>();

    private TowerStatsLog() {}

    public static StatsSink sink() {
        return sink;
    }

    public static void open(MinecraftServer started) {
        close();
        try {
            server = started;
            sink = StatsSink.open(MOD, started.getWorldPath(LevelResource.ROOT).normalize().resolve(StatsSink.FOLDER), FabricLoader.getInstance().getConfigDir());
            sink.event("server_start", e -> e.addProperty("version", FabricLoader.getInstance().getModContainer(MOD)
                    .map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("?")));
        } catch (RuntimeException | LinkageError ex) {
            TowerLog.warn("Tower developer stats could not be opened; continuing without them: {}", ex.toString());
            sink = StatsSink.inert(MOD);
        }
    }

    public static void close() {
        StatsSink current = sink;
        sink = StatsSink.inert(MOD);
        server = null;
        FLOORS.clear();
        STARTED.clear();
        try {
            current.event("server_stop", e -> {});
            current.close();
        } catch (RuntimeException ex) {
            TowerLog.warn("Closing tower developer stats failed: {}", ex.toString());
        }
    }

    private interface Body {
        void run();
    }

    private static void guard(String what, Body body) {
        if (!sink.enabled()) return;
        try {
            body.run();
        } catch (RuntimeException ex) {
            TowerLog.warn("Tower stat {} skipped: {}", what, ex.toString());
        }
    }

    static String name(UUID id) {
        MinecraftServer s = server;
        if (s == null || id == null) return "";
        try {
            ServerPlayer online = s.getPlayerList().getPlayer(id);
            if (online != null) return online.getGameProfile().getName();
            return s.getProfileCache() == null ? "" : s.getProfileCache().get(id).map(p -> p.getName()).orElse("");
        } catch (RuntimeException ex) {
            return "";
        }
    }

    private static String tower(ResourceLocation id) {
        return id == null ? "unknown" : id.toString();
    }

    private static List<UUID> players(PersistedRun run) {
        return run.participants().stream().map(PersistedParticipant::playerId).toList();
    }

    private static JsonArray uuids(List<UUID> ids) {
        JsonArray out = new JsonArray();
        ids.forEach(id -> out.add(id.toString()));
        return out;
    }

    // ------------------------------------------------------------------ run transitions

    /** Every move a run makes; called from {@link com.cobbletowers.report.RunTelemetry#onTransition}. */
    public static void onTransition(PersistedRun run, RunState from, RunState to, String startKind) {
        guard("transition", () -> {
            if (to == RunState.ALLOCATING_INSTANCE && from == RunState.VALIDATING_PARTY) runStarted(run, startKind);
            if (to == RunState.ENCOUNTER_ACTIVE && from == RunState.FLOOR_READY) floorEntered(run);
            if (to == RunState.INTERMISSION) sink.tallyServer(t -> t.add("intermissions.entered"));
            if (to.isTerminal()) runEnded(run, to);
        });
    }

    private static void runStarted(PersistedRun run, String startKind) {
        long now = System.currentTimeMillis();
        STARTED.put(run.runId(), now);
        List<UUID> party = players(run);
        String tower = tower(run.towerId());
        for (UUID p : party) {
            sink.tally(p, name(p), t -> t.add("runs.started").add(Stats.key("runs", "started_by_kind", startKind))
                    .add(Stats.key("runs", "started_on", tower)).add(Stats.key("runs", "party_size", String.valueOf(party.size())))
                    .last("runs.last_started_at", now));
        }
        sink.tallyServer(t -> t.add("runs.started").add(Stats.key("runs", "started_by_kind", startKind)).add(Stats.key("runs", "started_on", tower)));
        sink.event("run_start", e -> {
            e.addProperty("run", run.runId().toString());
            e.addProperty("tower", tower);
            e.addProperty("kind", startKind);
            e.addProperty("partySize", party.size());
            e.add("players", uuids(party));
            run.options().trial().ifPresent(trial -> e.addProperty("trial", trial));
        });
    }

    private static void floorEntered(PersistedRun run) {
        beginFloor(run.runId(), run.floorIndex());
        for (UUID p : players(run)) sink.tally(p, name(p), t -> t.add("floors.entered"));
    }

    /** Starts gathering a floor's battle figures for a run (replacing any floor it had). */
    static void beginFloor(UUID runId, int index) {
        Floor floor = new Floor();
        floor.index = index;
        FLOORS.put(runId, floor);
    }

    /** For tests: records into {@code testSink} instead of a world's stats folder. */
    static void useForTest(StatsSink testSink) {
        sink = testSink;
        FLOORS.clear();
        STARTED.clear();
    }

    private static void runEnded(PersistedRun run, RunState end) {
        FLOORS.remove(run.runId());
        Long started = STARTED.remove(run.runId());
        long ms = started == null ? -1 : Math.max(0, System.currentTimeMillis() - started);
        String state = end.name().toLowerCase(Locale.ROOT);
        String tower = tower(run.towerId());
        List<UUID> party = players(run);
        for (UUID p : party) {
            sink.tally(p, name(p), t -> {
                t.add(Stats.key("runs", state)).add(Stats.key("runs", state + "_on", tower))
                        .max(Stats.key("floors", "highest", tower), run.floorIndex()).max("floors.highest_any", run.floorIndex());
                if (ms >= 0) t.add("runs.time_ms", ms).max("runs.longest_ms", ms);
                if (end == RunState.COMPLETED && ms >= 0) t.min(Stats.key("runs", "fastest_completion_ms", tower), ms);
                if (end == RunState.FAILED) t.add(Stats.key("runs", "lost_at_floor", String.valueOf(run.floorIndex())));
            });
        }
        sink.tallyServer(t -> t.add(Stats.key("runs", state)).add(Stats.key("runs", state + "_on", tower)));
        sink.event("run_end", e -> {
            e.addProperty("run", run.runId().toString());
            e.addProperty("tower", tower);
            e.addProperty("state", state);
            e.addProperty("floor", run.floorIndex());
            e.addProperty("partySize", party.size());
            if (ms >= 0) e.addProperty("ms", ms);
            e.add("players", uuids(party));
            JsonArray held = new JsonArray();
            run.modifiers().accumulated().forEach(id -> held.add(id.toString()));
            run.modifiers().lockedIn().forEach(id -> held.add(id.toString()));
            e.add("modifiers", held);
        });
    }

    // ------------------------------------------------------------------ the tower's own events

    public static void onTowerEvent(TowerEvent event) {
        guard("tower_event", () -> {
            switch (event) {
                case TowerEvent.FloorCleared f -> floorCleared(f);
                case TowerEvent.BossDefeated b -> {
                    for (UUID p : b.players()) sink.tally(p, name(p), t -> t.add("bosses.defeated").add(Stats.key("bosses", "defeated_on", tower(b.tower())))
                            .add(b.solo() ? "bosses.solo" : "bosses.team"));
                    sink.event("boss_defeated", e -> {
                        e.addProperty("run", b.runId().toString());
                        e.addProperty("tower", tower(b.tower()));
                        e.addProperty("floor", b.floorIndex());
                        e.add("players", uuids(b.players()));
                    });
                }
                case TowerEvent.Purchased p -> {
                    for (UUID id : p.players()) {
                        String name = name(id);
                        sink.tally(id, name, t -> t.add("vendor.purchases").add(Stats.key("vendor", "bought", p.service().toString())));
                        sink.event("vendor_purchase", id, name, e -> { e.addProperty("run", p.runId().toString()); e.addProperty("service", p.service().toString()); });
                    }
                }
                case TowerEvent.Drafted d -> {
                    String risk = String.valueOf(d.risk()).toLowerCase(Locale.ROOT);
                    for (UUID p : d.players()) sink.tally(p, name(p), t -> t.add("modifiers.drafted").add(Stats.key("modifiers", "drafted", d.modifier().toString()))
                            .add(Stats.key("modifiers", "risk", risk)));
                }
                case TowerEvent.TrialFinished tr -> {
                    String kind = tr.daily() ? "daily" : "weekly";
                    for (UUID p : tr.players()) sink.tally(p, name(p), t -> {
                        t.add(Stats.key("trials", kind, "finished")).max(Stats.key("trials", kind, "best_floors"), tr.floorsCleared());
                        if (tr.completed()) t.add(Stats.key("trials", kind, "completed"));
                        if (tr.scored()) t.add(Stats.key("trials", kind, "scored"));
                    });
                    sink.event("trial_end", e -> {
                        e.addProperty("run", tr.runId().toString());
                        e.addProperty("trial", tr.trialId());
                        e.addProperty("scored", tr.scored());
                        e.addProperty("completed", tr.completed());
                        e.addProperty("floors", tr.floorsCleared());
                        e.add("players", uuids(tr.players()));
                    });
                }
            }
        });
    }

    private static void floorCleared(TowerEvent.FloorCleared f) {
        Floor floor = FLOORS.remove(f.runId());
        int turns = floor != null && floor.index == f.floorIndex() ? floor.turns : -1;
        int battles = floor != null && floor.index == f.floorIndex() ? floor.battles : -1;
        int faints = floor != null && floor.index == f.floorIndex() ? floor.faints : -1;
        String tower = tower(f.tower());
        for (UUID p : f.players()) {
            sink.tally(p, name(p), t -> {
                t.add("floors.cleared").add(Stats.key("floors", "cleared_on", tower)).add("floors.time_ms", f.floorMillis())
                        .min("floors.fastest_ms", f.floorMillis()).max(Stats.key("floors", "highest_cleared", tower), f.floorIndex());
                if (f.flawless()) t.add("floors.flawless");
                if (f.solo()) t.add("floors.solo");
                if (turns >= 0) t.add("floors.turns", turns).max("floors.most_turns", turns);
            });
        }
        sink.event("floor_clear", e -> {
            e.addProperty("run", f.runId().toString());
            e.addProperty("tower", tower);
            e.addProperty("floor", f.floorIndex());
            e.addProperty("ms", f.floorMillis());
            e.addProperty("flawless", f.flawless());
            e.addProperty("solo", f.solo());
            if (turns >= 0) e.addProperty("turns", turns);
            if (battles >= 0) e.addProperty("battles", battles);
            if (faints >= 0) e.addProperty("faints", faints);
            e.add("players", uuids(f.players()));
        });
    }

    // ------------------------------------------------------------------ battles inside a run

    /** A battle of a run's floor ended: its turns count toward the floor; each player's toward theirs. */
    public static void battleEnded(UUID runId, List<UUID> players, int turns, boolean won) {
        guard("battle", () -> {
            Floor floor = FLOORS.get(runId);
            if (floor != null) {
                floor.turns += turns;
                floor.battles++;
            }
            for (UUID p : players) sink.tally(p, name(p), t -> t.add(won ? "battles.won" : "battles.lost").add("battles.turns", turns)
                    .max("battles.longest_turns", turns));
        });
    }

    public static void ownFainted(UUID runId, UUID player, String species) {
        guard("fainted", () -> {
            Floor floor = FLOORS.get(runId);
            if (floor != null) floor.faints++;
            sink.tally(player, name(player), t -> t.add("battles.own_fainted").add(Stats.key("battles", "fainted_species", species)));
        });
    }

    /** {@code mega}, {@code tera} or {@code zmove}. */
    public static void battleMechanic(UUID player, String mechanic) {
        guard("mechanic", () -> sink.tally(player, name(player), t -> t.add(Stats.key("battles", mechanic))));
    }

    // ------------------------------------------------------------------ drafts, relics, events and pedestal votes

    /** One vote on an open draft. {@code kind} is {@code draft}, {@code route}, {@code relic} or {@code event}. */
    public static void voted(UUID runId, UUID player, String kind, int floor, ResourceLocation card) {
        guard("vote", () -> {
            String name = name(player);
            sink.tally(player, name, t -> t.add("votes.cast").add(Stats.key("votes", "cast", kind)));
            sink.event("vote", player, name, e -> {
                e.addProperty("run", runId.toString());
                e.addProperty("kind", kind);
                e.addProperty("floor", floor);
                e.addProperty("card", card.toString());
            });
        });
    }

    /** A draft settled: what was offered, what won, and whether each voter's pick was the one taken. */
    public static void draftSettled(PersistedRun run, String kind, int floor, List<ResourceLocation> cards, int chosen,
                                    Map<UUID, Integer> votes, boolean tieBreak) {
        guard("draft", () -> {
            ResourceLocation won = cards.get(chosen);
            votes.forEach((player, card) -> sink.tally(player, name(player), t -> t.add(card == chosen ? "votes.won" : "votes.lost")));
            for (UUID p : players(run)) {
                sink.tally(p, name(p), t -> {
                    if ("relic".equals(kind)) t.add("relics.gained").add(Stats.key("relics", "gained", won.toString()));
                    if ("event".equals(kind)) t.add(Stats.key("events", "chose", won.getPath()));
                    if ("route".equals(kind)) t.add(Stats.key("route", "took", won.getPath()));
                    if (!votes.containsKey(p)) t.add("votes.missed");
                });
            }
            sink.event("draft_settled", e -> {
                e.addProperty("run", run.runId().toString());
                e.addProperty("tower", tower(run.towerId()));
                e.addProperty("kind", kind);
                e.addProperty("floor", floor);
                JsonArray offered = new JsonArray();
                cards.forEach(c -> offered.add(c.toString()));
                e.add("offered", offered);
                e.addProperty("won", won.toString());
                e.addProperty("tieBreak", tieBreak);
                JsonObject ballot = new JsonObject();
                votes.forEach((p, c) -> ballot.addProperty(p.toString(), c));
                e.add("votes", ballot);
            });
        });
    }

    // ------------------------------------------------------------------ rewards

    /** One player's share of a banked payout: one counter per item, so loot is a column. */
    public static void rewardBanked(UUID runId, UUID player, int floor, ResourceLocation item, int amount) {
        guard("reward", () -> sink.tally(player, name(player), t -> t.add("rewards.items_total", amount)
                .add(Stats.key("rewards", "items", item.toString()), amount)));
    }

    /** A payout was banked for a run: the grants, the risk bonus and the mimic's cut. */
    public static void payout(PersistedRun run, List<String> grants, int trickCut) {
        guard("payout", () -> {
            for (UUID p : players(run)) sink.tally(p, name(p), t -> t.add("rewards.payouts"));
            sink.event("payout", e -> {
                e.addProperty("run", run.runId().toString());
                e.addProperty("tower", tower(run.towerId()));
                e.addProperty("floor", run.floorIndex());
                e.addProperty("state", run.state().name().toLowerCase(Locale.ROOT));
                e.addProperty("trickCut", trickCut);
                JsonArray list = new JsonArray();
                grants.forEach(list::add);
                e.add("grants", list);
                e.add("players", uuids(players(run)));
            });
        });
    }

    /** For tests: the per-floor figures being gathered for a run. */
    static Floor floorOf(UUID runId) {
        return FLOORS.get(runId);
    }
}
