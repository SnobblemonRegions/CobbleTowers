package com.cobbletowers.halloween.vault;

import eu.pb4.polymer.resourcepack.api.PolymerModelData;
import eu.pb4.polymer.resourcepack.api.PolymerResourcePackUtils;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomModelData;

/**
 * Allocates the vault's seven runtime models through Polymer ({@code requestModel}, so the custom model data values are Polymer's and never
 * hardcoded) on paper, the same base item the worn armor parts use. The model JSONs and the shared atlas live in the jar under
 * {@code assets/cobbletowers/models/halloween/jack_o_lantern_vault/} and are copied into the pack by {@code addModAssets}.
 */
public final class VaultModels {

    private static final Map<VaultSkin, Map<VaultPiece, PolymerModelData>> MODELS = new EnumMap<>(VaultSkin.class);

    static {
        for (VaultSkin skin : VaultSkin.values()) {
            Map<VaultPiece, PolymerModelData> set = new EnumMap<>(VaultPiece.class);
            for (VaultPiece piece : VaultPiece.values()) {
                set.put(piece, PolymerResourcePackUtils.requestModel(Items.PAPER,
                        ResourceLocation.fromNamespaceAndPath("cobbletowers", skin.id + "/" + piece.model)));
            }
            MODELS.put(skin, set);
        }
    }

    private VaultModels() {}

    /** Forces the class to load, so every model is requested before Polymer builds the pack. */
    public static void bootstrap() {}

    /** The stack an item display shows for a piece: paper wearing that piece's model. */
    public static ItemStack stack(VaultPiece piece) {
        return stack(VaultSkin.JACK_O_LANTERN, piece);
    }

    /** The stack an item display shows for a piece of a skin. */
    public static ItemStack stack(VaultSkin skin, VaultPiece piece) {
        ItemStack stack = new ItemStack(Items.PAPER);
        stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(MODELS.get(skin).get(piece).value()));
        return stack;
    }
}
