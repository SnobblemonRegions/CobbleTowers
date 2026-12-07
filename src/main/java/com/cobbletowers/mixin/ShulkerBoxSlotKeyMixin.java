package com.cobbletowers.mixin;

import com.cobbletowers.economy.TowerKeys;
import com.cobbletowers.route.RouteMapItem;
import net.minecraft.world.inventory.ShulkerBoxSlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * {@code ShulkerBoxSlot.mayPlace} overrides {@code Slot.mayPlace} without calling it, so {@link SlotKeyMixin} never
 * sees a shulker box's slots. Without this a tower key or the Route Map goes into a shulker, the box is broken and
 * handed over, and the trade lock is gone.
 */
@Mixin(ShulkerBoxSlot.class)
public abstract class ShulkerBoxSlotKeyMixin {

    @Inject(method = "mayPlace", at = @At("HEAD"), cancellable = true)
    private void cobbletowers$keepKey(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (TowerKeys.isTradeLocked(stack) || RouteMapItem.isRouteMap(stack)) cir.setReturnValue(false);
    }
}
