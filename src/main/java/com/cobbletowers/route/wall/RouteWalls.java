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
 * three route doors of the hall the party is choosing in (a hall too low for that gets a matching pair beside the doors). A run has at most one of
 * each; the hall's board moves up with the party, and either is
 * redrawn only when what it shows changes. Both are drawn again from the run after a restart (the prep room when it opens, the hall with its
 * pedestals), and go with the run or with its cell. Server thread only.
 */
public final class RouteWalls {

    /** Rows of wall above the route doors that a hall board may use, under the cornice that steps out above them. */
    static final int MAX_ROWS = 4;
    /**
     * A hall too low for a board over its doors (the walkable Hollow's Eve and Tinselpeak towers: the next storey's floor sits two rows over the door
     * frames) gets a pair beside them instead: each this wide, {@value #SIDE_GAP} blocks clear of the outer doors, {@value #SIDE_ROWS} rows from one
     * above the floor, so the pair stands symmetric about the doors at eye height.
     */
    static final int SIDE_WIDTH = 11, SIDE_GAP = 2, SIDE_ROWS = 4;
    /** The board's frame and the gap kept to the blocks round it. */
    static final double FRAME = 0.32;

    private record Shown(BlockPos key, int cell, Object signature, RouteWallDisplay display) {}

    private static final Map<UUID, Shown> PREP = new HashMap<>();
    private static final Map<UUID, Shown> HALL = new HashMap<>();
    /** The second (east) board of a hall whose boards stand beside the doors. */
    private static final Map<UUID, Shown> HALL_SIDE = new HashMap<>();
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
            List<HallSpot> spots = hallSpots((x, y, z) -> clear(level, origin.offset(x, y, z)), layout.doors(), origin);
            if (spots.isEmpty()) {
                if (NO_ROOM.add(run.runId())) TowerLog.warn("Run {}: no room above or beside the route doors at {} for the route map", run.runId(), origin.toShortString());
                return;
            }
            BlockState trim = trimOf(SealDoorModels.trimOf(run.towerId()));
            HallSpot s = spots.get(0);
            draw(HALL, level, run, s.key(), s.corner(), s.width(), s.height(), Optional.of(new RouteWallDisplay.Frame(trim, s.depth())));
            if (spots.size() > 1) {
                HallSpot e = spots.get(1);
                draw(HALL_SIDE, level, run, e.key(), e.corner(), e.width(), e.height(), Optional.of(new RouteWallDisplay.Frame(trim, e.depth())));
            } else {
                Shown side = HALL_SIDE.remove(run.runId());
                if (side != null) side.display().destroy();
            }
        } catch (RuntimeException ex) {
            TowerLog.error("Run {}: drawing the hall's route map failed", run.runId(), ex);
        }
    }

    /** Where a hall board goes: its key block, its face's bottom-left corner, its size, and how far it stands out from the wall. */
    record HallSpot(BlockPos key, Vec3 corner, double width, double height, double depth) {}

    /** Whether the block at (x, y, z) from the floor's origin is open air a board may stand in. */
    @FunctionalInterface
    interface Clear {
        boolean at(int x, int y, int z);
    }

    /**
     * Where the hall's boards go: one over the doors, as wide as the three of them and two blocks more each side, up to {@value #MAX_ROWS} rows, on the
     * wall's face where nothing stands out of it, else one block out (Rootvale's door frames stand out), with the backing reaching back to the wall.
     * A hall with no room for that gets two boards beside the doors, west then east ({@link #SIDE_WIDTH}), both or neither. Empty when neither fits.
     */
    static List<HallSpot> hallSpots(Clear clear, List<FloorDoor> doors, BlockPos origin) {
        FloorBox first = doors.get(0).open(), last = doors.get(doors.size() - 1).open();
        int dx0 = Math.min(first.minX(), last.minX()), dx1 = Math.max(first.maxX(), last.maxX());
        int wallZ = first.maxZ(), top = Math.max(first.maxY(), last.maxY()), floor = Math.min(first.minY(), last.minY());
        Optional<HallSpot> over = spot(clear, origin, dx0 - 2, dx1 + 2, top + 1, 3, MAX_ROWS, wallZ, 1, 2);
        if (over.isPresent()) return List.of(over.get());
        int w = dx0 - SIDE_GAP - 1, e = dx1 + SIDE_GAP + 1;
        Optional<HallSpot> west = spot(clear, origin, w - SIDE_WIDTH + 1, w, floor + 1, SIDE_ROWS, SIDE_ROWS, wallZ, 2, 3);
        Optional<HallSpot> east = spot(clear, origin, e, e + SIDE_WIDTH - 1, floor + 1, SIDE_ROWS, SIDE_ROWS, wallZ, 2, 3);
        return west.isPresent() && east.isPresent() ? List.of(west.get(), east.get()) : List.of();
    }

    /** A board over columns x0..x1 from row y0, at least {@code minRows} clear rows (at most {@code maxRows}), at the first depth out from the wall that has them. */
    private static Optional<HallSpot> spot(Clear clear, BlockPos origin, int x0, int x1, int y0, int minRows, int maxRows, int wallZ, int outMin, int outMax) {
        for (int out = outMin; out <= outMax; out++) {
            int rows = 0;
            while (rows < maxRows && clearRow(clear, x0, x1, y0 + rows, wallZ + out)) rows++;
            if (rows >= minRows) {
                double height = rows - 2 * FRAME;
                Vec3 corner = new Vec3(origin.getX() + x0 + FRAME, origin.getY() + y0 + FRAME, origin.getZ() + wallZ + out + 0.06);
                return Optional.of(new HallSpot(origin.offset(x0, y0, wallZ), corner, x1 - x0 + 1 - 2 * FRAME, height, out - 1 + 0.06));
            }
        }
        return Optional.empty();
    }

    private static boolean clearRow(Clear clear, int x0, int x1, int y, int z) {
        for (int x = x0; x <= x1; x++) {
            if (!clear.at(x, y, z)) return false;
        }
        return true;
    }

    private static boolean clear(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos)) return false;
        BlockState state = level.getBlockState(pos);
        return state.isAir() || state.is(Blocks.LIGHT);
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
        int next = walls != PREP ? com.cobbletowers.intermission.CycleEnd.nextAscension(run) : 0;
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
        for (Map<UUID, Shown> walls : List.of(PREP, HALL, HALL_SIDE)) {
            Shown shown = walls.remove(runId);
            if (shown != null) shown.display().destroy();
        }
    }

    /** A wiped cell takes its walls with it. */
    static int forgetCell(int cell) {
        int gone = 0;
        for (Map<UUID, Shown> walls : List.of(PREP, HALL, HALL_SIDE)) {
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
        for (Map<UUID, Shown> walls : List.of(PREP, HALL, HALL_SIDE)) {
            walls.values().forEach(s -> s.display().destroy());
            walls.clear();
        }
    }
}
