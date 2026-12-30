package com.cobbletowers.definition;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Event bosses (Halloween, Christmas) and the towers' own bosses are raid definitions this mod ships itself under data/cobbleraids/raids; CobbleRaids has no such files. A
 * floor, pool or milestone naming one that is not shipped cannot start its boss and parks the run (5 Dec 2026, Tinselpeak floor 2).
 */
class EventRaidFilesTest {

    private static final Path DATA = Path.of("src/main/resources/data");
    private static final Pattern EVENT_RAID = Pattern.compile("cobbleraids:((?:halloween|christmas|neutral|rootvale|tideforge|duskvale)_[a-z0-9_]+)");

    @Test
    void everyEventRaidATowerNamesIsShipped() throws IOException {
        Set<String> named = new TreeSet<>();
        try (Stream<Path> files = Files.walk(DATA.resolve("cobbletowers/cobbletowers"))) {
            for (Path file : files.filter(f -> f.toString().endsWith(".json")).toList()) {
                Matcher m = EVENT_RAID.matcher(Files.readString(file));
                while (m.find()) named.add(m.group(1));
            }
        }
        assertTrue(named.size() > 10, "expected the Halloween and Christmas bosses, found " + named);
        List<String> missing = named.stream().filter(id -> !Files.exists(DATA.resolve("cobbleraids/raids/" + id + ".json"))).toList();
        assertTrue(missing.isEmpty(), "event raids named by a tower but not shipped: " + missing);
    }
}
