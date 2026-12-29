package com.cobbletowers.mixin;

import com.cobbletowers.season.fallenstar.Treats;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Snowball Truce: in the hub a snowball bursts into stars and pushes nobody. */
@Mixin(Snowball.class)
public abstract class HubSnowballMixin {

    @Inject(method = "onHit", at = @At("HEAD"), cancellable = true)
    private void cobbletowers$burstIntoStars(HitResult hit, CallbackInfo ci) {
        if (Treats.burst((Snowball) (Object) this, hit)) ci.cancel();
    }
}
