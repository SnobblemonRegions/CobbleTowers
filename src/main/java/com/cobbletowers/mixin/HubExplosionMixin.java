package com.cobbletowers.mixin;

import com.cobbletowers.instance.HubGuard;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** An explosion (TNT, a creeper, a wind charge) leaves the Tower Hub's blocks alone; see {@link HubGuard}. */
@Mixin(Explosion.class)
public abstract class HubExplosionMixin {

    @Shadow
    @Final
    private Level level;

    @Inject(method = "finalizeExplosion", at = @At("HEAD"))
    private void cobbletowers$spareTheHub(boolean spawnParticles, CallbackInfo ci) {
        if (level.isClientSide()) return;
        ((Explosion) (Object) this).getToBlow().removeIf(pos -> HubGuard.inHub(level, pos));
    }
}
