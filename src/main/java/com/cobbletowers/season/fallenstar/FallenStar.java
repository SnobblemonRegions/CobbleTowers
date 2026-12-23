package com.cobbletowers.season.fallenstar;

import com.cobbletowers.ServerState;
import com.cobbletowers.TowerLog;
import com.cobbletowers.hub.HubLayout;
import com.cobbletowers.hub.HubStore;
import com.cobbletowers.runtime.TowerRuns;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;

/**
 * Season 1 in the Tower Hub: the Observatory with its lamps and Tamsin, the weekly looks and the comet. AscensionLib says whether there is a season
 * and what week it is; with the season off nothing here is drawn, and lamps that were lit go dark. Only the Observatory's blocks stay, until an
 * operator takes them away. A part that fails is switched off until the next restart and logged once. Server thread only.
 */
public final class FallenStar {

    private static final int LOOK = 20, ASK = 100, AIR = 10;
    private static final double MARGIN = 24;

    private static FallenStarConfig config = FallenStarConfig.STANDARD;
    private static MinecraftServer server;
    private static SeasonDay day = SeasonDay.NONE;
    private static final Map<UUID, Seen> SEEN = new HashMap<>();
    private static final Map<UUID, HubComet> COMETS = new HashMap<>();
    private static final ClimbWatch CLIMBS = new ClimbWatch();
    private static LampHall hall;
    private static HubWeather weather = new HubWeather();
    private static boolean dark;                            // the lamps' blocks have been put out since the season went off
    private static boolean hallBroken, weatherBroken, cometBroken;
    /** Set from any thread when the season says something changed: ask again at once. */
    private static final AtomicBoolean NEWS = new AtomicBoolean();

    /** What was last asked about a player in the hub. */
    private record Seen(SeasonView view, boolean calm, long asked) {}

    private FallenStar() {}

    public static void install() {
        StarModels.bootstrap();
        FallenStarBridge.install();
        com.cobbletowers.season.PartyLookup.install();
        CommandRegistrationCallback.EVENT.register((dispatcher, registry, environment) -> {
            try {
                ObservatoryCommand.register(dispatcher);
            } catch (RuntimeException ex) {
                TowerLog.error("Could not register /cobbletowers observatory", ex);
            }
        });
        ServerLifecycleEvents.SERVER_STARTED.register(s -> {
            server = s;
            reload();
            SeasonBridge.listen((event, json) -> {
                if (event.equals("lamp.lit") || event.equals("week") || event.equals("finale")) NEWS.set(true);
            });
        });
        ServerState.onStop(FallenStar::stop);
        ServerTickEvents.END_SERVER_TICK.register(FallenStar::tick);
    }

    static void reload() {
        config = FallenStarConfig.load();
    }

    static FallenStarConfig config() {
        return config;
    }

    private static void stop() {
        ObservatoryBuilder.stop();
        hall = null;                                        // the players are gone, so there is nobody to take the displays from
        weather = new HubWeather();
        COMETS.clear();
        SEEN.clear();
        CLIMBS.reset();
        day = SeasonDay.NONE;
        dark = hallBroken = weatherBroken = cometBroken = false;
        server = null;
    }

    /** Takes down everything that is drawn; blocks are not touched. */
    static void clear() {
        if (hall != null) hall.destroy();
        hall = null;
        weather.destroy();
        COMETS.values().forEach(HubComet::destroy);
        COMETS.clear();
        SEEN.clear();
    }

    /** The four gate lanterns as the lines AscensionLib's config wants, or null without a hub. */
    static String lanternLines(MinecraftServer s) {
        Ground hub = hub(s);
        if (hub == null) return null;
        List<String> out = new ArrayList<>();
        HubPlan.load().lanterns().forEach((tower, l) -> {
            BlockPos at = hub.corner.offset(l[0], l[1], l[2]);
            out.add("{\"id\":\"" + tower + "\",\"dimension\":\"" + hub.level.dimension().location() + "\",\"x\":" + at.getX() + ",\"y\":" + at.getY() + ",\"z\":" + at.getZ() + "}");
        });
        return "\"lanterns\": [" + String.join(", ", out) + "]";
    }

    static int drawn() {
        return (hall == null ? 0 : hall.count()) + weather.count() + COMETS.values().stream().mapToInt(HubComet::count).sum();
    }

    private static void tick(MinecraftServer s) {
        if (server == null) return;
        ObservatoryBuilder.tick(s);
        long tick = s.getTickCount();
        boolean news = NEWS.getAndSet(false);
        if (news || tick % LOOK == 0) look(s, tick, news);
        if (hall != null && hall.lighting()) guard("the lamps", () -> hallBroken = true, () -> {
            int lit = hall.tick(id -> SEEN.containsKey(id) && SEEN.get(id).calm);
            if (lit > 0) {
                ObservatoryStore store = ObservatoryStore.get(s);
                store.shown(List.of(lit), List.of());
                store.checkpoint(s);
            }
        });
        if (tick % HubComet.STEP == 0 && !COMETS.isEmpty()) guard("the comet", () -> cometBroken = true, () -> COMETS.values().forEach(HubComet::go));
        if (tick % AIR == 0 && !weatherBroken && !SEEN.isEmpty()) guard("the hub's weather", () -> weatherBroken = true, () -> {
            HubLooks looks = looks();
            if (!looks.frost() && !looks.embers() && !looks.fog()) return;
            SEEN.forEach((id, seen) -> {
                ServerPlayer p = s.getPlayerList().getPlayer(id);
                if (p != null) HubWeather.air(p, looks.seenBy(seen.view), seen.calm);
            });
        });
    }

    private static void guard(String part, Runnable off, Runnable work) {
        try {
            work.run();
        } catch (RuntimeException | LinkageError ex) {
            TowerLog.error("The season's hub: {} failed and stays off until the next restart", part, ex);
            off.run();
            try {
                clear();
            } catch (RuntimeException again) {
                hall = null;
                weather = new HubWeather();
                COMETS.clear();
            }
        }
    }

    private static HubLooks looks() {
        boolean first = SEEN.values().stream().findFirst().map(v -> v.view.lit(1)).orElse(false);
        return config.hubLooks() ? HubLooks.of(day, first) : HubLooks.NONE;
    }

    /** Where the hub is counted from, or where it would be round an Observatory that stands somewhere else. */
    private record Ground(ServerLevel level, BlockPos corner, AABB area) {}

    private static Ground hub(MinecraftServer s) {
        var placed = HubStore.get(s).placed();
        if (placed.isEmpty()) return null;
        ServerLevel level = ObservatoryBuilder.level(s, placed.get().dimension());
        if (level == null) return null;
        HubLayout l = HubLayout.load();
        BlockPos o = placed.get().origin();
        return new Ground(level, o, new AABB(o.getX(), o.getY(), o.getZ(), o.getX() + l.sizeX(), o.getY() + l.sizeY(), o.getZ() + l.sizeZ()).inflate(MARGIN));
    }

    private static Ground observatory(MinecraftServer s) {
        if (ObservatoryStore.get(s).stage() != ObservatoryStore.Stage.PLACED) return null;
        var site = ObservatoryBuilder.standing(s);
        return site == null ? null : new Ground(site.level(), site.corner(), ObservatoryBuilder.box(site).inflate(MARGIN));
    }

    private static boolean within(Ground g, ServerPlayer p) {
        return g != null && p.serverLevel() == g.level && g.area.contains(p.position());
    }

    /** Tells the guide who went into a tower and who came out. Followed with the season off too, so that switching it on says nothing old. */
    private static void climbs(MinecraftServer s, boolean on) {
        if (!CLIMBS.begun()) {
            List<UUID> climbing = new ArrayList<>();
            for (var run : TowerRuns.all()) if (!run.isRetired()) run.participants().forEach(p -> climbing.add(p.playerId()));
            CLIMBS.begin(climbing);
        }
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            ClimbWatch.Change change = CLIMBS.see(p.getUUID(), TowerRuns.forPlayer(p.getUUID()).filter(run -> !run.isRetired()).isPresent());
            if (on && change != ClimbWatch.Change.NONE) SeasonBridge.fact(p, change == ClimbWatch.Change.ENTERED ? "tower.enter" : "tower.leave");
        }
    }

    private static void look(MinecraftServer s, long tick, boolean news) {
        boolean on = SeasonBridge.enabled();
        climbs(s, on);
        Ground observatory = observatory(s);
        if (!on) {
            if (drawn() > 0 || !SEEN.isEmpty()) clear();
            day = SeasonDay.NONE;
            if (!dark && observatory != null) dark = putOut(observatory);
            return;
        }
        dark = false;
        if (news || day == SeasonDay.NONE || tick % ASK == 0) day = SeasonBridge.day();
        Ground hub = hub(s);
        List<ServerPlayer> here = new ArrayList<>();
        for (ServerPlayer p : s.getPlayerList().getPlayers()) if (within(hub, p) || within(observatory, p)) here.add(p);
        SEEN.keySet().removeIf(id -> here.stream().noneMatch(p -> p.getUUID().equals(id)));
        for (ServerPlayer p : here) {
            Seen old = SEEN.get(p.getUUID());
            if (news || old == null || tick - old.asked >= ASK) {
                SEEN.put(p.getUUID(), new Seen(SeasonBridge.view(p.getUUID()), SeasonBridge.calm(p.getUUID()), tick));
            }
        }
        comets(here);
        if (here.isEmpty()) return;                         // nobody to show it to; what is drawn waits, and goes with its chunks
        if (!hallBroken) guard("the lamps", () -> hallBroken = true, () -> hall(s, observatory, here));
        if (!weatherBroken) guard("the hub's looks", () -> weatherBroken = true, () -> {
            Ground g = hub != null ? hub : observatory;
            boolean building = observatory != null && observatory.corner.equals(g.corner) && observatory.level == g.level;
            weather.show(g.level, g.corner, building, looks(), id -> SEEN.containsKey(id) ? looks().seenBy(SEEN.get(id).view) : HubLooks.NONE);
        });
    }

    private static void hall(MinecraftServer s, Ground at, List<ServerPlayer> here) {
        if (hall != null && (at == null || hall.lost())) {
            hall.destroy();
            hall = null;
        }
        if (at == null || !LampHall.loaded(at.level, at.corner)) return;
        List<SeasonView.Lamp> lamps = SEEN.values().iterator().next().view.lamps();
        if (lamps.isEmpty()) return;
        if (hall == null) hall = new LampHall(at.level, at.corner, (id, n) -> SEEN.containsKey(id) && SEEN.get(id).view.metKeeper(n));
        long now = System.currentTimeMillis();
        ObservatoryStore store = ObservatoryStore.get(s);
        LampMoments.Due due = LampMoments.due(lamps, store.shown(), now);
        store.shown(due.quiet(), LampMoments.stale(lamps, store.shown()));
        hall.show(lamps, day, due.owed(), now);
        if (due.owed().isEmpty() || hall.lighting()) return;
        double[] c = HubPlan.load().centre();
        BlockPos middle = at.corner.offset((int) c[0], (int) c[1], (int) c[2]);
        if (here.stream().anyMatch(p -> p.serverLevel() == at.level && p.blockPosition().closerThan(middle, 22))) hall.light(due.owed().get(0));
    }

    private static void comets(List<ServerPlayer> here) {
        if (cometBroken) return;
        guard("the comet", () -> cometBroken = true, () -> {
            COMETS.entrySet().removeIf(e -> {
                boolean stays = config.comet() && here.stream().anyMatch(e.getValue()::of);
                if (!stays) e.getValue().destroy();
                return !stays;
            });
            if (!config.comet()) return;
            HubLooks looks = looks();
            for (ServerPlayer p : here) {
                float time = p.serverLevel().getTimeOfDay(1f);
                boolean night = time > 0.26f && time < 0.74f;
                CometLook want = CometLook.of(day, night);
                boolean beam = night && looks.seenBy(SEEN.get(p.getUUID()).view).beam();
                if (want == CometLook.HIDDEN && !beam && !COMETS.containsKey(p.getUUID())) continue;
                COMETS.computeIfAbsent(p.getUUID(), id -> new HubComet(p)).show(want, beam);
            }
        });
    }

    /** Puts the lamps' blocks out; false when some of them are not loaded, to be tried again. */
    private static boolean putOut(Ground at) {
        boolean all = true;
        for (HubPlan.Lamp lamp : HubPlan.load().lamps()) all &= LampBlocks.show(at.level, at.corner, LampBlocks.of(lamp), false);
        return all;
    }

    // ---- what other mods ask -----------------------------------------------------------------------------------------------------------------

    public static double[] place(String id) {
        try {
            if (server == null || id == null) return null;
            HubPlan plan = HubPlan.load();
            Ground at = observatory(server);
            if (id.startsWith("lantern_")) {                 // these hang in the hub whether or not the Observatory stands
                Ground hub = hub(server);
                int[] l = plan.lanterns().get(id.substring("lantern_".length()));
                if (hub == null || l == null || at != null && at.level != hub.level) return null;
                return new double[] {hub.corner.getX() + l[0] + 0.5, hub.corner.getY() + l[1] - 4, hub.corner.getZ() + l[2] + 0.5};
            }
            if (at == null) return null;
            double[] p = switch (id) {
                case "observatory" -> plan.door();
                case "tamsin" -> plan.tamsin();
                case "telescope" -> plan.telescope();
                case "lamps" -> new double[] {plan.centre()[0] + 0.5, plan.centre()[1], plan.centre()[2] + 0.5};
                case "crater" -> plan.craterMiddle();
                case "roof" -> plan.bench();
                default -> null;
            };
            return p == null ? null : new double[] {at.corner.getX() + p[0], at.corner.getY() + p[1], at.corner.getZ() + p[2]};
        } catch (RuntimeException ex) {
            TowerLog.errorOnce("season-place", "Could not say where the season's place is", ex);
            return null;
        }
    }

    public static String placeWorld() {
        try {
            Ground at = server == null ? null : observatory(server);
            if (at == null && server != null) at = hub(server);
            return at == null ? null : at.level.dimension().location().toString();
        } catch (RuntimeException ex) {
            TowerLog.errorOnce("season-world", "Could not say which world the Observatory is in", ex);
            return null;
        }
    }
}
