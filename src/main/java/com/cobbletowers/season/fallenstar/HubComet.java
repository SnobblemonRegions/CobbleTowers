package com.cobbletowers.season.fallenstar;

import eu.pb4.polymer.virtualentity.api.elements.TextDisplayElement;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * The comet over the hub, for one player. It hangs a fixed way off in a fixed direction and goes along with them, so it stands still in the sky
 * however they walk. One picture with star, glow and tail, so nothing in it can fight for the front. In weeks 7 and 8 the far beam hangs with it.
 */
final class HubComet extends Showpiece {

    /** Over the Observatory as seen from the warp pad: north west, high enough to clear the roofs. */
    static final double TURN = Math.toRadians(-147), HEIGHT = Math.toRadians(40);
    private static final double BEAM_TURN = Math.toRadians(60), BEAM_HEIGHT = Math.toRadians(6);
    static final int STEP = 5;

    private final ServerPlayer player;
    private TextDisplayElement comet;
    private LightBeam beam;
    private CometLook look = CometLook.HIDDEN;
    private double far;
    private int ticks;

    HubComet(ServerPlayer player) {
        super(id -> id.equals(player.getUUID()));
        this.player = player;
        Eyes.open(this, player, null);
    }

    boolean of(ServerPlayer p) {
        return p == player && p.serverLevel() == getAttachment().getWorld() && !p.hasDisconnected();
    }

    void show(CometLook want, boolean withBeam) {
        double d = CometLook.distance(Math.min(player.requestedViewDistance(), player.server.getPlayerList().getViewDistance()));
        if (want != look || d != far) {
            if (comet != null) removeElement(comet);
            comet = want == CometLook.HIDDEN ? null : glow(want.model(), TURN, HEIGHT, d, want.scale());
            if (beam != null) beam.remove(this);
            beam = null;
            look = want;
            far = d;
        }
        if (withBeam && beam == null) {
            float size = (float) (d / 96);
            beam = new LightBeam(this, away(BEAM_TURN, BEAM_HEIGHT, d), 82 * size, 16 * size, false);
            beam.turn(beamTurn(ticks));
            beam.smooth(20);
            for (TextDisplayElement e : beam.sheets()) e.setTeleportDuration(STEP);
        } else if (!withBeam && beam != null) {
            beam.remove(this);
            beam = null;
        }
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

    static Vec3 away(double turn, double height, double distance) {
        return new Vec3(Math.sin(turn) * Math.cos(height), Math.sin(height), Math.cos(turn) * Math.cos(height)).scale(distance);
    }

    /** The turn that makes a picture out there look back at the player. */
    static Quaternionf facing(double turn, double height) {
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
            beam.turn(beamTurn(ticks));
            beam.go();
        }
        tick();
    }
}
