package com.cobbletowers.season.fallenstar;

import com.cobbletowers.ServerState;
import com.cobbletowers.TowerLog;
import com.cobbletowers.hub.HubLayout;
import com.cobbletowers.hub.HubStore;
import com.cobbletowers.runtime.TowerRuns;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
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

    private static final int LOOK = 20, ASK = 100, AIR = 10, SHOW = 5, PRESENT = 100;
    private static final double MARGIN = 24;

    private static FallenStarConfig config = FallenStarConfig.STANDARD;
    private static MinecraftServer server;
    private static SeasonDay day = SeasonDay.NONE;
    private static final Map<UUID, Seen> SEEN = new HashMap<>();
    private static final Map<UUID, HubComet> COMETS = new HashMap<>();
    private static final ClimbWatch CLIMBS = new ClimbWatch();
    private static LampHall hall;
    private static HubWeather weather = new HubWeather();
    private static Treats treats = new Treats();
    private static BlockPos treatsAt;                       // the corner they are counted from, while they stand
    private static ServerLevel treatsIn;
    private static FinaleShow show = FinaleShow.NONE;
    private static Sparks sparks = new Sparks();
    private static Stage stage;
    private static HubDimmer dimmer;                        // stays after the stage until everybody has the light back
    private static KeeperPass pass = KeeperPass.NONE, asked = KeeperPass.NONE;      // the evening's, or the one staff asked for
    private static final Map<UUID, StageSky> PASSES = new HashMap<>();
    private static List<ServerPlayer> hereNow = List.of();      // who was in the hub at the last look
    private static boolean dark;                            // the lamps' blocks have been put out since the season went off
    private static final Part HALL = new Part("the lamps", FallenStar::dropHall), WEATHER = new Part("the hub's looks", FallenStar::dropWeather),
            COMET = new Part("the comet", FallenStar::dropComets), CLIMB = new Part("the word about climbs", () -> { }), TREATS = new Part("the lamps' treats", FallenStar::dropTreats),
            SPARKS = new Part("the finale's sparks", FallenStar::dropSparks), STAGE = new Part("the finale's stage", FallenStar::dropStage),
            LIGHT = new Part("the hub's dimmed light", () -> dimmer = null), PASS = new Part("the Keepers' evening", FallenStar::dropPasses), HUB = new Part("the hub", FallenStar::clear);
    /** Asked for one look: with a hundred players in the hub everybody still has a turn in {@link #ASK} ticks. */
    private static final int ASKS = 20, REVIEW = 600;
    private static Map<UUID, Object> audience = Map.of();   // who sees what; the pieces only some may see are gone through when it changes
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
        ServerTickEvents.START_SERVER_TICK.register(s -> ObservatoryBuilder.startOfTick());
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
        treats = new Treats();
        treatsAt = null;
        treatsIn = null;
        Treats.forget();
        show = FinaleShow.NONE;
        sparks = new Sparks();
        stage = null;
        dimmer = null;
        pass = asked = KeeperPass.NONE;
        PASSES.clear();
        hereNow = List.of();
        HubSky.forget();
        SEEN.clear();
        CLIMBS.reset();
        day = SeasonDay.NONE;
        dark = false;
        audience = Map.of();
        for (Part p : List.of(HALL, WEATHER, COMET, CLIMB, TREATS, SPARKS, STAGE, LIGHT, PASS, HUB)) p.reset();
        server = null;
    }

    /** Takes down everything that is drawn; blocks are not touched. */
    static void clear() {
        HALL.takeDown();
        WEATHER.takeDown();
        COMET.takeDown();
        TREATS.takeDown();
        SPARKS.takeDown();
        STAGE.takeDown();
        PASS.takeDown();
        show = FinaleShow.NONE;
        hereNow = List.of();
        SEEN.clear();
        audience = Map.of();
    }

    private static void dropHall() {
        LampHall old = hall;
        hall = null;
        if (old != null) old.destroy();
    }

    private static void dropWeather() {
        HubWeather old = weather;
        weather = new HubWeather();
        old.destroy();
    }

    private static void dropTreats() {
        Treats old = treats;
        treats = new Treats();
        treatsAt = null;
        treatsIn = null;
        old.destroy();
        HubSky.clear();
    }

    private static void dropSparks() {
        Sparks old = sparks;
        sparks = new Sparks();
        old.destroy();
    }

    private static void dropStage() {
        Stage old = stage;
        stage = null;
        if (old != null) old.destroy();
    }

    private static void dropPasses() {
        List<StageSky> old = List.copyOf(PASSES.values());
        PASSES.clear();
        pass = asked = KeeperPass.NONE;
        old.forEach(StageSky::destroy);
    }

    private static void dropComets() {
        List<HubComet> old = List.copyOf(COMETS.values());
        COMETS.clear();
        old.forEach(HubComet::destroy);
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
        return (hall == null ? 0 : hall.count()) + weather.count() + treats.count() + sparks.count() + (stage == null ? 0 : stage.count()) + PASSES.values().stream().mapToInt(StageSky::count).sum() + COMETS.values().stream().mapToInt(HubComet::count).sum();
    }

    private static void tick(MinecraftServer s) {
        if (server == null) return;
        ObservatoryBuilder.tick(s);
        long tick = s.getTickCount();
        boolean news = NEWS.getAndSet(false);
        if (tick % LOOK == 0) CLIMB.run(() -> climbs(s, SeasonBridge.enabled()));
        if (news || tick % LOOK == 0) HUB.run(() -> look(s, tick, news));
        if (hall != null && hall.lighting()) HALL.run(() -> {
            int lit = hall.tick(id -> SEEN.containsKey(id) && SEEN.get(id).calm);
            if (lit > 0) {
                ObservatoryStore store = ObservatoryStore.get(s);
                store.shown(List.of(lit), List.of());
                store.checkpoint(s);
            }
        });
        if (tick % HubComet.STEP == 0 && !COMETS.isEmpty()) COMET.run(() -> COMETS.values().forEach(HubComet::go));
        if (show.on()) {
            if (tick % SHOW == 0) show = FinaleShow.parse(SeasonBridge.show());
            if (tick % PRESENT == 0) SeasonBridge.present(hereNow.stream().filter(p -> !p.hasDisconnected()).map(ServerPlayer::getUUID).toList());
            if (show.beat() != FinaleShow.Beat.ROUND && sparks.any()) SPARKS.takeDown();
        }
        if (stage != null) STAGE.run(() -> stage.tick(show, (int) tick));
        else if (dimmer != null) LIGHT.run(() -> {
            dimmer.tick();
            if (!dimmer.busy()) dimmer = null;
        });
        if (!PASSES.isEmpty()) PASS.run(() -> {
            StagePlan.Sky sky = null;
            for (StageSky p : PASSES.values()) {
                if ((tick + p.player.getId()) % StageSky.STEP != 0 || p.player.hasDisconnected()) continue;
                if (sky == null) sky = new StagePlan.Sky(null, 0, List.of(), List.of(), pass.at(System.currentTimeMillis()));
                p.go(sky, 0, false, null, 0, calm(p.player.getUUID()));
            }
        });
        if (sparks.any() && tick % Sparks.STEP == 0) SPARKS.run(() -> sparks.tick(FallenStar::calm));
        if (HubSky.any() && tick % HubSky.STEP == 0) TREATS.run(HubSky::tick);
        if (treatsAt != null && treats.busy()) TREATS.run(() -> treats.tick(treatsIn, treatsAt));
        if (tick % AIR == 0 && !SEEN.isEmpty()) WEATHER.run(() -> {
            HubLooks looks = looks();
            if (!looks.frost() && !looks.embers() && !looks.fog()) return;
            SEEN.forEach((id, seen) -> {
                ServerPlayer p = s.getPlayerList().getPlayer(id);
                if (p != null) HubWeather.air(p, looks.seenBy(seen.view), seen.calm);
            });
        });
    }

    private static boolean calm(UUID player) {
        return SEEN.containsKey(player) && SEEN.get(player).calm;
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
        Set<UUID> online = new HashSet<>();
        for (ServerPlayer p : s.getPlayerList().getPlayers()) online.add(p.getUUID());
        CLIMBS.online(online);
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            ClimbWatch.Change change = CLIMBS.see(p.getUUID(), TowerRuns.forPlayer(p.getUUID()).filter(run -> !run.isRetired()).isPresent());
            if (on && change != ClimbWatch.Change.NONE) SeasonBridge.fact(p, change == ClimbWatch.Change.ENTERED ? "tower.enter" : "tower.leave");
        }
    }

    private static void look(MinecraftServer s, long tick, boolean news) {
        show = config.stage() ? FinaleShow.parse(SeasonBridge.show()) : FinaleShow.NONE;
        boolean on = show.on() || SeasonBridge.enabled();       // a show on the last Sunday may outlive the season
        Ground observatory = observatory(s);
        if (!on) {
            if (drawn() > 0 || !SEEN.isEmpty() || HubSky.any() || treatsAt != null) clear();
            day = SeasonDay.NONE;
            if (!dark && observatory != null) dark = putOut(observatory);
            return;
        }
        dark = false;
        if (news || day == SeasonDay.NONE || tick % ASK == 0) day = SeasonBridge.day();
        Ground hub = hub(s);
        List<ServerPlayer> here = new ArrayList<>();
        for (ServerPlayer p : s.getPlayerList().getPlayers()) if (within(hub, p) || within(observatory, p)) here.add(p);
        Set<UUID> ids = new HashSet<>();
        here.forEach(p -> ids.add(p.getUUID()));
        SEEN.keySet().retainAll(ids);
        if (news) SEEN.replaceAll((id, seen) -> new Seen(seen.view, seen.calm, tick - ASK));
        // who came now is asked at once; then those who waited longest, some at a time
        List<ServerPlayer> ask = new ArrayList<>(here);
        ask.removeIf(p -> SEEN.containsKey(p.getUUID()) && tick - SEEN.get(p.getUUID()).asked < ASK);
        ask.sort(java.util.Comparator.comparingLong(p -> SEEN.containsKey(p.getUUID()) ? SEEN.get(p.getUUID()).asked : Long.MIN_VALUE));
        int asked = 0;
        for (ServerPlayer p : ask) {
            if (asked++ >= ASKS && SEEN.containsKey(p.getUUID())) break;
            SEEN.put(p.getUUID(), new Seen(SeasonBridge.view(p.getUUID()), SeasonBridge.calm(p.getUUID()), tick));
        }
        Map<UUID, Object> now = new HashMap<>();
        HubLooks general = looks();
        SEEN.forEach((id, seen) -> now.put(id, List.of(seen.view.met(), general.seenBy(seen.view))));
        boolean review = tick % REVIEW < LOOK || !now.equals(audience);
        audience = now;
        hereNow = List.copyOf(here);
        pass = passing();
        TREATS.run(() -> treats(hub, observatory, here));
        STAGE.run(() -> stage(hub, observatory, here));
        if (show.beat() == FinaleShow.Beat.ROUND && hub != null) SPARKS.run(() -> sparks.show(hub.level, hub.corner, observatory != null && observatory.level == hub.level, here));
        else if (sparks.any()) SPARKS.takeDown();
        COMET.run(() -> comets(here));
        PASS.run(() -> passes(here));                       // after the comet, which hangs behind them
        if (here.isEmpty()) return;                         // nobody to show it to; what is drawn waits, and goes with its chunks
        HALL.run(() -> hall(s, observatory, here, review));
        WEATHER.run(() -> {
            Ground g = hub != null ? hub : observatory;
            boolean building = observatory != null && observatory.corner.equals(g.corner) && observatory.level == g.level;
            weather.show(g.level, g.corner, building, looks(), id -> SEEN.containsKey(id) ? looks().seenBy(SEEN.get(id).view) : HubLooks.NONE, review);
        });
    }

    private static void hall(MinecraftServer s, Ground at, List<ServerPlayer> here, boolean review) {
        if (hall != null && (at == null || hall.lost())) dropHall();
        if (at == null || SEEN.isEmpty() || !LampHall.loaded(at.level, at.corner)) return;
        List<SeasonView.Lamp> lamps = lamps();
        if (lamps.isEmpty()) return;
        if (hall == null) hall = new LampHall(at.level, at.corner, (id, n) -> SEEN.containsKey(id) && SEEN.get(id).view.metKeeper(n));
        long now = System.currentTimeMillis();
        ObservatoryStore store = ObservatoryStore.get(s);
        LampMoments.Due due = LampMoments.due(lamps, store.shown(), now);
        store.shown(due.quiet(), LampMoments.stale(lamps, store.shown()));
        hall.show(lamps, day, due.owed(), now, review);
        if (due.owed().isEmpty() || hall.lighting()) return;
        double[] c = HubPlan.load().centre();
        BlockPos middle = at.corner.offset((int) c[0], (int) c[1], (int) c[2]);
        if (here.stream().anyMatch(p -> p.serverLevel() == at.level && p.blockPosition().closerThan(middle, 22))) hall.light(due.owed().get(0));
    }

    /** The lamps as somebody in the hub was last told about them. */
    private static List<SeasonView.Lamp> lamps() {
        return SEEN.isEmpty() ? List.of() : java.util.Collections.max(SEEN.values(), java.util.Comparator.comparingLong(Seen::asked)).view.lamps();
    }

    private static KeeperPass passing() {
        long now = System.currentTimeMillis();
        if (!config.stage() || show.on() || PASS.broken()) return asked = KeeperPass.NONE;
        if (asked.on(now)) return asked;
        return KeeperPass.evening(day, lamps().stream().filter(SeasonView.Lamp::lit).map(SeasonView.Lamp::n).toList(), now);
    }

    /** Staff want to see the Keepers' evening now. Null when it runs, else why not. */
    static String askPass(List<Integer> who) {
        if (server == null || !SeasonBridge.enabled()) return "The season is off.";
        if (!config.stage() || PASS.broken()) return "The stage is switched off.";
        if (show.on()) return "The finale is running.";
        asked = KeeperPass.once(who, System.currentTimeMillis() + 2000);
        if (who.isEmpty()) asked = KeeperPass.NONE;
        return null;
    }

    private static void passes(List<ServerPlayer> here) {
        boolean on = pass.on(System.currentTimeMillis());
        PASSES.values().removeIf(p -> {
            if (on && p.of(p.player) && here.contains(p.player)) return false;
            p.destroy();
            return true;
        });
        if (on) for (ServerPlayer p : here) {
            // their sky turns to night first
            if (!PASSES.containsKey(p.getUUID()) && night(HubSky.seen(p), p.serverLevel())) PASSES.put(p.getUUID(), new StageSky(p));
        }
    }

    /** The stage stands while a show runs, and a moment longer until its last rockets are gone. */
    private static void stage(Ground hub, Ground observatory, List<ServerPlayer> here) {
        if (stage != null && (hub == null || !stage.of(hub.level, hub.corner) || !show.on() && !stage.busy())) dropStage();
        if (hub == null || stage == null && !show.on()) return;
        if (stage == null) {
            double[] c = HubPlan.load().centre();
            if (dimmer == null || !dimmer.of(hub.level)) dimmer = new HubDimmer(hub.level, hub.area, HubWeather.place(hub.corner, new double[] {c[0] + 0.5, c[1], c[2] + 0.5}));
            stage = new Stage(hub.level, hub.corner, dimmer);
        }
        stage.show(show, observatory != null && observatory.level == hub.level && observatory.corner.equals(hub.corner), here, FallenStar::calm);
    }

    private static void treats(Ground hub, Ground observatory, List<ServerPlayer> here) {
        boolean[] on = new boolean[7];
        for (int n = TreatRules.SNOWBALL; n <= TreatRules.GOLDEN; n++) on[n] = ready(n, hub, observatory) && SeasonBridge.treat(n);
        boolean dark = show.dark() && !STAGE.broken() || pass.on(System.currentTimeMillis());
        Set<UUID> own = new HashSet<>();
        if (dark || on[TreatRules.GOLDEN]) for (ServerPlayer p : here) {
            HubSky.want(p, dark ? SkyClock.MIDNIGHT : SkyClock.SUNSET);
            own.add(p.getUUID());
        }
        HubSky.keep(own);
        if (hub == null || !(show.on() || on[TreatRules.SNOWBALL] || on[TreatRules.BONFIRE] || on[TreatRules.BEAM])) {
            if (treatsAt != null) treats.destroy();
            treatsAt = null;
            return;
        }
        if (treatsAt != null && (!hub.corner.equals(treatsAt) || hub.level != treatsIn)) treats.destroy();
        treatsAt = hub.corner;
        treatsIn = hub.level;
        treats.show(hub.level, hub.corner, hub.area, n -> on[n], night(hub.level.getDayTime(), hub.level), show.on(), show.beat() == FinaleShow.Beat.DOORS, here, FallenStar::calm);
    }

    /** Whether the place of a treat stands and nobody has switched it off. The beam starts at the Observatory's roof, the others need the hub alone. */
    private static boolean ready(int lamp, Ground hub, Ground observatory) {
        if (!config.treats() || TREATS.broken() || HUB.broken() || lamp < TreatRules.SNOWBALL || lamp > TreatRules.GOLDEN || hub == null) return false;
        return lamp != TreatRules.BEAM || observatory != null && observatory.level == hub.level && observatory.corner.equals(hub.corner);
    }

    private static boolean night(long time, ServerLevel level) {
        float t = level.dimensionType().timeOfDay(time);
        return t > 0.26f && t < 0.74f;
    }

    private static void comets(List<ServerPlayer> here) {
        COMETS.entrySet().removeIf(e -> {
            boolean stays = config.comet() && here.stream().anyMatch(e.getValue()::of);
            if (!stays) e.getValue().destroy();
            return !stays;
        });
        if (!config.comet()) return;
        HubLooks looks = looks();
        for (ServerPlayer p : here) {
            boolean night = night(HubSky.seen(p), p.serverLevel());
            boolean stage = show.dark() && !STAGE.broken();        // the finale has a sky of its own
            CometLook want = stage ? CometLook.HIDDEN : CometLook.of(day, night);
            boolean beam = !stage && night && looks.seenBy(SEEN.get(p.getUUID()).view).beam();
            if (want == CometLook.HIDDEN && !beam && !COMETS.containsKey(p.getUUID())) continue;
            COMETS.computeIfAbsent(p.getUUID(), id -> new HubComet(p)).show(want, beam);
        }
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

    public static boolean treatReady(int lamp) {
        try {
            return server != null && SeasonBridge.enabled() && ready(lamp, hub(server), observatory(server));
        } catch (RuntimeException ex) {
            TowerLog.errorOnce("season-treat", "Could not say whether a lamp's treat is ready", ex);
            return false;
        }
    }

    public static boolean inHub(ServerPlayer player) {
        try {
            return server != null && player != null && (within(hub(server), player) || within(observatory(server), player));
        } catch (RuntimeException ex) {
            TowerLog.errorOnce("season-in-hub", "Could not say who is in the hub", ex);
            return false;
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
