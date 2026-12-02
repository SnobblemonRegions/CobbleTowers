package com.cobbletowers.mixin;

import com.cobbletowers.instance.HubGuard;
import com.cobbletowers.instance.TowerDimension;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * An arrow or a trident breaks no decorated pot, chorus or dripstone in the Tower Hub or the tower (a pot's drops would
 * survive in the overworld); see {@link HubGuard}.
 */
@Mixin(Projectile.class)
public abstract class HubProjectileMixin {

    @Inject(method = "mayInteract", at = @At("HEAD"), cancellable = true)
    private void cobbletowers$spareTheHub(Level level, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (level.dimension().equals(TowerDimension.LEVEL) || HubGuard.inHub(level, pos)) cir.setReturnValue(false);
    }
}
