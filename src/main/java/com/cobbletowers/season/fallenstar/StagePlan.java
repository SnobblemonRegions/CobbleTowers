package com.cobbletowers.season.fallenstar;

import java.util.ArrayList;
import java.util.List;

/**
 * What the finale's sky shows at a moment, worked out from the running beat alone, so whoever comes late or comes back after a restart sees the same as
 * everybody. Directions are in degrees as somebody in the hub sees them: {@code turn} like the comet's, {@code height} over the horizon. Sizes are blocks
 * at a distance of 96. The parts of a beat are those of the timetable in FINALE.md, which the story's lines follow too.
 */
final class StagePlan {

    static final double TURN = -147;
    /** The comet of the last weeks, where the finale takes it over. */
    static final double WEEKLY_HEIGHT = 40, WEEKLY_SIZE = 30;
    /** The drawn star fills this part of its picture. */
    static final double STAR_IN_PICTURE = 60 / 128.0;
    /** Where the star begins and ends its dive: the roofs round the plaza reach up to about 40 degrees, and nothing may sink behind them. */
    private static final double HIGH = 55, LOW = 46, RING = 31, KEEPER = 40, STEP = 31;

    /** @param picture one of the sky font's; @param size of the whole picture; @param roll in degrees; @param alpha 0 to 1 */
    record Star(String picture, double turn, double height, double size, double roll, double alpha) {}

    record Keeper(int n, double turn, double height, double size, double roll, double alpha) {}

    /** One of the star's five points, on its way out. */
    record Point(int n, double turn, double height, double roll, double alpha) {}

    /** A beam between a Keeper and the star, both in degrees. */
    record Ray(int n, double turn, double height, double length, double roll, double alpha) {}

    /** @param homing 0 to 1: how far the star in the sky has turned to the place over the Observatory where the real one takes over */
    record Sky(Star star, double homing, List<Point> points, List<Ray> rays, List<Keeper> keepers) {}

    private StagePlan() {}

    // ---- small tools -----------------------------------------------------------------------------------------------------------------------------

    /** 0 before a, 1 after b, softly between. */
    static double ease(double a, double b, double v) {
        double t = Math.clamp((v - a) / (b - a), 0, 1);
        return t * t * (3 - 2 * t);
    }

    static double mix(double a, double b, double t) {
        return a + (b - a) * t;
    }

    /** @param roll what keeps a picture there upright beside the star, for near the zenith every up is another one */
    record Spot(double turn, double height, double roll) {}

    /** The place so many degrees away from the star, in the direction of a clock's hand as somebody looking at it sees it. */
    static Spot beside(double middle, double hand, double away) {
        double c = Math.toRadians(middle), a = Math.toRadians(hand), r = Math.toRadians(away);
        double h = Math.asin(Math.sin(c) * Math.cos(r) + Math.cos(c) * Math.sin(r) * Math.cos(a));
        double right = Math.atan2(Math.sin(a) * Math.sin(r), Math.cos(c) * Math.cos(r) - Math.sin(c) * Math.sin(r) * Math.cos(a));
        return new Spot(TURN - Math.toDegrees(right), Math.toDegrees(h), -Math.toDegrees(right) * Math.sin((h + c) / 2));
    }

    // ---- the star --------------------------------------------------------------------------------------------------------------------------------

    /** How deep the star should have dived by now, 0 to 1: it goes on with the rounds, and sooner when the bar empties sooner. */
    static double depth(FinaleShow show, long now) {
        return switch (show.beat()) {
            case ROUND -> 0.12 + 0.88 * Math.max((Math.clamp(show.round(), 1, 3) - 1 + show.part(now)) / 3 * 0.92, 1 - show.bar());
            case STILL, ENDING, PARTY -> 1;
            default -> 0;
        };
    }

    private static Star star(FinaleShow show, long now, double depth) {
        double p = show.part(now);
        double size = mix(58, 88, depth), height = mix(HIGH, LOW, depth);
        return switch (show.beat()) {
            case GATHER -> new Star("comet_big", TURN, mix(WEEKLY_HEIGHT, HIGH, ease(0, 0.5, p)), mix(WEEKLY_SIZE, 58, ease(0, 0.5, p)), 0, 1);
            case KEEPERS, ROUND -> new Star("comet_big", TURN, height, size, 0, 1);
            case STILL -> new Star("star_calm", TURN, height, size, 0, 1);
            case ENDING -> show.caught() ? new Star("star_calm", TURN, mix(LOW, HIGH, ease(0, 0.15, p)), mix(88, 16, ease(0.17, 0.42, p)), -300 * ease(0.17, 0.44, p), p < 0.44 ? 1 : 0)
                    : new Star("star_calm", TURN, mix(LOW, 50, ease(0, 0.15, p)), 88 * (1 + 0.25 * ease(0.51, 0.56, p)), 0, 1 - ease(0.51, 0.55, p));
            default -> null;
        };
    }

    private static List<Point> points(FinaleShow show, double p) {
        if (show.beat() != FinaleShow.Beat.ENDING || show.caught() || p < 0.51 || p > 0.66) return List.of();
        List<Point> out = new ArrayList<>();
        double away = 22 * (1 - Math.pow(1 - Math.clamp((p - 0.51) / 0.15, 0, 1), 2));
        for (int n = 1; n <= 5; n++) {
            Spot at = beside(50, (n - 1) * 72 - 8, away);          // the drawn star stands 8 degrees to the left; its points lie on that turn
            out.add(new Point(n, at.turn, at.height, at.roll, 1 - ease(0.57, 0.65, p)));
        }
        return out;
    }

    // ---- the Keepers -----------------------------------------------------------------------------------------------------------------------------

    /** Who comes, in the order they come: the lit lamps among the first five, then the star's own Keeper, always. */
    static List<Integer> guests(FinaleShow show) {
        List<Integer> out = new ArrayList<>();
        for (int n : show.lit()) if (n <= 5 && !out.contains(n)) out.add(n);
        out.add(6);
        return out;
    }

    private static List<Keeper> keepers(FinaleShow show, double p, Star star) {
        if (show.beat().ordinal() < FinaleShow.Beat.KEEPERS.ordinal()) return List.of();
        List<Integer> guests = guests(show);
        int n = guests.size();
        double middle = star != null ? star.height : show.caught() ? HIGH : 50;
        boolean ending = show.beat() == FinaleShow.Beat.ENDING, party = show.beat() == FinaleShow.Beat.PARTY;
        List<Keeper> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            double arc = (i - (n - 1) / 2.0) * STEP, radius = RING, size = KEEPER, alpha = 1, drop = 0;
            if (show.beat() == FinaleShow.Beat.KEEPERS) {               // up out of the mist, one after the other
                double come = ease((double) i / n, (i + 0.55) / n, p);
                if (come <= 0) continue;
                alpha = come;
                drop = 16 * (1 - come);
                size *= mix(0.7, 1, come);
            } else if (ending || party) {
                double t = ending ? p : 1;
                if (show.caught()) {                                      // a whole ring round the star
                    double go = ease(0, 0.15, t);
                    arc = mix(arc, -150 + i * 60, go);
                    radius = mix(RING, 29, go);
                    size = mix(KEEPER, 37, go);
                } else {                                                  // they reach for it, and let it go
                    radius = mix(RING, 28, ease(0, 0.13, t)) + 5 * ease(0.45, 0.6, t);
                }
                if (party) {
                    double leave = ease(0, 0.08, p);
                    if (leave >= 1) continue;
                    alpha = 1 - leave;
                    drop = -14 * leave;
                }
            }
            Spot at = beside(middle, arc, radius);
            out.add(new Keeper(guests.get(i), at.turn, at.height - drop, size, at.roll, alpha));
        }
        return out;
    }

    /** Light that runs from hand to hand along the Keepers, until their ring gives way. */
    private static List<Ray> hands(double p, double middle, List<Keeper> keepers) {
        if (p > 0.31) return List.of();
        List<Ray> out = new ArrayList<>();
        for (int i = 0; i + 1 < keepers.size(); i++) {
            double from = 0.02 + 0.10 * i / keepers.size(), alpha = 0.75 * ease(from, from + 0.03, p) * (1 - ease(0.27, 0.31, p));
            if (alpha <= 0) continue;
            Keeper a = keepers.get(i);
            double hand = (i + 0.5 - (keepers.size() - 1) / 2.0) * STEP;
            Spot at = beside(middle, hand, 23);
            out.add(new Ray(a.n, at.turn, at.height, 27, -hand + at.roll, alpha));
        }
        return out;
    }

    private static List<Ray> rays(FinaleShow show, double p, Star star, List<Keeper> keepers) {
        if (show.beat() != FinaleShow.Beat.ENDING) return List.of();
        if (!show.caught()) return hands(p, star.height, keepers);
        if (p < 0.16 || p > 0.4) return List.of();
        List<Ray> out = new ArrayList<>();
        double alpha = 0.9 * ease(0.16, 0.2, p) * (1 - ease(0.36, 0.4, p));
        double from = 22, to = Math.max(2, Math.toDegrees(Math.atan(star.size * STAR_IN_PICTURE * 0.36 / 96)));
        for (int i = 0; i < 6; i++) {
            Spot at = beside(star.height, -150 + i * 60, (from + to) / 2);
            out.add(new Ray(i + 1, at.turn, at.height, Math.tan(Math.toRadians(from - to)) * 96, 90 - (-150 + i * 60) + at.roll, alpha));
        }
        return out;
    }

    static Sky sky(FinaleShow show, long now, double depth) {
        double p = show.part(now);
        Star star = star(show, now, depth);
        List<Keeper> keepers = keepers(show, p, star);
        double homing = show.beat() == FinaleShow.Beat.ENDING && show.caught() ? ease(0.37, 0.435, p) : 0;
        return new Sky(star == null || star.alpha <= 0 ? null : star, homing, points(show, p), rays(show, p, star, keepers), keepers);
    }

    // ---- the hub ---------------------------------------------------------------------------------------------------------------------------------

    /** Whether the paper lanterns are there at all. */
    static boolean lanterns(FinaleShow show) {
        return show.beat() == FinaleShow.Beat.DOORS || show.beat() == FinaleShow.Beat.GATHER || show.beat() == FinaleShow.Beat.KEEPERS;
    }

    /** Whether this one of many moves in this tick, when each moves once in so many ticks. */
    static boolean turn(int i, int tick, int every) {
        return Math.floorMod(tick - i, every) == 0;
    }

    /** How far the paper lanterns have risen, 0 to 1. */
    static double lift(FinaleShow show, long now) {
        double p = show.part(now);
        return switch (show.beat()) {
            case GATHER -> p < 0.2 ? 0 : (p - 0.2) / 0.8 * 0.6;
            case KEEPERS -> 0.6 + 0.4 * p;
            default -> show.beat().ordinal() > FinaleShow.Beat.KEEPERS.ordinal() ? 1 : 0;
        };
    }

    /** How strongly the beam over a lamp's roof light shines: once when its Keeper comes, and all six when the caught star is home. */
    static double lampBeam(FinaleShow show, long now, int lamp) {
        double p = show.part(now);
        if (show.beat() == FinaleShow.Beat.KEEPERS) {
            List<Integer> guests = guests(show);
            int i = guests.indexOf(lamp), n = guests.size();
            if (i < 0 || !show.lit().contains(lamp)) return 0;
            return ease((i - 0.02) / n, (i + 0.12) / n, p) * (1 - ease((i + 0.6) / n, (i + 0.9) / n, p));
        }
        if (show.beat() == FinaleShow.Beat.ENDING && show.caught()) return ease(0.76, 0.79, p) * (1 - 0.35 * ease(0.9, 1, p));
        return 0;
    }

    /** The real star over the Observatory: 1 high up, 0 at home; below 0 while it is not there. */
    static double homeStar(FinaleShow show, long now) {
        if (!show.caught() || show.beat().ordinal() < FinaleShow.Beat.ENDING.ordinal()) return -1;
        if (show.beat() == FinaleShow.Beat.PARTY) return 0;
        double p = show.part(now);
        return p < 0.44 ? -1 : 1 - ease(0.44, 0.55, p);
    }

    /** Whether pieces of the star lie in the hub, or are on their way down. */
    static boolean shards(FinaleShow show, long now) {
        return !show.caught() && (show.beat() == FinaleShow.Beat.PARTY || show.beat() == FinaleShow.Beat.ENDING && show.part(now) >= 0.52);
    }

    static boolean ownShard(FinaleShow show, long now) {
        return !show.caught() && (show.beat() == FinaleShow.Beat.PARTY || show.beat() == FinaleShow.Beat.ENDING && show.part(now) >= 0.66);
    }

    /** Ticks until the next rocket: a volley, then a breath. */
    static int rocketEvery(long millis) {
        return millis % 45_000 < 18_000 ? 9 : 34;
    }

    /** How bright the hub's own lights are. */
    static double lights(FinaleShow show) {
        return show.dark() && show.beat() != FinaleShow.Beat.PARTY ? 0.34 : 1;
    }

    /** One half byte of block light, dimmed; the lamps' own hall keeps its light. @param away from the Observatory's middle, in blocks */
    static int dim(int light, double lights, double away) {
        if (light == 0 || lights >= 1) return light;
        double keep = mix(1, lights, ease(15, 27, away));
        return Math.max(1, (int) Math.round(light * keep));
    }
}
