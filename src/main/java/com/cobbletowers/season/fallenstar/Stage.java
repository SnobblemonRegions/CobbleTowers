package com.cobbletowers.season.fallenstar;

import com.cobbletowers.TowerLog;
import eu.pb4.polymer.virtualentity.api.elements.TextDisplayElement;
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
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The finale in the hub. AscensionLib runs the show; this only draws the beat it names: lights out, the star and the Keepers in each player's sky, paper
 * lanterns, the ending, fireworks. Everything is told to the players and nothing is put into the world, so a stop or a crash leaves nothing behind.
 */
final class Stage {

    private static final int OPEN_A_TICK = 6;

    private final ServerLevel level;
    private final BlockPos corner;
    private final StageProps props;
    private final HubDimmer dimmer;
    private final Rockets rockets = new Rockets();
    private final Map<UUID, StageSky> skies = new HashMap<>();
    private final Map<UUID, OwnShard> gifts = new HashMap<>();
    private List<ServerPlayer> here = List.of();
    private Predicate<UUID> calm = id -> false;
    private FinaleShow show = FinaleShow.NONE;
    private boolean observatory;
    private double depth = -1;
    private int nextRocket, rocket;
    private Set<Integer> heard = new HashSet<>();
    private long ticks, spent, longest;

    Stage(ServerLevel level, BlockPos corner, AABB hub) {
        this.level = level;
        this.corner = corner;
        this.props = new StageProps(level, corner);
        double[] c = HubPlan.load().centre();
        this.dimmer = new HubDimmer(level, hub, HubWeather.place(corner, new double[] {c[0] + 0.5, c[1], c[2] + 0.5}));
    }

    boolean of(ServerLevel other, BlockPos at) {
        return level == other && corner.equals(at);
    }

    /** Once a second, and as soon as the season says that the beat changed. */
    void show(FinaleShow now, boolean observatoryStands, List<ServerPlayer> people, Predicate<UUID> calmly) {
        here = people.stream().filter(p -> p.serverLevel() == level).toList();
        calm = calmly;
        observatory = observatoryStands;
        dimmer.show(StagePlan.lights(now), here);
        Set<UUID> ids = new HashSet<>();
        here.forEach(p -> ids.add(p.getUUID()));
        gifts.entrySet().removeIf(e -> {
            if (ids.contains(e.getKey()) && !e.getValue().lostTo(level)) return false;
            e.getValue().destroy();
            return true;
        });
        long at = System.currentTimeMillis();
        if (StagePlan.ownShard(now, at)) {
            for (ServerPlayer p : here) gifts.computeIfAbsent(p.getUUID(), id -> new OwnShard(p));
        } else if (!gifts.isEmpty()) {
            gifts.values().forEach(OwnShard::destroy);
            gifts.clear();
        }
        beat(now);
    }

    private void beat(FinaleShow now) {
        boolean newer = now.newer(show);
        FinaleShow.Beat before = show.beat();
        show = now;
        if (!newer) return;
        heard = new HashSet<>();
        nextRocket = 0;
        if (before == FinaleShow.Beat.NONE && show.part(System.currentTimeMillis()) > 0.3) return;     // came back in the middle: no late sounds
        switch (show.beat()) {
            case GATHER -> sound(SoundEvents.BEACON_DEACTIVATE, 0.9f, 0.6f);
            case ROUND -> {
                if (show.round() == 1) sound(SoundEvents.WIND_CHARGE_BURST.value(), 1f, 0.5f);
            }
            case PARTY -> sound(SoundEvents.BEACON_ACTIVATE, 0.9f, 1.1f);
            default -> { }
        }
    }

    private void sound(SoundEvent what, float loud, float pitch) {
        for (ServerPlayer p : here) if (!p.hasDisconnected()) p.playNotifySound(what, SoundSource.AMBIENT, loud, pitch);
    }

    /** Every tick. */
    void tick(FinaleShow latest, int tick) {
        long began = System.nanoTime();
        try {
            if (latest.on()) beat(latest);
            draw(tick);
        } finally {
            long took = System.nanoTime() - began;
            ticks++;
            spent += took;
            longest = Math.max(longest, took);
        }
    }

    private void draw(int tick) {
        long now = System.currentTimeMillis();
        dimmer.tick();
        if (tick % 10 == 0) props.show(show, now, observatory);
        props.go(show, now, tick);
        if (tick % StageSky.STEP == 0) dive(now);
        skies(tick, now);
        for (OwnShard g : gifts.values()) g.tick();
        moments(tick, now);
        rockets.tick(tick);
        if (show.beat() == FinaleShow.Beat.PARTY && tick >= nextRocket) {
            nextRocket = tick + StagePlan.rocketEvery(now);
            List<double[]> places = HubPlan.load().treats().paper();
            double[] from = places.get(level.random.nextInt(places.size()));
            boolean third = ++rocket % 3 == 0;                // calm players see one in three
            rockets.launch(level, HubWeather.place(corner, from).add(0, 9, 0), rocket % 7, 22 + level.random.nextInt(12), tick, p -> third || !calm.test(p.getUUID()));
        }
    }

    /** The star goes to its depth without a jump, however the bar falls. */
    private void dive(long now) {
        double want = StagePlan.depth(show, now), most = show.beat() == FinaleShow.Beat.ROUND ? 0.006 : 0.05;
        depth = depth < 0 ? want : depth + Math.clamp(want - depth, -most, most);
    }

    private void skies(int tick, long now) {
        skies.values().removeIf(s -> {
            if (show.dark() && s.of(s.player) && here.contains(s.player)) return false;
            s.destroy();
            return true;
        });
        if (!show.dark()) return;
        int opened = 0;
        for (ServerPlayer p : here) {
            if (p.hasDisconnected() || p.serverLevel() != level || skies.containsKey(p.getUUID())) continue;
            if (opened++ >= OPEN_A_TICK) break;
            skies.put(p.getUUID(), new StageSky(p));
        }
        StagePlan.Sky sky = null;
        for (StageSky s : skies.values()) {
            if ((tick + s.player.getId()) % StageSky.STEP != 0) continue;       // a fifth of the people each tick
            if (sky == null) sky = StagePlan.sky(show, now, Math.max(0, depth));
            s.go(sky, show.bar(), show.beat() == FinaleShow.Beat.ROUND, observatory ? props.over() : null, StageProps.HOME_WIDE, calm.test(s.player.getUUID()));
        }
    }

    /** Small things at their moment: a low note for each Keeper, gold in the air when the star has opened, the lamps' sparks when it is home. */
    private void moments(int tick, long now) {
        double p = show.part(now);
        if (show.beat() == FinaleShow.Beat.KEEPERS) {
            List<Integer> guests = StagePlan.guests(show);
            for (int i = 0; i < guests.size(); i++) {
                if (p >= (double) i / guests.size() && p < (i + 0.5) / guests.size() && heard.add(i)) sound(SoundEvents.BEACON_POWER_SELECT, 0.8f, 0.5f + i * 0.06f);
            }
        }
        if (show.beat() != FinaleShow.Beat.ENDING) return;
        if (show.caught() && p >= 0.55 && heard.add(55)) sound(SoundEvents.AMETHYST_BLOCK_RESONATE, 1f, 0.8f);
        if (show.caught() && p >= 0.76 && heard.add(76)) sound(SoundEvents.BEACON_ACTIVATE, 0.9f, 1.4f);
        if (!show.caught() && p >= 0.51 && heard.add(51)) sound(SoundEvents.AMETHYST_BLOCK_RESONATE, 1f, 0.7f);
        if (tick % 5 != 0) return;
        if (!show.caught() && p >= 0.52 && p < 0.97) for (ServerPlayer q : here) {
            if (q.hasDisconnected() || calm.test(q.getUUID()) && tick % 20 != 0) continue;
            for (int i = 0; i < 4; i++) {                     // count 0: the numbers are its way, slowly down
                level.sendParticles(q, ParticleTypes.END_ROD, true, q.getX() + (level.random.nextDouble() * 2 - 1) * 16, q.getY() + 6 + level.random.nextDouble() * 9,
                        q.getZ() + (level.random.nextDouble() * 2 - 1) * 16, 0, 0, -1, 0, 0.07);
            }
        }
        if (show.caught() && observatory && p >= 0.76 && tick % 10 == 0) for (HubPlan.Lamp l : HubPlan.load().lamps()) {
            Vec3 at = HubWeather.place(corner, new double[] {l.roof()[0] + 0.5, l.roof()[1] + 2.2, l.roof()[2] + 0.5});
            for (ServerPlayer q : here) if (!q.hasDisconnected() && !calm.test(q.getUUID())) level.sendParticles(q, ParticleTypes.WAX_ON, true, at.x, at.y, at.z, 3, 0.4, 0.4, 0.4, 2);
        }
    }

    int count() {
        return props.count() + skies.values().stream().mapToInt(StageSky::count).sum() + gifts.size();
    }

    /** Whether anything still has to go back to what it was. */
    boolean busy() {
        return dimmer.busy() || rockets.any();
    }

    /** Takes everything down at once and gives the light back. */
    void destroy() {
        dimmer.clear();
        rockets.clear();
        props.destroy();
        skies.values().forEach(StageSky::destroy);
        skies.clear();
        gifts.values().forEach(OwnShard::destroy);
        gifts.clear();
        if (ticks > 0) {
            TowerLog.info("The finale's stage is down: {} ticks, on average {} ms, the longest {} ms", ticks, String.format(java.util.Locale.ROOT, "%.2f", spent / 1e6 / ticks),
                    String.format(java.util.Locale.ROOT, "%.1f", longest / 1e6));
        }
        ticks = 0;
    }

    /** The shard that lands softly before one player, and stays there. */
    private static final class OwnShard extends Showpiece {
        private static final int DOWN = 70;
        private final ServerPlayer player;
        private final TextDisplayElement glow, shard;
        private int age;

        OwnShard(ServerPlayer player) {
            super(id -> id.equals(player.getUUID()));
            this.player = player;
            double a = Math.toRadians(player.getYRot());
            Vec3 place = player.position().add(-Math.sin(a) * 2.2, 0, Math.cos(a) * 2.2);
            glow = upright("glow", new Vec3(0, 1.1, 0), 2.6f, 2.6f);
            glow.setTextOpacity(opacity(0));
            shard = upright("shard_1", new Vec3(0, 1.1, 0), 0.8f, 1.35f);
            shard.setTranslation(new Vector3f(0, 13, 0.1f));
            Eyes.open(this, player, place);
        }

        boolean lostTo(ServerLevel level) {
            return player.hasDisconnected() || player.serverLevel() != level;
        }

        @Override
        protected void onTick() {
            age++;
            if (age == 2) {
                shard.setInterpolationDuration(DOWN);
                shard.setTranslation(new Vector3f(0, 0, 0.1f));
                shard.startInterpolation();
            } else if (age == DOWN + 2) {
                glow.setInterpolationDuration(20);
                glow.setTextOpacity(opacity(0.9));
                glow.startInterpolation();
                Vec3 at = getPos();
                player.serverLevel().sendParticles(player, ParticleTypes.END_ROD, false, at.x, at.y + 0.9, at.z, 6, 0.2, 0.2, 0.2, 0.03);
                player.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.AMBIENT, 0.9f, 1.3f);
            } else if (age > DOWN && age % 30 == 0) {
                shard.setInterpolationDuration(30);
                shard.setTranslation(new Vector3f(0, age / 30 % 2 * 0.16f, 0.1f));
                shard.startInterpolation();
            }
        }
    }
}
