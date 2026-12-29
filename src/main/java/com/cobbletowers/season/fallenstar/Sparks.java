package com.cobbletowers.season.fallenstar;

import com.cobbletowers.battle.cobblemon.PartyStorage;
import eu.pb4.polymer.virtualentity.api.elements.TextDisplayElement;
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
import net.minecraft.world.entity.Display;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The finale's second job: bits of star rain on the plaza, you pick one up and run it to a lamp. Every player has their own; nobody else sees them, and
 * nobody can take them away. One at a time, none in a battle. Nothing of it is an item or an entity of the world.
 */
final class Sparks {

    static final int STEP = 2;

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
        private final List<TextDisplayElement> marks = new ArrayList<>();
        private Carried carried;
        private int ticks, nextFall, offer;

        /** @param beam a thin ray over it, so that it is found across the plaza */
        private record Lying(TextDisplayElement star, TextDisplayElement beam, int since) {}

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
                    removeElement(e.getValue().beam);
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
            Vec3 at = from(places.get(i)).add(0, 0.8, 0);
            TextDisplayElement beam = picture("ray", at.add(0, 3.2, 0), new Quaternionf().rotateZ((float) (Math.PI / 2)), 7, 0.7f);
            beam.setBillboardMode(Display.BillboardConstraints.VERTICAL);
            beam.setTextOpacity(opacity(0));
            TextDisplayElement e = upright("spark", at, 1.6f, 1.6f);
            e.setTranslation(new Vector3f(0, 26, 0));
            lying.put(i, new Lying(e, beam, ticks));
        }

        /** Down in one go, then rocking softly on its place. */
        private void move(Lying l) {
            int age = ticks - l.since;
            if (age == STEP) {
                l.star.setInterpolationDuration(SparkRules.FALL - STEP * 2);
                l.star.setTranslation(new Vector3f(0, 0, 0));
                l.star.startInterpolation();
            } else if (age >= SparkRules.FALL && (age - SparkRules.FALL) % 20 == 0) {
                if (age == SparkRules.FALL) {
                    l.beam.setInterpolationDuration(10);
                    l.beam.setTextOpacity((byte) 170);
                    l.beam.startInterpolation();
                    Vec3 at = middle.add(l.star.getOffset());
                    level.sendParticles(player, ParticleTypes.END_ROD, false, at.x, at.y, at.z, 4, 0.2, 0.1, 0.2, 0.03);
                }
                int n = (age - SparkRules.FALL) / 20 + 1;
                l.star.setInterpolationDuration(20);
                l.star.setTranslation(new Vector3f(0, n % 2 == 0 ? 0 : 0.14f, 0));
                l.star.setLeftRotation(new Quaternionf().rotateZ(n % 2 == 0 ? 0.12f : -0.12f));
                l.star.startInterpolation();
            }
        }

        private void carry() {
            carried = new Carried(player);
            for (double[] l : lamps) {
                TextDisplayElement m = upright("arrow", from(l).add(0, 6.6, 0), 1.1f, 1.4f);
                m.setSeeThrough(true);                        // the lamps stand in a hall; the way there shows through its walls
                m.setInterpolationDuration(20);
                marks.add(m);
            }
            player.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1f, 1.5f);
        }

        private void hold() {
            carried.go();
            if (ticks % 20 == 0) for (TextDisplayElement m : marks) {
                m.setTranslation(new Vector3f(0, ticks % 40 == 0 ? 0 : -0.35f, 0));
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
            if (carried != null) carried.destroy();
            carried = null;
            marks.forEach(this::removeElement);
            marks.clear();
        }

        @Override
        public void destroy() {
            if (carried != null) carried.destroy();
            carried = null;
            super.destroy();
        }
    }

    /**
     * The spark a player carries. It cannot ride on them: Polymer tells the passengers of a player to everybody but that player. So it goes along with
     * their eyes, and only its place there is sent. The turn costs nothing: its translation counts from the camera of its only viewer, to the right, a
     * little down and ahead, so it always floats beside the crosshair and never on it.
     */
    private static final class Carried extends Showpiece {
        private static final int GLIDE = 3;
        private final ServerPlayer player;
        private final TextDisplayElement star;
        private Vec3 last, speed = Vec3.ZERO, ahead = Vec3.ZERO;

        Carried(ServerPlayer player) {
            super(id -> id.equals(player.getUUID()));
            this.player = player;
            last = player.position();
            star = picture("spark", Vec3.ZERO, new Quaternionf(), 0.6f);
            star.setBillboardMode(Display.BillboardConstraints.CENTER);
            star.setTranslation(new Vector3f(0.65f, -0.4f, -1.3f));
            star.setSeeThrough(true);                         // with the back to a wall it would stand in it
            star.setTeleportDuration(GLIDE);
            Eyes.open(this, player, null);
        }

        /** Every {@link #STEP} ticks. What the server knows is old by the time it is drawn, so whoever runs has it sent a little ahead of them. */
        void go() {
            Vec3 now = player.position();
            speed = SparkRules.speed(speed, now.subtract(last).scale(1.0 / STEP));
            last = now;
            Vec3 want = speed.scale(SparkRules.lead(STEP + GLIDE, player.connection.latency()));
            if (want.distanceToSqr(ahead) > 0.0025 || want.lengthSqr() == 0 && ahead.lengthSqr() > 0) star.setOffset(ahead = want);
            tick();
        }
    }
}
