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
}
