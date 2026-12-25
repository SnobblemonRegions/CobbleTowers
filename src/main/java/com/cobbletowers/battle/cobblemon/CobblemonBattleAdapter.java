package com.cobbletowers.battle.cobblemon;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.events.CobblemonEvents;
import com.cobblemon.mod.common.api.events.battles.BattleFaintedEvent;
import com.cobblemon.mod.common.api.events.battles.BattleFledEvent;
import com.cobblemon.mod.common.api.events.battles.BattleVictoryEvent;
import com.cobblemon.mod.common.api.battles.model.PokemonBattle;
import com.cobblemon.mod.common.battles.BattleRegistry;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.battles.BattleBuilder;
import com.cobblemon.mod.common.battles.BattleFormat;
import com.cobblemon.mod.common.battles.BattleStartError;
import com.cobblemon.mod.common.battles.BattleStartResult;
import com.cobblemon.mod.common.battles.ErroredBattleStart;
import com.cobblemon.mod.common.battles.SuccessfulBattleStart;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.cobblemon.mod.common.pokemon.properties.UncatchableProperty;
import com.cobbletowers.TowerLog;
import com.cobbletowers.encounter.EncounterSnapshot;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import kotlin.Unit;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * The only place that names a Cobblemon battle: one exhibition per player (an Echo Duel or a vault mimic), fought with a
 * cloned, healed party against an uncatchable opponent (TDS #78). Floors are bosses and go through CobbleRaids instead.
 */
public final class CobblemonBattleAdapter {

    /** What a running battle belongs to. Ids only -- an entity reference here would pin its level. */
    public record Binding(UUID runId, UUID playerId, int floorIndex, ResourceLocation species, UUID opponentEntity,
                          long startedAt, boolean exhibition) {}

    /** Every open battle, its run, its last activity, its turn counter and its stall watch. */
    private static final BattleIndex INDEX = new BattleIndex();
    private static final int TURN_POLL_TICKS = 20;
    /** A stall is looked for twice a second: a player should not sit in a frozen battle for long. */
    private static final int STALL_POLL_TICKS = 10;
    private static int pollTicks;
    /** The running server, so a result never depends on a participant still being online to find it. */
    private static volatile MinecraftServer runningServer;
    private static boolean installed;
    private static java.util.function.Predicate<ServerPlayer> sharedBattleDeparture = player -> false;

    /** Marks an entity this adapter spawned as a tower opponent, so a stray one can be told from anything else. */
    static final String OPPONENT_TAG = "cobbletowers_opponent";
    private static final int ORPHAN_SWEEP_TICKS = 100;
    /** An opponent must have stood this long (ticks) before it can be called stray: the battle starts the tick it spawns. */
    private static final int ORPHAN_GRACE_TICKS = 200;
    private static int sweepTicks;
    /** Opponents to discard once they can be found, with the ticks left to try. Server thread only. */
    private static final Map<UUID, Integer> PENDING_DISCARDS = new HashMap<>();
    private static final int PENDING_DISCARD_TICKS = 100;

    private CobblemonBattleAdapter() {}

    /** The shared battle's owner withdraws one actor; this adapter terminates standalone fights. */
    public static void setSharedBattleDeparture(java.util.function.Predicate<ServerPlayer> departure) {
        sharedBattleDeparture = java.util.Objects.requireNonNull(departure);
    }

    /** What happens when a floor's battle ends. Implemented by the encounter, called by this. */
    public interface Listener {
        void onResolved(MinecraftServer server, Binding binding, boolean playerWon);
    }

    private static Listener listener = (server, binding, won) -> {};

    /**
     * Subscribes to Cobblemon's global battle events once. Routing by battle id keeps other battles from ending a
     * floor.
     */
    public static void install(Listener encounterListener) {
        listener = encounterListener;
        if (installed) return;
        installed = true;
        CobblemonEvents.BATTLE_VICTORY.subscribe(CobblemonBattleAdapter::onVictorySafely);
        CobblemonEvents.BATTLE_FAINTED.subscribe(CobblemonBattleAdapter::onFaintedSafely);
        CobblemonEvents.BATTLE_FLED.subscribe(CobblemonBattleAdapter::onFledSafely);
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STARTED
                .register(server -> runningServer = server);
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(server -> {
            // An exception out of a tick callback ends the server: every step is contained.
            try {
                retryPendingDiscards(server);
                pollTicks++;
                if (pollTicks % TURN_POLL_TICKS == 0) pollTurns(System.currentTimeMillis());
                if (pollTicks % STALL_POLL_TICKS == 0) watchStalls(System.currentTimeMillis());
            } catch (RuntimeException ex) {
                TowerLog.errorOnce("battle-tick", "The battle adapter tick failed", ex);
            }
            if (++sweepTicks % ORPHAN_SWEEP_TICKS != 0) return;
            try {
                sweepOrphanOpponents(server);
            } catch (RuntimeException ex) {
                TowerLog.errorOnce("orphan-sweep", "The stray opponent sweep failed", ex);
            }
        });
        TowerLog.info("Cobblemon battle adapter installed");
    }

    /**
     * Spawns an opponent and starts an exhibition (an Echo Duel or a vault mimic): a cloned, healed party, no floor
     * effects. @return the battle id, empty if it could not start
     */
    public static Optional<UUID> startExhibition(ServerLevel level, ServerPlayer player, EncounterSnapshot snapshot,
                                                 BlockPos where, UUID runId, int floorIndex) {
        PokemonEntity opponent = spawn(level, snapshot, where);
        if (opponent == null) return Optional.empty();
        // sent out with no turn, it faced south whatever way the floor runs (owner's walk, 6 Dec 2026): it faces its challenger
        float yaw = (float) Math.toDegrees(Math.atan2(-(player.getX() - opponent.getX()), player.getZ() - opponent.getZ()));
        opponent.setYRot(yaw);
        opponent.setYHeadRot(yaw);
        opponent.setYBodyRot(yaw);
        BattleStartResult result = startPve(player, opponent);
        if (!(result instanceof SuccessfulBattleStart success)) {
            TowerLog.error("Cobblemon refused a tower battle for {} on floor {}: {}",
                    player.getGameProfile().getName(), floorIndex, describe(result, player));
            opponent.discard();
            return Optional.empty();
        }

        UUID battleId = success.getBattle().getBattleId();
        Binding binding = new Binding(runId, player.getUUID(), floorIndex, snapshot.species(), opponent.getUUID(),
                System.currentTimeMillis(), true);
        register(battleId, binding);
        // An Echo's Pokemon is named by what is actually built, not by the pool species the slot was drawn from.
        String opponentName = snapshot.echoProperties().map(com.cobbletowers.echo.EchoPolicy::speciesOf)
                .orElse(snapshot.species().toString());
        TowerLog.info("Floor {} exhibition battle {} started: {} vs {} at level {}", floorIndex, battleId,
                player.getGameProfile().getName(), opponentName, snapshot.level());
        return Optional.of(battleId);
    }

    private static void register(UUID battleId, Binding binding) {
        INDEX.register(battleId, binding);
    }

    /** Drops a battle from every index. @return its binding, null if it was not (or no longer) ours */
    private static Binding forget(UUID battleId) {
        return INDEX.forget(battleId);
    }

    /** A turn that moved is the player acting; the watchdog reads it as life. Once a second is plenty. */
    private static void pollTurns(long now) {
        if (INDEX.byBattle.isEmpty()) return;
        try {
            for (UUID battleId : INDEX.byBattle.keySet()) {
                PokemonBattle battle = BattleRegistry.getBattle(battleId);
                if (battle == null || battle.getEnded()) continue;
                if (INDEX.turns.advanced(battleId, battle.getTurn())) INDEX.lastActivity.put(battleId, now);
            }
        } catch (RuntimeException ex) {
            TowerLog.errorOnce("battle-turns", "Could not poll battle turns", ex);
        }
    }

    /**
     * Twice a second: a battle whose every actor has been idle on one turn for a couple of seconds is stalled, so its AI side is told
     * to choose. Cobblemon can drop the opponent's request when the player answers first, so the AI's choice never reaches
     * Showdown and the turn waits forever (seen live: only {@code >p1} written). Showdown picks a legal move for an AI side
     * told {@code default}. Any turn: a player should never sit in a frozen battle.
     */
    private static void watchStalls(long now) {
        if (INDEX.byBattle.isEmpty()) return;
        for (UUID battleId : new ArrayList<>(INDEX.byBattle.keySet())) {
            try {
                PokemonBattle battle = BattleRegistry.getBattle(battleId);
                Binding binding = INDEX.byBattle.get(battleId);
                if (battle == null || binding == null || battle.getEnded() || !battle.getStarted()) {
                    INDEX.stalls.forget(battleId);
                    continue;
                }
                boolean allIdle = true;
                for (var actor : battle.getActors()) {
                    if (actor.getMustChoose() || actor.getRequest() != null || !actor.getResponses().isEmpty()) allIdle = false;
                }
                if (INDEX.stalls.observe(battleId, battle.getTurn(), allIdle, now)) nudgeIdleOpponents(battle, binding);
            } catch (RuntimeException ex) {
                TowerLog.errorOnce("battle-stall-watch", "The stalled-battle check failed", ex);
            }
        }
    }

    /** Each actor's showdown id and whether it must choose, has a request, and has answered: the shape of a stall. */
    private static String describeActors(PokemonBattle battle) {
        StringBuilder actors = new StringBuilder();
        for (var actor : battle.getActors()) {
            actors.append(' ').append(actor.getShowdownId()).append("{mustChoose=").append(actor.getMustChoose())
                    .append(",request=").append(actor.getRequest() != null)
                    .append(",responses=").append(actor.getResponses().size()).append('}');
        }
        return actors.toString();
    }

    private static void nudgeIdleOpponents(PokemonBattle battle, Binding binding) {
        for (var actor : battle.getActors()) {
            if (!(actor instanceof com.cobblemon.mod.common.api.battles.model.actor.AIBattleActor)) continue;
            TowerLog.warn("Floor {} battle of run {} is stalled on turn {} ({} s into the battle): telling the idle opponent {} to choose ({})",
                    binding.floorIndex(), binding.runId(), battle.getTurn(), (System.currentTimeMillis() - binding.startedAt()) / 1000,
                    actor.getShowdownId(), describeActors(battle).trim());
            battle.writeShowdownAction(">" + actor.getShowdownId() + " default");
        }
    }

    private static BattleStartResult startPve(ServerPlayer player, PokemonEntity opponent) {
        return StorageGate.with(player, null, () -> BattleBuilder.INSTANCE.pve(
                player,
                opponent,
                // Leading Pokemon: null lets Cobblemon pick the party's first able one, which is the
                // same choice a wild encounter makes.
                null,
                BattleFormat.Companion.getGEN_9_SINGLES(),
                // A healed clone: an exhibition costs the real party nothing.
                true,
                true,
                Float.MAX_VALUE,
                // The real party, not null: the Kotlin method rejects null.
                Cobblemon.INSTANCE.getStorage().getParty(player)));
    }

    /** Whether {@code entity} is a Pokemon in a live battle; the post-crash sweep must not remove those. */
    public static boolean isBattlingPokemon(net.minecraft.world.entity.Entity entity) {
        return entity instanceof PokemonEntity pokemon && pokemon.isBattling();
    }

    /** Whether the player is in a live Cobblemon battle right now. */
    public static boolean inBattle(ServerPlayer player) {
        try {
            PokemonBattle battle = BattleRegistry.getBattleByParticipatingPlayer(player);
            return battle != null && !battle.getEnded();
        } catch (RuntimeException ex) {
            TowerLog.errorOnce("inBattle", "Could not read a player's battle state; treating them as not in battle", ex);
            return false;
        }
    }

    /** Why a battle did not start, in words: the result's own toString is only an object id. */
    private static String describe(BattleStartResult result, ServerPlayer player) {
        if (result instanceof ErroredBattleStart errored) {
            List<String> parts = new ArrayList<>();
            for (BattleStartError error : errored.getGeneralErrors()) {
                parts.add(error.getMessageFor(player).getString());
            }
            parts.add("participants: " + errored.getParticipantErrors());
            return String.join("; ", parts);
        }
        return String.valueOf(result);
    }

    private static PokemonEntity spawn(ServerLevel level, EncounterSnapshot snapshot, BlockPos where) {
        Pokemon pokemon = build(snapshot);
        if (pokemon == null) return null;
        UncatchableProperty.INSTANCE.uncatchable().apply(pokemon);
        pokemon.setCurrentHealth(pokemon.getMaxHealth());

        PokemonEntity entity = pokemon.sendOut(level, Vec3.atBottomCenterOf(where), null, spawned -> {
            // Persistent so it cannot despawn mid-battle, and outside the spawn cap so a tower never
            // eats the overworld's budget for mobs.
            spawned.addTag(OPPONENT_TAG);
            spawned.setPersistenceRequired();
            spawned.setCountsTowardsSpawnCap(false);
            spawned.setInvulnerable(true);
            return Unit.INSTANCE;
        });
        if (entity == null) {
            TowerLog.error("Cobblemon did not create an entity for tower opponent {}", snapshot.species());
        }
        return entity;
    }

    /**
     * Parses a snapshot into a Pokemon, falling back to the base species if its aspects are unrecognized (TDS #85).
     */
    private static Pokemon build(EncounterSnapshot snapshot) {
        try {
            return PokemonProperties.Companion.parse(snapshot.toProperties(), " ", "=").create();
        } catch (RuntimeException ex) {
            if (snapshot.aspects().isEmpty()) {
                TowerLog.error("Could not build a tower opponent from '{}': {}", snapshot.toProperties(), ex.toString());
                return null;
            }
            TowerLog.warn("Aspect(s) {} not recognized for tower opponent {}, falling back to the base species: {}",
                    snapshot.aspects(), snapshot.species(), ex.toString());
            try {
                return PokemonProperties.Companion.parse(snapshot.toProperties(false), " ", "=").create();
            } catch (RuntimeException fallbackEx) {
                TowerLog.error("Could not build a tower opponent from '{}' even without aspects: {}",
                        snapshot.toProperties(false), fallbackEx.toString());
                return null;
            }
        }
    }

    /** Contained: an exception here would unwind into Cobblemon's battle loop and the server tick. */
    private static void onVictorySafely(BattleVictoryEvent event) {
        try {
            onVictory(event);
        } catch (RuntimeException ex) {
            TowerLog.error("A tower floor failed to handle a battle result", ex);
        }
    }

    /** A faint proves the battle is still moving. Contained like the victory handler. */
    private static void onFaintedSafely(BattleFaintedEvent event) {
        try {
            UUID battleId = event.getBattle().getBattleId();
            if (INDEX.byBattle.containsKey(battleId)) INDEX.lastActivity.put(battleId, System.currentTimeMillis());
        } catch (RuntimeException ex) {
            TowerLog.error("A tower floor failed to note a faint", ex);
        }
    }

    private static void onVictory(BattleVictoryEvent event) {
        Binding binding = forget(event.getBattle().getBattleId());
        if (binding == null) return;  // somebody else's battle; the reason this index exists

        List<UUID> winnerIds = event.getWinners().stream().map(actor -> actor.getUuid()).toList();
        // An exhibition fights a clone: a tie (both sides fainted together) is not a win and heals nothing.
        boolean playerWon = BattleOutcome.playerWon(winnerIds, binding.playerId());
        MinecraftServer server = serverFor(event.getBattle());
        if (server == null) {
            TowerLog.error("Battle of run {} floor {} ended with no server to report it to", binding.runId(),
                    binding.floorIndex());
            return;
        }
        discardOpponent(server, binding);
        listener.onResolved(server, binding, playerWon);
    }

    /** The running server; a participant may already be gone by the time a result arrives. */
    private static MinecraftServer serverFor(PokemonBattle battle) {
        MinecraftServer server = runningServer;
        if (server != null) return server;
        return battle.getPlayers().isEmpty() ? null : battle.getPlayers().get(0).getServer();
    }

    /** A fled battle ends without a victory event; one stopped from outside is left to the watchdog. */
    private static void onFledSafely(BattleFledEvent event) {
        try {
            resolveWithoutWinner(event.getBattle(), "was fled");
        } catch (RuntimeException ex) {
            TowerLog.error("A tower floor failed to handle a fled battle", ex);
        }
    }

    /**
     * A player who left a floor battle has lost it. Idempotent: whoever takes the binding first resolves it.
     * Deferred a tick so Cobblemon finishes ending the battle before the floor moves the player.
     */
    private static void resolveWithoutWinner(PokemonBattle battle, String how) {
        Binding binding = forget(battle.getBattleId());
        if (binding == null) return;
        MinecraftServer server = serverFor(battle);
        if (server == null) {
            TowerLog.error("Battle of run {} floor {} {} with no server to report it to", binding.runId(),
                    binding.floorIndex(), how);
            return;
        }
        TowerLog.info("Floor {} battle of run {} {}; counted as lost", binding.floorIndex(), binding.runId(), how);
        server.execute(() -> {
            discardOpponentNow(server, binding);
            listener.onResolved(server, binding, false);
        });
    }

    /**
     * Removes a tower opponent that is in no battle of ours and in none of Cobblemon's: left standing by a battle that ended
     * some other way. Only entities this adapter tagged, only in the tower dimension, every five seconds.
     */
    static int sweepOrphanOpponents(MinecraftServer server) {
        ServerLevel level = com.cobbletowers.instance.TowerDimension.level(server);
        if (level == null) return 0;
        java.util.Set<UUID> bound = new java.util.HashSet<>();
        for (Binding binding : INDEX.byBattle.values()) bound.add(binding.opponentEntity());
        List<? extends PokemonEntity> strays = level.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(PokemonEntity.class),
                entity -> entity.getTags().contains(OPPONENT_TAG) && entity.tickCount > ORPHAN_GRACE_TICKS
                        && !entity.isBattling() && !bound.contains(entity.getUUID()));
        for (PokemonEntity stray : strays) {
            TowerLog.warn("Removing a stray tower opponent ({}) that is in no battle", stray.getPokemon().getSpecies().getName());
            stray.discard();
        }
        return strays.size();
    }

    /** Removes a run's opponents and forgets its battles, on every way out that is not a won battle. */
    public static int endRun(MinecraftServer server, UUID runId) {
        List<UUID> battles = INDEX.byRun.remove(runId);
        if (battles == null) return 0;
        int ended = 0;
        for (UUID battleId : List.copyOf(battles)) {
            Binding binding = forget(battleId);
            if (binding == null) continue;
            closeBattle(server, battleId);
            discardOpponent(server, binding);
            ended++;
        }
        return ended;
    }

    /** Whether the player is a participant in a battle that has not ended, ours or CobbleRaids'. */
    public static boolean inLiveBattle(ServerPlayer player) {
        return inBattle(player);
    }

    /** Leaves a shared battle through its owner, or ends a standalone battle. */
    public static boolean endBattleOf(ServerPlayer player) {
        try {
            PokemonBattle battle = BattleRegistry.getBattleByParticipatingPlayer(player);
            onServerThread(player.getServer(), () -> {
                try {
                    BattleDeparturePolicy.depart(() -> sharedBattleDeparture.test(player), () -> {
                        if (battle != null) TowerBattleTermination.end(battle);
                    });
                } catch (RuntimeException ex) {
                    TowerLog.error("Could not end the battle of " + player.getUUID(), ex);
                } finally {
                    forgetPlayer(player.server, player.getUUID());
                    if (BattleRegistry.getBattleByParticipatingPlayer(player) == null) {
                        new com.cobblemon.mod.common.net.messages.client.battle.BattleEndPacket().sendToPlayer(player);
                    }
                }
            });
            return battle != null;
        } catch (RuntimeException ex) {
            TowerLog.error("Could not end the battle of " + player.getUUID(), ex);
            return false;
        }
    }

    /**
     * Drops the player's bindings and removes their opponents: a battle ended from outside sends no result, so its
     * invulnerable opponent would otherwise stand until the run ends. Nothing is resolved; the caller decides that.
     */
    private static void forgetPlayer(MinecraftServer server, UUID playerId) {
        for (UUID battleId : List.copyOf(INDEX.byBattle.keySet())) {
            Binding binding = INDEX.byBattle.get(battleId);
            if (binding == null || !binding.playerId().equals(playerId)) continue;
            forget(battleId);
            if (server != null) discardOpponentNow(server, binding);
        }
    }

    /** Only end a journal's rental battle; an unrelated battle must not be closed by stale recovery work. */
    public static boolean endRentalBattleOf(ServerPlayer player, java.util.Collection<UUID> rentals) {
        PokemonBattle battle = BattleRegistry.getBattleByParticipatingPlayer(player);
        if (battle == null || rentals.isEmpty()) return false;
        for (var actor : battle.getActors()) {
            for (var pokemon : actor.getPokemonList()) {
                if (rentals.contains(pokemon.getOriginalPokemon().getUuid())) return endBattleOf(player);
            }
        }
        return false;
    }

    private static void discardOpponent(MinecraftServer server, Binding binding) {
        onServerThread(server, () -> discardOpponentNow(server, binding));
    }

    private static void discardOpponentNow(MinecraftServer server, Binding binding) {
        for (ServerLevel level : server.getAllLevels()) {
            Entity entity = level.getEntity(binding.opponentEntity());
            if (entity != null) {
                entity.discard();
                return;
            }
        }
        // Just sent out and not yet findable by id (a disconnect in the first ticks of a battle): try again each tick.
        PENDING_DISCARDS.put(binding.opponentEntity(), PENDING_DISCARD_TICKS);
    }

    private static void retryPendingDiscards(MinecraftServer server) {
        if (PENDING_DISCARDS.isEmpty()) return;
        PENDING_DISCARDS.replaceAll((id, left) -> left - 1);
        PENDING_DISCARDS.entrySet().removeIf(entry -> {
            for (ServerLevel level : server.getAllLevels()) {
                Entity entity = level.getEntity(entry.getKey());
                if (entity != null) {
                    entity.discard();
                    return true;
                }
            }
            return entry.getValue() <= 0;
        });
    }

    /** Ends one player's battle and removes their opponent, leaving the floor alone. */
    public static boolean endPlayer(MinecraftServer server, UUID runId, UUID playerId) {
        for (UUID battleId : List.copyOf(INDEX.byRun.getOrDefault(runId, List.of()))) {
            Binding binding = INDEX.byBattle.get(battleId);
            if (binding == null || !binding.playerId().equals(playerId)) continue;
            forget(battleId);
            closeBattle(server, battleId);
            discardOpponent(server, binding);
            return true;
        }
        return false;
    }

    /**
     * Ends the Cobblemon battle itself. The index entry is removed first so the victory event cannot score a
     * cancelled battle.
     */
    private static void closeBattle(MinecraftServer server, UUID battleId) {
        onServerThread(server, () -> {
            try {
                PokemonBattle battle = BattleRegistry.getBattle(battleId);
                if (battle != null) TowerBattleTermination.end(battle);
            } catch (RuntimeException ex) {
                TowerLog.error("Could not end tower battle " + battleId, ex);
            }
        });
    }

    /**
     * Runs {@code task} on the server thread: now if already there, else queued in order. Disconnects arrive on Netty
     * threads, which must not touch Showdown's GraalJS context.
     */
    private static void onServerThread(MinecraftServer server, Runnable task) {
        com.cobbletowers.runtime.ServerThread.run(server, task);
    }

    /** When each of a run's players last saw their battle do something. */
    public static Map<UUID, Long> lastActivityByPlayer(UUID runId) {
        Map<UUID, Long> activity = new LinkedHashMap<>();
        for (UUID battleId : INDEX.byRun.getOrDefault(runId, List.of())) {
            Binding binding = INDEX.byBattle.get(battleId);
            if (binding == null) continue;
            activity.put(binding.playerId(), INDEX.lastActivity.getOrDefault(battleId, binding.startedAt()));
        }
        return activity;
    }

    /** Every battle a run has open, for the watchdog to judge. */
    public static List<Binding> battlesOf(UUID runId) {
        List<UUID> battles = INDEX.byRun.get(runId);
        if (battles == null) return List.of();
        List<Binding> open = new ArrayList<>(battles.size());
        for (UUID battleId : battles) {
            Binding binding = INDEX.byBattle.get(battleId);
            if (binding != null) open.add(binding);
        }
        return open;
    }

    public static int activeBattles() {
        return INDEX.byBattle.size();
    }

    /** Memory hygiene at shutdown. The subscription itself lives as long as the JVM, by design. */
    public static int onServerStopped(MinecraftServer server) {
        int held = INDEX.byBattle.size();
        for (Binding binding : List.copyOf(INDEX.byBattle.values())) discardOpponent(server, binding);
        INDEX.clear();
        PENDING_DISCARDS.clear();
        sweepTicks = 0;
        pollTicks = 0;
        runningServer = null;
        return held;
    }
}
