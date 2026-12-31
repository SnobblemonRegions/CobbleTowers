package com.cobbletowers.economy;

import java.lang.reflect.Method;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;

/**
 * Item tooltips in the Route Charter's look, drawn by AscensionLib ({@code com.ascensionlib.AscensionTooltips}) and reached by reflection because
 * the library is optional. Its pictures come from its part of the server resource pack, so without the library, or with one too old to have the
 * call, an item keeps the plain lines its caller passes.
 */
public final class CharterTooltip {
    private static final String CLASS = "com.ascensionlib.AscensionTooltips";
    private static boolean resolved;
    private static Method item;
    private static Method material;

    private CharterTooltip() {}

    /**
     * @param uses  the table, each row as "what it is used for|what that gives"
     * @param hint  how to use it, in yellow; may be null
     * @param held  the last line, in grey; may be null
     * @param plain what to show without the library
     */
    @SuppressWarnings("unchecked")
    public static List<Component> lines(String badge, String kind, List<String> uses, List<String> notes, String hint, String held, List<Component> plain) {
        resolve();
        if (item == null) return plain;
        try {
            return (List<Component>) item.invoke(null, badge, kind, uses, notes, hint, held);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
            item = null;                      // it will not get better: stay plain rather than fail on every item drawn
            return plain;
        }
    }

    /** Gives a stack of an AscensionLib material the library's own current tooltip; anything else, or no library, leaves it as it is. */
    @SuppressWarnings("unchecked")
    public static void refresh(net.minecraft.world.item.ItemStack stack) {
        resolve();
        var data = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        if (material == null || data == null) return;
        String id = data.copyTag().getCompound(AscensionMaterials.NAMESPACE).getString("material");
        if (id.isEmpty()) return;
        try {
            var lines = (List<Component>) material.invoke(null, id);
            if (!lines.isEmpty()) stack.set(net.minecraft.core.component.DataComponents.LORE, new net.minecraft.world.item.component.ItemLore(lines));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
            material = null;
        }
    }

    private static synchronized void resolve() {
        if (resolved) return;
        resolved = true;
        try {
            if (!FabricLoader.getInstance().isModLoaded("ascensionlib")) return;
            var type = Class.forName(CLASS);
            item = type.getMethod("item", String.class, String.class, List.class, List.class, String.class, String.class);
            material = type.getMethod("material", String.class);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError older) {
            // an AscensionLib without the call, or a unit test without Fabric: plain tooltips
        }
    }
}
