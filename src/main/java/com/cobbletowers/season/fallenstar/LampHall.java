package com.cobbletowers.season.fallenstar;

import eu.pb4.polymer.virtualentity.api.elements.ItemDisplayElement;
import eu.pb4.polymer.virtualentity.api.elements.TextDisplayElement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.BiPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Everything that hangs and burns in the hall: the six lamps with their signs, the six plaques, the board, the telescope and Tamsin. */
final class LampHall {

    private static final int INK = 0xFFF2D0, DIM = 0xC9BEE0, GOLD = 0xFFD36A;
    /** The lighting of a lamp, in ticks: a star comes down, the lamp takes it, all is still again. */
    private static final int FALL = 60, END = 110;

    private final ServerLevel level;
    private final BlockPos corner;
    private final BiPredicate<UUID, Integer> met;
    private final List<LampPiece> lamps = new ArrayList<>();
    private final List<Showpiece> others = new ArrayList<>(), hung = new ArrayList<>();
    private final Board board;
    private Showpiece star;
    private int lighting, age;

    /** @param met whether a player has met the Keeper of a lamp */
    LampHall(ServerLevel level, BlockPos corner, BiPredicate<UUID, Integer> met) {
        this.level = level;
        this.corner = corner;
        this.met = met;
        HubPlan plan = HubPlan.load();
        try {
            for (HubPlan.Lamp l : plan.lamps()) lamps.add(new LampPiece(l));
            board = new Board(at(plan.board()), plan.boardYaw());
            others.add(board);
            others.add(new Tamsin(level, at(plan.tamsin()), plan.tamsinYaw()));
            Showpiece eye = new Showpiece(id -> true);
            eye.click(new Vec3(0, -0.6, 0), 1.2f, 1.2f, SeasonBridge::telescope);
            eye.attach(level, at(plan.eyepiece()));
            others.add(eye);
        } catch (RuntimeException | LinkageError ex) {
            destroy();                                      // nothing half built stays hanging
            throw ex;
        }
    }

    private void hang(Showpiece piece, Vec3 where) {
        hung.add(piece);
        piece.attach(level, where);
    }

    private Vec3 at(double[] p) {
        return new Vec3(corner.getX() + p[0], corner.getY() + p[1], corner.getZ() + p[2]);
    }

    static boolean loaded(ServerLevel level, BlockPos corner) {
        HubPlan plan = HubPlan.load();
        List<double[]> all = new ArrayList<>(List.of(plan.board(), plan.tamsin(), plan.eyepiece()));
        for (HubPlan.Lamp l : plan.lamps()) {
            all.add(new double[] {l.core()[0], l.core()[1], l.core()[2]});
            all.add(l.plaque());
        }
        return all.stream().allMatch(p -> level.isLoaded(BlockPos.containing(corner.getX() + p[0], corner.getY() + p[1], corner.getZ() + p[2])));
    }

    boolean lost() {
        return others.stream().anyMatch(Showpiece::lost) || lamps.stream().anyMatch(LampPiece::lost);
    }

    int count() {
        return lamps.stream().mapToInt(LampPiece::count).sum() + others.stream().mapToInt(o -> o.getElements().size()).sum();
    }

    void show(List<SeasonView.Lamp> views, SeasonDay day, List<Integer> owed, long now, boolean review) {
        for (SeasonView.Lamp v : views) lamps.get(v.n() - 1).show(v, day, v.lit() && !owed.contains(v.n()));
        board.show(LampText.board(views, day, now), LampText.boardScale(day));
        if (review) for (LampPiece l : lamps) l.review();
    }

    boolean lighting() {
        return lighting > 0;
    }

    void light(int lamp) {
        lighting = lamp;
        age = 0;
    }

    /** One tick of a lamp's lighting. Returns the lamp when it has just been lit, 0 otherwise. */
    int tick(java.util.function.Predicate<UUID> calm) {
        if (lighting == 0) return 0;
        LampPiece lamp = lamps.get(lighting - 1);
        Vec3 middle = lamp.middle;
        if (age == 0) {
            star = new Showpiece(id -> true);
            ItemDisplayElement s = star.model("comet_spark", Vec3.ZERO, new Quaternionf(), 2f, Showpiece.FULL);
            s.setBillboardMode(net.minecraft.world.entity.Display.BillboardConstraints.CENTER);
            s.setTranslation(new Vector3f(0, 8, 0));
            star.attach(level, middle);
            level.playSound(null, middle.x, middle.y, middle.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1f, 0.8f);
        } else if (age == 2 && star != null) {
            ItemDisplayElement s = (ItemDisplayElement) star.getElements().get(0);
            s.setInterpolationDuration(FALL - 4);
            s.setTranslation(new Vector3f(0, 0.2f, 0));
            s.startInterpolation();
        } else if (age == FALL) {
            dropStar();
            lamp.lit(true);
            lamp.pulse(1.12f, 12);
            level.playSound(null, middle.x, middle.y, middle.z, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.5f, 1.4f);
            for (ServerPlayer p : level.players()) {
                if (p.distanceToSqr(middle) < 48 * 48 && !calm.test(p.getUUID())) {
                    level.sendParticles(p, ParticleTypes.END_ROD, false, middle.x, middle.y + 1.6, middle.z, 14, 0.5, 0.3, 0.5, 0.03);
                }
            }
            age++;
            return lighting;
        } else if (age == FALL + 14) {
            lamp.pulse(1f, 24);
        } else if (age >= END) {
            lighting = 0;
        }
        age++;
        return 0;
    }

    private void dropStar() {
        if (star != null) star.destroy();
        star = null;
    }

    void destroy() {
        dropStar();
        hung.forEach(Showpiece::destroy);
        others.forEach(Showpiece::destroy);
    }

    /** One lamp: the thing in its glass, the sign on its foot, and its plaque on the wall. */
    private final class LampPiece {
        final int n;
        final Vec3 middle;
        final Showpiece body = new Showpiece(id -> true);
        final ItemDisplayElement core;
        final TextDisplayElement count, pace;
        final Showpiece frame = new Showpiece(id -> true), unmet, known;
        final ItemDisplayElement picture;
        final List<LampBlocks.Swap> blocks;
        String countText = "", paceText = "";
        Boolean lit;
        boolean blocksRight;

        LampPiece(HubPlan.Lamp lamp) {
            n = lamp.n();
            blocks = LampBlocks.of(lamp);
            middle = new Vec3(corner.getX() + lamp.core()[0] + 0.5, corner.getY() + lamp.core()[1] + 1, corner.getZ() + lamp.core()[2] + 0.5);
            core = body.model("lamp_" + n + "_dark", Vec3.ZERO, new Quaternionf(), 1f, Showpiece.INDOORS);
            int fx = lamp.face()[0], fz = lamp.face()[1];
            Quaternionf front = new Quaternionf().rotateY((float) Math.atan2(fx, fz));
            body.sign(LampText.name(n), GOLD, new Vec3(fx * 1.52, -2.36, fz * 1.52), front, 1f);
            count = body.sign("", INK, new Vec3(fx * 1.52, -2.62, fz * 1.52), front, 0.75f);
            pace = body.sign("", DIM, new Vec3(fx * 1.52, -2.86, fz * 1.52), front, 0.75f);
            body.click(new Vec3(0, -3, 0), 3.04f, 4.6f, p -> SeasonBridge.lamp(p, n));
            hang(body, middle);

            Vec3 wall = at(lamp.plaque());
            Quaternionf turn = Showpiece.yaw(lamp.plaqueYaw());
            frame.model("plaque_frame", Vec3.ZERO, turn, 2f, Showpiece.INDOORS);
            hang(frame, wall);
            unmet = new Showpiece(id -> !met.test(id, n));
            picture = unmet.model("plaque_" + n + "_dark", Vec3.ZERO, turn, 2f, Showpiece.INDOORS);
            unmet.sign(LampText.keeper(n), INK, before(turn, -2.2), turn, 0.9f);
            hang(unmet, wall);
            known = new Showpiece(id -> met.test(id, n));
            known.model("plaque_" + n + "_met", Vec3.ZERO, turn, 2f, Showpiece.INDOORS);
            known.sign(LampText.keeper(n), GOLD, before(turn, -1.9), turn, 1f);
            known.sign("You have met", INK, before(turn, -2.18), turn, 0.8f);
            hang(known, wall);
        }

        /** Just in front of a plaque's picture. */
        private Vec3 before(Quaternionf turn, double y) {
            Vector3f out = turn.transform(new Vector3f(0, 0, 0.02f));
            return new Vec3(out.x, y, out.z);
        }

        void show(SeasonView.Lamp v, SeasonDay day, boolean burning) {
            if (lighting != n) lit(burning);
            SeasonView.Lamp told = v.lit() && !burning ? new SeasonView.Lamp(n, v.goal(), v.goal(), false, 0, v.opensWeek(), "") : v;
            String c = LampText.count(told, day.week()), p = LampText.pace(told);
            if (!c.equals(countText)) count.setText(Showpiece.lettered(countText = c, INK));
            if (!p.equals(paceText)) pace.setText(Showpiece.lettered(paceText = p, DIM));
        }

        void lit(boolean now) {
            if (lit == null || lit != now) {
                lit = now;
                blocksRight = false;
                core.setItem(StarModels.item("lamp_" + n + (now ? "_lit" : "_dark")));
                core.setBrightness(now ? Showpiece.FULL : Showpiece.INDOORS);
                picture.setItem(StarModels.item("plaque_" + n + (now ? "_lit" : "_dark")));
            }
            if (!blocksRight) blocksRight = LampBlocks.show(level, corner, blocks, now);
        }

        void pulse(float scale, int ticks) {
            core.setInterpolationDuration(ticks);
            core.setScale(new Vector3f(scale, scale, scale));
            core.startInterpolation();
        }

        void review() {
            unmet.review();
            known.review();
        }

        boolean lost() {
            return body.lost() || frame.lost() || unmet.lost() || known.lost();
        }

        int count() {
            return body.getElements().size() + frame.getElements().size() + unmet.getElements().size() + known.getElements().size();
        }
    }

    /** The board over the shelves. */
    private final class Board extends Showpiece {
        private static final float MODEL = 2.4f, WIDE = 5.8f;
        private static final float[] SIZES = {1.7f, 1.4f, 1.4f};
        private final TextDisplayElement[] lines = new TextDisplayElement[3];
        private List<String> told = List.of();
        private float big;

        Board(Vec3 at, float facing) {
            super(id -> true);
            Quaternionf turn = yaw(facing);
            model("board", Vec3.ZERO, turn, MODEL, INDOORS);
            for (int i = 0; i < 3; i++) lines[i] = sign("", i == 0 ? GOLD : i == 1 ? INK : DIM, Vec3.ZERO, turn, SIZES[i]);
            attach(level, at);
        }

        void show(List<String> text, float scale) {
            if (text.equals(told) && scale == big) return;
            told = text;
            big = scale;
            float[] s = new float[3];
            float high = 0;
            for (int i = 0; i < 3; i++) {
                s[i] = Math.min(SIZES[i] * scale, WIDE / Math.max(1, text.get(i).length() * 6 * 0.025f));
                high += s[i] * 0.32f;
            }
            float y = high / 2;
            Vector3f out = yaw(HubPlan.load().boardYaw()).transform(new Vector3f(0, 0, 0.02f));
            for (int i = 0; i < 3; i++) {
                y -= s[i] * 0.32f;
                lines[i].setText(lettered(text.get(i), i == 0 ? GOLD : i == 1 ? INK : DIM));
                lines[i].setScale(new Vector3f(s[i], s[i], s[i]));
                lines[i].setTranslation(new Vector3f(out.x, y, out.z));
            }
        }
    }
}
