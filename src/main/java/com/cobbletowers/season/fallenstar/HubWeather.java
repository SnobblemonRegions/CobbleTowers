package com.cobbletowers.season.fallenstar;

import eu.pb4.polymer.virtualentity.api.elements.ItemDisplayElement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** The weekly looks: mushrooms that glow, frost and icicles, the clock on the turret, and what drifts through the air. Displays and particles only. */
final class HubWeather {

    private static final int CLOCK_STEP = 40;

    private final List<Placed> standing = new ArrayList<>();

    private record Placed(Kind kind, Vec3 at, Showpiece piece) {}

    private enum Kind { MUSHROOM, FROST, CLOCK }

    /** @param looks what a player sees; pieces whose chunk is not loaded are added on a later call */
    void show(ServerLevel level, BlockPos corner, boolean building, HubLooks looks, Function<UUID, HubLooks> own, boolean review) {
        standing.removeIf(p -> {
            boolean wanted = switch (p.kind) {
                case MUSHROOM -> looks.mushrooms();
                case FROST -> looks.frost();
                case CLOCK -> looks.clock() && building;
            };
            if (wanted && !p.piece.lost()) return false;
            p.piece.destroy();
            return true;
        });
        HubPlan plan = HubPlan.load();
        if (looks.mushrooms()) for (HubPlan.Piece p : plan.mushrooms()) stand(level, corner, p, Kind.MUSHROOM, Showpiece.FULL, id -> true);
        if (looks.frost()) {
            for (HubPlan.Piece p : plan.drifts()) stand(level, corner, p, Kind.FROST, Showpiece.OUTDOORS, id -> own.apply(id).frost());
            if (building) for (HubPlan.Piece p : plan.icicles()) stand(level, corner, p, Kind.FROST, Showpiece.OUTDOORS, id -> own.apply(id).frost());
        }
        if (looks.clock() && building) {
            Vec3 at = place(corner, plan.clock());
            if (free(at) && level.isLoaded(BlockPos.containing(at))) standing.add(new Placed(Kind.CLOCK, at, new Clock(level, at, plan.clockYaw())));
        }
        if (review) for (Placed p : standing) if (p.kind == Kind.FROST) p.piece.review();
    }

    private void stand(ServerLevel level, BlockPos corner, HubPlan.Piece p, Kind kind, net.minecraft.util.Brightness light, java.util.function.Predicate<UUID> sees) {
        Vec3 at = place(corner, p.at());
        if (!free(at) || !level.isLoaded(BlockPos.containing(at))) return;
        Showpiece piece = new Showpiece(sees);
        piece.model(p.model(), Vec3.ZERO, new Quaternionf().rotateY((float) Math.toRadians(p.turn())), p.scale(), light);
        piece.attach(level, at);
        standing.add(new Placed(kind, at, piece));
    }

    private boolean free(Vec3 at) {
        return standing.stream().noneMatch(p -> p.at.equals(at));
    }

    private static Vec3 place(BlockPos corner, double[] p) {
        return new Vec3(corner.getX() + p[0], corner.getY() + p[1], corner.getZ() + p[2]);
    }

    int count() {
        return standing.stream().mapToInt(p -> p.piece.getElements().size()).sum();
    }

    void destroy() {
        standing.forEach(p -> p.piece.destroy());
        standing.clear();
    }

    /** Called twice a second for each player in the hub: a few flakes, sparks or wisps near them, under the open sky, sent to them alone. */
    static void air(ServerPlayer player, HubLooks looks, boolean calm) {
        if (calm) return;
        if (looks.frost()) drift(player, ParticleTypes.SNOWFLAKE, 7, 12, 5, 9, 0.02);
        if (looks.embers()) drift(player, ParticleTypes.SMALL_FLAME, 3, 14, 0.5, 5, 0.012);
        if (looks.fog()) drift(player, ParticleTypes.CLOUD, 4, 16, 0.2, 1.2, 0.006);
    }

    private static void drift(ServerPlayer player, ParticleOptions what, int count, double wide, double low, double high, double speed) {
        ServerLevel level = player.serverLevel();
        RandomSource random = level.random;
        for (int i = 0; i < count; i++) {
            double x = player.getX() + (random.nextDouble() * 2 - 1) * wide, z = player.getZ() + (random.nextDouble() * 2 - 1) * wide;
            double y = player.getY() + low + random.nextDouble() * (high - low);
            BlockPos at = BlockPos.containing(x, y, z);
            if (!level.isLoaded(at) || !level.canSeeSky(at) || !level.getBlockState(at).isAir()) continue;
            level.sendParticles(player, what, false, x, y, z, 1, 0, 0, 0, speed);
        }
    }

    /** From week 9 the clock on the turret runs backwards: a round of the long hand in two minutes, smoothly. */
    private static final class Clock extends Showpiece {
        private static final float SCALE = 1.6f;
        private final Quaternionf turn;
        private final ItemDisplayElement minute, hour;
        private int ticks;

        Clock(ServerLevel level, Vec3 at, float facing) {
            super(id -> true);
            turn = yaw(facing);
            model("clock_dial", Vec3.ZERO, turn, SCALE, OUTDOORS);
            minute = model("clock_minute", Vec3.ZERO, turn, SCALE, OUTDOORS);
            hour = model("clock_hour", Vec3.ZERO, turn, SCALE, OUTDOORS);
            minute.setInterpolationDuration(CLOCK_STEP);
            hour.setInterpolationDuration(CLOCK_STEP);
            hands();
            attach(level, at);
        }

        /** Seen from the front a clock runs to negative turns; this one turns the other way. */
        private void hands() {
            double long_ = ticks / 2400.0 * Math.PI * 2;
            turn(minute, new Quaternionf(turn).rotateZ((float) long_));
            turn(hour, new Quaternionf(turn).rotateZ((float) (long_ / 12 - 0.9)));
        }

        @Override
        protected void onTick() {
            if (++ticks % CLOCK_STEP != 0) return;
            hands();
            minute.startInterpolation();
            hour.startInterpolation();
        }
    }
}
