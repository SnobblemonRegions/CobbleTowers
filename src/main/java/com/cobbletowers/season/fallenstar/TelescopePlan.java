package com.cobbletowers.season.fallenstar;

import java.util.List;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Where the telescope is clicked. A click goes to what the crosshair meets first, so each box stands a little out of the blocks it is for. */
final class TelescopePlan {

    /** One place to click, in the hub's own blocks: the middle of its floor, how wide and how high. */
    record Box(double x, double y, double z, float wide, float high) {
        AABB area() {
            return new AABB(x - wide / 2, y, z - wide / 2, x + wide / 2, y + high, z + wide / 2);
        }
    }

    /** The eyepiece, the tube over it (low enough for an arm's reach), and three for the foot, which stands across the blocks. */
    static final List<Box> BOXES = List.of(new Box(71, 50.6, 66, 2.4f, 2.5f), new Box(69.5, 52.2, 67.5, 3.2f, 2.85f),
            new Box(71.9, 48, 62.9, 2, 1.15f), new Box(71.5, 48, 63.5, 1.2f, 1.15f), new Box(73.5, 48, 64.5, 3.2f, 1.15f));
    /** Over the foot and under the tube, where nothing hides it from any side. */
    static final Vec3 LABEL = new Vec3(73, 50.2, 64);

    private TelescopePlan() {}
}
