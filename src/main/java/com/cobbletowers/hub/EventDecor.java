package com.cobbletowers.hub;

import eu.pb4.polymer.resourcepack.api.PolymerModelData;
import eu.pb4.polymer.resourcepack.api.PolymerResourcePackUtils;
import eu.pb4.polymer.virtualentity.api.ElementHolder;
import eu.pb4.polymer.virtualentity.api.attachment.ChunkAttachment;
import eu.pb4.polymer.virtualentity.api.elements.ItemDisplayElement;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Brightness;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Tinselpeak's plaza dressing (owner, 18 Dec 2026): garlands, gate wreaths, candy canes, presents, snowmen and a sleigh, one item display each,
 * placed by {@code tools/tower_gen/hub_decor.py} and standing exactly while its tower is open. Decoration only: no blocks, no collision, nothing
 * to rebuild and nothing left behind when the event closes. Main thread.
 */
public final class EventDecor {

    private static final int EVERY = 20;
    private static final Map<ResourceLocation, PolymerModelData> MODELS = new HashMap<>();
    /** Drawn displays, by their place in the layout. */
    private static final Map<Integer, ElementHolder> DRAWN = new HashMap<>();

    private EventDecor() {}

    /** Requests every model before Polymer builds the pack. */
    public static void bootstrap() {
        for (DecorLayout.Piece piece : DecorLayout.load().pieces()) {
            MODELS.computeIfAbsent(piece.model(), id -> PolymerResourcePackUtils.requestModel(Items.PAPER, id));
        }
    }

    static void clear() {
        DRAWN.values().forEach(ElementHolder::destroy);
        DRAWN.clear();
    }

    static void tick(MinecraftServer server, PartyService.Hub hub) {
        if (server.getTickCount() % EVERY != 0) return;
        DecorLayout decor = DecorLayout.load();
        if (!HubPortals.eventOpen(decor.tower(), System.currentTimeMillis())) {
            if (!DRAWN.isEmpty()) clear();
            return;
        }
        for (int i = 0; i < decor.pieces().size(); i++) {
            ElementHolder drawn = DRAWN.get(i);
            if (drawn != null && drawn.getAttachment() != null) continue;
            DecorLayout.Piece piece = decor.pieces().get(i);
            Vec3 at = new Vec3(hub.origin().getX() + piece.x(), hub.origin().getY() + piece.y(), hub.origin().getZ() + piece.z());
            if (!hub.level().hasChunk(((int) Math.floor(at.x)) >> 4, ((int) Math.floor(at.z)) >> 4)) continue;   // drawn when its chunk is loaded
            if (drawn != null) drawn.destroy();
            ElementHolder holder = holder(piece);
            ChunkAttachment.ofTicking(holder, hub.level(), at);
            DRAWN.put(i, holder);
        }
    }

    private static ElementHolder holder(DecorLayout.Piece piece) {
        ItemStack stack = new ItemStack(Items.PAPER);
        PolymerModelData data = MODELS.get(piece.model());
        if (data != null) stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(data.value()));
        ItemDisplayElement body = new ItemDisplayElement(stack);
        body.setModelTransformation(ItemDisplayContext.NONE);
        body.setScale(new Vector3f(piece.scale(), piece.scale(), piece.scale()));
        // an item display shows its model turned half round: turn it back, then to the piece's own heading
        body.setLeftRotation(new Quaternionf().rotateY((float) (Math.PI + Math.toRadians(piece.turn()))));
        body.setViewRange(2.0f);
        body.setShadowRadius(0f);
        body.setDisplaySize(20f, 20f);
        if (piece.lit()) body.setBrightness(new Brightness(15, 15));
        ElementHolder holder = new ElementHolder();
        holder.addElement(body);
        return holder;
    }
}
