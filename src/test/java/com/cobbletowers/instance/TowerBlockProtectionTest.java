package com.cobbletowers.instance;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.DecoratedPotBlockEntity;
import net.minecraft.world.level.block.entity.EnderChestBlockEntity;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The halls are dressed with barrels a player could fill and lose when the cell is wiped: anything that stores items stays shut. */
class TowerBlockProtectionTest {

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void containersStayShut() {
        assertTrue(TowerBlockProtection.holdsItems(new BarrelBlockEntity(BlockPos.ZERO, Blocks.BARREL.defaultBlockState())));
        assertTrue(TowerBlockProtection.holdsItems(new ChestBlockEntity(BlockPos.ZERO, Blocks.CHEST.defaultBlockState())));
        assertTrue(TowerBlockProtection.holdsItems(new FurnaceBlockEntity(BlockPos.ZERO, Blocks.FURNACE.defaultBlockState())));
        assertTrue(TowerBlockProtection.holdsItems(new DecoratedPotBlockEntity(BlockPos.ZERO, Blocks.DECORATED_POT.defaultBlockState())));
    }

    @Test
    void blocksThatKeepNothingStillWork() {
        assertFalse(TowerBlockProtection.holdsItems(null), "plain blocks such as doors and buttons have no block entity");
        assertFalse(TowerBlockProtection.holdsItems(new SignBlockEntity(BlockPos.ZERO, Blocks.OAK_SIGN.defaultBlockState())));
        assertFalse(TowerBlockProtection.holdsItems(new EnderChestBlockEntity(BlockPos.ZERO, Blocks.ENDER_CHEST.defaultBlockState())),
                "an ender chest is the player's own storage, so nothing is lost");
    }

    @Test
    void clicksThatChangeTheBlockAreRefused() {
        for (var block : java.util.List.of(Blocks.ANVIL, Blocks.CHIPPED_ANVIL, Blocks.POTTED_AZALEA, Blocks.FLOWER_POT, Blocks.CANDLE, Blocks.CAKE,
                Blocks.WATER_CAULDRON, Blocks.LAVA_CAULDRON, Blocks.OAK_SIGN, Blocks.OAK_WALL_SIGN, Blocks.CAVE_VINES, Blocks.CAVE_VINES_PLANT,
                Blocks.RED_BED, Blocks.REPEATER, Blocks.LECTERN, Blocks.CAMPFIRE, Blocks.DRAGON_EGG)) {
            assertTrue(TowerBlockProtection.changedByUse(block), block + " changes when clicked");
        }
        for (var block : java.util.List.of(Blocks.OAK_DOOR, Blocks.STONE_BUTTON, Blocks.LEVER, Blocks.OAK_TRAPDOOR, Blocks.OAK_FENCE_GATE, Blocks.BARRIER,
                Blocks.BELL)) {
            assertFalse(TowerBlockProtection.changedByUse(block), block + " still works");
        }
    }

    @Test
    void workstationsMatchTheCommandRules() {
        for (var block : java.util.List.of(Blocks.CRAFTING_TABLE, Blocks.SMITHING_TABLE, Blocks.GRINDSTONE, Blocks.STONECUTTER, Blocks.ENCHANTING_TABLE)) {
            assertTrue(TowerBlockProtection.workstation(block), block + " is a workstation");
        }
        assertFalse(TowerBlockProtection.workstation(Blocks.OAK_DOOR));
    }

    @Test
    void hubBoxEdges() {
        BlockPos o = new BlockPos(4890, 102, 4872);
        assertTrue(TowerBlockProtection.inBox(o, o, 220, 152, 220));
        assertTrue(TowerBlockProtection.inBox(o.offset(219, 151, 219), o, 220, 152, 220));
        assertFalse(TowerBlockProtection.inBox(o.offset(220, 0, 0), o, 220, 152, 220));
        assertFalse(TowerBlockProtection.inBox(o.offset(0, -1, 0), o, 220, 152, 220));
        assertFalse(TowerBlockProtection.inBox(o.offset(0, 0, 220), o, 220, 152, 220));
    }
}
