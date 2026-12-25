package com.cobbletowers.hub;

import com.cobbletowers.TowerLog;
import com.cobbletowers.definition.TowerDefinition;
import com.cobbletowers.definition.TowerDefinitionRegistry;
import com.cobbletowers.persistence.CommunityTreeStore;
import com.cobbletowers.persistence.PendingTowerReward;
import com.cobbletowers.persistence.TowerPendingRewardStore;
import com.cobbletowers.trick.TinselRules;
import com.cobbletowers.trial.TrialService;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import eu.pb4.polymer.virtualentity.api.ElementHolder;
import eu.pb4.polymer.virtualentity.api.attachment.ChunkAttachment;
import eu.pb4.polymer.virtualentity.api.elements.ItemDisplayElement;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Brightness;
import net.minecraft.world.entity.Display;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * The Community Tree (Tinselpeak, P60, design doc item 7; owner, 5 Dec 2026): a fir in the middle of the Tower Hub's plaza while Tinselpeak is
 * open, standing in the fountain's place ({@link HubCentrepiece} swaps the fountain for the tree's plaza and back; owner, 6 Dec 2026). Each player's first Tinselpeak champion clear of the day hangs an ornament ({@link #hang}, called from the Daily Gift Box); the tree
 * fills with baubles, its lights come on at 250 and 750 ornaments and its star at 1500, each announced to the server once; on Christmas Day
 * everyone who hung one gets a Gift Box of Tinsel. Display entities only, never saved; the count lives in {@link CommunityTreeStore}.
 * Server thread only.
 */
public final class CommunityTree {

    static final ResourceLocation TOWER = ResourceLocation.fromNamespaceAndPath("cobbletowers", "christmas");
    private static final String LAYOUT = "/data/cobbletowers/cobbletowers/hub/community_tree.json";
    /** How often the tree re-reads the count and gives Christmas Day boxes, in ticks. */
    private static final int EVERY = 100;

    private static Tree tree;
    private static long due;
    private static Layout layout;

    private CommunityTree() {}

    /** Where the generator put things: blocks from the fountain's centre at the walking level. */
    record Part(String model, double y, float scale) {}

    record Slot(double x, double y, double z, String colour) {}

    record Layout(List<Part> tree, List<Part> lights, Part star, List<Slot> ornaments) {
        static Layout parse(JsonObject root) {
            List<Part> tree = new ArrayList<>(), lights = new ArrayList<>();
            for (var e : root.getAsJsonArray("tree")) tree.add(part(e.getAsJsonObject()));
            for (var e : root.getAsJsonArray("lights")) lights.add(part(e.getAsJsonObject()));
            JsonObject s = root.getAsJsonObject("star");
            List<Slot> slots = new ArrayList<>();
            for (var e : root.getAsJsonArray("ornaments")) {
                JsonObject o = e.getAsJsonObject();
                slots.add(new Slot(o.get("x").getAsDouble(), o.get("y").getAsDouble(), o.get("z").getAsDouble(), o.get("colour").getAsString()));
            }
            return new Layout(List.copyOf(tree), List.copyOf(lights), new Part("star", s.get("y").getAsDouble(), s.get("scale").getAsFloat()),
                    List.copyOf(slots));
        }

        private static Part part(JsonObject o) {
            return new Part(o.get("model").getAsString(), o.get("y").getAsDouble(), o.get("scale").getAsFloat());
        }
    }

    static Layout layout() {
        if (layout != null) return layout;
        try (InputStream in = CommunityTree.class.getResourceAsStream(LAYOUT)) {
            if (in == null) throw new IllegalStateException("The Community Tree layout " + LAYOUT + " is missing from the jar");
            layout = Layout.parse(JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject());
        } catch (java.io.IOException ex) {
            throw new IllegalStateException("Could not read the Community Tree layout", ex);
        }
        return layout;
    }

    /** Whether Tinselpeak is loaded and open: the tree stands exactly while the tower does (a rig's ignoreWindows flag opens both). */
    private static boolean open(long now) {
        TowerDefinition tower = TowerDefinitionRegistry.content().towers().get(TOWER);
        return tower != null && tower.window().isPresent() && tower.isOpen(now);
    }

    /**
     * Hangs a player's ornament for a Tinselpeak champion clear (the caller has checked the run pays: Tinselpeak, in its window, not practice).
     * One a player a day; tells them, and the server when the tree reaches a new stage.
     */
    public static void hang(MinecraftServer server, UUID player, String dayKey) {
        CommunityTreeStore store = CommunityTreeStore.get(server, TinselRules.EVENT_YEAR);
        if (!store.hang(player, dayKey)) return;
        int count = store.ornaments();
        ServerPlayer online = server.getPlayerList().getPlayer(player);
        if (online != null) online.sendSystemMessage(Component.literal(CommunityTreeRules.hungLine(count)).withStyle(ChatFormatting.GREEN));
        int stage = CommunityTreeRules.stage(count);
        if (stage > store.announced()) {
            store.announce(stage);
            server.getPlayerList().broadcastSystemMessage(Component.literal(CommunityTreeRules.announcement(stage)).withStyle(ChatFormatting.GOLD), false);
            TowerLog.info("Community Tree reached stage {} at {} ornaments", stage, count);
        }
        store.checkpoint(server);
        due = 0;                                            // redraw at once
    }

    static void clear() {
        if (tree != null) tree.destroy();
        tree = null;
    }

    static void tick(MinecraftServer server, PartyService.Hub hub) {
        long now = System.currentTimeMillis();
        boolean open = open(now);
        HubCentrepiece.tick(hub, open);                     // the fountain gives way to the tree's plaza, and comes back after
        if (!open) {
            clear();
            return;
        }
        HubLayout l = hub.layout();
        BlockPos at = hub.origin().offset(l.sizeX() / 2, l.pad().y(), l.sizeZ() / 2);        // the plaza's middle, at the walking level
        if (!hub.level().hasChunk(at.getX() >> 4, at.getZ() >> 4)) return;
        if (tree == null || tree.getAttachment() == null) {
            if (tree != null) tree.destroy();
            tree = new Tree(hub.level(), new Vec3(at.getX() + 0.5, at.getY(), at.getZ() + 0.5), layout());
            due = 0;
        }
        long tick = server.getTickCount();
        if (tick < due) return;
        due = tick + EVERY;
        CommunityTreeStore store = CommunityTreeStore.get(server, TinselRules.EVENT_YEAR);
        tree.show(store.ornaments());
    }

    /**
     * The Christmas boxes run on the server's own tick, not the hub's: the hub only ticks while someone stands in it, so a quiet hub on the
     * 25th would have given nobody a box.
     */
    public static void install() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTickCount() % EVERY != 0) return;
            try {
                christmasPass(server);
            } catch (RuntimeException ex) {
                com.cobbletowers.TowerLog.errorOnce("christmas-pass", "The Christmas boxes could not be given", ex);
            }
        });
    }

    /** Gives the boxes through Christmas Day; a server that was down that whole day gives them once, later in the event. */
    private static void christmasPass(MinecraftServer server) {
        if (!open(System.currentTimeMillis())) return;
        var today = TrialService.today();
        if (today.isBefore(CommunityTreeRules.CHRISTMAS_DAY)) return;
        CommunityTreeStore store = CommunityTreeStore.get(server, TinselRules.EVENT_YEAR);
        if (store.christmasGiven() && !today.equals(CommunityTreeRules.CHRISTMAS_DAY)) return;
        christmas(server, store);
        store.markChristmasGiven();
    }

    /** Christmas Day: a Gift Box for everyone who hung an ornament and has not had theirs; held in the reward queue for anyone offline. */
    private static void christmas(MinecraftServer server, CommunityTreeStore store) {
        var queue = TowerPendingRewardStore.get(server);
        long now = System.currentTimeMillis();
        boolean any = false;
        for (UUID id : store.contributors()) {
            if (store.gifted(id)) continue;
            store.markGifted(id);                           // marked before anything is queued: a crash never gives two
            int amount = TinselRules.gift(id, "community-tree-" + TinselRules.EVENT_YEAR);
            UUID payout = UUID.nameUUIDFromBytes(("tinsel-tree|" + id + "|" + TinselRules.EVENT_YEAR).getBytes(StandardCharsets.UTF_8));
            queue.addIfAbsent(id, new PendingTowerReward(payout, 10, TinselRules.ITEM, amount, now));
            ServerPlayer online = server.getPlayerList().getPlayer(id);
            if (online != null) {
                online.sendSystemMessage(Component.literal("Merry Christmas! A Gift Box from the Community Tree: " + amount + " Tinsel.")
                        .withStyle(ChatFormatting.GOLD));
                com.cobbletowers.reward.RewardDelivery.deliver(server, online);
            }
            any = true;
        }
        if (any) {
            store.checkpoint(server);
            queue.checkpoint(server);
        }
    }

    /** The tree's displays: the two halves (the trunk in the lower), the two strings of lights, the star, and the bauble slots. */
    private static final class Tree extends ElementHolder {

        private static final Brightness FULL = new Brightness(15, 15);
        /**
         * A display takes its light from the block it stands in, and the tree's once stood inside the fountain's solid spire (light 0) and drew
         * black. A fixed light keeps it the same wherever it stands: full sky light keeps the world's day and night on it, a little block light
         * keeps the needles green after dark.
         */
        private static final Brightness OUTDOORS = new Brightness(4, 15);
        private final List<ItemDisplayElement> lights = new ArrayList<>();
        private final List<ItemDisplayElement> baubles = new ArrayList<>();
        private final List<ItemStack> baubleItems = new ArrayList<>();
        private final ItemDisplayElement star;
        private int shownStage = -1, shownBaubles = -1;

        Tree(ServerLevel level, Vec3 base, Layout layout) {
            for (Part p : layout.tree()) element(CommunityTreeModels.part(p.model()), new Vec3(0, p.y(), 0), p.scale(), false, 16f);
            for (Part p : layout.lights()) lights.add(element(ItemStack.EMPTY, new Vec3(0, p.y(), 0), p.scale(), true, 16f));
            star = element(CommunityTreeModels.part("star_dull"), new Vec3(0, layout.star().y(), 0), layout.star().scale(), false, 6f);
            star.setBillboardMode(Display.BillboardConstraints.VERTICAL);       // the star faces whoever looks up at it
            for (Slot s : layout.ornaments()) {
                baubles.add(element(ItemStack.EMPTY, new Vec3(s.x(), s.y(), s.z()), 1f, false, 1.5f));
                baubleItems.add(CommunityTreeModels.part("ornament_" + s.colour()));
            }
            ChunkAttachment.ofTicking(this, level, base);
        }

        private ItemDisplayElement element(ItemStack stack, Vec3 offset, float scale, boolean bright, float cull) {
            ItemDisplayElement e = new ItemDisplayElement(stack);
            e.setModelTransformation(ItemDisplayContext.NONE);
            e.setScale(new Vector3f(scale, scale, scale));
            e.setBrightness(bright ? FULL : OUTDOORS);
            e.setViewRange(2.0f);
            e.setShadowRadius(0f);
            e.setDisplaySize(cull, cull);
            e.setOffset(offset);
            return addElement(e);
        }

        void show(int ornaments) {
            int stage = CommunityTreeRules.stage(ornaments);
            if (stage != shownStage) {
                shownStage = stage;
                lights.get(0).setItem(stage >= 1 ? CommunityTreeModels.part("lights_low") : ItemStack.EMPTY);
                lights.get(1).setItem(stage >= 2 ? CommunityTreeModels.part("lights_high") : ItemStack.EMPTY);
                star.setItem(CommunityTreeModels.part(stage >= 3 ? "star_lit" : "star_dull"));
                star.setBrightness(stage >= 3 ? FULL : OUTDOORS);
            }
            int n = CommunityTreeRules.shown(ornaments, baubles.size());
            if (n != shownBaubles) {
                shownBaubles = n;
                for (int i = 0; i < baubles.size(); i++) baubles.get(i).setItem(i < n ? baubleItems.get(i) : ItemStack.EMPTY);
            }
        }
    }
}
