package com.cobbletowers.vendor;

import com.cobbletowers.CobbleTowers;
import com.cobbletowers.blackmarket.BlackMarket;
import com.cobbletowers.blackmarket.BlackMarketOffers;
import com.cobbletowers.economy.MysteryBagItem;
import com.cobbletowers.persistence.PersistedRun;
import com.cobbletowers.runtime.TowerRuns;
import eu.pb4.polymer.resourcepack.api.PolymerModelData;
import eu.pb4.polymer.resourcepack.api.PolymerResourcePackUtils;
import eu.pb4.polymer.virtualentity.api.ElementHolder;
import eu.pb4.polymer.virtualentity.api.attachment.EntityAttachment;
import eu.pb4.polymer.virtualentity.api.elements.ItemDisplayElement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Brightness;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomModelData;
import org.joml.Matrix4f;

/**
 * The Gilded Merchant's travelling wagon: an interaction entity (its click box, which opens the shop as he does) carrying one item display per
 * part of {@link WagonModel}, and his goods on its shelves. At a Black Market the four relics of this run stand on the upper shelf and the one
 * the party buys leaves it; anywhere else books and bottles fill it. Barrier blocks ({@link MerchantBooth.Style#WAGON}) make it solid.
 */
final class WagonDisplay {

    private static final float WIDTH = 3.6f;
    private static final float HEIGHT = 3.4f;
    private static final float RELIC = 0.74f;
    private static final float SUPPLY = 0.5f;
    /** Ticks between two looks at what the shelves should hold. */
    private static final int LOOK = 20;

    private static final Map<WagonModel.Part, PolymerModelData> MODELS = new LinkedHashMap<>();
    private static final Map<String, PolymerModelData> RELICS = new HashMap<>();

    static {
        WagonModel wagon = WagonModel.get();
        for (WagonModel.Part part : wagon.parts()) MODELS.put(part, PolymerResourcePackUtils.requestModel(Items.PAPER, CobbleTowers.id(part.model())));
        for (String relic : wagon.relicModels()) RELICS.put(relic, PolymerResourcePackUtils.requestModel(Items.PAPER, CobbleTowers.id("item/relic/" + relic)));
    }

    private WagonDisplay() {}

    /** Forces the class to load so the models are requested before Polymer builds the pack. */
    static void bootstrap() {}

    /** Puts the wagon at {@code x, y, z}, its open side toward {@code yaw}. {@link #attach} draws it when the entity loads. */
    static boolean spawn(ServerLevel level, UUID runId, double x, double y, double z, float yaw) {
        Interaction wagon = new Interaction(EntityType.INTERACTION, level);
        CompoundTag size = new CompoundTag();
        wagon.saveWithoutId(size);
        size.putFloat("width", WIDTH);
        size.putFloat("height", HEIGHT);
        size.putBoolean("response", true);
        wagon.load(size);
        wagon.addTag(VendorNpcRules.VENDOR_TAG);
        wagon.addTag(VendorNpcRules.WAGON_TAG);
        wagon.addTag(VendorNpcRules.runTag(runId));
        wagon.moveTo(x, y, z, yaw, 0f);
        return level.addFreshEntity(wagon);
    }

    static void attach(Interaction wagon, UUID runId) {
        EntityAttachment.ofTicking(new Body(wagon, runId), wagon);
    }

    private static ItemStack paper(PolymerModelData model) {
        ItemStack stack = new ItemStack(model.item());
        stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(model.value()));
        return stack;
    }

    private static final class Body extends ElementHolder {
        private final UUID runId;
        private final float yaw;
        private final List<ItemDisplayElement> shelf = new ArrayList<>();
        private String shown;
        private int ticks;

        Body(Interaction wagon, UUID runId) {
            this.runId = runId;
            this.yaw = wagon.getYRot();
            for (Map.Entry<WagonModel.Part, PolymerModelData> m : MODELS.entrySet()) {
                if (!m.getKey().curios()) addElement(display(paper(m.getValue()), WagonModel.get().part(yaw), m.getKey().glow()));
            }
            List<ItemStack> supplies = List.of(cobblemon("full_heal"), cobblemon("max_potion"), MysteryBagItem.picture());
            for (int i = 0; i < supplies.size(); i++) {
                addElement(display(supplies.get(i), WagonModel.get().good(WagonModel.get().supplies().get(i), SUPPLY, yaw), false));
            }
            fill();
        }

        private static ItemStack cobblemon(String path) {
            return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("cobblemon", path)));
        }

        private static ItemDisplayElement display(ItemStack stack, Matrix4f at, boolean glow) {
            ItemDisplayElement element = new ItemDisplayElement(stack);
            element.setModelTransformation(ItemDisplayContext.NONE);
            element.setViewRange(1.5f);
            element.setShadowRadius(0f);
            element.setTransformation(at);
            if (glow) element.setBrightness(new Brightness(15, 15));
            return element;
        }

        @Override
        protected void onTick() {
            if (++ticks % LOOK == 0) fill();
        }

        /** Sets the upper shelf to what the run is offered now; does nothing while that is what stands there. */
        private void fill() {
            PersistedRun run = TowerRuns.get(runId).filter(BlackMarket::open).orElse(null);
            Optional<ResourceLocation> sold = run == null ? Optional.empty() : BlackMarket.sold(run);
            String want = run == null ? "" : run.floorIndex() + " " + sold;
            if (want.equals(shown)) return;
            shown = want;
            shelf.forEach(this::removeElement);
            shelf.clear();
            WagonModel wagon = WagonModel.get();
            if (run == null) {
                MODELS.forEach((part, model) -> {
                    if (part.curios()) shelf.add(display(paper(model), wagon.part(yaw), false));
                });
            } else {
                List<BlackMarketOffers.Offer> offers = BlackMarket.offers(run);
                for (int i = 0; i < offers.size() && i < wagon.relics().size(); i++) {
                    PolymerModelData model = RELICS.get(offers.get(i).id().getPath());
                    if (model == null || sold.filter(offers.get(i).id()::equals).isPresent()) continue;
                    shelf.add(display(paper(model), wagon.good(wagon.relics().get(i), RELIC, yaw), false));
                }
            }
            shelf.forEach(this::addElement);
        }
    }
}
