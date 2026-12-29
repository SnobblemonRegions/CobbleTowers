package com.cobbletowers.season.fallenstar;

import com.cobbletowers.definition.TowerDefinition;
import com.cobbletowers.definition.TowerDefinitionRegistry;
import com.cobbletowers.events.TowerEvent;
import com.cobbletowers.events.TowerEvents;
import com.cobbletowers.persistence.PersistedParticipant;
import com.cobbletowers.persistence.PersistedRun;
import com.cobbletowers.runtime.TowerRuns;
import com.cobbletowers.tutorial.Tutorial;
import java.util.List;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;

/** Tells the season about tower climbs: every floor cleared, and every tower's last boss. Trials, practice and the tutorial do not count,
 * and neither does somebody who has left the run. */
public final class FallenStarBridge {

    private FallenStarBridge() {}

    public static void install() {
        TowerEvents.subscribe(FallenStarBridge::onEvent);
    }

    private static void onEvent(TowerEvent event) {
        switch (event) {
            case TowerEvent.FloorCleared e -> report(e, e.tower(), e.floorIndex(), false);
            case TowerEvent.BossDefeated e -> report(e, e.tower(), e.floorIndex(), true);
            default -> { }
        }
    }

    /** Whom a climb counts for: those of the event who are still in the run, as with its pay. */
    static List<UUID> players(PersistedRun run, List<UUID> told) {
        if (run.options().isTrial() || Tutorial.isTutorial(run.towerId())) return List.of();
        return run.participants().stream().filter(p -> p.state().isInRun()).map(PersistedParticipant::playerId).filter(told::contains).toList();
    }

    private static void report(TowerEvent event, ResourceLocation id, int runFloor, boolean boss) {
        if (!SeasonBridge.enabled()) return;
        TowerDefinition tower = TowerDefinitionRegistry.content().towers().get(id);
        var run = TowerRuns.get(event.runId());
        if (tower == null || run.isEmpty() || players(run.get(), event.players()).isEmpty()) return;
        int floor = tower.contentFloor(runFloor);
        if (boss && floor != tower.floorCount()) return;
        long now = System.currentTimeMillis();
        for (UUID player : players(run.get(), event.players())) {
            SeasonBridge.count(boss ? TowerCounts.top(id.getPath(), player, now) : TowerCounts.floor(id.getPath(), floor, player, now), player);
        }
    }
}
