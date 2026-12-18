package com.cobbletowers.economy;

import com.cobbletowers.TowerLog;
import com.cobbletowers.rental.LevelCapCompat;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.level.ServerPlayer;

/**
 * Applies {@link EntryCapPolicy} to a player. The setting is {@code config/cobbletowers-entry.json}, written with the default when
 * missing and read at each check (starts are rare), so an edit takes effect at once. A file that cannot be read keeps the last
 * value, so a typo never opens the towers.
 */
public final class EntryGate {

    private static int lastGood = EntryCapPolicy.DEFAULT_CAP;

    private EntryGate() {}

    /** Why this player may not enter a tower, spoken to them, or empty when they may. */
    public static Optional<String> problemFor(ServerPlayer player) {
        return EntryCapPolicy.problem("You need", "Yours", LevelCapCompat.capFor(player), required());
    }

    /** As {@link #problemFor}, naming the player, for the list a team's host is shown. */
    public static Optional<String> problemNaming(ServerPlayer player, String name) {
        return EntryCapPolicy.problem(name + " needs", "Theirs", LevelCapCompat.capFor(player), required());
    }

    private static synchronized int required() {
        Path file = FabricLoader.getInstance().getConfigDir().resolve("cobbletowers-entry.json");
        try {
            if (!Files.exists(file)) {
                Files.writeString(file, "{\n  \"required_level_cap\": " + EntryCapPolicy.DEFAULT_CAP + "\n}\n");
                return lastGood = EntryCapPolicy.DEFAULT_CAP;
            }
            return lastGood = EntryCapPolicy.parse(Files.readString(file));
        } catch (IOException | RuntimeException ex) {
            TowerLog.error("{} is not usable ({}); towers keep needing a level cap of {}", file, ex.toString(), lastGood);
            return lastGood;
        }
    }
}
