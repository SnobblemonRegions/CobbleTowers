package com.cobbletowers.mixin;

import com.cobbletowers.instance.HubGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.FireBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Fire neither burns the Tower Hub's blocks away nor spreads into it; see {@link HubGuard}. */
@Mixin(FireBlock.class)
public abstract class HubFireMixin {

    @Inject(method = "checkBurnOut", at = @At("HEAD"), cancellable = true)
    private void cobbletowers$noBurningTheHub(Level level, BlockPos pos, int chance, RandomSource random, int age, CallbackInfo ci) {
        if (HubGuard.inHub(level, pos)) ci.cancel();
    }

    @Inject(method = "getIgniteOdds(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;)I", at = @At("HEAD"), cancellable = true)
    private void cobbletowers$noSpreadingIntoTheHub(LevelReader level, BlockPos pos, CallbackInfoReturnable<Integer> cir) {
        if (HubGuard.inHub(level, pos)) cir.setReturnValue(0);
    }
}
