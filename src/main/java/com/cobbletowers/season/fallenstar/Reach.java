package com.cobbletowers.season.fallenstar;

import java.util.List;
import java.util.function.BiFunction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Whether a player can really click a thing: what a client says about itself is not believed. */
final class Reach {

    /** What the game itself allows on top of a player's reach, for a slow connection. */
    private static final double SLACK = 3;

    private Reach() {}

    static boolean ok(ServerPlayer player, AABB box) {
        if (!player.isAlive() || player.isSpectator() || !player.canInteractWithEntity(box, SLACK)) return false;
        return seen(player.getEyePosition(), box, (from, to) -> {
            HitResult hit = player.serverLevel().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            return hit.getType() == HitResult.Type.MISS ? null : hit.getLocation();
        });
    }

    /** @param wall the first point where a line meets a block, or null. The thing's own blocks (a lamp's glass) do not hide it. */
    static boolean seen(Vec3 eye, AABB box, BiFunction<Vec3, Vec3, Vec3> wall) {
        AABB near = box.inflate(0.1);
        if (near.contains(eye)) return true;
        Vec3 c = box.getCenter();
        for (Vec3 to : List.of(nearest(eye, box), c, new Vec3(c.x, Math.clamp(eye.y, box.minY, box.maxY), c.z), new Vec3(c.x, box.maxY, c.z), new Vec3(c.x, box.minY, c.z))) {
            Vec3 hit = wall.apply(eye, to);
            if (hit == null || near.contains(hit)) return true;
        }
        return false;
    }

    private static Vec3 nearest(Vec3 eye, AABB b) {
        return new Vec3(Math.clamp(eye.x, b.minX, b.maxX), Math.clamp(eye.y, b.minY, b.maxY), Math.clamp(eye.z, b.minZ, b.maxZ));
    }
}
