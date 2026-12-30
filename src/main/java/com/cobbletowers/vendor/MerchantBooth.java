package com.cobbletowers.vendor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.CarvedPumpkinBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The goblin merchant's stall: a counter in front of her, shelves and cauldrons behind, a striped awning over all of it. Built from the vendor's
 * feet in her own frame (right, up, forward = toward the party) so it fits any facing, only into empty cells, and taken down with her.
 * The counter is a slab, so a click still reaches her over it. Server thread only.
 */
public final class MerchantBooth {

    private record Part(int right, int up, int forward, BlockState state) {}

    /** The stall's look: the goblin's (Hollow's Eve), or Tinselpeak's, in the tower's own skin (tools/halloween_tower/tinsel_tower.py SKIN). */
    public enum Style {
        GOBLIN,
        /** Raised before the wagon (Dec 2026); kept so one left standing by an older version is still found and taken down. */
        TINSEL,
        /** The Gilded Merchant's wagon ({@link WagonDisplay}): only the unseen blocks that keep players from walking through it and light it. */
        WAGON
    }

    private static final Map<UUID, List<BlockPos>> RAISED = new HashMap<>();

    private MerchantBooth() {}

    private static List<Part> plan(Direction front, Style style) {
        return switch (style) {
            case GOBLIN -> goblin(front);
            case TINSEL -> tinsel(front);
            case WAGON -> wagon();
        };
    }

    /** From the merchant's feet: the wagon stands on his right hand, its open side in line with him. */
    private static List<Part> wagon() {
        List<Part> out = new ArrayList<>();
        for (int r = 2; r <= 5; r++) {
            for (int f = -2; f <= -1; f++) {
                for (int up = 0; up <= 2; up++) out.add(new Part(r, up, f, Blocks.BARRIER.defaultBlockState()));
            }
        }
        // the lamps of the stall that stood here went with it: unseen lights before the shelves and before him
        for (int r : new int[] {0, 2, 5}) out.add(new Part(r, 2, 1, Blocks.LIGHT.defaultBlockState()));
        return out;
    }

    /**
     * Clears the stall the halls and preparation rooms are built with, around {@code stand} (its middle) and facing {@code front}, to make room for
     * the wagon. The cell is laid again for every run, so nothing is put back.
     */
    static void clearBuiltStall(ServerLevel level, BlockPos stand, Direction front) {
        Direction right = front.getClockWise();
        for (int up = 5; up >= 0; up--) {            // its canopy steps up toward the back; what hangs on the chain above it stays
            for (int f = -3; f <= 3; f++) {
                for (int r = -4; r <= 4; r++) {
                    if (Math.abs(r) == 4 && f != 1) continue;        // only the crates beside the counter stand this far out
                    BlockPos pos = stand.relative(right, r).relative(Direction.UP, up).relative(front, f);
                    if (level.isLoaded(pos) && !level.getBlockState(pos).isAir()) {
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
                    }
                }
            }
        }
    }

    /**
     * Tinselpeak's stall (owner's walk, 6 Dec 2026): the goblin's shape in the tower's palette, symmetric. Crates and shelves behind, a wrapped
     * present at each side, a counter between two posts with a warm lamp on each, red and gold awning stripes.
     */
    private static List<Part> tinsel(Direction front) {
        List<Part> out = new ArrayList<>();
        BlockState barrel = Blocks.BARREL.defaultBlockState();
        BlockState planks = Blocks.SPRUCE_PLANKS.defaultBlockState();
        BlockState fence = Blocks.DARK_OAK_FENCE.defaultBlockState();
        BlockState slab = Blocks.SPRUCE_SLAB.defaultBlockState();
        BlockState present = Blocks.RED_WOOL.defaultBlockState();
        for (int r = -2; r <= 2; r++) {
            out.add(new Part(r, 0, -2, r % 2 == 0 ? barrel : planks));
            out.add(new Part(r, 1, -2, Blocks.BOOKSHELF.defaultBlockState()));
            out.add(new Part(r, 2, -2, slab));
        }
        out.add(new Part(-2, 0, -1, present));
        out.add(new Part(2, 0, -1, present));
        for (int r = -1; r <= 1; r++) out.add(new Part(r, 0, 1, slab));
        for (int r : new int[] {-2, 2}) {
            out.add(new Part(r, 0, 1, barrel));
            out.add(new Part(r, 1, 1, Blocks.OCHRE_FROGLIGHT.defaultBlockState()));
            out.add(new Part(r, 2, 1, fence));
        }
        for (int f = -2; f <= 1; f++) {
            for (int r = -2; r <= 2; r++) out.add(new Part(r, 3, f, (r % 2 == 0 ? Blocks.RED_WOOL : Blocks.YELLOW_WOOL).defaultBlockState()));
        }
        // no lanterns over the counter: the Gilded Merchant's name hangs there (owner's rig look, 6 Dec 2026); the posts' lamps light the stall
        for (int r = -2; r <= 2; r++) out.add(new Part(r, 3, 2, Blocks.RED_WOOL.defaultBlockState()));
        return out;
    }

    /** The stall's blocks for a goblin facing {@code front}, as offsets in her frame. */
    private static List<Part> goblin(Direction front) {
        List<Part> out = new ArrayList<>();
        BlockState barrel = Blocks.BARREL.defaultBlockState();
        BlockState planks = Blocks.SPRUCE_PLANKS.defaultBlockState();
        BlockState fence = Blocks.DARK_OAK_FENCE.defaultBlockState();
        BlockState slab = Blocks.SPRUCE_SLAB.defaultBlockState();
        // back wall (forward -2): crates, a row of bookshelves, a shelf board
        for (int r = -2; r <= 2; r++) {
            out.add(new Part(r, 0, -2, r % 2 == 0 ? barrel : planks));
            out.add(new Part(r, 1, -2, Blocks.BOOKSHELF.defaultBlockState()));
            out.add(new Part(r, 2, -2, slab));
        }
        // a cold cauldron and a bubbling one at her sides, webs above them
        out.add(new Part(-2, 0, -1, Blocks.CAULDRON.defaultBlockState()));
        out.add(new Part(2, 0, -1, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3)));
        out.add(new Part(-2, 2, -1, Blocks.COBWEB.defaultBlockState()));
        out.add(new Part(2, 2, -1, Blocks.COBWEB.defaultBlockState()));
        // the counter (forward +1: the party keeps the rest of the platform in front of it): slabs between two posts, a jack-o'-lantern on one and candles on the other
        for (int r = -1; r <= 1; r++) out.add(new Part(r, 0, 1, slab));
        out.add(new Part(-2, 0, 1, barrel));
        out.add(new Part(-2, 1, 1, Blocks.JACK_O_LANTERN.defaultBlockState().setValue(CarvedPumpkinBlock.FACING, front)));
        out.add(new Part(-2, 2, 1, fence));
        out.add(new Part(2, 0, 1, barrel));
        out.add(new Part(2, 1, 1, Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 3).setValue(CandleBlock.LIT, true)));
        out.add(new Part(2, 2, 1, fence));
        // the awning: orange and black stripes over the stall, a purple valance on the front edge, two soul lanterns hanging from it
        for (int f = -2; f <= 1; f++) {
            for (int r = -2; r <= 2; r++) out.add(new Part(r, 3, f, (r % 2 == 0 ? Blocks.ORANGE_WOOL : Blocks.BLACK_WOOL).defaultBlockState()));
        }
        for (int r = -2; r <= 2; r++) out.add(new Part(r, 3, 2, Blocks.PURPLE_WOOL.defaultBlockState()));
        BlockState lantern = Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
        out.add(new Part(-1, 2, 1, lantern));
        out.add(new Part(1, 2, 1, lantern));
        return out;
    }

    /** Raises the stall around {@code feet} (the vendor's block) for a goblin facing {@code front}; blocks already there are left alone. */
    public static void raise(ServerLevel level, UUID runId, BlockPos feet, Direction front, Style style) {
        Direction right = front.getClockWise();
        List<BlockPos> placed = new ArrayList<>();
        for (Part part : plan(front, style)) {
            BlockPos pos = feet.relative(right, part.right).relative(Direction.UP, part.up).relative(front, part.forward);
            if (!level.isLoaded(pos) || !level.getBlockState(pos).isAir()) continue;
            level.setBlock(pos, part.state, Block.UPDATE_ALL);
            placed.add(pos);
        }
        RAISED.put(runId, placed);
    }

    /** Takes down what {@link #raise} put up for the run (the cell is cleared at the end of a run anyway). Safe more than once. */
    public static void takeDown(ServerLevel level, UUID runId) {
        List<BlockPos> placed = RAISED.remove(runId);
        if (placed == null) return;
        for (BlockPos pos : placed) {
            if (level.isLoaded(pos)) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /**
     * As {@link #takeDown(ServerLevel, UUID)}, for a goblin standing at {@code feet} facing {@code front}. After a restart {@code RAISED}
     * (memory only) has nothing for the run, so the stall is found again from her plan: each planned spot that still holds exactly the
     * planned block is cleared.
     */
    public static void takeDown(ServerLevel level, UUID runId, BlockPos feet, Direction front, Style style) {
        if (RAISED.containsKey(runId)) {
            takeDown(level, runId);
            return;
        }
        Direction right = front.getClockWise();
        for (Part part : plan(front, style)) {
            BlockPos pos = feet.relative(right, part.right).relative(Direction.UP, part.up).relative(front, part.forward);
            if (level.isLoaded(pos) && level.getBlockState(pos).equals(part.state)) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }

    /** The booth blocks a run has standing, for tests. */
    public static int standing(UUID runId) {
        return RAISED.getOrDefault(runId, List.of()).size();
    }
}
