package com.cobbletowers.season.fallenstar;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The few blocks that change when a lamp is lit: its glass takes its colour, the rod on its cap glows, a light stands in its case, and the same on the
 * roof. A cell is only changed while it holds the dark or the lit block, so a cell somebody has changed by hand is left alone.
 */
final class LampBlocks {

    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    record Swap(BlockPos at, BlockState dark, BlockState lit) {}

    private LampBlocks() {}

    static List<Swap> of(HubPlan.Lamp lamp) {
        List<Swap> out = new ArrayList<>();
        BlockPos core = new BlockPos(lamp.core()[0], lamp.core()[1], lamp.core()[2]);
        BlockState gray = Blocks.GRAY_STAINED_GLASS.defaultBlockState(), glass = block(lamp.glass() + "_stained_glass");
        for (int up = 0; up < 2; up++) {
            BlockPos c = core.above(up);
            for (BlockPos p : List.of(c.north(), c.south(), c.east(), c.west())) out.add(new Swap(p, gray, glass));
        }
        out.add(new Swap(core, Blocks.AIR.defaultBlockState(), Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 13)));
        out.add(new Swap(core.above(3), Blocks.LIGHTNING_ROD.defaultBlockState(), Blocks.END_ROD.defaultBlockState()));
        BlockPos roof = new BlockPos(lamp.roof()[0], lamp.roof()[1], lamp.roof()[2]);
        out.add(new Swap(roof, Blocks.COAL_BLOCK.defaultBlockState(), block(lamp.roofCore())));
        out.add(new Swap(roof.above(), gray, glass));
        return out;
    }

    private static BlockState block(String name) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.withDefaultNamespace(name))
                .orElseThrow(() -> new IllegalStateException("no block " + name)).defaultBlockState();
    }

    /** Lights or darkens a lamp; false when its chunks are not loaded, to be tried again. */
    static boolean show(ServerLevel level, BlockPos corner, List<Swap> lamp, boolean lit) {
        for (Swap s : lamp) if (!level.isLoaded(corner.offset(s.at()))) return false;
        for (Swap s : lamp) {
            BlockPos at = corner.offset(s.at());
            BlockState want = lit ? s.lit() : s.dark(), from = lit ? s.dark() : s.lit(), now = level.getBlockState(at);
            if (now != want && now == from) level.setBlock(at, want, FLAGS);
        }
        return true;
    }
}
