package com.cobbletowers.mixin;

import com.cobbletowers.instance.TowerDimension;
import com.cobbletowers.persistence.TowerSpectatorStore;
import net.minecraft.network.protocol.game.ServerboundTeleportToEntityPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A player the tower made a spectator (a party member who lost their fight, or a watcher) cannot use vanilla's spectator
 * menu to teleport to another player: it would take them out of the tower to anyone online, in any dimension, for free
 * (audit 1 Dec 2026). Operators keep the menu.
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class SpectatorTeleportMixin {

    @Shadow
    public ServerPlayer player;

    @Inject(method = "handleTeleportToEntityPacket", at = @At("HEAD"), cancellable = true)
    private void cobbletowers$noTeleportOutOfTower(ServerboundTeleportToEntityPacket packet, CallbackInfo ci) {
        // The first call arrives on the network thread; vanilla hands the packet to the server thread, where it comes back here.
        if (player == null || player.getServer() == null || !player.getServer().isSameThread()) return;
        if (player.hasPermissions(2)) return;
        boolean inTower = player.level().dimension().equals(TowerDimension.LEVEL);
        if (inTower || TowerSpectatorStore.get(player.getServer()).hasPending(player.getUUID())) ci.cancel();
    }
}
