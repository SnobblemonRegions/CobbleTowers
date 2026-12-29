package com.cobbletowers.season.fallenstar;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * The telescope in the hall can be clicked at its eyepiece, at the tube over it and at its foot, and has its name over the foot: {@link TelescopePlan}.
 */
final class Telescope extends Showpiece {

    Telescope(ServerLevel level, BlockPos corner) {
        super(id -> true);
        Vec3 home = TelescopePlan.LABEL;
        for (TelescopePlan.Box b : TelescopePlan.BOXES) click(new Vec3(b.x(), b.y(), b.z()).subtract(home), b.wide(), b.high(), SeasonBridge::telescope);
        sign("Telescope", 0xFFE08A, Vec3.ZERO, new Quaternionf(), 1f).setBillboardMode(Display.BillboardConstraints.VERTICAL);
        attach(level, home.add(corner.getX(), corner.getY(), corner.getZ()));
    }
}
