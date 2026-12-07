package com.cobbletowers.intermission;

import com.cobbletowers.TowerLog;
import com.cobbletowers.api.tower.RunState;
import com.cobbletowers.ascension.AscensionPolicy;
import com.cobbletowers.definition.FloorDoor;
import com.cobbletowers.definition.FloorLayout;
import com.cobbletowers.definition.TowerDefinition;
import com.cobbletowers.definition.TowerDefinitionRegistry;
import com.cobbletowers.persistence.PersistedParticipant;
import com.cobbletowers.persistence.PersistedRun;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/**
 * The end of an Ascension cycle (owner, 29 Nov 2026): the party has beaten the tower's last floor, its loot is banked, and the doors climb on into a
 * harder Ascension with richer loot. The moment is told three ways: a title with a victory sound and sparks as the party arrives in the hall, the
 * board over the doors turned into a banner ({@link com.cobbletowers.route.wall.RouteWalls}), and a cash-out stand in the hall for a party that
 * would rather stop ({@link CashOutStand}).
 */
public final class CycleEnd {

    /** How far into the hall the cash-out stand stands, from the doors' pedestals: well clear of the route cards and the way to each door. */
    static final double STAND_OUT = 6.0;

    private static final Map<UUID, CashOutStand> STANDS = new ConcurrentHashMap<>();

    private CycleEnd() {}

    /** The Ascension the doors lead into when the run sits in the hall at the end of a cycle; 0 anywhere else. */
    public static int nextAscension(PersistedRun run) {
        if (run.state() != RunState.INTERMISSION || run.options().isTrial()) return 0;
        TowerDefinition tower = TowerDefinitionRegistry.content().towers().get(run.towerId());
        if (tower == null || !tower.ascension() || !AscensionPolicy.isCycleEnd(run.floorIndex(), tower.floorCount())) return 0;
        return tower.ascensionOf(run.floorIndex()) + 1;
    }

    /**
     * The party has just walked into the hall: at the end of a cycle, the sound and the sparks at once, and the title as soon as each player can see
     * it. The Tower Completion screen opens at the same moment and would cover it (owner, 30 Nov 2026), so a player's title waits until that screen
     * is closed: a short wait for it to open, then a look every half second.
     */
    static void onArrival(MinecraftServer server, PersistedRun run) {
        int next = nextAscension(run);
        if (next <= 0) return;
        long now = System.currentTimeMillis();
        for (PersistedParticipant participant : IntermissionService.members(run)) {
            ServerPlayer player = server.getPlayerList().getPlayer(participant.playerId());
            if (player == null) continue;
            player.playNotifySound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.MASTER, 0.9f, 1.0f);
            if (player.level() instanceof ServerLevel level) {
                Vec3 at = player.position();
                level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, at.x, at.y + 1.2, at.z, 40, 0.6, 0.8, 0.6, 0.35);
                level.sendParticles(ParticleTypes.FIREWORK, at.x, at.y + 2.2, at.z, 24, 0.8, 0.4, 0.8, 0.08);
            }
            TITLES.put(player.getUUID(), new Waiting(run.runId(), now + TITLE_WAIT_MILLIS, now + TITLE_GIVE_UP_MILLIS));
        }
        TowerLog.info("Run {} conquered its tower: the doors lead into Ascension {}", run.runId(), next);
    }

    /** The page that covers the title while it is open. */
    static final String COMPLETION_PAGE = "ascensionlib_completion";
    /** How long a title waits for the completion screen to open before it shows anyway; how long it waits for the screen to close at most. */
    static final long TITLE_WAIT_MILLIS = 3_000, TITLE_GIVE_UP_MILLIS = 10 * 60_000;

    private record Waiting(UUID runId, long from, long until) {}

    private static final Map<UUID, Waiting> TITLES = new ConcurrentHashMap<>();
    /** Each player's hint callout, due once their title has faded. */
    private static final Map<UUID, Waiting> HINTS = new ConcurrentHashMap<>();
    private static long lastLook;

    static {
        // the stands' entities go with the world; only the references are dropped
        com.cobbletowers.ServerState.onStop(STANDS::clear);
        com.cobbletowers.ServerState.onStop(TITLES::clear);
        com.cobbletowers.ServerState.onStop(HINTS::clear);
    }

    /** Every half second: shows each waiting title whose player has nothing covering it. */
    static void tick(MinecraftServer server, long now) {
        if ((TITLES.isEmpty() && HINTS.isEmpty()) || now - lastLook < 500) return;
        lastLook = now;
        for (Map.Entry<UUID, Waiting> e : List.copyOf(HINTS.entrySet())) {
            Waiting w = e.getValue();
            if (now < w.from()) continue;
            HINTS.remove(e.getKey());
            ServerPlayer player = server.getPlayerList().getPlayer(e.getKey());
            var run = com.cobbletowers.runtime.TowerRuns.get(w.runId());
            if (player != null && run.isPresent() && nextAscension(run.get()) > 0) hint(player, nextAscension(run.get()));
        }
        for (Map.Entry<UUID, Waiting> e : List.copyOf(TITLES.entrySet())) {
            Waiting w = e.getValue();
            ServerPlayer player = server.getPlayerList().getPlayer(e.getKey());
            var run = com.cobbletowers.runtime.TowerRuns.get(w.runId());
            if (player == null || now > w.until() || run.isEmpty() || nextAscension(run.get()) <= 0) {
                TITLES.remove(e.getKey());
                continue;
            }
            if (now < w.from() || COMPLETION_PAGE.equals(com.cobbletowers.webgui.WebGuiBridge.openPage(player))) continue;
            TITLES.remove(e.getKey());
            title(player, nextAscension(run.get()));
            HINTS.put(e.getKey(), new Waiting(w.runId(), now + HINT_AFTER_MILLIS, now + HINT_AFTER_MILLIS));
        }
    }

    static void title(ServerPlayer player, int next) {
        Component title = Component.literal("TOWER CONQUERED").setStyle(Style.EMPTY.withColor(0xF2C744).withBold(true));
        Component subtitle = Component.literal("Ascend into Ascension " + next + " for more, or cash out at the stand.").setStyle(Style.EMPTY.withColor(0xFFFFFF));
        player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 70, 20));
        player.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
        player.connection.send(new ClientboundSetTitleTextPacket(title));
        player.playNotifySound(SoundEvents.PLAYER_LEVELUP, SoundSource.MASTER, 0.6f, 1.2f);
    }

    /**
     * The top hall has no stairs up (owner, 4 Dec 2026: a player at floor 100 looked for one), so a callout says how the way up works. It waits
     * for the title above to fade ({@link #HINT_AFTER_MILLIS}): the title is drawn over the callout's slot.
     */
    static void hint(ServerPlayer player, int next) {
        com.cobbletowers.cue.TowerCues.show(player, com.cobbletowers.cue.TowerCues.callout("ASCENSION " + next, com.cobbletowers.cue.TowerCues.GOLD,
                "No stairs here: vote a door", "The vote takes the team straight up to Ascension " + next + "  ·  or cash out at the stand",
                "", 7), null, false);
    }

    /** How long after the title the hint follows: the title's fade-in, stay and most of its fade-out (10 + 70 + 10 ticks). */
    static final long HINT_AFTER_MILLIS = 4_500;

    /** Puts up (or keeps) the run's cash-out stand while it sits in the hall at the end of a cycle; takes it down anywhere else. */
    static void stand(ServerLevel level, PersistedRun run, FloorLayout layout, BlockPos origin) {
        CashOutStand shown = STANDS.get(run.runId());
        if (nextAscension(run) <= 0 || layout.doors().isEmpty()) {
            if (shown != null) drop(run.runId());
            return;
        }
        if (shown != null && !shown.isGone()) return;
        Vec3 at = spot(layout.doors(), origin);
        STANDS.put(run.runId(), new CashOutStand(level, run.runId(), run.towerId(), at));
        TowerLog.info("Run {}: cash-out stand put up at {}", run.runId(), BlockPos.containing(at).toShortString());
    }

    /**
     * In the hall, {@value #STAND_OUT} blocks out from the pedestals, half way between the first door's and the middle door's: in sight of the party as
     * it turns from the doors, and never in front of a route card or on the way to a door.
     */
    static Vec3 spot(List<FloorDoor> doors, BlockPos origin) {
        FloorDoor middle = doors.get(doors.size() / 2);
        BlockPos stand = middle.pedestal().in(origin);
        BlockPos low = middle.open().minIn(origin);
        BlockPos high = middle.open().maxIn(origin);
        double dx = stand.getX() + 0.5 - (low.getX() + high.getX() + 1) / 2.0;
        double dz = stand.getZ() + 0.5 - (low.getZ() + high.getZ() + 1) / 2.0;
        double len = Math.max(0.001, Math.hypot(dx, dz));
        BlockPos first = doors.get(0).pedestal().in(origin);
        double sideX = doors.size() > 1 ? (first.getX() - stand.getX()) / 2.0 : 0, sideZ = doors.size() > 1 ? (first.getZ() - stand.getZ()) / 2.0 : 0;
        return new Vec3(stand.getX() + 0.5 + dx / len * STAND_OUT + sideX, stand.getY(), stand.getZ() + 0.5 + dz / len * STAND_OUT + sideZ);
    }

    /** The run has left the hall or ended: its stand goes. */
    public static void drop(UUID runId) {
        CashOutStand shown = STANDS.remove(runId);
        if (shown != null) shown.destroy();
    }
}
