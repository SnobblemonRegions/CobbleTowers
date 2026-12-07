package com.cobbletowers.hub;

import eu.pb4.polymer.resourcepack.api.PolymerModelData;
import eu.pb4.polymer.resourcepack.api.PolymerResourcePackUtils;
import eu.pb4.polymer.virtualentity.api.ElementHolder;
import eu.pb4.polymer.virtualentity.api.attachment.ChunkAttachment;
import eu.pb4.polymer.virtualentity.api.elements.ItemDisplayElement;
import eu.pb4.polymer.virtualentity.api.elements.TextDisplayElement;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * The event gates' arches (owner, 6 Dec 2026; Tinselpeak's Gingerbread Arch, P60): one item display drawing the arch, written by
 * {@code tools/tower_gen/tinsel_gate.py}, and the name on its sign, standing exactly while the gate's tower is open; nothing is built into the
 * hub's blocks. Decoration only: the arch has no collision, its portal is {@link HubPortals}' and its veil {@link PortalVeil}'s. Main thread.
 */
public final class EventArches {

    private static final Map<ResourceLocation, PolymerModelData> MODELS = new HashMap<>();
    /** Drawn arches, by their gate's tower. */
    private static final Map<ResourceLocation, Arch> DRAWN = new HashMap<>();
    private static final int EVERY = 20;

    private EventArches() {}

    /** Requests every event gate's model before Polymer builds the pack. */
    public static void bootstrap() {
        for (HubLayout.EventGate gate : HubLayout.load().events()) {
            MODELS.computeIfAbsent(gate.model(), id -> PolymerResourcePackUtils.requestModel(Items.PAPER, id));
        }
    }

    static void clear() {
        DRAWN.values().forEach(ElementHolder::destroy);
        DRAWN.clear();
    }

    static void tick(MinecraftServer server, PartyService.Hub hub) {
        if (server.getTickCount() % EVERY != 0) return;
        long now = System.currentTimeMillis();
        for (HubLayout.EventGate gate : hub.layout().events()) {
            ResourceLocation tower = gate.portal().tower();
            Arch arch = DRAWN.get(tower);
            if (!HubPortals.eventOpen(tower, now)) {
                if (arch != null) DRAWN.remove(tower).destroy();
                continue;
            }
            if (arch != null && arch.getAttachment() != null) continue;
            BlockPos at = hub.origin().offset((int) Math.floor(gate.at().x()), (int) Math.floor(gate.at().y()), (int) Math.floor(gate.at().z()));
            if (!hub.level().hasChunk(at.getX() >> 4, at.getZ() >> 4)) continue;           // drawn when its chunk is loaded
            if (arch != null) arch.destroy();
            Vec3 base = new Vec3(hub.origin().getX() + gate.at().x(), hub.origin().getY() + gate.at().y(), hub.origin().getZ() + gate.at().z());
            Arch drawn = new Arch(gate, model(gate.model()));
            ChunkAttachment.ofTicking(drawn, hub.level(), base);
            DRAWN.put(tower, drawn);
        }
    }

    private static ItemStack model(ResourceLocation id) {
        PolymerModelData data = MODELS.get(id);
        if (data == null) return ItemStack.EMPTY;
        ItemStack stack = new ItemStack(Items.PAPER);
        stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(data.value()));
        return stack;
    }

    /** The arch and its sign. The arch stands in air above the rim, so the world's own light falls on it. */
    private static final class Arch extends ElementHolder {
        Arch(HubLayout.EventGate gate, ItemStack model) {
            ItemDisplayElement body = new ItemDisplayElement(model);
            body.setModelTransformation(ItemDisplayContext.NONE);
            body.setScale(new Vector3f(gate.scale(), gate.scale(), gate.scale()));
            // an item display shows its model turned half round (its +z to the north): turn it back, so the arch's front faces the warp pad
            body.setLeftRotation(new org.joml.Quaternionf().rotateY((float) Math.PI));
            body.setViewRange(2.0f);
            body.setShadowRadius(0f);
            body.setDisplaySize(16f, 16f);
            addElement(body);
            // the sign's text faces the gate's front (+z, toward the warp pad), its foot on the plaque
            TextDisplayElement sign = new TextDisplayElement(Component.literal(gate.sign())
                    .withStyle(Style.EMPTY.withBold(true).withColor(TextColor.fromRgb(gate.signColor()))));
            sign.setScale(new Vector3f(gate.signScale(), gate.signScale(), gate.signScale()));
            sign.setBackground(0);
            sign.setShadow(false);
            sign.setLineWidth(200);
            sign.setViewRange(1.0f);
            sign.setOffset(new Vec3(gate.signAt().x() - gate.at().x(), gate.signAt().y() - gate.at().y(), gate.signAt().z() - gate.at().z()));
            addElement(sign);
        }
    }
}
