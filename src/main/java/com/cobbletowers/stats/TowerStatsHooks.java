package com.cobbletowers.stats;

import com.cobblemon.mod.common.api.battles.model.PokemonBattle;
import com.cobblemon.mod.common.api.battles.model.actor.BattleActor;
import com.cobblemon.mod.common.api.Priority;
import com.cobblemon.mod.common.api.events.CobblemonEvents;
import com.cobblemon.mod.common.api.events.battles.BattleFaintedEvent;
import com.cobblemon.mod.common.api.events.battles.BattleVictoryEvent;
import com.cobblemon.mod.common.battles.actor.PlayerBattleActor;
import com.cobblemon.mod.common.battles.pokemon.BattlePokemon;
import com.cobbletowers.TowerLog;
import com.cobbletowers.api.tower.RunState;
import com.cobbletowers.events.TowerEvents;
import com.cobbletowers.persistence.PersistedRun;
import com.cobbletowers.runtime.TowerRuns;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.commands.Commands;

/**
 * Wires {@link TowerStatsLog} into the server: opens it at start and closes it after the world stops, subscribes to the
 * tower's own events, adds {@code /cobbletowers devstats}, and reads Cobblemon's battle events for battles fought by a
 * run's party on a floor ({@link RunState#ENCOUNTER_ACTIVE}). Nothing here runs per tick.
 */
public final class TowerStatsHooks {

    private static boolean installed;

    private TowerStatsHooks() {}

    public static synchronized void install() {
        if (installed) return;
        installed = true;
        ServerLifecycleEvents.SERVER_STARTING.register(TowerStatsLog::open);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> TowerStatsLog.close());
        TowerEvents.subscribe(TowerStatsLog::onTowerEvent);
        CommandRegistrationCallback.EVENT.register((dispatcher, registry, environment) -> {
            try {
                dispatcher.register(Commands.literal("cobbletowers").then(StatsCommand.node(TowerStatsLog::sink)));
            } catch (RuntimeException ex) {
                TowerLog.error("Could not register /cobbletowers devstats", ex);
            }
        });
        // HIGHEST: the battle adapter's own victory handler settles the floor at once (the run leaves ENCOUNTER_ACTIVE, or fails), so a
        // later handler finds no run being fought and every battle went unrecorded. Read it first, while the floor is still being fought.
        CobblemonEvents.BATTLE_VICTORY.subscribe(Priority.HIGHEST, TowerStatsHooks::onVictory);
        CobblemonEvents.BATTLE_FAINTED.subscribe(TowerStatsHooks::onFainted);
        CobblemonEvents.MEGA_EVOLUTION.subscribe(event -> mechanic(event.getPokemon(), "mega"));
        CobblemonEvents.TERASTALLIZATION.subscribe(event -> mechanic(event.getPokemon(), "tera"));
        CobblemonEvents.ZPOWER_USED.subscribe(event -> mechanic(event.getPokemon(), "zmove"));
    }

    /** The run a player is fighting a floor of, if any. */
    private static Optional<PersistedRun> fighting(UUID player) {
        return TowerRuns.forPlayer(player).filter(run -> run.state() == RunState.ENCOUNTER_ACTIVE);
    }

    private static List<UUID> players(Iterable<BattleActor> actors) {
        List<UUID> out = new ArrayList<>();
        for (BattleActor actor : actors) if (actor instanceof PlayerBattleActor) actor.getPlayerUUIDs().forEach(out::add);
        return out;
    }

    private static UUID owner(BattlePokemon pokemon) {
        return pokemon != null && pokemon.getActor() instanceof PlayerBattleActor actor ? actor.getUuid() : null;
    }

    // Cobblemon calls these from its battle loop; nothing may escape back into it.
    private static void onVictory(BattleVictoryEvent event) {
        try {
            PokemonBattle battle = event.getBattle();
            int turns = battle.getTurn();
            record(players(event.getWinners()), turns, true);
            record(players(event.getLosers()), turns, false);
        } catch (RuntimeException ex) {
            TowerLog.warn("Tower battle stats skipped: {}", ex.toString());
        }
    }

    /** Groups a battle side's players by run, so a shared floor battle counts its turns toward the floor once. */
    private static void record(List<UUID> side, int turns, boolean won) {
        java.util.Map<UUID, List<UUID>> byRun = new java.util.LinkedHashMap<>();
        for (UUID player : side) fighting(player).ifPresent(run -> byRun.computeIfAbsent(run.runId(), id -> new ArrayList<>()).add(player));
        byRun.forEach((run, players) -> TowerStatsLog.battleEnded(run, players, turns, won));
    }

    private static void onFainted(BattleFaintedEvent event) {
        try {
            UUID player = owner(event.getKilled());
            if (player == null) return;
            fighting(player).ifPresent(run -> TowerStatsLog.ownFainted(run.runId(), player,
                    event.getKilled().getOriginalPokemon().getSpecies().getResourceIdentifier().getPath()));
        } catch (RuntimeException ex) {
            TowerLog.warn("Tower faint stats skipped: {}", ex.toString());
        }
    }

    private static void mechanic(BattlePokemon pokemon, String what) {
        try {
            UUID player = owner(pokemon);
            if (player != null && fighting(player).isPresent()) TowerStatsLog.battleMechanic(player, what);
        } catch (RuntimeException ex) {
            TowerLog.warn("Tower battle stats skipped: {}", ex.toString());
        }
    }
}
