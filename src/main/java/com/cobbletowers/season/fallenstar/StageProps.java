package com.cobbletowers.season.fallenstar;

import eu.pb4.polymer.virtualentity.api.elements.TextDisplayElement;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** What stands or floats in the hub itself during the finale, the same for everybody: paper lanterns, beams over the lamps, the star at home, its shards. */
final class StageProps {

    private static final int STEP = 10;
    /** The star that comes home is as big as a cart. */
    static final float HOME_WIDE = 3.4f;
    /** How far above its home it is taken over from the sky. */
    static final double OVER = 58;

    private final ServerLevel level;
    private final BlockPos corner;
    private final HubPlan plan = HubPlan.load();
    private Lanterns lanterns;
    private Beams beams;
    private HomeStar star;
    private Shards shards;

    StageProps(ServerLevel level, BlockPos corner) {
        this.level = level;
        this.corner = corner;
    }

    private Vec3 at(double[] p) {
        return HubWeather.place(corner, p);
    }

    Vec3 over() {
        return at(plan.treats().home()).add(0, OVER, 0);
    }

    Vec3 home() {
        return at(plan.treats().home());
    }

    private boolean loaded(Vec3 p) {
        return level.isLoaded(BlockPos.containing(p));
    }

    /** Once every half second: puts up what the beat wants and takes down the rest. */
    void show(FinaleShow show, long now, boolean observatory) {
        Vec3 middle = at(plan.treats().middle()), home = home();
        boolean want = StagePlan.lanterns(show);
        if (lanterns != null && (!want || lanterns.lost())) lanterns = gone(lanterns);
        if (want && lanterns == null && loaded(middle)) lanterns = new Lanterns(middle, StagePlan.lift(show, now));
        want = observatory && (show.beat() == FinaleShow.Beat.KEEPERS || StagePlan.homeStar(show, now) >= 0);
        if (beams != null && (!want || beams.lost())) beams = gone(beams);
        if (want && beams == null && loaded(home)) beams = new Beams(home);
        double high = observatory ? StagePlan.homeStar(show, now) : -1;
        if (star != null && (high < 0 || star.lost())) star = gone(star);
        if (high >= 0 && star == null && loaded(home)) star = new HomeStar(home, high);
        want = StagePlan.shards(show, now);
        if (shards != null && (!want || shards.lost())) shards = gone(shards);
        if (want && shards == null && loaded(middle)) {
            boolean late = show.beat() == FinaleShow.Beat.PARTY || show.part(now) > 0.62;
            shards = new Shards(middle, late, (int) Math.clamp((show.endsAt() - show.since()) * 0.3 / 50, 60, 1100));
        }
    }

    /** Every {@link #STEP} ticks. */
    void go(FinaleShow show, long now, int tick) {
        if (tick % STEP != 0) return;
        if (lanterns != null) lanterns.lift(StagePlan.lift(show, now), tick);
        if (beams != null) beams.shine(show, now);
        if (star != null) star.come(Math.max(0, StagePlan.homeStar(show, now)), tick);
    }

    int count() {
        int n = 0;
        for (Showpiece p : new Showpiece[] {lanterns, beams, star, shards}) if (p != null) n += p.getElements().size();
        return n;
    }

    void destroy() {
        for (Showpiece p : new Showpiece[] {lanterns, beams, star, shards}) if (p != null) p.destroy();
        lanterns = null;
        beams = null;
        star = null;
        shards = null;
    }

    private static <T extends Showpiece> T gone(T piece) {
        piece.destroy();
        return null;
    }

    /** They wait at the height of a hand, swing a little, and rise all at once, each at its own pace. */
    private final class Lanterns extends Showpiece {
        private final List<TextDisplayElement> all = new ArrayList<>();
        private static final float WIDE = 1.5f, TALL = 2f;
        private static final double HIGH = 85;
        private static final int BREATH = 40;
        private Vec3 middle;

        Lanterns(Vec3 middle, double lift) {
            super(id -> true);
            for (double[] p : plan.treats().paper()) {
                TextDisplayElement e = upright("lantern", at(p).subtract(middle).add(0, 1.6, 0), WIDE, TALL);
                e.setInterpolationDuration(STEP);
                all.add(e);
            }
            this.middle = middle;
            place(lift, 0);
            all.forEach(e -> e.setTeleportDuration(STEP));
            attach(level, middle);
        }

        private void place(double lift, int tick) {
            for (int i = 0; i < all.size(); i++) {
                double own = Math.min(1, lift * (0.85 + 0.3 * ((i * 37 % 28) / 28.0))), up = own * own * (2 - own) * HIGH, wide = 0.15 + 4 * own;
                double t = tick / 20.0 * 0.5 + i * 2.1;
                // it turns to whoever looks, so only its height may be a translation; the drift is a real move
                Vec3 home = at(plan.treats().paper().get(i)).subtract(middle).add(0, 1.6, 0);
                all.get(i).setOffset(home.add(Math.sin(t) * wide, up + Math.sin(t * 1.7) * 0.12, Math.cos(t * 0.8) * wide));
                all.get(i).setTextOpacity(opacity(1 - StagePlan.ease(0.85, 1, lift)));
            }
        }

        void lift(double lift, int tick) {
            if (lift <= 0) {                                  // half an hour of waiting: a slow breath every second look, no more
                if (tick % BREATH != 0) return;
                for (int i = 0; i < all.size(); i++) {
                    all.get(i).setInterpolationDuration(BREATH);
                    all.get(i).setTranslation(new Vector3f(0, (tick / BREATH + i) % 2 * 0.16f, 0));
                    all.get(i).startInterpolation();
                }
                return;
            }
            place(lift, tick);
            for (TextDisplayElement e : all) {
                e.setInterpolationDuration(STEP);
                e.startInterpolation();
            }
        }
    }

    /** Over each lamp on the roof a beam into the sky. It turns to whoever looks, so one letter is enough. */
    private final class Beams extends Showpiece {
        private static final float LONG = 90, WIDE = 3.4f;
        private final TextDisplayElement[] beams = new TextDisplayElement[6];
        private final double[] shown = new double[6];

        Beams(Vec3 home) {
            super(id -> true);
            for (HubPlan.Lamp l : plan.lamps()) {
                Vec3 foot = at(new double[] {l.roof()[0] + 0.5, l.roof()[1] + 1.5, l.roof()[2] + 0.5}).subtract(home);
                TextDisplayElement e = picture("ray", foot, new Quaternionf().rotateZ((float) (Math.PI / 2)), LONG, WIDE);
                e.setBillboardMode(Display.BillboardConstraints.VERTICAL);
                e.setTranslation(new Vector3f(0, LONG / 2 - 6, 0));
                e.setTextOpacity(opacity(0));
                e.setInterpolationDuration(STEP);
                e.setText(StarModels.letter("ray", StarModels.HUES[l.n() - 1]));
                beams[l.n() - 1] = e;
            }
            attach(level, home);
        }

        void shine(FinaleShow show, long now) {
            for (int i = 0; i < 6; i++) {
                double a = StagePlan.lampBeam(show, now, i + 1);
                if (opacity(a) == opacity(shown[i])) continue;
                shown[i] = a;
                beams[i].setTextOpacity(opacity(a));
                beams[i].startInterpolation();
            }
        }
    }

    /** The caught star, small enough now for the dome. */
    private final class HomeStar extends Showpiece {
        private static final float SIZE = HOME_WIDE / (float) StagePlan.STAR_IN_PICTURE;
        private final TextDisplayElement star;

        HomeStar(Vec3 home, double high) {
            super(id -> true);
            star = picture("star_calm", Vec3.ZERO, new Quaternionf(), SIZE);
            star.setBillboardMode(Display.BillboardConstraints.CENTER);
            star.setInterpolationDuration(STEP);
            star.setTeleportDuration(STEP);
            come(high, 0);
            attach(level, home);
        }

        void come(double high, int tick) {
            star.setOffset(new Vec3(0, high * OVER + Math.sin(tick / 20.0) * 0.18, 0));
            star.setLeftRotation(new Quaternionf().rotateZ((float) Math.sin(tick / 20.0 * 0.6) * 0.1f));
            star.startInterpolation();
        }
    }

    /** The star's pieces: down as slowly as snow, then they lie and shine all over the hub. */
    private final class Shards extends Showpiece {
        private final List<TextDisplayElement> all = new ArrayList<>();
        private final int slow;
        private int ticks;

        Shards(Vec3 middle, boolean late, int slow) {
            super(id -> true);
            this.slow = slow;
            List<double[]> places = plan.treats().sparks();
            for (int i = 0; i < places.size(); i++) {
                float size = 0.8f + i % 3 * 0.2f;
                TextDisplayElement e = upright(i % 2 == 0 ? "shard_1" : "shard_2", at(places.get(i)).subtract(middle).add(0, 0.2 + size * 0.6, 0), size * 0.72f, size * 1.2f);
                if (!late) e.setTranslation(new Vector3f(0, 42 + i * 13 % 30, 0));
                all.add(e);
            }
            if (late) ticks = 2;
            attach(level, middle);
        }

        @Override
        protected void onTick() {
            if (++ticks != 2) return;
            for (int i = 0; i < all.size(); i++) {
                TextDisplayElement e = all.get(i);
                e.setInterpolationDuration((int) (slow * (0.6 + 0.4 * (i * 17 % 20) / 20.0)));
                e.setTranslation(new Vector3f());
                e.setLeftRotation(new Quaternionf().rotateZ(i % 5 * 0.12f - 0.24f));
                e.startInterpolation();
            }
        }
    }
}
