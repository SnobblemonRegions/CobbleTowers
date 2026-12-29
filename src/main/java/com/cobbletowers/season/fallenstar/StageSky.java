package com.cobbletowers.season.fallenstar;

import eu.pb4.polymer.virtualentity.api.elements.TextDisplayElement;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The finale's sky for one player: the star, the Keepers round it, their beams. Letters of the sky font that go along with the player, like the comet.
 * Pictures write their soft edges into the depth of the scene, so they are made from far to near: first the star, which stays one display and only
 * changes its picture, then the Keepers, then beams and points.
 */
final class StageSky extends Showpiece {

    static final int STEP = 5;
    private static final double KEEPERS = 0.93, FRONT = 0.88;

    final ServerPlayer player;
    private final Map<String, Shown> shown = new HashMap<>();
    private int ticks;

    private static final class Shown {
        TextDisplayElement display;
        String picture = "";
        Vec3 offset = Vec3.ZERO;
        double width, height, roll, alpha = -1;
        Quaternionf turn = new Quaternionf();
    }

    StageSky(ServerPlayer player) {
        super(id -> id.equals(player.getUUID()));
        this.player = player;
        Eyes.open(this, player, null);
    }

    boolean of(ServerPlayer p) {
        return p == player && !p.hasDisconnected() && p.serverLevel() == getAttachment().getWorld();
    }

    int count() {
        return getElements().size();
    }

    /** Every {@link #STEP} ticks. @param over where over the Observatory the real star waits, or null; @param calm no trembling and no breathing */
    void go(StagePlan.Sky sky, double bar, boolean falling, Vec3 over, float overSize, boolean calm) {
        ticks += STEP;
        double far = CometLook.distance(Math.min(player.requestedViewDistance(), player.server.getPlayerList().getViewDistance()));
        Set<String> now = new HashSet<>();
        StagePlan.Star s = sky.star();
        if (s != null) {
            double turn = s.turn(), height = s.height(), size = s.size();
            if (sky.homing() > 0 && over != null) {
                Vec3 to = over.subtract(getAttachment().getPos());
                double flat = Math.hypot(to.x, to.z), t = sky.homing();
                double toTurn = Math.toDegrees(Math.atan2(to.x, to.z));
                turn += t * wrap(toTurn - turn);
                height = StagePlan.mix(height, Math.toDegrees(Math.atan2(to.y, flat)), t);
                size = StagePlan.mix(size, overSize / StagePlan.STAR_IN_PICTURE * 96 / Math.max(8, to.length()), t);
            }
            if (falling && !calm) {                           // it is fast, and shakes until it has been slowed
                turn += Math.sin(ticks * 1.9) * 0.35 * bar;
                height += Math.cos(ticks * 2.6) * 0.3 * bar;
            }
            put(now, "star", s.picture(), turn, height, size, size, s.roll(), s.alpha(), far);
        }
        for (StagePlan.Keeper k : sky.keepers()) {
            double breath = calm ? 1 : 1 + 0.018 * Math.sin(ticks / 20.0 * 0.9 + k.n() * 1.3);
            put(now, "keeper" + k.n(), "keeper_" + k.n(), k.turn(), k.height(), k.size() * breath, k.size() * breath, k.roll(), k.alpha(), far * KEEPERS);
        }
        for (StagePlan.Ray r : sky.rays()) put(now, "ray" + r.n(), "ray", r.turn(), r.height(), r.length(), 7, r.roll(), r.alpha(), far * FRONT);
        for (StagePlan.Point p : sky.points()) {
            put(now, "point" + p.n(), "star_point_" + p.n(), p.turn(), p.height(), 48, 48, p.roll(), p.alpha(), far * FRONT);
        }
        shown.entrySet().removeIf(e -> {
            if (now.contains(e.getKey())) return false;
            removeElement(e.getValue().display);
            return true;
        });
        tick();
    }

    private static double wrap(double degrees) {
        return degrees - 360 * Math.rint(degrees / 360);
    }

    /** Draws or moves one picture. Only what changed is sent, and a change is drawn out over the step. */
    private void put(Set<String> now, String key, String picture, double turn, double height, double width, double high, double roll, double alpha, double far) {
        now.add(key);
        double t = Math.toRadians(turn), h = Math.toRadians(height), scale = far / 96;
        Vec3 offset = HubComet.away(t, h, far);
        Quaternionf facing = HubComet.facing(t, h).rotateZ((float) Math.toRadians(roll));
        Shown s = shown.get(key);
        if (s == null) {
            shown.put(key, s = new Shown());
            s.display = picture(picture, offset, facing, (float) (width * scale), (float) (high * scale));
            if (key.startsWith("ray")) s.display.setText(StarModels.letter(picture, StarModels.HUES[key.charAt(3) - '1']));
            s.display.setTextOpacity(opacity(alpha));
            s.display.setTeleportDuration(STEP);
            s.display.setInterpolationDuration(STEP);
            s.picture = picture;
        } else {
            if (!picture.equals(s.picture)) s.display.setText(StarModels.letter(s.picture = picture));
            if (s.offset.distanceToSqr(offset) > 0.0004) s.display.setOffset(s.offset = offset);
            else offset = s.offset;
            boolean moved = Math.abs(width * scale - s.width) > 0.01 || Math.abs(high * scale - s.height) > 0.01 || Math.abs(facing.dot(s.turn)) < 0.9999999f || opacity(alpha) != opacity(s.alpha);
            if (moved) {
                int[] dots = StarModels.dots(picture);
                s.display.setScale(new Vector3f((float) (width * scale * 40 / dots[0]), (float) (high * scale * 40 / dots[1]), 1));
                s.display.setLeftRotation(facing);
                s.display.setTextOpacity(opacity(alpha));
                s.display.startInterpolation();
            } else {
                return;
            }
        }
        s.offset = offset;
        s.width = width * scale;
        s.height = high * scale;
        s.turn = facing;
        s.alpha = alpha;
    }
}
