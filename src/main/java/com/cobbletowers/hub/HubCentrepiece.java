package com.cobbletowers.hub;

import com.cobbletowers.TowerLog;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.phys.AABB;

/**
 * The middle of the Tower Hub's plaza (owner, 6 Dec 2026): the fountain, or, while Tinselpeak is open, the Community Tree's plaza in its place,
 * a flush floor with barriers inside the tree's needles and the Gingerbread Arch's pillars. The world keeps whichever piece was placed last, so
 * the swap happens once when the event opens and once when it closes (or the first time the hub is loaded after either), never every tick.
 * The marker block tells the pieces apart: a barrier only in the tree's. Server thread only.
 */
public final class HubCentrepiece {

    /** As the hub itself is pasted: no neighbour updates, so the fountain's water does not run while the box is half done. */
    private static final int PLACE_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    enum Swap { NONE, TO_TREE, TO_FOUNTAIN }

    private HubCentrepiece() {}

    /** What to do, from whether the tree should stand and whether its piece is the one in the world. */
    static Swap swap(boolean treeOpen, boolean treeInWorld) {
        if (treeOpen == treeInWorld) return Swap.NONE;
        return treeOpen ? Swap.TO_TREE : Swap.TO_FOUNTAIN;
    }

    static void tick(PartyService.Hub hub, boolean treeOpen) {
        HubLayout.Centrepiece c = hub.layout().centrepiece().orElse(null);
        if (c == null) return;
        ServerLevel level = hub.level();
        BlockPos lo = hub.origin().offset(c.min().x(), c.min().y(), c.min().z());
        BlockPos hi = hub.origin().offset(c.max().x(), c.max().y(), c.max().z());
        for (int cx = lo.getX() >> 4; cx <= hi.getX() >> 4; cx++) {
            for (int cz = lo.getZ() >> 4; cz <= hi.getZ() >> 4; cz++) {
                if (!level.hasChunk(cx, cz)) return;                    // the whole box or nothing
            }
        }
        BlockPos marker = hub.origin().offset(c.marker().x(), c.marker().y(), c.marker().z());
        Swap swap = swap(treeOpen, level.getBlockState(marker).is(Blocks.BARRIER));
        if (swap == Swap.NONE) return;
        ResourceLocation id = swap == Swap.TO_TREE ? c.tree() : c.fountain();
        var template = level.getStructureManager().get(id);
        if (template.isEmpty()) {
            TowerLog.warn("The hub centrepiece {} is missing from the jar; the plaza's middle stays as it is", id);
            return;
        }
        BlockState air = Blocks.AIR.defaultBlockState();
        for (BlockPos p : BlockPos.betweenClosed(lo, hi)) {
            if (!level.getBlockState(p).isAir()) level.setBlock(p, air, PLACE_FLAGS);
        }
        template.get().placeInWorld(level, lo, lo, new StructurePlaceSettings().setIgnoreEntities(true).setKnownShape(true), level.getRandom(),
                PLACE_FLAGS);
        if (swap == Swap.TO_TREE) moveOut(hub, lo, hi);
        TowerLog.info("Tower Hub: the {} now stands in the plaza", swap == Swap.TO_TREE ? "Community Tree" : "fountain");
    }

    /** Anyone standing where the tree's barriers just went is set on the warp pad, rather than left inside them. */
    private static void moveOut(PartyService.Hub hub, BlockPos lo, BlockPos hi) {
        AABB box = new AABB(lo.getX(), lo.getY(), lo.getZ(), hi.getX() + 1, hi.getY() + 1, hi.getZ() + 1);
        HubLayout.Spot pad = hub.layout().pad();
        BlockPos at = hub.origin().offset(pad.x(), pad.y(), pad.z());
        for (ServerPlayer player : hub.level().getEntitiesOfClass(ServerPlayer.class, box)) {
            boolean stuck = BlockPos.betweenClosedStream(player.getBoundingBox().deflate(1.0e-3)).anyMatch(p -> hub.level().getBlockState(p).is(Blocks.BARRIER));
            if (stuck) player.teleportTo(hub.level(), at.getX() + 0.5, at.getY(), at.getZ() + 0.5, pad.yaw(), 0f);
        }
    }
}
