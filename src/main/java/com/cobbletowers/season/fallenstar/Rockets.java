package com.cobbletowers.season.fallenstar;

import it.unimi.dsi.fastutil.ints.IntList;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.phys.Vec3;

/**
 * Fireworks that are only told to the players near them: the rocket is never put into the world, so it hurts nobody, hits nothing and is never saved.
 * The game's own rocket on the player's side flies, bursts and sounds as always.
 */
final class Rockets {

    /** The lamps' colours, by lamp, and gold. */
    private static final int[] COLOURS = {0x9AB8FF, 0xE8F8FF, 0xFF8A3A, 0xFFF0A8, 0xFFC83C, 0xB9A0FF};
    private static final int GOLD = 0xFFD75E, WHITE = 0xFFFBE8;
    private static final int MOST = 12;

    private final List<Flying> flying = new ArrayList<>();

    private record Flying(FireworkRocketEntity rocket, List<ServerPlayer> told, int burstAt) {}

    /** @param lamp 1 to 6 for its colour, 0 for gold */
    void launch(ServerLevel level, Vec3 from, int lamp, int fuse, int tick, Predicate<ServerPlayer> sees) {
        if (flying.size() >= MOST) return;
        List<ServerPlayer> told = level.players().stream().filter(p -> p.distanceToSqr(from) < 110 * 110 && sees.test(p)).toList();
        if (told.isEmpty()) return;
        RandomSource random = level.random;
        int colour = lamp == 0 ? GOLD : COLOURS[lamp - 1];
        FireworkExplosion.Shape shape = switch (random.nextInt(5)) {
            case 0, 1 -> FireworkExplosion.Shape.STAR;
            case 2 -> FireworkExplosion.Shape.BURST;
            default -> FireworkExplosion.Shape.LARGE_BALL;
        };
        ItemStack stack = new ItemStack(Items.FIREWORK_ROCKET);
        stack.set(DataComponents.FIREWORKS, new Fireworks(1, List.of(new FireworkExplosion(shape, IntList.of(colour, colour, WHITE), IntList.of(GOLD), random.nextBoolean(), false))));
        FireworkRocketEntity rocket = new FireworkRocketEntity(level, from.x, from.y, from.z, stack);
        var add = new ClientboundAddEntityPacket(rocket, 0, rocket.blockPosition());
        var data = new ClientboundSetEntityDataPacket(rocket.getId(), rocket.getEntityData().getNonDefaultValues());
        for (ServerPlayer p : told) {
            p.connection.send(add);
            p.connection.send(data);
        }
        flying.add(new Flying(rocket, told, tick + fuse));
    }

    void tick(int tick) {
        flying.removeIf(f -> {
            if (tick < f.burstAt) return false;
            var burst = new ClientboundEntityEventPacket(f.rocket, (byte) 17);
            var gone = new ClientboundRemoveEntitiesPacket(f.rocket.getId());
            for (ServerPlayer p : f.told) {
                if (p.hasDisconnected() || p.serverLevel() != f.rocket.level()) continue;
                p.connection.send(burst);
                p.connection.send(gone);
            }
            return true;
        });
    }

    boolean any() {
        return !flying.isEmpty();
    }

    /** Takes the ones in the air away without a burst. */
    void clear() {
        for (Flying f : flying) for (ServerPlayer p : f.told) if (!p.hasDisconnected()) p.connection.send(new ClientboundRemoveEntitiesPacket(f.rocket.getId()));
        flying.clear();
    }
}
