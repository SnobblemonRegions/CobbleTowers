package com.cobbletowers.season.fallenstar;

import com.cobbletowers.TowerLog;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.level.ServerPlayer;

/**
 * The season's other mods, found by reflection once: AscensionLib holds the season's truth, SnobblemonServer tells its story. A missing side means
 * "do nothing", a side that does not fit is logged once, and a call that throws is
 * logged once and rests for a minute.
 */
public final class SeasonBridge {

    private static final String SEASON = "com.ascensionlib.season.AscensionSeason";
    private static final String STORY = "net.snobblemon.server.season.story.StoryPlayer";
    private static final String SCREENS = "net.snobblemon.server.season.screens.SeasonScreens";
    private static final String FACTS = "net.snobblemon.server.season.SeasonFacts";
    private static final Map<String, Method> FOUND = new HashMap<>();
    private static final Map<String, Long> RESTS = new java.util.concurrent.ConcurrentHashMap<>();
    private static final long REST = 60_000;

    private SeasonBridge() {}

    public static boolean enabled() {
        return Boolean.TRUE.equals(call("ascensionlib", SEASON, "enabled", new Class<?>[0]));
    }

    public static SeasonDay day() {
        return call("ascensionlib", SEASON, "calendar", new Class<?>[0]) instanceof String json ? SeasonDay.parse(json) : SeasonDay.NONE;
    }

    public static SeasonView view(UUID player) {
        return call("ascensionlib", SEASON, "view", new Class<?>[] {UUID.class}, player) instanceof String json ? SeasonView.parse(json) : SeasonView.EMPTY;
    }

    public static void count(TowerCounts c, UUID player) {
        call("ascensionlib", SEASON, "count", new Class<?>[] {String.class, UUID.class, String.class, String.class, int.class},
                c.operation(), player, c.counter(), c.mark(), 1);
    }

    /** Whether the treat of a lamp runs: for seven days from its lighting. */
    public static boolean treat(int lamp) {
        return Boolean.TRUE.equals(call("ascensionlib", SEASON, "treatOn", new Class<?>[] {int.class}, lamp));
    }

    /** The finale's running show as JSON; empty while there is none. */
    public static String show() {
        return call("ascensionlib", SEASON, "finaleShow", new Class<?>[0]) instanceof String json ? json : "{}";
    }

    /** Who is in the hub while a show runs. */
    public static void present(java.util.Collection<UUID> here) {
        call("ascensionlib", SEASON, "finalePresent", new Class<?>[] {java.util.Collection.class}, here);
    }

    /** One spark was brought to a lamp; false when it is too soon or no round runs. */
    public static boolean spark(UUID player) {
        return Boolean.TRUE.equals(call("ascensionlib", SEASON, "finaleSpark", new Class<?>[] {UUID.class}, player));
    }

    /** The listener may be called on any thread. */
    public static void listen(BiConsumer<String, String> listener) {
        call("ascensionlib", SEASON, "listen", new Class<?>[] {BiConsumer.class}, listener);
    }

    public static boolean calm(UUID player) {
        return Boolean.TRUE.equals(call("ascensionlib", "com.ascensionlib.AscensionApi", "calmEffects", new Class<?>[] {UUID.class}, player));
    }

    /** Tamsin talks; when the story has nothing to say she opens the journal. */
    public static void tamsin(ServerPlayer player) {
        if (Boolean.TRUE.equals(call("snobblemon_server", STORY, "tamsin", new Class<?>[] {ServerPlayer.class}, player))) return;
        if (Boolean.TRUE.equals(call("snobblemon_server", STORY, "busy", new Class<?>[] {ServerPlayer.class}, player))) return;   // mid talk
        call("snobblemon_server", SCREENS, "openJournal", new Class<?>[] {ServerPlayer.class, String.class}, player, "story");
    }

    public static void telescope(ServerPlayer player) {
        call("snobblemon_server", STORY, "telescope", new Class<?>[] {ServerPlayer.class}, player);
    }

    public static void lamp(ServerPlayer player, int lamp) {
        call("snobblemon_server", STORY, "lamp", new Class<?>[] {ServerPlayer.class, int.class}, player, lamp);
    }

    /** Something this player did, for the guide's steps and hints. */
    public static void fact(ServerPlayer player, String fact) {
        call("snobblemon_server", FACTS, "post", new Class<?>[] {ServerPlayer.class, String.class, String.class}, player, fact, "{}");
    }

    private static synchronized Method find(String mod, String owner, String name, Class<?>[] types) {
        String key = owner + "#" + name;
        if (FOUND.containsKey(key)) return FOUND.get(key);
        Method method = null;
        if (FabricLoader.getInstance().isModLoaded(mod)) {
            try {
                method = Class.forName(owner).getMethod(name, types);
            } catch (ClassNotFoundException older) {
                // that mod from before the season: nothing to ask
            } catch (ReflectiveOperationException | LinkageError ex) {
                TowerLog.error("{} is here but does not fit this CobbleTowers: {} is missing or different, so the season goes on without it ({})",
                        mod, key, ex.toString());
            }
        }
        FOUND.put(key, method);
        return method;
    }

    private static Object call(String mod, String owner, String name, Class<?>[] types, Object... args) {
        Method method = find(mod, owner, name, types);
        if (method == null) return null;
        String key = owner + "#" + name;
        Long until = RESTS.get(key);
        if (until != null && System.currentTimeMillis() < until) return null;
        try {
            return method.invoke(null, args);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            TowerLog.errorOnce("season-call-" + key, "The season's {} failed; it is asked again after a minute (said once)", name, ex);
            RESTS.put(key, System.currentTimeMillis() + REST);
            return null;
        }
    }
}
