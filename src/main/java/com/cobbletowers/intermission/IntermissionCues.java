package com.cobbletowers.intermission;

import com.cobbletowers.blackmarket.BlackMarket;
import com.cobbletowers.cue.TowerCues;
import com.cobbletowers.definition.TowerDefinition;
import com.cobbletowers.definition.TowerDefinitionRegistry;
import com.cobbletowers.network.TowerCuePayload.Arrow;
import com.cobbletowers.network.TowerCuePayload.Row;
import com.cobbletowers.network.TowerCuePayload.Tracker;
import com.cobbletowers.persistence.PersistedDraft;
import com.cobbletowers.persistence.PersistedRun;
import com.cobbletowers.api.tower.RunState;
import com.cobbletowers.runtime.TowerRuns;
import eu.pb4.polymer.virtualentity.api.ElementHolder;
import eu.pb4.polymer.virtualentity.api.attachment.EntityAttachment;
import eu.pb4.polymer.virtualentity.api.elements.TextDisplayElement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Brightness;
import net.minecraft.world.entity.Display;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * The intermission's cues (owner, 3 Dec 2026): the "what now" tracker at the top of the screen, an arrow on the screen's edge toward the
 * Gilded Merchant while his Black Market waits, and a gold "!" over his stall. Also keeps every run player's battle flag current, so a
 * callout in a battle takes the top slot. Server thread only.
 */
public final class IntermissionCues {

    /** How often the cues are worked out, in ticks. */
    private static final int EVERY = 10;
    /** The arrow hides when the merchant is this close (or in view: CueArrow). */
    private static final double NEAR_BLOCKS = 4;

    private static int ticks;
    /** The "!" over each run's merchant while its Black Market has a relic to sell. */
    private static final Map<UUID, ElementHolder> BEACONS = new HashMap<>();
    /** Where each run's "!" hangs ({@link #fitOver}), for the sparkle under it. */
    private static final Map<UUID, double[]> FITS = new HashMap<>();

    private IntermissionCues() {}

    /** Whether a tracker, an arrow or a beacon is still up somewhere and may need taking down. */
    static boolean anythingUp() {
        return TowerCues.anyShowing() || !BEACONS.isEmpty();
    }

    static void tick(MinecraftServer server, long now) {
        if (++ticks % EVERY != 0) return;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            Optional<PersistedRun> run = TowerRuns.forPlayer(player.getUUID());
            if (run.isEmpty() || run.get().state().isTerminal()) {
                if (TowerCues.showing(player.getUUID())) TowerCues.clear(player);
                continue;
            }
            boolean battle = com.cobbletowers.battle.cobblemon.CobblemonBattleAdapter.inBattle(player);
            if (run.get().state() != RunState.INTERMISSION || !member(run.get(), player)) {
                TowerCues.live(player, Tracker.NONE, Arrow.NONE, battle);
                continue;
            }
            TowerCues.live(player, trackerOf(server, run.get(), player, now), arrowOf(server, run.get(), player), battle);
        }
        beacons(server);
        if (ticks % (EVERY * 2) == 0) sparkle(server);
    }

    private static boolean member(PersistedRun run, ServerPlayer player) {
        return IntermissionService.members(run).stream().anyMatch(participant -> participant.playerId().equals(player.getUUID()));
    }

    // ---- the tracker ----------------------------------------------------------------------------------------------------------------

    static Tracker trackerOf(MinecraftServer server, PersistedRun run, ServerPlayer viewer, long now) {
        IntermissionRound round = IntermissionService.roundOf(run.runId());
        TowerDefinition tower = TowerDefinitionRegistry.content().towers().get(run.towerId());
        String right;
        if (round != null && round.counting()) right = "Next floor in " + round.secondsLeft(now);
        else if (round != null && round.walking()) right = "Climb  " + clock(round.walkSecondsLeft(now));
        else if (tower != null) right = "Floor " + tower.contentFloor(run.floorIndex()) + " / " + tower.floorCount();
        else right = "";

        List<Row> rows = new ArrayList<>();
        Optional<PersistedDraft> draft = run.modifiers().draft();
        String kind = run.modifiers().routeKindAtFloor(run.floorIndex());
        if (com.cobbletowers.echo.EchoDuels.active(server, run.runId())) rows.add(new Row("duel", "Finish " + com.cobbletowers.trick.TrickOrTreatService.exhibitionName(run)));
        int ascend = CycleEnd.nextAscension(run);
        if (run.modifiers().hasOpenDraft() && ascend > 0) {
            // the top hall has no stairs (owner, 4 Dec 2026: a player at floor 100 looked for one): the vote itself takes the team up
            rows.add(new Row("vote", "Vote a door: it takes you straight up to Ascension " + ascend));
        } else if (run.modifiers().hasOpenDraft()) {
            rows.add(new Row("vote", draft.map(PersistedDraft::route).orElse(false) ? "Vote the next lane at the pedestals" : "Vote at the pedestals"));
        } else if (kind != null && !kind.isEmpty()) {
            rows.add(new Row("done", "Lane chosen: " + com.cobbletowers.route.RouteText.stopName(kind)));
        }
        // the market's lines stay only while the team is still in its hall (not once the stair has taken them up)
        boolean inHall = round == null || !round.walking() || round.climbing();
        if (BlackMarket.open(run) && inHall) {
            if (BlackMarket.sold(run).isPresent()) rows.add(new Row("done", "Relic bought at the Black Market"));
            else if (IntermissionService.marketWarned(run.runId()) && BlackMarket.visitors(run.runId()).isEmpty()) {
                rows.add(new Row("market", "Black Market open  ·  nobody has visited"));
            } else rows.add(new Row("market", "Black Market open  ·  one relic for the party"));
        }
        if (ascend > 0) rows.add(new Row("do", "Or cash out at the stand to keep your loot"));
        if (round != null && round.walking()) {
            Row climb = round.climbing() ? new Row("climb", "Climb the stair together") : new Row("door", "Walk to the arena door together");
            // the bar shows one step, the first not done: whoever has been to the stall and bought nothing is told to climb, the market second
            boolean seen = viewer != null && BlackMarket.visitors(run.runId()).contains(viewer.getUUID());
            int market = seen && !rows.isEmpty() && rows.getLast().mark().equals("market") ? rows.size() - 1 : rows.size();
            rows.add(market, climb);
        }
        if (rows.isEmpty()) return Tracker.NONE;
        // Tinselpeak: how much of the day's Tinsel this player has earned, last, as a status rather than a thing to do
        if (tower != null && viewer != null) com.cobbletowers.trick.TinselPay.todayRow(server, run, tower, viewer.getUUID()).ifPresent(rows::add);
        return new Tracker(ascend > 0 ? "TOWER CONQUERED" : "INTERMISSION", right, List.copyOf(rows));
    }

    private static String clock(int seconds) {
        return seconds / 60 + ":" + String.format(java.util.Locale.ROOT, "%02d", seconds % 60);
    }

    // ---- the arrow and the beacon -----------------------------------------------------------------------------------------------------

    /** Toward the merchant while the Black Market has something to sell and this player has not been to his stall. */
    static Arrow arrowOf(MinecraftServer server, PersistedRun run, ServerPlayer player) {
        if (!BlackMarket.open(run) || BlackMarket.sold(run).isPresent() || BlackMarket.visitors(run.runId()).contains(player.getUUID())) return Arrow.NONE;
        IntermissionRound round = IntermissionService.roundOf(run.runId());
        if (round != null && round.walking() && !round.climbing()) return Arrow.NONE;       // already up the stair
        Optional<Vec3> stand = com.cobbletowers.vendor.VendorNpc.standOf(server, run);
        if (stand.isEmpty()) return Arrow.NONE;
        double dx = stand.get().x - player.getX(), dz = stand.get().z - player.getZ();
        double distance = Math.sqrt(dx * dx + dz * dz);
        if (distance < NEAR_BLOCKS) return Arrow.NONE;
        String side = com.cobbletowers.cue.CueArrow.sideOf(player.getYRot(), dx, dz);
        if (side.isEmpty()) return Arrow.NONE;
        return new Arrow(side, "Gilded Merchant", Math.round(distance) + " blocks");
    }

    /** Hangs a gold "!" over the stall of every run whose Black Market waits, and takes it down after. */
    private static void beacons(MinecraftServer server) {
        ServerLevel level = com.cobbletowers.instance.TowerDimension.level(server);
        if (level == null) return;
        Map<UUID, net.minecraft.world.entity.Entity> wanted = new HashMap<>();
        for (PersistedRun run : TowerRuns.all()) {
            if (!BlackMarket.open(run) || BlackMarket.sold(run).isPresent()) continue;
            com.cobbletowers.vendor.VendorNpc.vendorOf(server, run).ifPresent(vendor -> wanted.put(run.runId(), vendor));
        }
        for (UUID runId : List.copyOf(BEACONS.keySet())) {
            if (!wanted.containsKey(runId)) {
                BEACONS.remove(runId).destroy();
                FITS.remove(runId);
            }
        }
        for (Map.Entry<UUID, net.minecraft.world.entity.Entity> e : wanted.entrySet()) {
            if (BEACONS.containsKey(e.getKey())) continue;
            ElementHolder holder = new BeaconHolder();
            // a bold gold "!" in the clear air over the stall, drawn through blocks like a waypoint: the awning's front and the hall's
            // beams stand between most of the hall and that air. No backing tile: through blocks, text and tile are drawn in no fixed
            // order and the tile can land on top of the glyph
            double[] fit = fitOver(level, e.getValue().position());
            holder.addElement(beaconMark(fit));
            // on the merchant mob, like his name tag: it is sent to whoever is tracking him
            EntityAttachment.ofTicking(holder, e.getValue());
            BEACONS.put(e.getKey(), holder);
            FITS.put(e.getKey(), fit);
            com.cobbletowers.TowerLog.info("Run {}: Black Market beacon over the merchant at {} (offset {}, scale {})", e.getKey(),
                    e.getValue().blockPosition(), String.format(java.util.Locale.ROOT, "%.1f %.1f %.1f", fit[0], fit[1], fit[2]), String.format(java.util.Locale.ROOT, "%.1f", fit[3]));
        }
    }

    /** A beacon not sent to players whose cue level is Off ({@code /tower cues}). */
    private static final class BeaconHolder extends ElementHolder {
        @Override
        public boolean startWatching(net.minecraft.server.network.ServerGamePacketListenerImpl connection) {
            if (!TowerCues.level(connection.player).showsBeacon()) return false;
            return super.startWatching(connection);
        }
    }

    /**
     * A player changed their cue level: takes the "!" away at once if they turned cues off. Turned back on, it comes back the next time the
     * merchant comes into their view (a new Black Market, or walking back into his hall).
     */
    public static void levelChanged(ServerPlayer player) {
        if (TowerCues.level(player).showsBeacon()) return;
        for (ElementHolder holder : BEACONS.values()) holder.stopWatching(player.connection);
    }

    private static TextDisplayElement beaconMark(double[] fit) {
        TextDisplayElement mark = new TextDisplayElement(Component.literal("!").withStyle(st -> st.withBold(true).withColor(0xF6D270)));
        mark.setBillboardMode(Display.BillboardConstraints.CENTER);
        float scale = (float) fit[3];
        mark.setScale(new Vector3f(scale, scale, scale));
        mark.setBackground(0);
        mark.setSeeThrough(true);
        mark.setBrightness(new Brightness(15, 15));
        mark.setViewRange(1.5f);
        mark.setOffset(new Vec3(fit[0], fit[1], fit[2]));
        return mark;
    }

    /** Blocks of height one point of text-display scale takes (a 10-pixel line at 1/40 block a pixel). */
    private static final double BLOCKS_PER_SCALE = 0.25;

    /**
     * Where the "!" hangs over a merchant at {@code stand}: {x offset, y offset, z offset, scale}. Each hall's stall has a different
     * roof and ceiling, so this looks straight up: past the awning, then the open air above it until the next block, and sizes the
     * mark to that air.
     */
    static double[] fitOver(ServerLevel level, Vec3 stand) {
        net.minecraft.core.BlockPos feet = net.minecraft.core.BlockPos.containing(stand);
        int dy = 2;
        while (dy <= 6 && level.getBlockState(feet.above(dy)).isAir()) dy++;      // up to the awning
        if (dy > 6) return new double[] {0, 3.2, 0, 5.0};                         // no roof over him: float above his head
        while (dy <= 8 && !level.getBlockState(feet.above(dy)).isAir()) dy++;     // through it
        int bottom = dy;
        while (dy <= bottom + 8 && level.getBlockState(feet.above(dy)).isAir()) dy++;  // the clear air above
        double room = dy - bottom;
        double scale = Math.max(2.5, Math.min(6.5, (room - 0.3) / BLOCKS_PER_SCALE));
        return new double[] {0, bottom - (stand.y - feet.getY()) + 0.15, 0, scale};
    }

    /** A soft sparkle under each waiting stall's "!". */
    private static void sparkle(MinecraftServer server) {
        ServerLevel level = com.cobbletowers.instance.TowerDimension.level(server);
        if (level == null) return;
        for (Map.Entry<UUID, ElementHolder> e : BEACONS.entrySet()) {
            var attachment = e.getValue().getAttachment();
            if (attachment == null) continue;
            Vec3 at = attachment.getPos();
            double[] fit = FITS.get(e.getKey());
            if (fit == null) continue;
            level.sendParticles(ParticleTypes.END_ROD, at.x + fit[0], at.y + fit[1] - 0.2, at.z + fit[2], 2, 0.2, 0.2, 0.2, 0.01);
        }
    }

    static void clear() {
        BEACONS.values().forEach(ElementHolder::destroy);
        BEACONS.clear();
        FITS.clear();
    }
}
