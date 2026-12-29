package com.cobbletowers.season.fallenstar;

import com.cobbletowers.TowerLog;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

/**
 * {@code config/cobbletowers-fallenstar.json}, read at server start and by {@code /cobbletowers observatory reload}. Without the file the Observatory's
 * place is the one it was drawn for, in the hub's empty bay. It is never built by itself; the file only says where the command would build it.
 *
 * <pre>{"observatory": {"from": "hub", "x": 0, "y": 0, "z": 0}, "blocksPerTick": 256, "comet": true, "hubLooks": true, "treats": true, "stage": true}</pre>
 *
 * {@code from: hub}: moved that many blocks from its drawn place. {@code from: world}: the plot's lowest corner in {@code "dimension"}.
 */
public record FallenStarConfig(boolean fromHub, String dimension, int x, int y, int z, int blocksPerTick, boolean comet, boolean hubLooks, boolean treats, boolean stage) {

    public static final FallenStarConfig STANDARD = new FallenStarConfig(true, "", 0, 0, 0, 256, true, true, true, true);
    private static final String FILE = "cobbletowers-fallenstar.json";

    static FallenStarConfig load() {
        Path file = FabricLoader.getInstance().getConfigDir().resolve(FILE);
        if (!Files.exists(file)) return STANDARD;
        try {
            return parse(Files.readString(file));
        } catch (IOException | RuntimeException ex) {
            TowerLog.error("{} is not usable ({}); the Observatory uses its drawn place", file, ex.toString());
            return STANDARD;
        }
    }

    static FallenStarConfig parse(String json) {
        JsonObject o = JsonParser.parseString(json).getAsJsonObject();
        JsonObject at = o.has("observatory") ? o.getAsJsonObject("observatory") : new JsonObject();
        String from = at.has("from") ? at.get("from").getAsString() : "hub";
        if (!from.equals("hub") && !from.equals("world")) throw new IllegalArgumentException("\"from\" is \"hub\" or \"world\", not \"" + from + "\"");
        boolean world = from.equals("world");
        if (world && !(at.has("dimension") && at.has("x") && at.has("y") && at.has("z"))) {
            throw new IllegalArgumentException("a place in the world needs dimension, x, y and z");
        }
        int speed = o.has("blocksPerTick") ? o.get("blocksPerTick").getAsInt() : STANDARD.blocksPerTick;
        return new FallenStarConfig(!world, world ? at.get("dimension").getAsString() : "", whole(at, "x"), whole(at, "y"), whole(at, "z"),
                Math.clamp(speed, 16, 2048), !o.has("comet") || o.get("comet").getAsBoolean(), !o.has("hubLooks") || o.get("hubLooks").getAsBoolean(),
                !o.has("treats") || o.get("treats").getAsBoolean(), !o.has("stage") || o.get("stage").getAsBoolean());
    }

    private static int whole(JsonObject o, String key) {
        return o.has(key) ? o.get(key).getAsInt() : 0;
    }
}
