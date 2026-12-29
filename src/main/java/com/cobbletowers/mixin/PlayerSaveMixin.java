package com.cobbletowers.mixin;

import com.cobbletowers.persistence.TowerStore;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A player is never written to disk ahead of the tower's own record of what they were just given. */
@Mixin(PlayerList.class)
public abstract class PlayerSaveMixin {

    @Inject(method = "save", at = @At("HEAD"))
    private void cobbletowers$recordFirst(ServerPlayer player, CallbackInfo ci) {
        TowerStore.settle();
    }
}
