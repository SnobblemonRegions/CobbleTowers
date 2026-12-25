package com.cobbletowers.mixin;

import com.cobbletowers.season.fallenstar.HubSky;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** People in the hub may see a sunset or a night of their own; the word about the world's time must not break it once a second. */
@Mixin(MinecraftServer.class)
public abstract class HubSkyMixin {

    @Inject(method = "synchronizeTime", at = @At("HEAD"), cancellable = true)
    private void cobbletowers$eachTheirOwnSky(ServerLevel level, CallbackInfo ci) {
        if (HubSky.tells(level)) ci.cancel();
    }
}
