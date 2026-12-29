package com.cobbletowers.season.fallenstar;

import eu.pb4.polymer.virtualentity.api.elements.ItemDisplayElement;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Tamsin at her place in the hall: she breathes, turns her head to whoever comes near, and talks when she is clicked. */
final class Tamsin extends Showpiece {

    private static final float SIZE = 30f / 32f;
    private static final int STEP = 10;
    private static final double NEAR = 7;

    private final ServerLevel level;
    private final Vec3 at;
    private final float yaw;
    private final ItemDisplayElement head, right, left;
    private int ticks;
    private float look;

    Tamsin(ServerLevel level, Vec3 at, float yaw) {
        super(id -> true);
        this.level = level;
        this.at = at;
        this.yaw = yaw;
        Quaternionf turn = yaw(yaw);
        model("tamsin_body", new Vec3(0, 12 / 16.0 * SIZE, 0), turn, SIZE, INDOORS);
        head = model("tamsin_head", new Vec3(0, 24 / 16.0 * SIZE, 0), turn, SIZE, INDOORS);
        right = arm("tamsin_arm_right", -6);
        left = arm("tamsin_arm_left", 6);
        for (ItemDisplayElement e : List.of(head, right, left)) e.setInterpolationDuration(STEP);
        pose();
        sign("Tamsin", 0xFFE08A, new Vec3(0, 2.1, 0), new Quaternionf(), 1f).setBillboardMode(Display.BillboardConstraints.VERTICAL);
        click(Vec3.ZERO, 0.9f, 2f, SeasonBridge::tamsin);
        attach(level, at);
    }

    private ItemDisplayElement arm(String name, double side) {
        double a = Math.toRadians(-yaw);
        return model(name, new Vec3(Math.cos(a) * side / 16 * SIZE, 22 / 16.0 * SIZE, -Math.sin(a) * side / 16 * SIZE), yaw(yaw), SIZE, INDOORS);
    }

    @Override
    protected void onTick() {
        if (++ticks % STEP != 0 || getWatchingPlayers().isEmpty()) return;
        pose();
        for (ItemDisplayElement e : List.of(head, right, left)) e.startInterpolationIfDirty();
    }

    private void pose() {
        ServerPlayer near = null;
        double best = NEAR * NEAR;
        for (ServerPlayer p : level.players()) {
            double d = p.distanceToSqr(at);
            if (d < best && !p.isSpectator()) {
                best = d;
                near = p;
            }
        }
        float want = 0;
        if (near != null) {
            float to = (float) Math.toDegrees(Math.atan2(-(near.getX() - at.x), near.getZ() - at.z));
            want = net.minecraft.util.Mth.wrapDegrees(to - yaw);
            want = Math.abs(want) > 100 ? 0 : Math.clamp(want, -55f, 55f);
        }
        look += Math.clamp(want - look, -30f, 30f);
        double breath = Math.sin(ticks / 40.0 * Math.PI);
        turn(head, yaw(yaw + look).rotateX((float) (0.04 + 0.03 * breath)));
        turn(right, yaw(yaw).rotateX((float) Math.toRadians(-30 + 2 * breath)));
        turn(left, yaw(yaw).rotateX((float) Math.toRadians(-14 - 2 * breath)));
    }
}
