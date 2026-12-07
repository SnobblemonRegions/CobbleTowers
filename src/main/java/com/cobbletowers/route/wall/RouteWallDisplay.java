package com.cobbletowers.route.wall;

import com.cobbletowers.route.RouteBookIcons;
import com.cobbletowers.route.RouteBookMapPages.StopState;
import com.cobbletowers.route.RouteIcons;
import eu.pb4.polymer.resourcepack.api.PolymerResourcePackUtils;
import eu.pb4.polymer.virtualentity.api.ElementHolder;
import eu.pb4.polymer.virtualentity.api.attachment.ChunkAttachment;
import eu.pb4.polymer.virtualentity.api.elements.BlockDisplayElement;
import eu.pb4.polymer.virtualentity.api.elements.DisplayElement;
import eu.pb4.polymer.virtualentity.api.elements.ItemDisplayElement;
import eu.pb4.polymer.virtualentity.api.elements.TextDisplayElement;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.util.Brightness;
import net.minecraft.world.entity.Display;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * One route-map wall: the pieces of a {@link RouteWallLayout.Board} drawn as display entities on a board facing +Z, its bottom-left corner at
 * {@code corner} (on the board's face). Links are thin bars of concrete, stops are their 3D icons (the fog and the rings are the route book's own
 * pictures), names and floor numbers are text in the draft cards' face. A board out in the hall also gets a black backing reaching back to the wall
 * and a frame in the tower's trim. Never saved: it is drawn again from the run when the hall's pedestals are. Main thread only.
 */
final class RouteWallDisplay extends ElementHolder {

    /** A client without the pack would see the fog and rings as boxes. */
    static volatile boolean requirePack = true;

    static final ResourceLocation TEXT_FONT = ResourceLocation.fromNamespaceAndPath("cobbletowers", "draft_text");
    private static final Brightness FULL = new Brightness(15, 15);
    /** A text display draws one font pixel as 1/40 of a block. */
    static final double TEXT_PIXEL = 1 / 40.0;
    /** Pixel heights of the route book's fog (its icon sheet) and ring glyphs, and of the draft face's capitals. */
    static final double FOG_PX = 18, RING_PX = 22, CAP_PX = 7;
    /** How far a 3D icon in its GUI pose spans, as a share of the display's scale. */
    static final double ICON_SPAN = 0.5;
    /** How far out of the board an icon's centre stands, as a share of its size: its 3D model clears the board, and a ring stands at the same depth. */
    static final double ICON_OUT = 0.42;

    record Frame(BlockState trim, double depth) {}

    RouteWallDisplay(ServerLevel level, Vec3 corner, double width, double height, RouteWallLayout.Board board, Optional<Frame> frame) {
        frame.ifPresent(f -> backing(width, height, f));
        for (RouteWallLayout.Link l : board.links()) link(l);
        // a ring stands as far out as the icon it rings, so it still rings it seen from the side
        for (RouteWallLayout.Ring r : board.rings()) glyph(RouteBookIcons.ring(), r.u(), r.v(), r.size(), RING_PX, r.rgb(), r.size() / 1.35 * ICON_OUT);
        for (RouteWallLayout.Tile t : board.tiles()) {
            if (t.state() == StopState.HIDDEN) glyph(RouteBookIcons.fog(), t.u(), t.v(), t.size(), FOG_PX, 0x9AA0AC, 0.04);
            else icon(t);
        }
        for (RouteWallLayout.Label l : board.labels()) label(l);
        ChunkAttachment.of(this, level, corner);
    }

    @Override
    public boolean startWatching(ServerGamePacketListenerImpl handler) {
        return (!requirePack || PolymerResourcePackUtils.hasMainPack(handler.getPlayer())) && super.startWatching(handler);
    }

    private <T extends DisplayElement> T common(T e) {
        e.setViewRange(1.5f);
        e.setShadowRadius(0);
        e.setBrightness(FULL);
        return addElement(e);
    }

    /** A box of {@code state} from (u, v, z) to (u + w, v + h, z + d), in board units. */
    private void box(BlockState state, double u, double v, double z, double w, double h, double d) {
        BlockDisplayElement e = new BlockDisplayElement(state);
        e.setTranslation(new Vector3f((float) u, (float) v, (float) z));
        e.setScale(new Vector3f((float) w, (float) h, (float) d));
        e.setDisplaySize((float) Math.max(w, h) + 1, (float) Math.max(w, h) + 1);
        common(e);
    }

    /** The black board behind the map, back to the wall, and a frame of the tower's trim round it. */
    private void backing(double width, double height, Frame f) {
        double back = f.depth() + 0.02, bar = 0.22;
        box(Blocks.BLACK_CONCRETE.defaultBlockState(), -0.1, -0.1, -back, width + 0.2, height + 0.2, back - 0.005);
        box(f.trim(), -0.1 - bar, -0.1 - bar, -back, width + 0.2 + 2 * bar, bar, back + 0.06);              // bottom
        box(f.trim(), -0.1 - bar, height + 0.1, -back, width + 0.2 + 2 * bar, bar, back + 0.06);              // top
        box(f.trim(), -0.1 - bar, -0.1, -back, bar, height + 0.2, back + 0.06);                               // left
        box(f.trim(), width + 0.1, -0.1, -back, bar, height + 0.2, back + 0.06);                              // right
    }

    private void link(RouteWallLayout.Link l) {
        double du = l.u1() - l.u0(), dv = l.v1() - l.v0();
        double len = Math.hypot(du, dv);
        if (len < 0.05) return;
        float angle = (float) Math.atan2(dv, du);
        Quaternionf turn = new Quaternionf().rotateZ(angle);
        Vector3f start = new Vector3f(0, (float) (-l.width() / 2), 0);
        turn.transform(start);
        BlockDisplayElement e = new BlockDisplayElement(linkBlock(l.rgb()));
        e.setTranslation(new Vector3f((float) l.u0() + start.x, (float) l.v0() + start.y, 0.01f));
        e.setLeftRotation(turn);
        e.setScale(new Vector3f((float) len, (float) l.width(), 0.02f));
        e.setDisplaySize((float) len + 1, (float) len + 1);
        common(e);
    }

    static BlockState linkBlock(int rgb) {
        if (rgb == RouteWallLayout.WALKED) return Blocks.YELLOW_CONCRETE.defaultBlockState();
        if (rgb == RouteWallLayout.NEXT) return Blocks.LIME_CONCRETE.defaultBlockState();
        return Blocks.GRAY_CONCRETE.defaultBlockState();
    }

    /** A stop's 3D icon, a touch dimmer for the way the party came and dimmer still for the scouted rest, as the book tints them. */
    private void icon(RouteWallLayout.Tile t) {
        ItemDisplayElement e = new ItemDisplayElement(RouteIcons.stackFor(t.stop()));
        e.setModelTransformation(ItemDisplayContext.GUI);
        float scale = (float) (t.size() / ICON_SPAN);
        e.setScale(new Vector3f(scale, scale, scale));
        e.setTranslation(new Vector3f((float) t.u(), (float) t.v(), (float) (t.size() * ICON_OUT)));
        e.setDisplaySize(2, 2);
        common(e);
        e.setBrightness(brightness(t.state()));
    }

    static Brightness brightness(StopState state) {
        return switch (state) {
            case HERE, OPEN -> FULL;
            case TRAIL -> new Brightness(13, 13);
            default -> new Brightness(10, 10);
        };
    }

    /** A picture from the route book's font, {@code size} tall, centred at (u, v). */
    private void glyph(char c, double u, double v, double size, double px, int rgb, double z) {
        Component text = Component.literal(String.valueOf(c)).withStyle(Style.EMPTY.withFont(RouteBookIcons.FONT).withColor(TextColor.fromRgb(rgb)));
        double scale = size / (px * TEXT_PIXEL);
        flat(text, u, v - size / 2, z, scale, false);
    }

    private void label(RouteWallLayout.Label l) {
        Component text = Component.literal(l.text()).withStyle(Style.EMPTY.withFont(TEXT_FONT).withColor(TextColor.fromRgb(l.rgb())));
        double scale = l.height() / (CAP_PX * TEXT_PIXEL);
        flat(text, l.u(), l.v() - l.height() * 0.75, 0.03, scale, true);
    }

    /** Text standing on the board, facing out of it, its bottom centre at (u, v). */
    private void flat(Component text, double u, double v, double z, double scale, boolean shadow) {
        TextDisplayElement t = new TextDisplayElement(text);
        t.setBillboardMode(Display.BillboardConstraints.FIXED);
        t.setTextAlignment(Display.TextDisplay.Align.CENTER);
        t.setLineWidth(400);
        t.setBackground(0);
        t.setShadow(shadow);
        t.setScale(new Vector3f((float) scale, (float) scale, (float) scale));
        t.setTranslation(new Vector3f((float) u, (float) v, (float) z));
        t.setDisplaySize(4, 2);
        common(t);
    }
}
