package com.cobbletowers.season.fallenstar;

import com.cobbletowers.battle.cobblemon.PartyStorage;
import eu.pb4.polymer.virtualentity.api.VirtualEntityUtils;
import eu.pb4.polymer.virtualentity.api.elements.ItemDisplayElement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The finale's second job: bits of star rain on the plaza, you pick one up and run it to a lamp. Every player has their own; nobody else sees them, and
 * nobody can take them away. One at a time, none in a battle. Nothing of it is an item or an entity of the world.
 */
final class Sparks {

    static final int STEP = 2;
    private static final int GOLD = 0xFFD75E;

    private final Map<UUID, Bag> bags = new HashMap<>();
    private ServerLevel level;
    private BlockPos corner;
    private List<double[]> places = List.of(), lamps = List.of();

    /** Once a second while a round runs: everybody in the hub who is not in a battle has sparks. */
    void show(ServerLevel in, BlockPos at, boolean observatory, List<ServerPlayer> here) {
        if (level != in || !at.equals(corner) || lamps.isEmpty()) {
            destroy();
            level = in;
            corner = at;
            HubPlan plan = HubPlan.load();
            places = plan.treats().sparks().stream().map(this::world).toList();
            // without the Observatory the lanterns at the four gates take them
            lamps = observatory ? plan.lamps().stream().map(l -> world(new double[] {l.core()[0] + 0.5, l.core()[1] - 2, l.core()[2] + 0.5})).toList()
                    : plan.lanterns().values().stream().map(l -> world(new double[] {l[0] + 0.5, l[1] - 4, l[2] + 0.5})).toList();
        }
        Set<UUID> stay = new HashSet<>();
        for (ServerPlayer p : here) {
            if (p.serverLevel() != level || p.isSpectator() || !p.isAlive() || PartyStorage.inBattle(p)) continue;
            stay.add(p.getUUID());
            Bag bag = bags.get(p.getUUID());
            if (bag != null && bag.player != p) {
                bag.destroy();
                bags.remove(p.getUUID());
            }
            bags.computeIfAbsent(p.getUUID(), id -> new Bag(p));
        }
        bags.entrySet().removeIf(e -> {
            if (stay.contains(e.getKey())) return false;
            e.getValue().destroy();
            return true;
        });
    }

    private double[] world(double[] p) {
        return new double[] {corner.getX() + p[0], corner.getY() + p[1], corner.getZ() + p[2]};
    }

    boolean any() {
        return !bags.isEmpty();
    }

    int count() {
        return bags.values().stream().mapToInt(b -> b.getElements().size()).sum();
    }

    /** Every {@link #STEP} ticks. */
    void tick(Predicate<UUID> calm) {
        for (Bag bag : List.copyOf(bags.values())) {
            if (bag.player.hasDisconnected() || bag.player.serverLevel() != level || PartyStorage.inBattle(bag.player)) {
                bags.remove(bag.player.getUUID());
                bag.destroy();
            } else {
                bag.go(calm.test(bag.player.getUUID()));
            }
        }
    }

    void destroy() {
        List<Bag> old = List.copyOf(bags.values());
        bags.clear();
        old.forEach(Bag::destroy);
    }

    /** One player's sparks: those that lie about, the one they carry, and the marks over the lamps while they carry it. */
    private final class Bag extends Showpiece {
        private final ServerPlayer player;
        private final Vec3 middle;
        private final Map<Integer, Lying> lying = new HashMap<>();
        private final List<ItemDisplayElement> marks = new ArrayList<>();
        private ItemDisplayElement carried;
        private int ticks, nextFall, offer;
        private float yaw = Float.NaN;

        private record Lying(ItemDisplayElement star, int since, float turn) {}

        Bag(ServerPlayer player) {
            super(id -> id.equals(player.getUUID()));
            this.player = player;
            this.middle = new Vec3(places.get(0)[0], places.get(0)[1], places.get(0)[2]);
            Eyes.open(this, player, middle);
        }

        private Vec3 from(double[] p) {
            return new Vec3(p[0] - middle.x, p[1] - middle.y, p[2] - middle.z);
        }

        void go(boolean calm) {
            ticks += STEP;
            if (lying.size() < SparkRules.LYING && ticks >= nextFall) {
                fall();
                nextFall = ticks + (lying.size() < SparkRules.LYING ? 12 : SparkRules.NEXT);
            }
            lying.forEach((place, l) -> move(l));
            if (carried == null) {
                for (var it = lying.entrySet().iterator(); it.hasNext();) {
                    var e = it.next();
                    if (ticks - e.getValue().since < SparkRules.FALL || !SparkRules.takes(places.get(e.getKey()), player.getX(), player.getY(), player.getZ())) continue;
                    removeElement(e.getValue().star);
                    it.remove();
                    nextFall = ticks + SparkRules.NEXT;
                    carry();
                    break;
                }
            } else {
                hold();
                if (ticks >= offer) {
                    int lamp = SparkRules.lamp(lamps, player.getX(), player.getY(), player.getZ());
                    if (lamp >= 0) give(lamps.get(lamp), calm);
                }
            }
            tick();
        }

        private void fall() {
            int i = SparkRules.next(places, lying.keySet(), player.getX(), player.getZ(), level.random::nextDouble);
            if (i < 0) return;
            float turn = level.random.nextFloat() * 6;
            ItemDisplayElement e = model("spark", from(places.get(i)).add(0, 0.75, 0), new Quaternionf().rotateY(turn), 0.8f, FULL);
            e.setTranslation(new Vector3f(3, 26, -2));
            e.setViewRange(3f);
            e.setGlowing(true);
            e.setGlowColorOverride(GOLD);
            lying.put(i, new Lying(e, ticks, turn));
        }

        /** Down in one go, then turning slowly on its place. */
        private void move(Lying l) {
            int age = ticks - l.since;
            if (age == STEP) {
                l.star.setInterpolationDuration(SparkRules.FALL - STEP * 2);
                l.star.setTranslation(new Vector3f(0, 0, 0));
                l.star.startInterpolation();
            } else if (age >= SparkRules.FALL && (age - SparkRules.FALL) % 20 == 0) {
                if (age == SparkRules.FALL) {
                    Vec3 at = middle.add(l.star.getOffset());
                    level.sendParticles(player, ParticleTypes.END_ROD, false, at.x, at.y, at.z, 4, 0.2, 0.1, 0.2, 0.03);
                }
                int n = (age - SparkRules.FALL) / 20 + 1;
                l.star.setInterpolationDuration(20);
                l.star.setTranslation(new Vector3f(0, n % 2 == 0 ? 0 : 0.14f, 0));
                turn(l.star, new Quaternionf().rotateY(l.turn + n * 1.1f));
                l.star.startInterpolation();
            }
        }

        private void carry() {
            carried = model("spark", Vec3.ZERO, new Quaternionf(), 0.36f, FULL);
            carried.ignorePositionUpdates();
            carried.setInterpolationDuration(STEP);
            yaw = Float.NaN;
            hold();
            VirtualEntityUtils.addVirtualPassenger(player, carried.getEntityId());
            for (double[] l : lamps) {
                ItemDisplayElement m = model("spark_goal", from(l).add(0, 6.6, 0), new Quaternionf(), 1.5f, FULL);
                m.setViewRange(3f);
                m.setGlowing(true);
                m.setGlowColorOverride(GOLD);
                m.setInterpolationDuration(20);
                marks.add(m);
            }
            player.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1f, 1.5f);
        }

        private void hold() {
            float now = player.getYRot();
            if (Float.isNaN(yaw) || Math.abs(now - yaw) > 0.5f) {
                yaw = now;
                double[] s = SparkRules.shoulder(now);
                carried.setTranslation(new Vector3f((float) s[0], (float) s[1], (float) s[2]));
                turn(carried, yaw(now));
                carried.startInterpolation();
            }
            if (ticks % 20 == 0) for (ItemDisplayElement m : marks) {
                m.setTranslation(new Vector3f(0, ticks % 40 == 0 ? 0 : -0.35f, 0));
                turn(m, new Quaternionf().rotateY(ticks / 20 * 1.2f));
                m.startInterpolation();
            }
        }

        private void give(double[] lamp, boolean calm) {
            if (!SeasonBridge.spark(player.getUUID())) {
                offer = ticks + SparkRules.AGAIN;           // too soon: keep it and try again
                return;
            }
            putDown();
            level.playSound(null, lamp[0], lamp[1] + 2, lamp[2], SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.35f, 1.7f);
            level.sendParticles(player, ParticleTypes.END_ROD, false, lamp[0], lamp[1] + 4.4, lamp[2], calm ? 4 : 18, 0.4, 0.5, 0.4, 0.06);
            // everybody sees a little of every spark that comes in
            for (ServerPlayer p : level.players()) {
                if (p != player && p.distanceToSqr(lamp[0], lamp[1], lamp[2]) < 24 * 24) {
                    level.sendParticles(p, ParticleTypes.END_ROD, false, lamp[0], lamp[1] + 4.4, lamp[2], 3, 0.3, 0.3, 0.3, 0.04);
                }
            }
        }

        private void putDown() {
            if (carried != null) {
                VirtualEntityUtils.removeVirtualPassenger(player, carried.getEntityId());
                removeElement(carried);
            }
            carried = null;
            marks.forEach(this::removeElement);
            marks.clear();
        }

        @Override
        public void destroy() {
            if (carried != null) VirtualEntityUtils.removeVirtualPassenger(player, carried.getEntityId());
            carried = null;
            super.destroy();
        }
    }
}
