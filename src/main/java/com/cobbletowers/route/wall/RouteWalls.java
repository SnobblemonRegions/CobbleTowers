package com.cobbletowers.route.wall;

import com.cobbletowers.ServerState;
import com.cobbletowers.TowerLog;
import com.cobbletowers.definition.FloorBox;
import com.cobbletowers.definition.FloorDoor;
import com.cobbletowers.definition.FloorLayout;
import com.cobbletowers.definition.PrepRoom;
import com.cobbletowers.definition.TowerDefinitionRegistry;
import com.cobbletowers.instance.CellEvents;
import com.cobbletowers.persistence.PersistedRun;
import com.cobbletowers.route.RouteBookService;
import com.cobbletowers.route.door.SealDoorModels;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The route-map walls (owner, 29 Nov 2026): the run's map drawn on the black panel of the prep room's north wall, and on a framed board above the
 * three route doors of the hall the party is choosing in. A run has at most one of each; the hall's board moves up with the party, and either is
 * redrawn only when what it shows changes. Both are drawn again from the run after a restart (the prep room when it opens, the hall with its
 * pedestals), and go with the run or with its cell. Server thread only.
 */
public final class RouteWalls {

    /** Rows of wall above the route doors that a hall board may use, under the cornice that steps out above them. */
    static final int MAX_ROWS = 4;
    /** The board's frame and the gap kept to the blocks round it. */
    static final double FRAME = 0.32;

    private record Shown(BlockPos key, int cell, Object signature, RouteWallDisplay display) {}

    private static final Map<UUID, Shown> PREP = new HashMap<>();
    private static final Map<UUID, Shown> HALL = new HashMap<>();
    /** Runs already told there is no room over their doors: the pedestals sync often, the warning is said once. */
    private static final java.util.Set<UUID> NO_ROOM = new java.util.HashSet<>();

    static {
        ServerState.onStop(RouteWalls::clear);
    }

    private RouteWalls() {}

    public static void bootstrap() {
        CellEvents.onWiped(RouteWalls::forgetCell);
    }

    /** Draws (or brings up to date) the map on the prep room's panel. Never throws. */
    public static void prep(ServerLevel level, PersistedRun run, PrepRoom prep, BlockPos origin) {
        if (prep.map().isEmpty() || run.cell().isEmpty()) return;
        try {
            FloorBox box = prep.map().get();
            BlockPos min = box.minIn(origin);
            Vec3 corner = new Vec3(min.getX(), min.getY(), box.maxIn(origin).getZ() + 1 + 0.02);
            draw(PREP, level, run, min, corner, box.maxX() - box.minX() + 1, box.maxY() - box.minY() + 1, Optional.empty());
        } catch (RuntimeException ex) {
            TowerLog.error("Run {}: drawing the prep room's route map failed", run.runId(), ex);
        }
    }

    /** Draws (or brings up to date) the board above the hall's route doors. Never throws. */
    public static void hall(ServerLevel level, PersistedRun run, FloorLayout layout, BlockPos origin) {
        if (layout.doors().isEmpty() || run.cell().isEmpty()) return;
        try {
            Optional<HallSpot> spot = hallSpot(level, layout.doors(), origin);
            if (spot.isEmpty()) {
                if (NO_ROOM.add(run.runId())) TowerLog.warn("Run {}: no room above the route doors at {} for the route map", run.runId(), origin.toShortString());
                return;
            }
            HallSpot s = spot.get();
            BlockState trim = trimOf(SealDoorModels.trimOf(run.towerId()));
            draw(HALL, level, run, s.key(), s.corner(), s.width(), s.height(), Optional.of(new RouteWallDisplay.Frame(trim, s.depth())));
        } catch (RuntimeException ex) {
            TowerLog.error("Run {}: drawing the hall's route map failed", run.runId(), ex);
        }
    }

    /** Where a hall board goes: its key block, its face's bottom-left corner, its size, and how far it stands out from the wall. */
    record HallSpot(BlockPos key, Vec3 corner, double width, double height, double depth) {}

    /**
     * Over the doors, as wide as the three of them and two blocks more each side, up to {@value #MAX_ROWS} rows, on the wall's face where nothing stands
     * out of it, else one block out (Rootvale's door frames stand out), with the backing reaching back to the wall.
     */
    static Optional<HallSpot> hallSpot(ServerLevel level, List<FloorDoor> doors, BlockPos origin) {
        FloorBox first = doors.get(0).open(), last = doors.get(doors.size() - 1).open();
        int x0 = Math.min(first.minX(), last.minX()) - 2, x1 = Math.max(first.maxX(), last.maxX()) + 2;
        int wallZ = first.maxZ(), top = Math.max(first.maxY(), last.maxY());
        for (int out = 1; out <= 2; out++) {
            int rows = 0;
            while (rows < MAX_ROWS && clearRow(level, origin, x0, x1, top + 1 + rows, wallZ + out)) rows++;
            if (rows >= 3) {
                double height = rows - 2 * FRAME;
                Vec3 corner = new Vec3(origin.getX() + x0 + FRAME, origin.getY() + top + 1 + FRAME, origin.getZ() + wallZ + out + 0.06);
                return Optional.of(new HallSpot(origin.offset(x0, top + 1, wallZ), corner, x1 - x0 + 1 - 2 * FRAME, height, out - 1 + 0.06));
            }
        }
        return Optional.empty();
    }

    private static boolean clearRow(ServerLevel level, BlockPos origin, int x0, int x1, int y, int z) {
        for (int x = x0; x <= x1; x++) {
            BlockPos pos = origin.offset(x, y, z);
            if (!level.isLoaded(pos)) return false;
            BlockState state = level.getBlockState(pos);
            if (!state.isAir() && !state.is(Blocks.LIGHT)) return false;
        }
        return true;
    }

    /** The trim block of the hall board's frame: the tower's own trim (tools/tower_gen/themes.py). */
    public static BlockState trimOf(String trim) {
        return switch (trim) {
            case "duskvale", "tinselpeak" -> Blocks.CALCITE.defaultBlockState();   // Tinselpeak: the icing
            case "rootvale" -> Blocks.STRIPPED_OAK_WOOD.defaultBlockState();
            case "tideforge" -> Blocks.POLISHED_DIORITE.defaultBlockState();
            default -> Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState();
        };
    }

    private static void draw(Map<UUID, Shown> walls, ServerLevel level, PersistedRun run, BlockPos key, Vec3 corner, double width, double height,
                             Optional<RouteWallDisplay.Frame> frame) {
        RouteWallLayout.Board board;
        int next = walls == HALL ? com.cobbletowers.intermission.CycleEnd.nextAscension(run) : 0;
        if (next > 0) {
            board = RouteWallLayout.banner(next, width, height);          // the route is walked: the board over the doors says so
        } else {
            var snapshot = RouteBookService.snapshot(TowerDefinitionRegistry.content(), run);
            if (snapshot.isEmpty()) return;
            var s = snapshot.get();
            int floorOffset = s.cycle() * s.map().rows();
            board = RouteWallLayout.layout(s.map(), s.trail(), s.reveal(), floorOffset, width, height);
        }
        Object signature = List.of(board, key, corner, width, height, frame);
        Shown shown = walls.get(run.runId());
        if (shown != null && shown.signature().equals(signature)) return;
        if (shown != null) shown.display().destroy();
        walls.put(run.runId(), new Shown(key, run.cell().getAsInt(), signature, new RouteWallDisplay(level, corner, width, height, board, frame)));
        TowerLog.info("Run {}: route map drawn at {} ({} x {})", run.runId(), key.toShortString(), Math.round(width), Math.round(height));
    }

    /** The run is over: its walls go. */
    public static void dropRun(UUID runId) {
        NO_ROOM.remove(runId);
        for (Map<UUID, Shown> walls : List.of(PREP, HALL)) {
            Shown shown = walls.remove(runId);
            if (shown != null) shown.display().destroy();
        }
    }

    /** A wiped cell takes its walls with it. */
    static int forgetCell(int cell) {
        int gone = 0;
        for (Map<UUID, Shown> walls : List.of(PREP, HALL)) {
            var stale = walls.entrySet().stream().filter(e -> e.getValue().cell() == cell).map(Map.Entry::getKey).toList();
            for (UUID run : stale) {
                walls.remove(run).display().destroy();
                gone++;
            }
        }
        return gone;
    }

    private static void clear() {
        NO_ROOM.clear();
        for (Map<UUID, Shown> walls : List.of(PREP, HALL)) {
            walls.values().forEach(s -> s.display().destroy());
            walls.clear();
        }
    }
}
