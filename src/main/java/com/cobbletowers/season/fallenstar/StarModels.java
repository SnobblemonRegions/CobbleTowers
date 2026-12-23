package com.cobbletowers.season.fallenstar;

import eu.pb4.polymer.resourcepack.api.PolymerModelData;
import eu.pb4.polymer.resourcepack.api.PolymerResourcePackUtils;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomModelData;

/** The season's item models, written by {@code tools/fallen_star/art.py}. */
public final class StarModels {

    private static final Map<String, PolymerModelData> MODELS = new HashMap<>();

    private StarModels() {}

    static List<String> names() {
        List<String> out = new ArrayList<>(List.of("mushrooms_1", "mushrooms_2", "mushrooms_3", "drift_1", "drift_2", "icicles", "clock_dial", "clock_minute",
                "clock_hour", "board", "plaque_frame", "tamsin_head", "tamsin_body", "tamsin_arm_right", "tamsin_arm_left", "comet_spark", "comet_tail",
                "comet_big", "comet_day", "beam"));
        for (int n = 1; n <= 6; n++) {
            for (String kind : new String[] {"lamp_%d_dark", "lamp_%d_lit", "plaque_%d_dark", "plaque_%d_lit", "plaque_%d_met"}) out.add(kind.formatted(n));
        }
        return out;
    }

    /** Asks for every model before Polymer builds the pack. */
    static void bootstrap() {
        for (String name : names()) {
            MODELS.put(name, PolymerResourcePackUtils.requestModel(Items.PAPER, ResourceLocation.fromNamespaceAndPath("cobbletowers", "fallen_star/" + name)));
        }
    }

    static ItemStack item(String name) {
        PolymerModelData model = MODELS.get(name);
        if (model == null) return ItemStack.EMPTY;
        ItemStack stack = new ItemStack(Items.PAPER);
        stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(model.value()));
        return stack;
    }
}
