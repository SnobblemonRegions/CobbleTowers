package com.cobbletowers.hub;

import com.cobbletowers.lobby.LobbyService;
import eu.pb4.polymer.resourcepack.api.PolymerResourcePackUtils;
import eu.pb4.polymer.virtualentity.api.ElementHolder;
import eu.pb4.polymer.virtualentity.api.attachment.ChunkAttachment;
import eu.pb4.polymer.virtualentity.api.elements.BlockDisplayElement;
import eu.pb4.polymer.virtualentity.api.elements.ItemDisplayElement;
import eu.pb4.polymer.virtualentity.api.elements.TextDisplayElement;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.util.Brightness;
import net.minecraft.world.entity.Display;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * One player's hover over a Gate Altar and its boards (owner, 29 Nov 2026): only that player is shown it, so four members looking at
 * four parts never see each other's. What it draws for the part looked at:
 * <ul>
 *   <li>a choice plate: the plate lifted a little, with a white edge;</li>
 *   <li>a mode tile: the tile slid half out of the board, in a white frame; and when it is not the chosen mode, the rules board shows that
 *       mode's rules marked PREVIEW;</li>
 *   <li>the Threat runes: the rune one click would light, faint, in its colour, and the level it would set.</li>
 * </ul>
 * Nothing is saved; the altar makes one for each player looking at it and drops it when they go. Main thread only.
 */
final class GateHover extends ElementHolder {

    /** How far the looked-at tile slides out of the board, and where its frame stands (blocks out from the tiles' middle). */
    static final double TILE_OUT = 0.3, FRAME_OUT = 0.47, FRAME_SIZE = 1.08, FRAME_BAR = 0.05;
    /** How far a looked-at plate rises. */
    static final double PLATE_LIFT = 0.05;
    private static final Brightness GHOST = new Brightness(6, 6);

    private final GateAltar altar;
    private final UUID owner;
    private final Quaternionf turn;
    private final TextDisplayElement plate, plateEdge, ghostLabel, rulesTitle, rulesBody, rulesFoot;
    private final ItemDisplayElement tile, ghostRune;
    private final BlockDisplayElement[] frame = new BlockDisplayElement[4];
    private final BlockDisplayElement rulesCover;
    private GateAltar.Shown drawnFor;
    /** The mode tile whose rules the board previews for this player (-1 none), and that preview. */
    private int previewTile = -1;
    private GateAltar.Preview previewed;

    GateHover(GateAltar altar, UUID owner) {
        this.altar = altar;
        this.owner = owner;
        this.turn = altar.turn();
        plateEdge = text(GateAltar.PLATE_SCALE * 1.08f, 0);
        plate = text(GateAltar.PLATE_SCALE, 0);
        tile = item();
        for (int i = 0; i < 4; i++) frame[i] = slab();
        ghostRune = item();
        ghostRune.setBrightness(GHOST);
        ghostLabel = text(0.62f, 0);
        rulesCover = slab();
        rulesCover.setBrightness(new Brightness(4, 4));
        rulesTitle = text(1.0f, -90);
        rulesBody = text(GateAltar.RULES_SCALE, -90);
        rulesBody.setLineWidth(300);
        rulesFoot = text(0.5f, -90);
        ChunkAttachment.ofTicking(this, altar.level(), altar.base());
    }

    @Override
    public boolean startWatching(ServerGamePacketListenerImpl handler) {
        return handler.getPlayer().getUUID().equals(owner) && PolymerResourcePackUtils.hasMainPack(handler.getPlayer())
                && super.startWatching(handler);
    }

    /** Whether the altar has changed since this hover was drawn (a vote or a pick), so it is drawn again. */
    boolean stale(GateAltar.Shown now) {
        return now != drawnFor;
    }

    /** Draws the hover for {@code hit} (null: nothing looked at). */
    void show(GateAltar.Hit hit, GateAltar.Preview preview) {
        GateAltar.Shown shown = altar.shown();
        drawnFor = shown;
        GateAltar.Part part = hit == null ? null : hit.part();
        // the plate looked at
        boolean onPlate = shown != null && shown.ascends() && (part == GateAltar.Part.FIRST || part == GateAltar.Part.BEST);
        if (onPlate) {
            boolean best = part == GateAltar.Part.BEST;
            double x = best ? GateAltar.PLATE_X : -GateAltar.PLATE_X;
            at(plate, new Vec3(x, GateAltar.PLATE_Y + PLATE_LIFT, GateAltar.PLATE_Z + 0.06), 0);    // well clear of its edge, which is well clear of the plate below
            at(plateEdge, new Vec3(x, GateAltar.PLATE_Y + PLATE_LIFT - 0.03, GateAltar.PLATE_Z + 0.03), 0);
            GateAltar.dressPlate(plate, plateEdge, GateAltar.plateWords(best, shown.bestAsc()), true, shown.pickBest() == best, true);
        } else {
            GateAltar.dressPlate(plate, plateEdge, "", false, false, false);
        }
        // the tile looked at, and its rules when it is not the chosen mode
        AltarModels.Tiles t = AltarModels.layout().tiles();
        boolean onTile = part == GateAltar.Part.TILE && hit.tile() >= 0 && hit.tile() < t.modes().size();
        if (onTile) {
            double z = t.z().get(hit.tile()), y = t.y();
            tile.setItem(AltarModels.common("tile_" + t.modes().get(hit.tile())));
            place(tile, new Vec3(t.x() + TILE_OUT, y, z), 180);
            float s = 1.08f;
            tile.setScale(new Vector3f(s, s, s));
            double px = t.x() + FRAME_OUT, h = FRAME_SIZE, w = FRAME_SIZE, b = FRAME_BAR;
            box(frame[0], new Vec3(px - 0.01, y - h / 2 - b, z - w / 2 - b), new Vec3(0.02, b, w + 2 * b));
            box(frame[1], new Vec3(px - 0.01, y + h / 2, z - w / 2 - b), new Vec3(0.02, b, w + 2 * b));
            box(frame[2], new Vec3(px - 0.01, y - h / 2, z - w / 2 - b), new Vec3(0.02, h, b));
            box(frame[3], new Vec3(px - 0.01, y - h / 2, z + w / 2), new Vec3(0.02, h, b));
            for (BlockDisplayElement f : frame) f.setBlockState(Blocks.WHITE_CONCRETE.defaultBlockState());
        } else {
            tile.setItem(ItemStack.EMPTY);
            for (BlockDisplayElement f : frame) f.setBlockState(Blocks.AIR.defaultBlockState());
        }
        // the rules board stands across the path from the tiles: a preview stays while the player turns to read it (looking at the board,
        // or at nothing), and goes when they look at another part, look at the chosen tile, or the mode they previewed is chosen
        if (onTile) previewTile = shown != null && hit.tile() != shown.mode() ? hit.tile() : -1;
        else if (part != null && part != GateAltar.Part.RULES) previewTile = -1;
        if (shown != null && previewTile == shown.mode()) previewTile = -1;
        if (onTile && previewTile >= 0) previewed = preview;
        boolean rules = previewTile >= 0 && previewed != null;
        if (rules) {
            preview = previewed;
            double fx = -t.x() - 0.21;                                  // just proud of the rules board's own text
            box(rulesCover, new Vec3(fx - 0.005, 0.78, -2.75), new Vec3(0.01, 1.86, 5.5));
            rulesCover.setBlockState(Blocks.BLACK_CONCRETE.defaultBlockState());
            at(rulesTitle, new Vec3(fx - 0.01, 2.25, 0), -90);
            at(rulesBody, new Vec3(fx - 0.01, 1.5, 0), -90);
            at(rulesFoot, new Vec3(fx - 0.01, 0.98, 0), -90);
            rulesTitle.setText(preview.modeTitle());
            rulesBody.setText(preview.modeRules());
            rulesFoot.setText(GateAltar.lettered("Preview", GateAltar.WHITE));
        } else {
            rulesCover.setBlockState(Blocks.AIR.defaultBlockState());
            for (TextDisplayElement e : new TextDisplayElement[] {rulesTitle, rulesBody, rulesFoot}) e.setText(Component.empty());
        }
        // the Threat one click would set
        int next = part == GateAltar.Part.THREAT ? preview.nextThreat() : -1;
        if (next > 0) {
            ghostRune.setItem(AltarModels.common("rune_" + next));
            place(ghostRune, AltarModels.layout().runes().get(next - 1).add(0, 0.004, 0), 0);
        } else {
            ghostRune.setItem(ItemStack.EMPTY);
        }
        if (next >= 0) {
            int rgb = next == 0 ? GateAltar.DIM : GateAltar.RUNE_RGB[Math.min(next, GateAltar.RUNE_RGB.length - 1)];
            at(ghostLabel, new Vec3(0, 1.16, 1.1), 0);                    // low on the front edge, clear of the runes behind it
            ghostLabel.setText(GateAltar.lettered(next == 0 ? " No Threat " : " Threat " + LobbyService.threatNumeral(next) + " ", rgb));
            ghostLabel.setBackground(0xC00B0A12);
        } else {
            ghostLabel.setText(Component.empty());
            ghostLabel.setBackground(0);
        }
    }

    // ---- building ----------------------------------------------------------------------------------------------------------------

    private TextDisplayElement text(float scale, float face) {
        TextDisplayElement t = new TextDisplayElement(Component.empty());
        t.setBillboardMode(Display.BillboardConstraints.FIXED);
        t.setTextAlignment(Display.TextDisplay.Align.CENTER);
        t.setLineWidth(300);
        t.setBackground(0);
        t.setShadow(false);
        t.setBrightness(GateAltar.FULL);
        t.setViewRange(0.8f);
        t.setDisplaySize(6, 3);
        t.setScale(new Vector3f(scale, scale, scale));
        t.setLeftRotation(new Quaternionf(turn).rotateY((float) Math.toRadians(face)));
        return addElement(t);
    }

    private ItemDisplayElement item() {
        ItemDisplayElement e = new ItemDisplayElement(ItemStack.EMPTY);
        e.setModelTransformation(ItemDisplayContext.NONE);
        e.setViewRange(1.2f);
        e.setShadowRadius(0);
        e.setBrightness(GateAltar.FULL);
        e.setDisplaySize(20f, 6);
        return addElement(e);
    }

    private BlockDisplayElement slab() {
        BlockDisplayElement e = new BlockDisplayElement(Blocks.AIR.defaultBlockState());
        e.setViewRange(0.8f);
        e.setShadowRadius(0);
        e.setBrightness(GateAltar.FULL);
        e.setDisplaySize(20f, 6);
        e.setLeftRotation(new Quaternionf(turn));
        return addElement(e);
    }

    /** Text at {@code local} (the altar's frame), its face turned {@code face} degrees from the altar's front. */
    private void at(TextDisplayElement e, Vec3 local, float face) {
        e.setOffset(rotated(local));
        e.setLeftRotation(new Quaternionf(turn).rotateY((float) Math.toRadians(face)));
    }

    /** An item centred at {@code local}, turned {@code spin} degrees more than the altar. */
    private void place(ItemDisplayElement e, Vec3 local, float spin) {
        Vec3 w = rotated(local);
        e.setTranslation(new Vector3f((float) w.x, (float) w.y, (float) w.z));
        e.setLeftRotation(new Quaternionf(turn).rotateY((float) Math.toRadians(spin)));
    }

    /** A box from {@code corner}, {@code size} long, in the altar's frame. */
    private void box(BlockDisplayElement e, Vec3 corner, Vec3 size) {
        Vec3 w = rotated(corner);
        e.setTranslation(new Vector3f((float) w.x, (float) w.y, (float) w.z));
        e.setScale(new Vector3f((float) size.x, (float) size.y, (float) size.z));
    }

    private Vec3 rotated(Vec3 local) {
        Vector3f p = new Vector3f((float) local.x, (float) local.y, (float) local.z);
        turn.transform(p);
        return new Vec3(p.x, p.y, p.z);
    }
}
