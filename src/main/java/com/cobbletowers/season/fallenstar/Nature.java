package com.cobbletowers.season.fallenstar;

import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/** Changes the world makes by itself: grass that loses its light, snow that falls, water that runs, plants that grow. Nobody built those. */
final class Nature {

    private static final Set<Block> SOIL = Set.of(Blocks.GRASS_BLOCK, Blocks.DIRT, Blocks.MYCELIUM);
    /** What a block's own properties do without anybody touching it. */
    private static final Set<String> SOFT = Set.of("distance", "persistent", "layers", "level", "age", "snowy", "moisture", "stage", "berries", "falling", "hydration", "leaves");
    private static final List<String> GROWS = List.of("vine", "cave_vines", "weeping_vines", "twisting_vines", "kelp", "bamboo", "sugar_cane", "cactus", "amethyst",
            "pointed_dripstone", "red_mushroom", "brown_mushroom");

    private Nature() {}

    /**
     * Whether {@code was} can have become {@code now} by itself.
     *
     * @param near whether a plant of this family stood close by before; a plant that grew has a parent, one that somebody set has not
     */
    static boolean made(BlockState now, BlockState was, Predicate<String> near) {
        if (now == was || soft(now, was)) return true;
        Block n = now.getBlock(), w = was.getBlock();
        if (SOIL.contains(n) && SOIL.contains(w) || n == Blocks.DIRT && (w == Blocks.DIRT_PATH || w == Blocks.FARMLAND)) return true;
        if (n == Blocks.ICE && w == Blocks.WATER || n == Blocks.WATER && w == Blocks.ICE) return true;
        if (n != w && worn(path(n)).equals(worn(path(w)))) return true;                          // copper that greens, coral that dies
        boolean open = was.isAir() || w == Blocks.SNOW || w == Blocks.WATER || family(w) != null;
        if (!open) return false;
        if (n == Blocks.SNOW) return now.getValue(net.minecraft.world.level.block.SnowLayerBlock.LAYERS) == 1 || w == Blocks.SNOW;
        if (n == Blocks.WATER) return now.getValue(LiquidBlock.LEVEL) != 0 || w == Blocks.WATER;
        String family = family(n);
        return family != null && (family.equals(family(w)) || near.test(family));
    }

    /** The same block, and nothing about it differs that a person sets: which way it faces, its half, its shape. */
    static boolean soft(BlockState now, BlockState was) {
        if (now.getBlock() != was.getBlock()) return false;
        for (Property<?> p : now.getProperties()) if (!SOFT.contains(p.getName()) && !now.getValue(p).equals(was.getValue(p))) return false;
        return true;
    }

    /** The family of a block that grows into empty places, or null. */
    static String family(Block block) {
        String name = path(block).replace("_plant", "").replace("bamboo_sapling", "bamboo");
        if (name.endsWith("amethyst_bud") || name.equals("amethyst_cluster")) name = "amethyst";
        return GROWS.contains(name) ? name : null;
    }

    private static String worn(String name) {
        return name.replace("exposed_", "").replace("weathered_", "").replace("oxidized_", "").replace("dead_", "").replaceFirst("^copper_block$", "copper");
    }

    private static String path(Block block) {
        return BuiltInRegistries.BLOCK.getKey(block).getPath();
    }
}
