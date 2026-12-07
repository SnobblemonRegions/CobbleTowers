package com.cobbletowers.mixin;

import com.cobbletowers.instance.HubGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.piston.PistonStructureResolver;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A piston outside the Tower Hub cannot push, pull or break anything inside it, nor extend its head into it; see {@link HubGuard}. */
@Mixin(PistonStructureResolver.class)
public abstract class HubPistonMixin {

    @Shadow
    @Final
    private Level level;

    @Shadow
    @Final
    private BlockPos pistonPos;

    @Shadow
    @Final
    private BlockPos startPos;

    @Inject(method = "resolve", at = @At("RETURN"), cancellable = true)
    private void cobbletowers$spareTheHub(CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() || level.isClientSide() || HubGuard.inHub(level, pistonPos)) return;
        PistonStructureResolver self = (PistonStructureResolver) (Object) this;
        boolean reaches = HubGuard.inHub(level, startPos);
        for (BlockPos pos : self.getToPush()) reaches |= HubGuard.inHub(level, pos) || HubGuard.inHub(level, pos.relative(self.getPushDirection()));
        for (BlockPos pos : self.getToDestroy()) reaches |= HubGuard.inHub(level, pos);
        if (reaches) cir.setReturnValue(false);
    }
}
