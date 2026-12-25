package com.cobbletowers.season.fallenstar;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.cobbletowers.TowerLog;
import com.cobbletowers.battle.cobblemon.PartyStorage;
import com.cobbletowers.runtime.TowerRuns;
import eu.pb4.polymer.virtualentity.api.elements.TextDisplayElement;
import eu.pb4.polymer.virtualentity.api.elements.ItemDisplayElement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Set;
import java.util.HashSet;
import java.util.Map;
import java.util.UUID;
import java.util.function.IntPredicate;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * What a lit lamp brings to the hub for seven days: 2 snowballs that burst into stars, 3 the big bonfire that heals, 4 a long beam at night, 5 a
 * sunset that stays ({@link HubSky} shows it). Displays and particles only. The fire also burns while the finale runs.
 */
public final class Treats {

    private static final int SNOWBALLS = 16, PILE_EVERY = 100, BURSTS_A_TICK = 4;
    private static final double STAR_SEEN = 16, PUFF_SEEN = 32;
    private static final Vector3f GOLD = new Vector3f(1f, 0.84f, 0.36f);

    /** Where snowballs burst now; null while they do not. Read in the snowball's own tick, on the server thread. */
    private static ServerLevel truce;
    private static AABB truceIn;
    private static Predicate<UUID> calmly = id -> false;
    private static int burstTick, bursts;

    private final TreatRules rules = new TreatRules();
    private final Map<UUID, Integer> piled = new HashMap<>();
    private final Rockets rockets = new Rockets();
    private Showpiece pile;
    private Fire fire;
    private Beam beam;
    private int volley;

    /**
     * Once a second.
     *
     * @param on whether a treat runs, by lamp
     * @param show whether the finale's show runs: the fire burns, and the beam leaves the sky to it
     * @param heals whether the fire heals now
     */
    void show(ServerLevel level, BlockPos corner, AABB hub, IntPredicate on, boolean night, boolean show, boolean heals, List<ServerPlayer> here, Predicate<UUID> calm) {
        HubPlan.Treats at = HubPlan.load().treats();
        boolean snow = on.test(TreatRules.SNOWBALL), burn = on.test(TreatRules.BONFIRE) || show, shine = on.test(TreatRules.BEAM) && night && !show;
        Set<UUID> ids = new HashSet<>();
        here.forEach(p -> ids.add(p.getUUID()));
        rules.keep(ids);
        truce = snow ? level : null;
        truceIn = hub;
        calmly = calm;
        if (pile != null && (!snow || pile.lost())) pile = gone(pile);
        if (snow && pile == null && loaded(level, corner, at.snow())) pile = pile(level, HubWeather.place(corner, at.snow()));
        if (fire != null && (!burn || fire.lost())) fire = gone(fire);
        if (burn && fire == null && loaded(level, corner, at.fire())) fire = new Fire(level, HubWeather.place(corner, at.fire()));
        if (beam != null && (!shine || beam.lost())) beam = gone(beam);
        if (shine && beam == null && loaded(level, corner, at.beam())) beam = new Beam(level, HubWeather.place(corner, at.beam()));
        if (heals || on.test(TreatRules.BONFIRE) && !show) warm(level, HubWeather.place(corner, at.fire()), here, level.getServer().getTickCount());
        if (rules.strikes(System.currentTimeMillis()) && on.test(TreatRules.BONFIRE) && !show) volley = 9;
    }

    private static boolean loaded(ServerLevel level, BlockPos corner, double[] p) {
        return level.isLoaded(BlockPos.containing(HubWeather.place(corner, p)));
    }

    private static <T extends Showpiece> T gone(T piece) {
        piece.destroy();
        return null;
    }

    boolean busy() {
        return volley > 0 || rockets.any();
    }

    /** Every tick while {@link #busy}. */
    void tick(ServerLevel level, BlockPos corner) {
        int tick = level.getServer().getTickCount();
        rockets.tick(tick);
        if (volley > 0 && tick % 14 == 0) {
            Vec3 from = HubWeather.place(corner, HubPlan.load().treats().fire());
            rockets.launch(level, from.add(level.random.nextInt(13) - 6, 8, level.random.nextInt(13) - 6), volley-- % 2 == 0 ? 3 : 0, 24, tick, p -> true);
        }
    }

    int count() {
        int n = 0;
        for (Showpiece p : new Showpiece[] {pile, fire, beam}) if (p != null) n += p.getElements().size();
        return n;
    }

    void destroy() {
        truce = null;
        volley = 0;
        rockets.clear();
        if (pile != null) pile = gone(pile);
        if (fire != null) fire = gone(fire);
        if (beam != null) beam = gone(beam);
    }

    /** After a stop: a world does not outlive its server. */
    static void forget() {
        truce = null;
    }

    // ---- the snowballs ---------------------------------------------------------------------------------------------------------------------------

    private Showpiece pile(ServerLevel level, Vec3 at) {
        Showpiece p = new Showpiece(id -> true);
        float size = 1.6f;
        p.model("snow_pile", new Vec3(0, size / 2, 0), new Quaternionf(), size, Showpiece.OUTDOORS);
        p.click(Vec3.ZERO, 1.7f, 1.4f, this::take);
        p.attach(level, at);
        return p;
    }

    /** Fills a player's snowballs up to one stack; a second helping has to wait a little. */
    private void take(ServerPlayer player) {
        int tick = player.server.getTickCount();
        Integer last = piled.get(player.getUUID());
        if (last != null && tick - last < PILE_EVERY) return;
        int have = player.getInventory().countItem(Items.SNOWBALL);
        if (have >= SNOWBALLS) {
            player.displayClientMessage(Component.literal("Throw some first!"), true);
            return;
        }
        piled.values().removeIf(t -> tick - t >= PILE_EVERY);
        piled.put(player.getUUID(), tick);
        int may = rules.snowballs(player.getUUID(), SNOWBALLS - have, tick);
        if (may <= 0) {
            player.displayClientMessage(Component.literal("That was a lot of snow! Come back in " + rules.snowIn(player.getUUID(), tick) + " min."), true);
            return;
        }
        ItemStack snow = new ItemStack(Items.SNOWBALL, may);
        player.getInventory().add(snow);                      // what does not fit stays in the stack
        rules.took(player.getUUID(), may - snow.getCount(), tick);
        if (snow.getCount() == may) {
            player.displayClientMessage(Component.literal("Your inventory is full."), true);
            return;
        }
        player.playNotifySound(SoundEvents.SNOW_BREAK, SoundSource.PLAYERS, 0.8f, 1.2f);
    }

    /** A snowball hit something. True when it burst into stars here and must do nothing else. */
    public static boolean burst(Projectile ball, HitResult hit) {
        if (truce == null || ball.level() != truce || hit.getType() == HitResult.Type.MISS || !truceIn.contains(ball.position())) return false;
        try {
            stars(truce, hit.getLocation(), ball.getDeltaMovement());
        } catch (RuntimeException ex) {
            TowerLog.errorOnce("season-snowball", "A snowball could not burst into stars", ex);
        }
        ball.discard();
        return true;
    }

    /** A star drawn in gold dust across the way it flew, and a puff of sparks. One whole star a tick, for those near it, in one packet; of many
     * bursts at once the rest are puffs, or nothing. */
    private static void stars(ServerLevel level, Vec3 at, Vec3 way) {
        int tick = level.getServer().getTickCount();
        if (tick != burstTick) {
            burstTick = tick;
            bursts = 0;
        }
        boolean whole = bursts++ == 0;
        if (bursts > BURSTS_A_TICK) return;
        Vec3 back = way.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : way.normalize().scale(-1);
        Vec3 right = back.cross(new Vec3(0, 1, 0));
        right = right.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : right.normalize();
        Vec3 up = right.cross(back).normalize(), c = at.add(back.scale(0.35));
        ClientboundLevelParticlesPacket few = puff(c, 3), puff = puff(c, 9);
        ClientboundBundlePacket star = null;
        for (ServerPlayer p : level.players()) {
            double far = p.distanceToSqr(at);
            if (far > PUFF_SEEN * PUFF_SEEN) continue;
            if (calmly.test(p.getUUID())) {
                p.connection.send(few);
            } else if (whole && far <= STAR_SEEN * STAR_SEEN) {
                if (star == null) {
                    DustParticleOptions gold = new DustParticleOptions(GOLD, 1.3f);
                    List<Packet<? super ClientGamePacketListener>> all = new ArrayList<>(List.of(puff));
                    for (double[] q : TreatRules.star(0.75)) {
                        Vec3 v = c.add(right.scale(q[0])).add(up.scale(q[1]));
                        all.add(new ClientboundLevelParticlesPacket(gold, false, v.x, v.y, v.z, 0, 0, 0, 0, 1));
                    }
                    star = new ClientboundBundlePacket(all);
                }
                p.connection.send(star);
            } else {
                p.connection.send(puff);
            }
        }
        if (whole) level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.7f, 1.2f + level.random.nextFloat() * 0.6f);
    }

    private static ClientboundLevelParticlesPacket puff(Vec3 c, int count) {
        return new ClientboundLevelParticlesPacket(ParticleTypes.FIREWORK, false, c.x, c.y, c.z, 0.1f, 0.1f, 0.1f, 0.07f, count);
    }

    // ---- the fire --------------------------------------------------------------------------------------------------------------------------------

    private void warm(ServerLevel level, Vec3 at, List<ServerPlayer> here, int tick) {
        for (ServerPlayer p : here) {
            double d = p.serverLevel() != level || p.isSpectator() || !p.isAlive() ? Double.MAX_VALUE : p.position().distanceTo(at);
            if (d > TreatRules.NEAR) {
                rules.gone(p.getUUID());
                continue;
            }
            boolean free = !PartyStorage.inBattle(p) && TowerRuns.forPlayer(p.getUUID()).filter(run -> !run.isRetired()).isEmpty();
            if (!rules.mayHeal(p.getUUID(), d, free, tick)) continue;
            boolean healed = com.cobbletowers.battle.cobblemon.StorageGate.with(p, false, () -> {
                var party = Cobblemon.INSTANCE.getStorage().getParty(p);
                boolean need = false;
                for (Pokemon pokemon : party) need |= pokemon.canBeHealed();
                if (need) party.heal();
                return need;
            });
            if (!healed) continue;
            rules.healed(p.getUUID(), tick);
            p.displayClientMessage(Component.literal("The fire warms your team. Everyone is healed."), true);
            p.playNotifySound(SoundEvents.CAMPFIRE_CRACKLE, SoundSource.PLAYERS, 1f, 1.1f);
            level.sendParticles(p, ParticleTypes.HEART, false, p.getX(), p.getY() + 1.2, p.getZ(), 5, 0.6, 0.4, 0.6, 0);
        }
    }

    /** Stones, logs and smoke; the {@link Flames} are a thing of their own, for they send more. */
    private static final class Fire extends Showpiece {
        private static final float SCALE = 4f;
        private static final int LOOK = 20;
        private static final double NEAR = 80;
        private final ServerLevel level;
        private final Flames flames;
        private int ticks;

        Fire(ServerLevel level, Vec3 at) {
            super(id -> true);
            this.level = level;
            model("bonfire", new Vec3(0, SCALE / 2, 0), new Quaternionf().rotateY(-0.75f), SCALE, OUTDOORS);
            attach(level, at);
            flames = new Flames();
            flames.attach(level, at);
        }

        @Override
        protected void onTick() {
            if (++ticks % LOOK != 0) return;
            Vec3 at = getPos();
            flames.near.clear();
            for (ServerPlayer p : level.players()) {
                double far = p.position().distanceToSqr(at);
                if (far < NEAR * NEAR) flames.near.add(p.getUUID());
                if (far > 48 * 48) continue;
                level.sendParticles(p, ParticleTypes.CAMPFIRE_COSY_SMOKE, false, at.x, at.y + 4.4, at.z, 0, 0, 0.05, 0, 1);
            }
            flames.review();
            if (ticks % (LOOK * 3) == 0) level.playSound(null, at.x, at.y + 1, at.z, SoundEvents.CAMPFIRE_CRACKLE, SoundSource.BLOCKS, 1.4f, 0.9f);
        }

        @Override
        public void destroy() {
            flames.destroy();
            super.destroy();
        }
    }

    /**
     * The flames are drawn, eight frames that run round, as letters of the sky font: they give their own light and turn to whoever looks. One tall fire
     * and two small ones before it, each at another frame, so three small packets every {@link #FRAME} ticks and only for those near enough.
     */
    private static final class Flames extends Showpiece {
        private static final int FRAME = 3, FRAMES = 8;
        private static final double FOOT = 0.4;
        private static final float[][] FIRES = {{0, 3.6f, 4.8f, 0}, {-0.95f, 2.0f, 2.7f, 0.35f}, {1.0f, 1.7f, 2.3f, 0.55f}};      // right, wide, high, nearer
        private final Set<UUID> near;
        private final TextDisplayElement[] fires = new TextDisplayElement[FIRES.length];
        private int ticks;

        Flames() {
            this(new HashSet<>());
        }

        private Flames(Set<UUID> near) {
            super(near::contains);
            this.near = near;
            // from far to near, as the sky's pictures
            picture("glow", new Vec3(0, 0.07, 0), new Quaternionf().rotateX((float) (-Math.PI / 2)), 10);
            upright("glow", new Vec3(0, 2.6, 0), 8, 8).setTranslation(new Vector3f(0, 0, -0.9f));
            for (int i = 0; i < FIRES.length; i++) {
                float[] f = FIRES[i];
                fires[i] = upright(frame(i), new Vec3(0, FOOT, 0), f[1], f[2]);
                fires[i].setTranslation(new Vector3f(f[0], f[2] / 2, f[3]));
            }
        }

        private String frame(int fire) {
            return "fire_" + (1 + (ticks / FRAME + fire * 3) % FRAMES);
        }

        @Override
        protected void onTick() {
            if (++ticks % FRAME != 0 || near.isEmpty()) return;
            for (int i = 0; i < fires.length; i++) fires[i].setText(StarModels.letter(frame(i)));
        }
    }

    // ---- the beam --------------------------------------------------------------------------------------------------------------------------------

    /** One long beam from the Observatory's roof, once round in a minute, above everybody's heads. */
    private static final class Beam extends Showpiece {
        private static final int STEP = 20, ROUND = 1200;
        private final LightBeam light;
        private int ticks;

        Beam(ServerLevel level, Vec3 at) {
            super(id -> true);
            light = new LightBeam(this, Vec3.ZERO, 84, 15, true);
            light.turn(way(0));
            light.smooth(STEP);
            attach(level, at);
        }

        private static Quaternionf way(int ticks) {
            return new Quaternionf().rotateY((float) (ticks % ROUND * Math.PI * 2 / ROUND)).rotateZ(0.08f);
        }

        @Override
        protected void onTick() {
            if (++ticks % STEP != 0) return;
            light.turn(way(ticks));
            light.go();
        }
    }
}
