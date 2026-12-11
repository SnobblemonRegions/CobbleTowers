package com.cobbletowers.hub;

import com.cobbletowers.definition.AchievementRegistry;
import com.cobbletowers.definition.TowerDefinition;
import com.cobbletowers.definition.TowerDefinitionRegistry;
import com.cobbletowers.definition.TrialPoolDefinition;
import com.cobbletowers.mastery.LeaderboardRules.Board;
import com.cobbletowers.mastery.LeaderboardRules.Entry;
import com.cobbletowers.mastery.LeaderboardRules.Key;
import com.cobbletowers.mastery.LeaderboardRules.Member;
import com.cobbletowers.mastery.LeaderboardRules.Mode;
import com.cobbletowers.network.TrackStatePayload;
import com.cobbletowers.persistence.TowerLeaderboardStore;
import com.cobbletowers.persistence.TowerMasteryStore;
import com.cobbletowers.persistence.TowerSeasonProgressStore;
import com.cobbletowers.season.SeasonPoints;
import com.cobbletowers.season.Seasons;
import com.cobbletowers.track.TrackService;
import com.cobbletowers.trial.TrialSchedule;
import com.cobbletowers.trial.TrialService;
import com.mojang.authlib.GameProfile;
import eu.pb4.polymer.virtualentity.api.ElementHolder;
import eu.pb4.polymer.virtualentity.api.attachment.ChunkAttachment;
import eu.pb4.polymer.virtualentity.api.elements.InteractionElement;
import eu.pb4.polymer.virtualentity.api.elements.ItemDisplayElement;
import eu.pb4.polymer.virtualentity.api.elements.TextDisplayElement;
import eu.pb4.polymer.virtualentity.api.elements.VirtualElement;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Brightness;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Display;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The Records Hall's live parts (owner, 20 Nov 2026). Everyone sees the same leaderboard wall (today's Daily and this week's Weekly top
 * ten, and each tower's deepest Ascension) and the season's top three as statues on the rank dais. Each player inside sees only their
 * own season track (the tier marks they have passed lit in the floor ring, and the Season Keep on the dais's front step, a little castle
 * whose roof lifts off as they walk up, whose turrets' crystals light for each tower they have conquered, and whose screen holds the track), their own trophies on every tower's case, and their own rank at the door. Display entities only, never saved; rebuilt from the stores every few seconds.
 */
final class RecordsHall {

    /** How often the hall re-reads the stores, in ticks. */
    private static final int EVERY = 100;
    private static final int BOARD_ROWS = 10;
    /** How long an earned trophy takes to turn a quarter, in ticks. */
    private static final int SPIN_TICKS = 40;
    /** The Season Keep: how near lifts its roof (blocks), how long the roof takes to rise, and the preview's bob. */
    private static final double NEAR = 4.5;
    private static final int LID_TICKS = 14, BOB_TICKS = 30;
    /** The crane's winch wheel turns in steps while the roof moves: how long each step takes (ticks) and how far it turns (degrees; under
     *  180, so the display turns the way it is told). */
    private static final int WHEEL_TICKS = 5;
    private static final float WHEEL_STEP = 100;
    /** The size of the keep's displays' culling box (blocks): it is near three blocks across and two and a half high. */
    private static final float KEEP_SIZE = 3.4f;

    private static Wall wall;
    private static final Map<UUID, View> VIEWS = new HashMap<>();

    private RecordsHall() {}

    /** Re-reads a player's own parts of the hall now (after a claim at the Season Chest), if they are inside. */
    static void refreshFor(ServerPlayer player) {
        View view = VIEWS.get(player.getUUID());
        if (view != null) view.refresh(player.server, player);
    }

    static void clear() {
        if (wall != null) wall.destroy();
        wall = null;
        VIEWS.values().forEach(View::destroy);
        VIEWS.clear();
    }

    static void tick(MinecraftServer server, PartyService.Hub hub) {
        Optional<HubLayout.Records> found = hub.layout().records();
        if (found.isEmpty()) return;
        HubLayout.Records records = found.get();
        BlockPos at = hub.origin().offset((int) records.centre().x(), (int) records.centre().y(), (int) records.centre().z());
        if (!hub.level().hasChunk(at.getX() >> 4, at.getZ() >> 4)) return;
        Vec3 centre = new Vec3(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        long now = server.getTickCount();
        if (wall == null || wall.getAttachment() == null) {
            if (wall != null) wall.destroy();
            wall = new Wall(hub.level(), centre, records);
        }
        if (now >= wall.due) {
            wall.due = now + EVERY;
            wall.refresh(server);
        }
        // one view per player inside; it goes when they leave
        for (ServerPlayer p : hub.level().players()) {
            boolean inside = records.inside(p.getX() - hub.origin().getX(), p.getY() - hub.origin().getY(), p.getZ() - hub.origin().getZ());
            View view = VIEWS.get(p.getUUID());
            if (inside && (view == null || view.getAttachment() == null)) {
                if (view != null) view.destroy();
                view = new View(hub.level(), centre, records, p.getUUID());
                VIEWS.put(p.getUUID(), view);
            }
            if (inside && now >= view.due) {
                view.due = now + EVERY;
                view.refresh(server, p);
            }
            if (inside) view.animate(p, now);
        }
        VIEWS.entrySet().removeIf(e -> {
            ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
            boolean gone = p == null || p.level() != hub.level() || !records.inside(p.getX() - hub.origin().getX(),
                    p.getY() - hub.origin().getY(), p.getZ() - hub.origin().getZ());
            if (gone) e.getValue().destroy();
            return gone;
        });
    }

    // ---- shared helpers --------------------------------------------------------------------------------------------------------------

    /** A point of the layout (structure coordinates) as an offset from the holder, which sits on the middle of the hall's centre block. */
    private static Vec3 local(HubLayout.Point p, HubLayout.Records r) {
        return new Vec3(p.x() - ((int) r.centre().x() + 0.5), p.y() - (int) r.centre().y(), p.z() - ((int) r.centre().z() + 0.5));
    }

    /** A point in a trophy case's own frame (blocks; +z out into the hall, origin the panel's face at floor level) as an offset from the holder. */
    private static Vec3 inCase(HubLayout.Shelf shelf, HubLayout.Records r, Vec3 p) {
        Vector3f v = new Quaternionf().rotateY((float) Math.toRadians(shelf.facing())).transform(new Vector3f((float) p.x, (float) p.y, (float) p.z));
        return local(shelf.at(), r).add(v.x, v.y, v.z);
    }

    /** The case's (and its trophies') light: steady, a little under full so the model's own face shading still reads. */
    private static final Brightness CASE_LIGHT = new Brightness(12, 12);
    private static final Brightness FULL = new Brightness(15, 15);

    /** A model part (a case chunk, a trophy, a medal) at {@code offset}, turned to face the hall. An item display draws its model half
     *  turned, so the turn is the case's facing plus 180. */
    private static ItemDisplayElement part(ElementHolder holder, ItemStack stack, Vec3 offset, float facing, boolean bright, float size) {
        ItemDisplayElement e = new ItemDisplayElement(stack);
        e.setModelTransformation(ItemDisplayContext.NONE);
        e.setBrightness(bright ? FULL : CASE_LIGHT);
        e.setViewRange(0.8f);
        e.setShadowRadius(0f);
        e.setDisplaySize(size, size);
        e.setOffset(offset);
        e.setLeftRotation(new Quaternionf().rotateY((float) Math.toRadians(facing + 180)));
        return holder.addElement(e);
    }

    private static TextDisplayElement text(ElementHolder holder, Vec3 offset, float scale, int width, boolean billboard) {
        TextDisplayElement t = new TextDisplayElement(Component.empty());
        t.setBillboardMode(billboard ? Display.BillboardConstraints.CENTER : Display.BillboardConstraints.FIXED);
        t.setTextAlignment(Display.TextDisplay.Align.CENTER);
        t.setLineWidth(width);
        t.setBackground(billboard ? 0xB0080710 : 0);
        t.setShadow(true);
        t.setBrightness(new Brightness(15, 15));
        t.setViewRange(1.0f);
        t.setScale(new Vector3f(scale, scale, scale));
        t.setOffset(offset);
        return holder.addElement(t);
    }

    private static ItemDisplayElement item(ElementHolder holder, Vec3 offset, float scale) {
        ItemDisplayElement e = new ItemDisplayElement(ItemStack.EMPTY);
        e.setModelTransformation(ItemDisplayContext.FIXED);
        e.setBillboardMode(Display.BillboardConstraints.VERTICAL);
        e.setScale(new Vector3f(scale, scale, scale));
        e.setBrightness(new Brightness(15, 15));
        e.setViewRange(0.8f);
        e.setShadowRadius(0f);
        e.setOffset(offset);
        return holder.addElement(e);
    }

    private static String nameOf(MinecraftServer server, UUID id) {
        return PlayerNames.orElse(server, id, "Someone");
    }

    private static String towerName(ResourceLocation id) {
        TowerDefinition tower = TowerDefinitionRegistry.content().towers().get(id);
        return tower == null ? id.getPath() : tower.displayName();
    }

    // ---- the wall and the statues (everyone) ---------------------------------------------------------------------------------------

    /** The leaderboard wall's three columns and the rank dais' three statues. */
    private static final class Wall extends ElementHolder {

        private final TextDisplayElement[] heads = new TextDisplayElement[3], bodies = new TextDisplayElement[3];
        private final ItemDisplayElement[] busts = new ItemDisplayElement[3];
        private final TextDisplayElement[] plates = new TextDisplayElement[3];
        private final UUID[] shownBust = new UUID[3];
        private final List<ResourceLocation> towers;
        /** The tick of the next re-read; the hub ticks every few ticks, so a due time, not a remainder. */
        long due;
        private String shown = "";

        Wall(ServerLevel level, Vec3 centre, HubLayout.Records r) {
            towers = r.shelves().stream().map(HubLayout.Shelf::tower).toList();
            Quaternionf face = new Quaternionf().rotateY((float) Math.toRadians(r.boardFacing()));
            for (int i = 0; i < 3 && i < r.board().size(); i++) {
                Vec3 top = local(r.board().get(i), r);
                heads[i] = text(this, top.add(0, -0.4, 0), 1.6f, 120, false);
                heads[i].setLeftRotation(face);
                bodies[i] = text(this, top.add(0, -6.2, 0), 1.25f, 190, false);
                bodies[i].setLeftRotation(face);
            }
            for (int i = 0; i < 3 && i < r.statues().size(); i++) {
                Vec3 top = local(r.statues().get(i), r);
                busts[i] = item(this, top.add(0, 0.75, 0), 1.7f);
                plates[i] = text(this, top.add(0, 2.05, 0), 0.8f, 200, true);
            }
            // each tower's trophy case, in its own stone (the trophies on it are each viewer's own)
            TrophyModels.Layout cases = TrophyModels.layout();
            for (HubLayout.Shelf shelf : r.shelves()) {
                String tower = shelf.tower().getPath();
                for (AltarModels.Chunk c : cases.cases().getOrDefault(tower, cases.cases().get("neutral"))) {
                    part(this, TrophyModels.chunk(c.model()), inCase(shelf, r, c.at()), shelf.facing(), c.glow(), 3.5f);
                }
            }
            ChunkAttachment.ofTicking(this, level, centre);
        }

        void refresh(MinecraftServer server) {
            List<Component> h = new ArrayList<>(), b = new ArrayList<>();
            column(server, TrialPoolDefinition.Kind.DAILY, h, b);
            ascension(server, towers, h, b);
            column(server, TrialPoolDefinition.Kind.WEEKLY, h, b);
            String key = h.toString() + b;
            if (!key.equals(shown)) {
                shown = key;
                for (int i = 0; i < 3; i++) {
                    if (heads[i] == null) continue;
                    heads[i].setText(h.get(i));
                    bodies[i].setText(b.get(i));
                }
            }
            statues(server);
        }

        private static void column(MinecraftServer server, TrialPoolDefinition.Kind kind, List<Component> h, List<Component> b) {
            boolean daily = kind == TrialPoolDefinition.Kind.DAILY;
            int colour = daily ? 0xF2C744 : 0xC58CFF;
            Optional<TrialSchedule.Instance> trial = TrialService.current(kind);
            h.add(Component.literal(daily ? "DAILY TRIAL" : "WEEKLY TRIAL").withColor(colour).withStyle(ChatFormatting.BOLD));
            if (trial.isEmpty()) {
                b.add(Component.literal("No trial running").withColor(0x8A8F9C));
                return;
            }
            TowerLeaderboardStore store = TowerLeaderboardStore.get(server);
            List<Entry> rows = new ArrayList<>();
            for (Mode mode : List.of(Mode.SOLO, Mode.TEAM)) rows.addAll(store.top(new Key(Board.TRIAL, trial.get().boardId(), mode), BOARD_ROWS));
            rows.sort(Comparator.comparingLong(Entry::value).reversed().thenComparingLong(Entry::at));
            MutableComponent body = Component.literal(trial.get().title()).withColor(0xDCE0EC);
            if (rows.isEmpty()) body.append(Component.literal("\n\nNo scores yet.\nBe the first.").withColor(0x8A8F9C));
            for (int i = 0; i < Math.min(BOARD_ROWS, rows.size()); i++) {
                Entry e = rows.get(i);
                body.append(Component.literal("\n" + (i + 1) + ".  ").withColor(i == 0 ? colour : 0xA0A6B4));
                body.append(Component.literal(names(e.players())).withColor(0xFFFFFF));
                body.append(Component.literal("  " + e.value()).withColor(0x96E6A0));
            }
            b.add(body);
        }

        private static void ascension(MinecraftServer server, List<ResourceLocation> towers, List<Component> h, List<Component> b) {
            h.add(Component.literal("DEEPEST ASCENSION").withColor(0x6FD3E8).withStyle(ChatFormatting.BOLD));
            TowerLeaderboardStore store = TowerLeaderboardStore.get(server);
            MutableComponent body = Component.literal("Best climb in each tower").withColor(0xDCE0EC);
            for (ResourceLocation tower : towers) {
                Optional<Entry> best = List.of(Mode.SOLO, Mode.TEAM).stream()
                        .flatMap(m -> store.top(new Key(Board.ASCENSION, tower, m), 1).stream())
                        .max(Comparator.comparingLong(Entry::value).thenComparing(Comparator.comparingLong(Entry::at).reversed()));
                body.append(Component.literal("\n\n" + towerName(tower)).withColor(0xF2C744));
                body.append(best.isEmpty() ? Component.literal("\nnot climbed yet").withColor(0x8A8F9C)
                        : Component.literal("\nAscension " + best.get().value() + "  ").withColor(0x96E6A0)
                                .append(Component.literal(names(best.get().players())).withColor(0xFFFFFF)));
            }
            b.add(body);
        }

        private static String names(List<Member> players) {
            String all = players.stream().map(Member::name).collect(Collectors.joining(", "));
            return all.length() > 26 ? all.substring(0, 25) + "…" : all;
        }

        /** The season's top three: a bust of each and their points; an empty plinth says what it waits for. */
        private void statues(MinecraftServer server) {
            Optional<Integer> season = Seasons.viewNumber();
            List<Map.Entry<UUID, SeasonPoints.Progress>> top = season.isEmpty() ? List.of()
                    : TowerSeasonProgressStore.get(server).top(season.get(), 3);
            int[] colours = {0xF2C744, 0xDCE0EC, 0xE0A070};
            for (int i = 0; i < 3; i++) {
                if (busts[i] == null) continue;
                if (i >= top.size()) {
                    shownBust[i] = null;
                    busts[i].setItem(ItemStack.EMPTY);
                    plates[i].setText(Component.literal("#" + (i + 1) + "\n").withColor(colours[i])
                            .append(Component.literal(season.isEmpty() ? "No season running" : "Unclaimed this season").withColor(0x8A8F9C)));
                    continue;
                }
                UUID id = top.get(i).getKey();
                plates[i].setText(Component.literal("#" + (i + 1) + "  ").withColor(colours[i]).withStyle(ChatFormatting.BOLD)
                        .append(Component.literal(nameOf(server, id)).withColor(0xFFFFFF))
                        .append(Component.literal("\n" + top.get(i).getValue().total() + " season points").withColor(0xA0A6B4)));
                if (!id.equals(shownBust[i])) {
                    shownBust[i] = id;
                    int slot = i;
                    bust(server, busts[i], id, () -> id.equals(shownBust[slot]));
                }
            }
        }

        /** A player head with that player's skin; an online player's profile has it already, others are looked up off the thread. */
        private static void bust(MinecraftServer server, ItemDisplayElement element, UUID id, java.util.function.BooleanSupplier stillShown) {
            ServerPlayer online = server.getPlayerList().getPlayer(id);
            GameProfile profile = online != null ? online.getGameProfile() : new GameProfile(id, nameOf(server, id));
            element.setItem(head(new ResolvableProfile(profile)));
            if (online == null) {
                // a lookup that comes back after the plinth has moved on to someone else is dropped (audit, 25 Nov 2026)
                new ResolvableProfile(profile).resolve().thenAcceptAsync(resolved -> {
                    if (stillShown.getAsBoolean()) element.setItem(head(resolved));
                }, server);
            }
        }

        private static ItemStack head(ResolvableProfile profile) {
            ItemStack stack = new ItemStack(Items.PLAYER_HEAD);
            stack.set(DataComponents.PROFILE, profile);
            return stack;
        }
    }

    // ---- one player's own records ------------------------------------------------------------------------------------------------

    /** The track markers, trophies and rank plate one player sees; nobody else is sent them. */
    private static final class View extends ElementHolder {

        private final UUID owner;
        long due;
        private int openedAt = Integer.MIN_VALUE / 2;
        private final List<ItemDisplayElement> inlays = new ArrayList<>();
        /** The Season Keep: its roof (the lid, and its lit window and gem), the hoard under it, the next reward floating over the hoard, each
         *  turret's crystal (lit once the viewer has cleared a full cycle of that tower), and where the keep is. */
        private final ItemDisplayElement chestLid, chestLidGlow, chestHoard, chestPreview;
        /** The crane: its winch wheel (turned in steps) and the rope from its pulley to the hook (stretched as the roof moves). */
        private final ItemDisplayElement chestWheel, chestRope;
        private float wheelAngle;
        private int wheelSteps, wheelDir;
        private long wheelDue;
        private final Map<String, ItemDisplayElement> crystals = new HashMap<>();
        private final Map<String, Boolean> crystalLit = new HashMap<>();
        private final List<Target> crystalTargets = new ArrayList<>();
        private final Vec3 chestAt;
        private final float chestFacing;
        private ItemStack preview = ItemStack.EMPTY;
        private int ready;
        /** How high the roof was last sent (blocks; -1 before the first), when the motes and sparkles next rise, and the preview's bob. */
        private float lid = -1;
        private long moteDue, bobDue;
        private boolean bobUp;
        private final Map<ResourceLocation, Case> cases = new HashMap<>();
        private final TextDisplayElement rank;
        private final HubLayout.Records records;
        /** The spin's next step, its angle, and what the viewer was last told they are looking at (and when to say it again). */
        private long spinDue, hintDue;
        private float spin;
        private Target gazed;

        /** One tower's case as this viewer sees it: a ladder trophy (and its glow part and light pool) per family, a medal per one-off feat. */
        private static final class Case {
            final HubLayout.Shelf shelf;
            final Map<String, ItemDisplayElement> ladders = new HashMap<>(), ladderGlow = new HashMap<>(), pools = new HashMap<>();
            final Map<String, ItemDisplayElement> medals = new HashMap<>();
            final Map<String, String> tier = new HashMap<>();
            final List<Target> targets = new ArrayList<>();
            TextDisplayElement plate;

            Case(HubLayout.Shelf shelf) {
                this.shelf = shelf;
            }
        }

        /** Something the viewer can look at: where its middle is (world), how near the gaze must pass, and what it is (a case's trophy or
         *  medal; or, with no case, a turret's crystal, whose feat is the tower's path). */
        private record Target(Vec3 at, double radius, Case c, String feat) {}

        View(ServerLevel level, Vec3 centre, HubLayout.Records r, UUID owner) {
            this.owner = owner;
            this.records = r;
            for (HubLayout.Point p : r.track()) {                                      // lit per viewer; laid flat, a hair over the floor
                inlays.add(part(this, ItemStack.EMPTY, local(p, r).add(0, 0.01, 0), 0, true, 1.0f));
            }
            chestFacing = r.chestFacing();
            Vec3 base = local(r.chest(), r);
            chestAt = centre.add(base);
            Vec3 up = base.add(0, SeasonChestModels.MODEL_UP, 0);               // every keep model is drawn from 1.5 blocks under its origin
            part(this, SeasonChestModels.part("keep_body"), up, chestFacing, false, KEEP_SIZE);
            part(this, SeasonChestModels.part("keep_body_glow"), up, chestFacing, true, KEEP_SIZE);
            chestLid = part(this, SeasonChestModels.part("keep_lid"), up, chestFacing, false, KEEP_SIZE);
            chestLidGlow = part(this, SeasonChestModels.part("keep_lid_glow"), up, chestFacing, true, KEEP_SIZE);
            for (ItemDisplayElement e : new ItemDisplayElement[] {chestLid, chestLidGlow}) e.setInterpolationDuration(LID_TICKS);
            chestHoard = part(this, ItemStack.EMPTY, up, chestFacing, true, KEEP_SIZE);
            Quaternionf facing = new Quaternionf().rotateY((float) Math.toRadians(chestFacing));
            for (Map.Entry<String, Vec3> c : SeasonChestModels.CRYSTALS.entrySet()) {
                Vec3 in = c.getValue();
                Vector3f at = facing.transform(new Vector3f((float) in.x, (float) in.y, (float) in.z));
                Vec3 o = base.add(at.x, at.y, at.z);
                ItemDisplayElement e = part(this, SeasonChestModels.crystal(c.getKey(), false), o, chestFacing, false, 1.0f);
                e.setInterpolationDuration(SPIN_TICKS + 2);
                crystals.put(c.getKey(), e);
                crystalTargets.add(new Target(centre.add(o), 0.35, null, c.getKey()));
            }
            part(this, SeasonChestModels.part("keep_crane_lo"), base.add(0, SeasonChestModels.CRANE_LO_UP, 0), chestFacing, false, KEEP_SIZE);
            part(this, SeasonChestModels.part("keep_crane_hi"), base.add(0, SeasonChestModels.CRANE_HI_UP, 0), chestFacing, false, KEEP_SIZE);
            Vec3 wIn = SeasonChestModels.WHEEL;
            Vector3f w = facing.transform(new Vector3f((float) wIn.x, (float) wIn.y, (float) wIn.z));
            chestWheel = part(this, SeasonChestModels.part("keep_crane_wheel"), base.add(w.x, w.y, w.z), chestFacing, false, 1.0f);
            chestWheel.setInterpolationDuration(WHEEL_TICKS);
            chestRope = part(this, SeasonChestModels.part("keep_crane_rope"), base.add(0, SeasonChestModels.PULLEY_Y, 0), chestFacing, false, 2.0f);
            chestRope.setScale(new Vector3f(1, SeasonChestModels.ropeFor(0), 1));        // hangs from the pulley down to the hook
            chestRope.setInterpolationDuration(LID_TICKS);
            chestPreview = item(this, base.add(0, 1.78, 0), 0.5f);          // over the heaped hoard, under the risen roof
            chestPreview.setInterpolationDuration(BOB_TICKS);
            InteractionElement hit = new InteractionElement(new VirtualElement.InteractionHandler() {
                @Override
                public void interact(ServerPlayer player, InteractionHand hand) {
                    if (hand != InteractionHand.MAIN_HAND || !player.getUUID().equals(owner)) return;          // both hands fire for one click
                    int tick = player.server.getTickCount();
                    if (tick - openedAt < 10) return;           // at most twice a second (audit, 25 Nov 2026): each open draws the track
                    openedAt = tick;
                    SeasonChest.open(player);
                }
            });
            hit.setSize(2.5f, 2.3f);
            hit.setOffset(base.add(0, -0.05, 0));
            addElement(hit);
            TrophyModels.Layout at = TrophyModels.layout();
            for (HubLayout.Shelf shelf : r.shelves()) {
                Case c = new Case(shelf);
                for (String family : TrophyModels.FAMILIES) {
                    Vec3 foot = at.ladders().get(family);
                    Vec3 o = inCase(shelf, r, foot.add(0, at.footUp(), 0));
                    ItemDisplayElement e = part(this, ItemStack.EMPTY, o, shelf.facing(), false, 2.2f);
                    ItemDisplayElement g = part(this, ItemStack.EMPTY, o, shelf.facing(), true, 2.2f);
                    for (ItemDisplayElement x : new ItemDisplayElement[] {e, g}) x.setInterpolationDuration(SPIN_TICKS + 2);
                    c.ladders.put(family, e);
                    c.ladderGlow.put(family, g);
                    c.pools.put(family, part(this, ItemStack.EMPTY, inCase(shelf, r, foot.add(0, 0.006, 0)), shelf.facing(), true, 1.2f));
                    c.targets.add(new Target(centre.add(inCase(shelf, r, foot.add(0, 0.85, 0))), 0.55, c, family));
                }
                for (String medal : TrophyModels.MEDALS) {
                    Vec3 m = at.medals().get(medal);
                    c.medals.put(medal, part(this, ItemStack.EMPTY, inCase(shelf, r, m), shelf.facing(), false, 1.0f));
                    c.targets.add(new Target(centre.add(inCase(shelf, r, m)), 0.3, c, medal));
                }
                c.plate = text(this, local(shelf.plate(), r), 0.7f, 240, false);
                c.plate.setLeftRotation(new Quaternionf().rotateY((float) Math.toRadians(shelf.facing())));
                c.plate.setBackground(0xB0080710);
                cases.put(shelf.tower(), c);
            }
            rank = text(this, local(r.rank(), r).add(0, 2.6, 0), 0.55f, 220, true);       // over the door, above the eye line
            ChunkAttachment.ofTicking(this, level, centre);
        }

        @Override
        public boolean startWatching(ServerGamePacketListenerImpl handler) {
            return handler.getPlayer().getUUID().equals(owner) && super.startWatching(handler);
        }

        void refresh(MinecraftServer server, ServerPlayer player) {
            track(server, player);
            crystals(server, player);
            shelves(server, player);
            rank(server, player);
        }

        /** The floor marks the viewer has passed, lit (the sixteen share the whole track out), and what the chest shows: the first reward
         *  still to claim (a ready one, else the next one ahead), and how many are ready. */
        private void track(MinecraftServer server, ServerPlayer player) {
            TrackStatePayload.Lane lane = TrackService.build(server, player, "", "").season();
            List<TrackStatePayload.Node> nodes = lane.present() ? lane.nodes() : List.of();
            for (int k = 0; k < inlays.size(); k++) {
                boolean lit = SeasonChestLayout.lit(k, inlays.size(), lane.current(), nodes.size());
                inlays.get(k).setItem(lit ? SeasonChestModels.part("inlay") : ItemStack.EMPTY);
            }
            ready = (int) nodes.stream().filter(n -> n.state() == TrackStatePayload.CLAIMABLE).count();
            TrackStatePayload.Node show = nodes.stream().filter(n -> n.state() == TrackStatePayload.CLAIMABLE).findFirst()
                    .orElse(nodes.stream().filter(n -> n.state() == TrackStatePayload.LOCKED).findFirst().orElse(null));
            preview = show == null ? ItemStack.EMPTY : SeasonChest.icon(show);
            if (lid == SeasonChestModels.LIFT_OPEN) chestPreview.setItem(preview);
        }

        /** Each turret's crystal: lit (full bright, turning with the trophies) once the viewer has cleared a full cycle of that tower. */
        private void crystals(MinecraftServer server, ServerPlayer player) {
            TowerMasteryStore store = TowerMasteryStore.get(server);
            for (Map.Entry<String, ItemDisplayElement> e : crystals.entrySet()) {
                ResourceLocation tower = ResourceLocation.fromNamespaceAndPath("cobbletowers", e.getKey());
                boolean lit = store.progressOf(player.getUUID(), tower).cyclesCleared() > 0;
                if (Boolean.valueOf(lit).equals(crystalLit.get(e.getKey()))) continue;
                crystalLit.put(e.getKey(), lit);
                e.getValue().setItem(SeasonChestModels.crystal(e.getKey(), lit));
                e.getValue().setBrightness(lit ? FULL : CASE_LIGHT);
            }
        }

        /** The roof: risen a block while the viewer is near, showing the hoard; lifted off its seat with a glint under the eave when
         *  something is ready to claim; else down. */
        private void chest(ServerPlayer player, long now) {
            boolean near = player.position().distanceToSqr(chestAt) < NEAR * NEAR;
            float open = SeasonChestModels.LIFT_OPEN;
            float want = near ? open : ready > 0 ? SeasonChestModels.LIFT_AJAR : 0;
            if (want != lid) {
                if (lid >= 0 && (want == open) != (lid == open)) {                                // the crane's chain rattles
                    player.playNotifySound(SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.7f, want == open ? 1.1f : 0.8f);
                    player.playNotifySound(want == open ? SoundEvents.AMETHYST_BLOCK_CHIME : SoundEvents.CHEST_CLOSE, SoundSource.BLOCKS, 0.6f, 1.2f);
                }
                if (lid >= 0) {                                                                    // the winch turns while the rope runs
                    wheelDir = want > lid ? 1 : -1;
                    wheelSteps = Math.abs(want - lid) > 0.5f ? 3 : 1;
                    wheelDue = now;
                }
                lid = want;
                chestRope.setScale(new Vector3f(1, SeasonChestModels.ropeFor(want), 1));
                chestRope.startInterpolation();
                for (ItemDisplayElement e : new ItemDisplayElement[] {chestLid, chestLidGlow}) {
                    e.setTranslation(new Vector3f(0, want, 0));
                    e.startInterpolation();
                }
                chestHoard.setItem(want == open ? SeasonChestModels.part("keep_hoard") : ItemStack.EMPTY);
                chestPreview.setItem(want == open ? preview : ItemStack.EMPTY);
            }
            if (wheelSteps > 0 && now >= wheelDue) {
                wheelSteps--;
                wheelDue = now + WHEEL_TICKS;
                wheelAngle = (wheelAngle + wheelDir * WHEEL_STEP) % 360;
                chestWheel.setLeftRotation(new Quaternionf().rotateY((float) Math.toRadians(chestFacing + 180)).rotateX((float) Math.toRadians(wheelAngle)));
                chestWheel.startInterpolation();
            }
            if (now >= bobDue && lid == open) {
                bobDue = now + BOB_TICKS;
                bobUp = !bobUp;
                chestPreview.setTranslation(new Vector3f(0, bobUp ? 0.12f : 0, 0));
                chestPreview.startInterpolation();
            }
            if (now >= moteDue && lid > 0) {
                moteDue = now + (lid == open ? 6 : 24);
                ServerLevel level = player.serverLevel();
                if (lid == open) {                                                            // motes rising off the hoard
                    level.sendParticles(player, ParticleTypes.END_ROD, false, chestAt.x, chestAt.y + 1.4, chestAt.z, 1, 0.5, 0.05, 0.3, 0.015);
                } else {                                                                      // a glint under the eave: something to claim
                    Vector3f front = new Quaternionf().rotateY((float) Math.toRadians(chestFacing)).transform(new Vector3f(0, 0, 0.62f));
                    level.sendParticles(player, ParticleTypes.WAX_ON, false, chestAt.x + front.x, chestAt.y + 1.0, chestAt.z + front.z, 2, 0.6, 0.03, 0.05, 0);
                }
            }
        }

        /** Each tower's case: a ladder trophy per family at the rung the player has reached there, a medal per one-off feat (dark until
         *  earned), and the tower's level and trophy count on its plate. */
        private void shelves(MinecraftServer server, ServerPlayer player) {
            TowerMasteryStore store = TowerMasteryStore.get(server);
            int total = AchievementRegistry.all().size();
            for (Case c : cases.values()) {
                String tower = c.shelf.tower().getPath();
                TowerMasteryStore.Progress progress = store.progressOf(player.getUUID(), c.shelf.tower());
                Set<String> held = progress.unlocked().keySet().stream().map(ResourceLocation::getPath).collect(Collectors.toSet());
                for (String family : TrophyModels.FAMILIES) {
                    String tier = Trophies.tier(family, held);
                    if (tier.equals(c.tier.get(family))) continue;
                    c.tier.put(family, tier);
                    c.ladders.get(family).setItem(TrophyModels.trophy(tower, family, tier));
                    c.ladderGlow.get(family).setItem(TrophyModels.trophyGlow(tower, family, tier));
                    boolean shines = tier.equals("gold") || tier.equals("ascended");
                    c.pools.get(family).setItem(shines ? TrophyModels.common("pool") : ItemStack.EMPTY);
                }
                for (int i = 0; i < TrophyModels.MEDALS.size(); i++) {
                    String medal = TrophyModels.MEDALS.get(i);
                    c.medals.get(medal).setItem(TrophyModels.common(held.contains(medal) ? (i % 2 == 0 ? "medal_a" : "medal_b") : "medal_dark"));
                }
                c.plate.setText(Component.literal(towerName(c.shelf.tower()).toUpperCase(java.util.Locale.ROOT))
                        .withColor(0xF2C744).withStyle(ChatFormatting.BOLD)
                        .append(Component.literal("\nLevel " + progress.level() + "  \u00b7  " + held.size() + " of " + total + " trophies")
                                .withColor(0xDCE0EC)));
            }
        }

        /** Every couple of seconds the earned trophies turn a quarter more; and whatever the viewer looks at is named on their action bar. */
        void animate(ServerPlayer player, long now) {
            chest(player, now);
            if (now >= spinDue) {
                spinDue = now + SPIN_TICKS;
                spin = (spin + 90) % 360;
                Quaternionf crystalTurn = new Quaternionf().rotateY((float) Math.toRadians(chestFacing + 180 + spin));
                for (Map.Entry<String, ItemDisplayElement> e : crystals.entrySet()) {
                    if (!Boolean.TRUE.equals(crystalLit.get(e.getKey()))) continue;
                    e.getValue().setLeftRotation(crystalTurn);
                    e.getValue().startInterpolation();
                }
                for (Case c : cases.values()) {
                    Quaternionf turn = new Quaternionf().rotateY((float) Math.toRadians(c.shelf.facing() + 180 + spin));
                    for (String family : TrophyModels.FAMILIES) {
                        String tier = c.tier.get(family);
                        if (tier == null || tier.equals("stone")) continue;
                        for (ItemDisplayElement e : new ItemDisplayElement[] {c.ladders.get(family), c.ladderGlow.get(family)}) {
                            e.setLeftRotation(turn);
                            e.startInterpolation();
                        }
                    }
                }
            }
            Target seen = gaze(player);
            if (seen == null) {
                if (gazed != null) player.displayClientMessage(Component.empty(), true);
                gazed = null;
                return;
            }
            if (seen != gazed || now >= hintDue) {
                gazed = seen;
                hintDue = now + 40;
                if (seen.c() == null) {                                                         // a turret's crystal
                    String name = towerName(ResourceLocation.fromNamespaceAndPath("cobbletowers", seen.feat()));
                    player.displayClientMessage(Boolean.TRUE.equals(crystalLit.get(seen.feat()))
                            ? Component.literal(name + "'s crystal \u00b7 conquered").withColor(0xF2C744)
                            : Component.literal(name + "'s crystal \u00b7 clear a full cycle there to light it").withColor(0xDCE0EC), true);
                    return;
                }
                Set<String> held = TowerMasteryStore.get(player.server).progressOf(player.getUUID(), seen.c().shelf.tower()).unlocked().keySet()
                        .stream().map(ResourceLocation::getPath).collect(Collectors.toSet());
                player.displayClientMessage(Trophies.hint(seen.feat(), held), true);
            }
        }

        /** The trophy or medal nearest along the viewer's line of sight, within eight blocks, or null. */
        private Target gaze(ServerPlayer player) {
            Vec3 eye = player.getEyePosition();
            Vec3 look = player.getLookAngle();
            Target best = null;
            double bestAlong = 8;
            List<List<Target>> all = new ArrayList<>();
            all.add(crystalTargets);
            for (Case c : cases.values()) all.add(c.targets);
            for (List<Target> targets : all) {
                for (Target t : targets) {
                    Vec3 to = t.at().subtract(eye);
                    double along = to.dot(look);
                    if (along <= 0 || along >= bestAlong) continue;
                    if (to.subtract(look.scale(along)).lengthSqr() > t.radius() * t.radius()) continue;
                    best = t;
                    bestAlong = along;
                }
            }
            return best;
        }

        private void rank(MinecraftServer server, ServerPlayer player) {
            Optional<Integer> season = Seasons.viewNumber();
            if (season.isEmpty()) {
                rank.setText(withClimb(server, player, Component.literal("No season running").withColor(0x8A8F9C)));
                return;
            }
            TowerSeasonProgressStore store = TowerSeasonProgressStore.get(server);
            SeasonPoints.Progress mine = store.of(player.getUUID(), season.get());
            int place = store.rankOf(player.getUUID(), season.get());
            rank.setText(withClimb(server, player, Component.literal("SEASON " + season.get()).withColor(0xF2C744).withStyle(ChatFormatting.BOLD)
                    .append(Component.literal(place == 0 ? "\nYou have no points yet" : "\nYou are #" + place + " of " + store.playersIn(season.get()))
                            .withColor(0xFFFFFF))
                    .append(Component.literal("\n" + mine.total() + " points  ·  step " + mine.steps()).withColor(0xA0A6B4))));
        }

        /** Event climbs under the rank (P60): "Climbed Tinselpeak 2026" in pine green once the player has beaten a Tinselpeak champion. */
        private static Component withClimb(MinecraftServer server, ServerPlayer player, net.minecraft.network.chat.MutableComponent text) {
            com.cobbletowers.trick.TinselPay.climbedLine(server, player.getUUID())
                    .ifPresent(line -> text.append(Component.literal("\n" + line).withColor(0x8FD19E)));
            return text;
        }
    }
}
