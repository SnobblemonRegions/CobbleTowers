package com.cobbletowers.season.fallenstar;

import eu.pb4.polymer.virtualentity.api.ElementHolder;
import eu.pb4.polymer.virtualentity.api.attachment.ChunkAttachment;
import eu.pb4.polymer.virtualentity.api.elements.InteractionElement;
import eu.pb4.polymer.virtualentity.api.elements.ItemDisplayElement;
import eu.pb4.polymer.virtualentity.api.elements.TextDisplayElement;
import eu.pb4.polymer.virtualentity.api.elements.VirtualElement;
import java.util.ArrayList;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.util.Brightness;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Display;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * One thing of the season in the hub: displays that exist only in the packets of the players near them, so nothing is ever saved with the world and a
 * crash leaves nothing behind. It hangs on its chunk; when the chunk goes, {@link #lost} says so and the thing is drawn again later. A thing may be
 * shown to some players only.
 */
class Showpiece extends ElementHolder {

    static final Brightness FULL = new Brightness(15, 15);
    /** Full sky light, so day and night still fall on it, and a little of its own. */
    static final Brightness OUTDOORS = new Brightness(4, 15);
    /** A room lit by lanterns. */
    static final Brightness INDOORS = new Brightness(12, 8);

    private final Predicate<UUID> sees;

    Showpiece(Predicate<UUID> sees) {
        this.sees = sees;
    }

    void attach(ServerLevel level, Vec3 at) {
        ChunkAttachment.ofTicking(this, level, at);
    }

    boolean lost() {
        return getAttachment() == null;
    }

    @Override
    public boolean startWatching(ServerGamePacketListenerImpl player) {
        return sees.test(player.getPlayer().getUUID()) && super.startWatching(player);
    }

    /** Shows it to those who may see it now and hides it from those who may not any more. */
    void review() {
        if (getAttachment() == null) return;
        for (ServerGamePacketListenerImpl p : new ArrayList<>(getWatchingPlayers())) if (!sees.test(p.getPlayer().getUUID())) stopWatching(p);
        getAttachment().updateCurrentlyTracking(new ArrayList<>(getWatchingPlayers()));
    }

    /** Minecraft's yaw (0 looks to +z, 90 to -x) as a turn. */
    static Quaternionf yaw(float degrees) {
        return new Quaternionf().rotateY((float) Math.toRadians(-degrees));
    }

    /** @param turn how the model stands, its front to +z; an item display draws its model half round, which is taken back here */
    ItemDisplayElement model(String name, Vec3 offset, Quaternionf turn, float scale, Brightness light) {
        ItemDisplayElement e = new ItemDisplayElement(StarModels.item(name));
        e.setModelTransformation(ItemDisplayContext.NONE);
        e.setScale(new Vector3f(scale, scale, scale));
        turn(e, turn);
        e.setBrightness(light);
        e.setViewRange(1.5f);
        e.setShadowRadius(0f);
        e.setOffset(offset);
        return addElement(e);
    }

    static void turn(ItemDisplayElement e, Quaternionf turn) {
        e.setLeftRotation(new Quaternionf(turn).rotateY((float) Math.PI));
    }

    TextDisplayElement sign(String text, int colour, Vec3 offset, Quaternionf turn, float scale) {
        TextDisplayElement t = new TextDisplayElement(lettered(text, colour));
        t.setTextAlignment(Display.TextDisplay.Align.CENTER);
        t.setLineWidth(600);
        t.setBackground(0);
        t.setShadow(true);
        t.setBrightness(FULL);
        t.setViewRange(0.6f);
        t.setScale(new Vector3f(scale, scale, scale));
        t.setLeftRotation(turn);
        t.setOffset(offset);
        return addElement(t);
    }

    TextDisplayElement picture(String name, Vec3 offset, Quaternionf turn, float size) {
        return picture(name, offset, turn, size, size);
    }

    /** A glowing picture of the sky font ({@link StarModels#letter}), so many blocks wide and high around its place, its front to +z. */
    TextDisplayElement picture(String name, Vec3 offset, Quaternionf turn, float width, float height) {
        TextDisplayElement t = new TextDisplayElement(StarModels.letter(name));
        t.setLineWidth(600);
        t.setBackground(0);
        t.setBrightness(FULL);
        t.setViewRange(5f);
        // a letter's dot is a fortieth of a block
        int[] dots = StarModels.dots(name);
        t.setScale(new Vector3f(width * 40 / dots[0], height * 40 / dots[1], 1));
        t.setLeftRotation(turn);
        t.setOffset(offset);
        return addElement(t);
    }

    /** The game draws a letter with (nearly) no opacity as a solid one, so the least is a trace that its shader leaves out. */
    static byte opacity(double alpha) {
        return (byte) Math.clamp(Math.round(alpha * 255), 8, 255);
    }

    /** A picture that stands upright and turns to whoever looks. Its translation then counts from the one who looks: x to the right, z towards them. */
    TextDisplayElement upright(String name, Vec3 offset, float width, float height) {
        TextDisplayElement t = picture(name, offset, new Quaternionf(), width, height);
        t.setBillboardMode(Display.BillboardConstraints.VERTICAL);
        return t;
    }

    static Component lettered(String text, int colour) {
        return Component.literal(text).withStyle(s -> s.withColor(colour));
    }

    /** One click a player every half second, however fast they press, and only from where they can reach and see it. */
    void click(Vec3 offset, float width, float height, Consumer<ServerPlayer> then) {
        java.util.Map<UUID, Integer> last = new java.util.HashMap<>();
        Consumer<ServerPlayer> once = player -> {
            Vec3 foot = getPos().add(offset);
            net.minecraft.world.phys.AABB box = new net.minecraft.world.phys.AABB(foot.x - width / 2, foot.y, foot.z - width / 2, foot.x + width / 2, foot.y + height, foot.z + width / 2);
            int tick = player.server.getTickCount();
            Integer before = last.get(player.getUUID());
            if (before != null && tick - before < 10 || getAttachment() == null || !Reach.ok(player, box)) return;
            last.put(player.getUUID(), tick);
            then.accept(player);
        };
        InteractionElement e = new InteractionElement(new VirtualElement.InteractionHandler() {
            @Override
            public void interact(ServerPlayer player, InteractionHand hand) {
                if (hand == InteractionHand.MAIN_HAND) once.accept(player);
            }

            @Override
            public void attack(ServerPlayer player) {
                once.accept(player);
            }
        });
        e.setSize(width, height);
        e.setOffset(offset);
        addElement(e);
    }
}
