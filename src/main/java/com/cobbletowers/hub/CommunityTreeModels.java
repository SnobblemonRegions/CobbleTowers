package com.cobbletowers.hub;

import eu.pb4.polymer.resourcepack.api.PolymerModelData;
import eu.pb4.polymer.resourcepack.api.PolymerResourcePackUtils;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomModelData;

/** The Community Tree's item models (Tinselpeak, P60), written by {@code tools/tower_gen/community_tree.py}. */
public final class CommunityTreeModels {

    private static final Map<String, PolymerModelData> MODELS = new HashMap<>();

    static {
        for (String part : new String[] {"tree_low", "tree_high", "lights_low", "lights_high", "star_dull", "star_lit",
                "ornament_red", "ornament_gold", "ornament_blue", "ornament_silver"}) {
            MODELS.put(part, PolymerResourcePackUtils.requestModel(Items.PAPER, ResourceLocation.fromNamespaceAndPath("cobbletowers", "community_tree/" + part)));
        }
    }

    private CommunityTreeModels() {}

    /** Forces the class to load, so every model is requested before Polymer builds the pack. */
    public static void bootstrap() {}

    public static ItemStack part(String name) {
        PolymerModelData model = MODELS.get(name);
        if (model == null) return ItemStack.EMPTY;
        ItemStack stack = new ItemStack(Items.PAPER);
        stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(model.value()));
        return stack;
    }
}
