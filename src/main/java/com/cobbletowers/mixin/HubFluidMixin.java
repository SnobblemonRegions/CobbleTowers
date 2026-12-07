package com.cobbletowers.mixin;

import com.cobbletowers.instance.HubGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Water or lava poured outside the Tower Hub does not flow into it (the Hub's own fluids still flow inside); see {@link HubGuard}. */
@Mixin(FlowingFluid.class)
public abstract class HubFluidMixin {

    @Inject(method = "canSpreadTo", at = @At("HEAD"), cancellable = true)
    private void cobbletowers$spareTheHub(BlockGetter level, BlockPos from, BlockState fromState, Direction direction, BlockPos to,
                                          BlockState toState, FluidState toFluid, Fluid fluid, CallbackInfoReturnable<Boolean> cir) {
        if (HubGuard.entersHub(level, from, to)) cir.setReturnValue(false);
    }
}
