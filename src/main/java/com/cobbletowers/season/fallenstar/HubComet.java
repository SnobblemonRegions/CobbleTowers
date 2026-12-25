package com.cobbletowers.season.fallenstar;

import eu.pb4.polymer.virtualentity.api.ElementHolder;
import eu.pb4.polymer.virtualentity.api.attachment.HolderAttachment;
import eu.pb4.polymer.virtualentity.api.elements.ItemDisplayElement;
import eu.pb4.polymer.virtualentity.api.elements.TextDisplayElement;
import java.util.Collection;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The comet over the hub, for one player. It hangs a fixed way off in a fixed direction and goes along with them, so it stands still in the sky
 * however they walk. One picture with star, glow and tail, so nothing in it can fight for the front. In weeks 7 and 8 the far beam hangs with it.
 */
final class HubComet extends Showpiece {

    /** Over the Observatory as seen from the warp pad: north west, high enough to clear the roofs. */
    private static final double TURN = Math.toRadians(-147), HEIGHT = Math.toRadians(40);
    private static final double BEAM_TURN = Math.toRadians(60), BEAM_HEIGHT = Math.toRadians(6);
    static final int STEP = 5;

    private final ServerPlayer player;
    private TextDisplayElement comet;
    private ItemDisplayElement beam;
    private CometLook look = CometLook.HIDDEN;
    private double far;
    private int ticks;

    HubComet(ServerPlayer player) {
        super(id -> id.equals(player.getUUID()));
        this.player = player;
        setAttachment(new Eyes(this, player, player.serverLevel()));
        startWatching(player.connection);
    }

    /**
     * Where the player's eyes are. Polymer's own ManualAttachment cannot be used: it attaches itself inside its constructor, and the holder then asks
     * for the position before the attachment knows it.
     */
    private record Eyes(ElementHolder holder, ServerPlayer player, ServerLevel level) implements HolderAttachment {
        @Override public Vec3 getPos() { return player.position().add(0, player.getEyeHeight(), 0); }
        @Override public ServerLevel getWorld() { return level; }
        @Override public void destroy() { if (holder.getAttachment() == this) holder.setAttachment(null); }
        @Override public void updateCurrentlyTracking(Collection<ServerGamePacketListenerImpl> players) {}
        @Override public void updateTracking(ServerGamePacketListenerImpl player) {}
    }

    boolean of(ServerPlayer p) {
        return p == player && p.serverLevel() == getAttachment().getWorld() && !p.hasDisconnected();
    }

    void show(CometLook want, boolean withBeam) {
        double d = CometLook.distance(Math.min(player.requestedViewDistance(), player.server.getPlayerList().getViewDistance()));
        if (want != look || d != far) {
            if (comet != null) removeElement(comet);
            comet = want == CometLook.HIDDEN ? null : glow(want.model(), TURN, HEIGHT, d, want.scale());
            if (beam != null) removeElement(beam);
            beam = null;
            look = want;
            far = d;
        }
        if (withBeam && beam == null) {
            beam = hang("beam", BEAM_TURN, BEAM_HEIGHT, d, 55);
            turn(beam, beamTurn(ticks));
            beam.setInterpolationDuration(20);
        } else if (!withBeam && beam != null) {
            removeElement(beam);
            beam = null;
        }
    }

    private ItemDisplayElement hang(String name, double turn, double height, double distance, float scale) {
        float size = (float) (scale * distance / 96);
        ItemDisplayElement e = new ItemDisplayElement(StarModels.item(name));
        e.setModelTransformation(net.minecraft.world.item.ItemDisplayContext.NONE);
        e.setScale(new Vector3f(size, size, size));
        turn(e, facing(turn, height));
        e.setBrightness(FULL);
        e.setViewRange(5f);
        e.setTeleportDuration(STEP);
        e.setOffset(away(turn, height, distance));
        return addElement(e);
    }

    /**
     * A picture of the season's sky font. An item display is shaded by the way it faces, so a picture that looks down at the player is drawn half dark
     * however bright it is set; a letter is not.
     */
    private TextDisplayElement glow(String name, double turn, double height, double distance, float scale) {
        TextDisplayElement e = picture(name, away(turn, height, distance), facing(turn, height), (float) (scale * distance / 96));
        e.setTeleportDuration(STEP);
        return e;
    }

    private static Vec3 away(double turn, double height, double distance) {
        return new Vec3(Math.sin(turn) * Math.cos(height), Math.sin(height), Math.cos(turn) * Math.cos(height)).scale(distance);
    }

    /** The turn that makes a picture out there look back at the player. */
    private static Quaternionf facing(double turn, double height) {
        return new Quaternionf().rotateY((float) (turn + Math.PI)).rotateX((float) height);
    }

    /** It stands behind the hub's wall like the light of a far tower and leans slowly from side to side, once a minute. */
    private static Quaternionf beamTurn(int ticks) {
        return facing(BEAM_TURN, BEAM_HEIGHT).rotateZ((float) (Math.PI / 2 + 0.45 * Math.sin(ticks / 1200.0 * Math.PI * 2)));
    }

    int count() {
        return getElements().size();
    }

    /** Every {@link #STEP} ticks. The beam sweeps slowly from side to side. */
    void go() {
        ticks += STEP;
        if (beam != null && ticks % 20 == 0) {
turn(beam, beamTurn(ticks));
            beam.startInterpolation();
        }
        tick();
    }
}
