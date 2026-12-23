package com.cobbletowers.season.fallenstar;

import com.cobbletowers.definition.TowerDefinition;
import com.cobbletowers.definition.TowerDefinitionRegistry;
import com.cobbletowers.events.TowerEvent;
import com.cobbletowers.events.TowerEvents;
import com.cobbletowers.runtime.TowerRuns;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;

/** Tells the season about tower climbs: every floor cleared, and every tower's last boss. Trials and practice do not count. */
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

    private static void report(TowerEvent event, ResourceLocation id, int runFloor, boolean boss) {
        if (!SeasonBridge.enabled()) return;
        TowerDefinition tower = TowerDefinitionRegistry.content().towers().get(id);
        var run = TowerRuns.get(event.runId());
        if (tower == null || run.isEmpty() || run.get().options().isTrial()) return;
        int floor = tower.contentFloor(runFloor);
        if (boss && floor != tower.floorCount()) return;
        long now = System.currentTimeMillis();
        for (UUID player : event.players()) {
            SeasonBridge.count(boss ? TowerCounts.top(id.getPath(), player, now) : TowerCounts.floor(id.getPath(), floor, player, now), player);
        }
    }
}
