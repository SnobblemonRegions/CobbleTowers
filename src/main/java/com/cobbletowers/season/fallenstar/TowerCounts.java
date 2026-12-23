package com.cobbletowers.season.fallenstar;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.UUID;

/** The names under which the season counts tower climbs (agreed with AscensionLib): counter, mark and operation. Days turn at midnight UTC. */
public record TowerCounts(String operation, String counter, String mark) {

    public static TowerCounts floor(String tower, int floor, UUID player, long now) {
        LocalDate day = day(now);
        return new TowerCounts("season-tower-floor/" + tower + "/" + floor + "/" + day + "/" + player, "tower_floor", tower + "/" + floor + "/" + day);
    }

    /** The last boss of a tower. */
    public static TowerCounts top(String tower, UUID player, long now) {
        return new TowerCounts("season-tower-top/" + tower + "/" + day(now) + "/" + player, "tower_top", tower);
    }

    private static LocalDate day(long now) {
        return Instant.ofEpochMilli(now).atZone(ZoneOffset.UTC).toLocalDate();
    }
}
