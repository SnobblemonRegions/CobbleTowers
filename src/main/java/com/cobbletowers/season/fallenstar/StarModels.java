package com.cobbletowers.season.fallenstar;

import eu.pb4.polymer.resourcepack.api.PolymerModelData;
import eu.pb4.polymer.resourcepack.api.PolymerResourcePackUtils;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomModelData;

/** The season's item models, written by {@code tools/fallen_star/art.py}. */
public final class StarModels {

    private static final Map<String, PolymerModelData> MODELS = new HashMap<>();

    /** The pictures of the font {@code cobbletowers:fallen_star}, in the order of its letters from U+E000. {@code art.py} writes the font. */
    static final List<String> LETTERS = List.of("comet_spark", "comet_tail", "comet_big", "comet_day", "beam", "keeper_1", "keeper_2", "keeper_3", "keeper_4",
            "keeper_5", "keeper_6", "star_calm", "star_point_1", "star_point_2", "star_point_3", "star_point_4", "star_point_5", "ray", "fire_1", "fire_2", "fire_3",
            "fire_4", "fire_5", "fire_6", "fire_7", "fire_8", "glow", "shard_1", "shard_2", "arrow", "spark", "lantern");
    private static final ResourceLocation FONT = ResourceLocation.fromNamespaceAndPath("cobbletowers", "fallen_star");

    private StarModels() {}

    /** How many dots a picture is wide and high. */
    static int[] dots(String name) {
        return switch (name) {
            case "beam" -> new int[] {128, 32};
            case "ray" -> new int[] {64, 32};
            case "glow" -> new int[] {64, 64};
            case "shard_1", "shard_2" -> new int[] {24, 40};
            case "arrow" -> new int[] {32, 40};
            case "spark" -> new int[] {32, 32};
            case "lantern" -> new int[] {48, 64};
            default -> name.startsWith("fire_") ? new int[] {48, 64} : name.startsWith("keeper_") ? new int[] {192, 192} : name.startsWith("star_point_") ? new int[] {64, 64} : new int[] {128, 128};
        };
    }

    /** The light of each lamp and its Keeper, as {@code art.py} draws them. */
    static final int[] HUES = {0xC9A2FF, 0xA6E4FF, 0xFFAE5C, 0xFFEEB0, 0xFFD35E, 0xA9B8FF};

    static Component letter(String name) {
        return letter(name, 0xFFFFFF);
    }

    static Component letter(String name, int tint) {
        return Component.literal(String.valueOf((char) (0xE000 + LETTERS.indexOf(name)))).withStyle(s -> s.withFont(FONT).withColor(tint));
    }

    static List<String> names() {
        List<String> out = new ArrayList<>(List.of("mushrooms_1", "mushrooms_2", "mushrooms_3", "drift_1", "drift_2", "icicles", "clock_dial", "clock_minute",
                "clock_hour", "board", "plaque_frame", "tamsin_head", "tamsin_body", "tamsin_arm_right", "tamsin_arm_left",
                "bonfire", "snow_pile"));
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
