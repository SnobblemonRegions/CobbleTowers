package com.cobbletowers.instance;

import com.cobbletowers.ServerState;
import com.cobbletowers.TowerLog;
import com.cobbletowers.definition.FloorLayout;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.OptionalInt;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;

/**
 * Cells already built and waiting so a party does not wait for a paste (#26). Kept per structure, since the paste is
 * the cost. One build starts at most once per {@link #COOLDOWN_MILLIS} ({@link #tick}) and runs a slice per tick.
 */
public final class CellWarmPool {

    /** How many ready cells to keep per structure. Two covers a party finishing as another starts. */
    public static final int TARGET_PER_STRUCTURE = 2;

    /**
     * As many of the Tutorial Tower's building as first-timers are online, up to this: everybody comes through it alone. A ready cell costs
     * about 0.2 ms in every tick, so more than the usual two stand only while somebody is there who may need them; one is built in about two
     * seconds, long before a player who has just joined reaches a tower.
     */
    static final int TUTORIAL_MOST = 8;
    /** How long cells beyond the target are kept before they are given back, one at a time: players come and go. */
    static final long SPARE_MILLIS = 5 * 60_000L;

    /** The shortest gap between top-ups, so a burst of runs cannot turn into a burst of pasting. */
    public static final long COOLDOWN_MILLIS = 5_000;

    /** The pool's own tenant id, so a warmed cell is leased rather than merely intended. */
    private static final UUID POOL = UUID.fromString("00000000-c0bb-1e70-0000-000000000001");

    private static final Map<ResourceLocation, Deque<Integer>> READY = new LinkedHashMap<>();
    private static long lastTopUp;

    private CellWarmPool() {}

    /**
     * A cell already built for this layout, if one is waiting. The lease moves to the caller, who must release it.
     */
    public static OptionalInt take(ResourceLocation structure, UUID runId) {
        Deque<Integer> ready = READY.get(structure);
        if (ready == null || ready.isEmpty()) return OptionalInt.empty();
        int cell = ready.removeFirst();
        InstanceAllocator.transferLease(cell, POOL, runId);
        TowerLog.info("Cell {} handed to run {} from the warm pool", cell, runId);
        return OptionalInt.of(cell);
    }

    /**
     * Layouts a run has used, so the pool knows what to keep ready. Building happens in {@link #tick}, not on the
     * tick that started a run.
     */
    private static final Map<ResourceLocation, FloorLayout> WANTED = new LinkedHashMap<>();

    static {
        ServerState.onStop(CellWarmPool::onServerStopped);
    }

    private static ResourceLocation tutorial;
    private static int tutorialTarget = TARGET_PER_STRUCTURE;

    /** @param waiting first-timers who are online */
    public static int tutorialTarget(int waiting) {
        return Math.clamp(waiting, TARGET_PER_STRUCTURE, TUTORIAL_MOST);
    }

    /** Since when there have been more ready tutorial cells than wanted; 0 when there are not. */
    private static long spareSince;

    /** Whether a cell too many is to be given back now. */
    static boolean spare(int ready, int target, long now) {
        if (ready <= target) {
            spareSince = 0;
            return false;
        }
        if (spareSince == 0) spareSince = now;
        return now - spareSince >= SPARE_MILLIS;
    }

    /** Gives one ready tutorial cell back when there have been too many for a while; it is cleared in slices like a finished floor. */
    private static void giveBackSpare(long now) {
        if (tutorial == null || !spare(readyCount(tutorial), tutorialTarget, now)) return;
        int cell = READY.get(tutorial).removeLast();
        UUID tenant = UUID.randomUUID();                       // the pool's id stands for all its cells; the clearing needs one of its own
        InstanceAllocator.transferLease(cell, POOL, tenant);
        TowerLog.info("Cell {} is no longer needed ready; {} left", cell, readyCount(tutorial));
        RunBuildJobs.retire(cell, tenant);
    }

    private static int target(ResourceLocation structure) {
        return structure.equals(tutorial) ? tutorialTarget : TARGET_PER_STRUCTURE;
    }

    public static void want(FloorLayout layout) {
        WANTED.put(layout.structure(), layout);
    }

    /**
     * The first-floor layouts of every tower a run can start in now, one per building. Pure. The pool learned what to keep ready only from a run
     * that had already started, so after every restart the first run of each tower built its floor on the server thread, holding the tick for the
     * whole paste (0.3 to 1 s, docs/design/cell-allocation-async.md). Wanting these at start lets the sliced build have them ready first.
     */
    static java.util.List<FloorLayout> startLayouts(com.cobbletowers.definition.TowerContent content, long nowMillis) {
        Map<ResourceLocation, FloorLayout> byStructure = new LinkedHashMap<>();
        for (var tower : content.openCatalogTowers(nowMillis)) {
            content.floorAt(tower.id(), 1).flatMap(com.cobbletowers.definition.FloorDefinition::layout)
                    .ifPresent(layout -> byStructure.putIfAbsent(layout.structure(), layout));
        }
        return java.util.List.copyOf(byStructure.values());
    }

    /** Asks the pool to keep every open tower's first floor ready; the once-a-second tick builds them, a slice at a time. */
    public static int prewarm(com.cobbletowers.definition.TowerContent content, long nowMillis) {
        // A live test that needs a run start with no ready cell turns this off; the pool still learns from runs, as before.
        if ("off".equals(System.getProperty("cobbletowers.prewarm"))) return 0;
        var layouts = startLayouts(content, nowMillis);
        layouts.forEach(CellWarmPool::want);
        content.floorAt(com.cobbletowers.tutorial.Tutorial.tower(), 1).flatMap(com.cobbletowers.definition.FloorDefinition::layout).ifPresent(layout -> {
            tutorial = layout.structure();
            WANTED.putIfAbsent(tutorial, layout);
        });
        if (!layouts.isEmpty()) TowerLog.info("Warm pool will keep {} building(s) ready for run starts", layouts.size());
        return layouts.size();
    }

    /** Queues every floor building of every tower to be cut into column pieces off the server thread (StructurePieces). */
    static int cutEveryFloor(MinecraftServer server, com.cobbletowers.definition.TowerContent content) {
        java.util.Set<ResourceLocation> seen = new java.util.LinkedHashSet<>();
        // Every loaded floor definition, read once: never walked by index, because floorAt past the last floor of an ascending tower is the
        // next cycle's floor, so a walk "until there is none" never ends (it hung the rig at start-up, 14 Nov).
        for (var floor : content.floors().values()) {
            floor.layout().ifPresent(layout -> seen.add(layout.structure()));
        }
        int queued = 0;
        for (ResourceLocation id : seen) {
            var template = server.getStructureManager().get(id);
            if (template.isPresent()) {
                StructurePieces.prepare(id, template.get());
                queued++;
            }
        }
        if (queued > 0) TowerLog.info("Queued {} floor building(s) to be cut into column pieces", queued);
        return queued;
    }

    /** The build in progress (one at a time) and who holds its lease. */
    private static SlicedBuild BUILD;
    private static UUID BUILD_TENANT;

    /**
     * Once a second: starts ONE missing cell if the tower is not busy with other heavy work. The build itself runs a
     * slice per tick ({@link #advance}), so it never holds the server thread for the whole paste. Returns how many
     * were started.
     */
    public static int tick(MinecraftServer server, long now) {
        if (BUILD != null || RunBuildJobs.busy() || RunBuildJobs.uncleared() > RunBuildJobs.MOST_UNCLEARED) return 0;
        if (tutorial != null) tutorialTarget = com.cobbletowers.tutorial.Tutorial.readyFloors(server);
        giveBackSpare(now);
        for (FloorLayout layout : WANTED.values()) {
            if (readyCount(layout.structure()) >= target(layout.structure())) continue;
            if (now - lastTopUp < (layout.structure().equals(tutorial) ? 1_000 : COOLDOWN_MILLIS)) return 0;
            if (!HeavyWork.tryAcquire(now)) return 0;
            lastTopUp = now;
            return begin(server, layout) ? 1 : 0;
        }
        return 0;
    }

    private static boolean begin(MinecraftServer server, FloorLayout layout) {
        Deque<Integer> ready = READY.computeIfAbsent(layout.structure(), key -> new ArrayDeque<>());
        UUID tenant = poolTenant(ready.size());
        if (!(InstanceAllocator.allocate(server, tenant) instanceof InstanceAllocator.Leased leased)) return false;
        var build = SlicedBuild.start(server, leased.cell(), layout);
        if (build.isEmpty()) {
            InstanceAllocator.release(server, tenant, leased.cell());
            return false;
        }
        BUILD = build.get();
        BUILD_TENANT = tenant;
        return true;
    }

    /** Every tick: gives the build in progress one slice, and files the cell when it is finished. */
    static void advance(MinecraftServer server, long deadline) {
        SlicedBuild build = BUILD;
        if (build == null) return;
        SlicedBuild.Status status;
        try {
            status = build.advance(server, deadline);
        } catch (RuntimeException ex) {
            // A build that throws would run again every tick and hold up the pool; it is given back like a failed one.
            TowerLog.error("Building warm cell " + build.cell + " threw", ex);
            status = SlicedBuild.Status.FAILED;
        }
        if (status == SlicedBuild.Status.WORKING) return;
        UUID tenant = BUILD_TENANT;
        BUILD = null;
        BUILD_TENANT = null;
        // The longest step, not the total: the allocation budget is about how long the server was held, and a sliced build's total
        // (spread over many ticks) read as a one-second stall in the diagnostics when no tick was held that long.
        com.cobbletowers.diagnostics.TowerMetrics.recordAllocation(server, build.longestStepMillis());
        if (status == SlicedBuild.Status.DONE && build.problems().isEmpty()) {
            InstanceAllocator.transferLease(build.cell, tenant, POOL);
            Deque<Integer> ready = READY.computeIfAbsent(build.layout.structure(), key -> new ArrayDeque<>());
            ready.addLast(build.cell);
            TowerLog.info("Warm pool built cell {} for {} in {} ms of slices (longest {} ms); {} ready", build.cell,
                    build.layout.structure(), build.workMillis(), build.longestStepMillis(), ready.size());
            return;
        }
        if (status == SlicedBuild.Status.DONE) TowerLog.error("Cell {} was built but is not playable: {}", build.cell, String.join("; ", build.problems()));
        // Give it straight back; release decides whether it is merely empty or actually bad.
        InstanceAllocator.release(server, tenant, build.cell);
    }

    private static int ticks;

    /**
     * One tick of all of it, inside one budget. Building and clearing take turns in going first; the second gets what the first left over. A party
     * waiting on its arena comes before the pool's own build.
     */
    private static void share(MinecraftServer server) {
        long deadline = System.nanoTime() + TowerBudget.now();
        boolean clearFirst = (ticks & 1) == 0 && CellClearJobs.count() > 0;
        if (clearFirst) CellClearJobs.advance(server, deadline);
        if (!clearFirst || System.nanoTime() < deadline) {
            if (RunBuildJobs.busy()) RunBuildJobs.advanceBuilds(server, deadline);
            else advance(server, deadline);
        }
        if (!clearFirst && System.nanoTime() < deadline) CellClearJobs.advance(server, deadline);
        RunBuildJobs.advanceRetirement(server);
    }

    /** Registers the per-tick slice and the once-a-second start. */

    public static void install() {
        TowerBudget.install();
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            try {
                prewarm(com.cobbletowers.definition.TowerDefinitionRegistry.content(), System.currentTimeMillis());
            } catch (RuntimeException ex) {
                TowerLog.error("The warm pool could not plan its start-up builds", ex);
            }
            try {
                cutEveryFloor(server, com.cobbletowers.definition.TowerDefinitionRegistry.content());
            } catch (RuntimeException ex) {
                TowerLog.error("Floor structures could not be queued for cutting", ex);
            }
        });
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(server -> {
            try {
                share(server);
                if (++ticks % 20 == 0) tick(server, System.currentTimeMillis());
            } catch (RuntimeException ex) {
                TowerLog.error("The warm pool tick failed", ex);
            }
        });
    }

    /** A distinct tenant per in-flight warm build; the allocator refuses to lease twice to one holder. */
    private static UUID poolTenant(int index) {
        return new UUID(POOL.getMostSignificantBits(), POOL.getLeastSignificantBits() + index);
    }

    public static int readyCount() {
        return READY.values().stream().mapToInt(Deque::size).sum();
    }

    public static int readyCount(ResourceLocation structure) {
        Deque<Integer> ready = READY.get(structure);
        return ready == null ? 0 : ready.size();
    }

    /** True while this cell is being kept ready, rather than being played in. */
    public static boolean isWarm(int cell) {
        return READY.values().stream().anyMatch(ready -> ready.contains(cell));
    }

    /** Memory hygiene at shutdown; warmed cells are simply cells again on the next start. */
    public static int onServerStopped() {
        int ready = readyCount();
        READY.clear();
        WANTED.clear();
        tutorial = null;
        tutorialTarget = TARGET_PER_STRUCTURE;
        BUILD = null;
        BUILD_TENANT = null;
        lastTopUp = 0;
        spareSince = 0;
        return ready;
    }

    /** Test seam. */
    static void resetForTests() {
        BUILD = null;
        BUILD_TENANT = null;
        READY.clear();
        WANTED.clear();
        tutorial = null;
        tutorialTarget = TARGET_PER_STRUCTURE;
        lastTopUp = 0;
        spareSince = 0;
    }

    static void addForTests(ResourceLocation structure, int cell) {
        READY.computeIfAbsent(structure, key -> new ArrayDeque<>()).addLast(cell);
    }
}
