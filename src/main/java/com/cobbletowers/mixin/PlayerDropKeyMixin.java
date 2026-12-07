package com.cobbletowers.mixin;

import com.cobbletowers.economy.TowerKeys;
import com.cobbletowers.route.RouteMapItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A tower key never reaches the world: any drop goes back into the inventory, or is held and returned at the next
 * respawn or login when it cannot (a death, a full inventory, a disconnect). So a key is neither lost nor left for
 * someone else.
 */
@Mixin(Player.class)
public abstract class PlayerDropKeyMixin {

    @Inject(method = "drop(Lnet/minecraft/world/item/ItemStack;ZZ)Lnet/minecraft/world/entity/item/ItemEntity;",
            at = @At("HEAD"), cancellable = true)
    private void cobbletowers$keepKey(ItemStack stack, boolean randomly, boolean byPlayer,
                                      CallbackInfoReturnable<ItemEntity> cir) {
        if ((Object) this instanceof ServerPlayer holder && RouteMapItem.isRouteMap(stack)) {
            // The Route Map is never in the world: a toss goes back into the inventory, and a death drop is simply lost (the next run gets a fresh one).
            if (byPlayer) holder.getInventory().add(stack);
            cir.setReturnValue(null);
            return;
        }
        if (!((Object) this instanceof ServerPlayer player) || !TowerKeys.isTradeLocked(stack)) return;
        cir.setReturnValue(null);
        // Death drop: the key is kept for the respawn instead of lying in the world.
        if (!byPlayer && player.isDeadOrDying()) {
            TowerKeys.setAside(player.server, player.getUUID(), stack.getCount());
            return;
        }
        // Anything else (a toss, a cursor stack on logout, a menu closed with a full inventory): back into the inventory,
        // and what does not fit, or a player already disconnecting, is held for their next respawn or login. Never the world.
        if (!player.hasDisconnected()) player.getInventory().add(stack);
        if (!stack.isEmpty()) {
            TowerKeys.setAside(player.server, player.getUUID(), stack.getCount());
            stack.setCount(0);
        }
    }
}
