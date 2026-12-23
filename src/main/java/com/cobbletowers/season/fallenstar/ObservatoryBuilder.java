package com.cobbletowers.season.fallenstar;

import com.cobbletowers.TowerLog;
import com.cobbletowers.hub.HubLayout;
import com.cobbletowers.hub.HubStore;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Builds the Observatory and takes it away again, some blocks a tick, only when an operator says so. Everything it replaces is written to a file and
 * forced to the disk before the first block changes. After a crash nothing goes on by itself: {@code place} finishes the building, {@code undo} takes
 * it back, both from wherever it stopped, because every step only sets what is not right yet. Server thread only.
 */
final class ObservatoryBuilder {

    /** No neighbour updates, like the hub's own paste: nothing pops off, water stands still, slabs stay dry. */
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    /** Where the building goes: its world and the point the plan is counted from. */
    record Site(ServerLevel level, BlockPos corner, boolean onHub) {}

    /** What stands in the plot now. {@code foreign}: cells that are not what the hub's own file has there, so somebody built them. */
    record Survey(int cells, int change, Map<String, Integer> replaced, List<String> data, int foreign, List<String> foreignAt, Map<String, Integer> entities) {
        boolean clean() {
            return data.isEmpty() && foreign == 0 && entities.isEmpty();
        }
    }

    private static Job job;
    private static BlockPlan design;

    private ObservatoryBuilder() {}

    // ---- the plan ----------------------------------------------------------------------------------------------------------------------------

    static BlockPlan design(MinecraftServer server) throws IOException {
        if (design == null) design = structure(server, ResourceLocation.parse(HubPlan.load().structure()));
        return design;
    }

    private static BlockPlan structure(MinecraftServer server, ResourceLocation id) throws IOException {
        ResourceLocation file = id.withPath(p -> "structure/" + p + ".nbt");
        try (InputStream in = server.getResourceManager().open(file)) {
            return BlockPlan.read(in);
        }
    }

    private static BlockState[] states(ServerLevel level, BlockPlan plan) {
        var blocks = level.holderLookup(Registries.BLOCK);
        return plan.palette().stream().map(t -> NbtUtils.readBlockState(blocks, t)).toArray(BlockState[]::new);
    }

    static ServerLevel level(MinecraftServer server, ResourceLocation id) {
        return server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
    }

    /** Where the config says the building goes. */
    static Site site(MinecraftServer server, FallenStarConfig config) throws IOException {
        int[] at = HubPlan.load().at(), size = HubPlan.load().size();
        Site site;
        if (config.fromHub()) {
            var hub = HubStore.get(server).placed().orElseThrow(() -> new IOException("The Tower Hub has not been built here, and the config counts from the hub."));
            ServerLevel level = level(server, hub.dimension());
            if (level == null) throw new IOException("The hub's world " + hub.dimension() + " is not loaded.");
            site = new Site(level, hub.origin().offset(config.x(), config.y(), config.z()), config.x() == 0 && config.y() == 0 && config.z() == 0);
        } else {
            ResourceLocation id = ResourceLocation.tryParse(config.dimension());
            ServerLevel level = id == null ? null : level(server, id);
            if (level == null) throw new IOException("There is no world " + config.dimension() + ".");
            site = new Site(level, new BlockPos(config.x() - at[0], config.y() - at[1], config.z() - at[2]), false);
        }
        int low = site.corner.getY() + at[1];
        if (low < site.level.getMinBuildHeight() || low + size[1] > site.level.getMaxBuildHeight()) {
            throw new IOException("The Observatory is " + size[1] + " blocks tall and does not fit between the world's floor and ceiling there.");
        }
        return site;
    }

    /** The place of the building that stands (or is being built), whatever the config says today. */
    static Site standing(MinecraftServer server) {
        ObservatoryStore store = ObservatoryStore.get(server);
        ServerLevel level = store.dimension().map(d -> level(server, d)).orElse(null);
        return level == null ? null : new Site(level, store.corner(), false);
    }

    private static BlockPos cell(Site site, BlockPlan plan, int i) {
        int[] at = HubPlan.load().at();
        return site.corner.offset(at[0] + plan.x(i), at[1] + plan.y(i), at[2] + plan.z(i));
    }

    private static String name(BlockState state) {
        return BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
    }

    // ---- the dry run -------------------------------------------------------------------------------------------------------------------------

    static Survey survey(MinecraftServer server, Site site) throws IOException {
        BlockPlan plan = design(server);
        BlockState[] want = states(site.level, plan);
        Map<Long, BlockState> hub = site.onHub ? hubBlocks(server, site.level) : null;
        Map<String, Integer> replaced = new TreeMap<>();
        List<String> data = new ArrayList<>(), foreignAt = new ArrayList<>();
        int change = 0, foreign = 0;
        int[] at = HubPlan.load().at();
        for (int i : plan.order(site.corner.getX() + at[0], site.corner.getZ() + at[2], new boolean[want.length])) {
            BlockPos pos = cell(site, plan, i);
            BlockState now = site.level.getBlockState(pos);
            if (hub != null) {
                BlockState old = hub.getOrDefault(BlockPos.asLong(at[0] + plan.x(i), at[1] + plan.y(i), at[2] + plan.z(i)), Blocks.AIR.defaultBlockState());
                if (old.getBlock() != now.getBlock() && want[plan.state(i)].getBlock() != now.getBlock()) {
                    foreign++;
                    if (foreignAt.size() < 200) foreignAt.add(name(now) + " at " + pos.toShortString() + " (the hub has " + name(old) + ")");
                }
            }
            if (now == want[plan.state(i)]) continue;
            change++;
            if (!now.isAir()) replaced.merge(name(now), 1, Integer::sum);
            if (site.level.getBlockEntity(pos) != null) data.add(name(now) + " at " + pos.toShortString());
        }
        return new Survey(plan.count(), change, replaced, data, foreign, foreignAt, entities(site));
    }

    private static Map<String, Integer> entities(Site site) {
        Map<String, Integer> out = new TreeMap<>();
        for (Entity e : site.level.getEntities((Entity) null, box(site), e -> !(e instanceof net.minecraft.world.entity.player.Player))) {
            out.merge(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString(), 1, Integer::sum);
        }
        return out;
    }

    static AABB box(Site site) {
        int[] at = HubPlan.load().at(), size = HubPlan.load().size();
        BlockPos low = site.corner.offset(at[0], at[1], at[2]);
        return new AABB(low.getX(), low.getY(), low.getZ(), low.getX() + size[0], low.getY() + size[1], low.getZ() + size[2]);
    }

    private static Map<Long, BlockState> hubBlocks(MinecraftServer server, ServerLevel level) throws IOException {
        BlockPlan hub = structure(server, HubLayout.load().structure());
        BlockState[] states = states(level, hub);
        int[] at = HubPlan.load().at(), size = HubPlan.load().size();
        Map<Long, BlockState> out = new HashMap<>();
        for (int i = 0; i < hub.count(); i++) {
            int x = hub.x(i) - at[0], y = hub.y(i) - at[1], z = hub.z(i) - at[2];
            if (x >= 0 && y >= 0 && z >= 0 && x < size[0] && y < size[1] && z < size[2]) out.put(BlockPos.asLong(hub.x(i), hub.y(i), hub.z(i)), states[hub.state(i)]);
        }
        return out;
    }

    /** The whole list of a dry run, as a text file beside the backups. */
    static Path writeSurvey(MinecraftServer server, Site site, Survey s) throws IOException {
        StringBuilder text = new StringBuilder("Observatory at ").append(box(site)).append(" in ").append(site.level.dimension().location()).append('\n')
                .append(s.change).append(" of ").append(s.cells).append(" blocks would change\n\nReplaced:\n");
        s.replaced.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .forEach(e -> text.append("  ").append(e.getValue()).append("  ").append(e.getKey()).append('\n'));
        text.append("\nWith something inside:\n");
        s.data.forEach(d -> text.append("  ").append(d).append('\n'));
        text.append("\nNot as the hub was built: ").append(s.foreign).append('\n');
        s.foreignAt.forEach(d -> text.append("  ").append(d).append('\n'));
        text.append("\nStanding there:\n");
        s.entities.forEach((k, n) -> text.append("  ").append(n).append("  ").append(k).append('\n'));
        Path file = folder(server).resolve("dryrun.txt");
        Files.writeString(file, text, StandardCharsets.UTF_8);
        return file;
    }

    private static Path folder(MinecraftServer server) throws IOException {
        return Files.createDirectories(server.getWorldPath(LevelResource.ROOT).resolve("cobbletowers").resolve("observatory"));
    }

    // ---- placing and taking away -------------------------------------------------------------------------------------------------------------

    static boolean busy() {
        return job != null;
    }

    static int percent() {
        return job == null ? 100 : (int) (100L * job.next / job.order.length);
    }

    /** Starts the building, or goes on with one that was stopped. The backup is written once, before the first block. */
    static void place(MinecraftServer server, Site site, FallenStarConfig config, UUID who) throws IOException {
        ObservatoryStore store = ObservatoryStore.get(server);
        if (store.stage() == ObservatoryStore.Stage.NONE) {
            String file = backup(server, site);
            store.begin(site.level.dimension().location(), site.corner, file);
        } else {
            site = standing(server);                        // a building that has begun stays where it began
            if (site == null) throw new IOException("The Observatory's world is not loaded.");
            if (!Files.isRegularFile(folder(server).resolve(store.backup()))) throw new IOException("Its backup " + store.backup() + " is missing. Nothing was changed.");
            store.stage(ObservatoryStore.Stage.PLACING);
        }
        store.checkpoint(server);
        job = new Job(site, design(server), config.blocksPerTick(), who, true);
        TowerLog.info("Building the Observatory at {} in {}; backup {}", site.corner.toShortString(), site.level.dimension().location(), store.backup());
    }

    /** Puts every replaced block back from the backup. */
    static void undo(MinecraftServer server, FallenStarConfig config, UUID who) throws IOException {
        ObservatoryStore store = ObservatoryStore.get(server);
        Site site = standing(server);
        if (site == null) throw new IOException("The Observatory's world is not loaded.");
        BlockPlan old = readBackup(server, store.backup());
        store.stage(ObservatoryStore.Stage.REMOVING);
        store.checkpoint(server);
        job = new Job(site, old, config.blocksPerTick(), who, false);
        TowerLog.info("Taking the Observatory away at {}; from backup {}", site.corner.toShortString(), store.backup());
    }

    private static BlockPlan readBackup(MinecraftServer server, String name) throws IOException {
        Path file = folder(server).resolve(name);
        if (!Files.isRegularFile(file)) throw new IOException("The backup " + file + " is missing. Nothing was changed.");
        try (InputStream in = Files.newInputStream(file)) {
            return BlockPlan.read(in);
        }
    }

    /** Things in the plot that are neither the building's, nor what stood there before: an undo would lose them (the Charting Atlas, for one). */
    static List<String> added(MinecraftServer server) throws IOException {
        Site site = standing(server);
        if (site == null) throw new IOException("The Observatory's world is not loaded.");
        BlockPlan old = readBackup(server, ObservatoryStore.get(server).backup()), plan = design(server);
        Map<Long, Set<Block>> known = new HashMap<>();
        for (BlockPlan p : List.of(old, plan)) {
            BlockState[] states = states(site.level, p);
            for (int i = 0; i < p.count(); i++) known.computeIfAbsent(cell(site, p, i).asLong(), k -> new HashSet<>()).add(states[p.state(i)].getBlock());
        }
        for (HubPlan.Lamp lamp : HubPlan.load().lamps()) {
            for (LampBlocks.Swap s : LampBlocks.of(lamp)) known.computeIfAbsent(site.corner.offset(s.at()).asLong(), k -> new HashSet<>()).add(s.lit().getBlock());
        }
        List<String> out = new ArrayList<>();
        known.forEach((key, blocks) -> {
            BlockPos pos = BlockPos.of(key);
            BlockState now = site.level.getBlockState(pos);
            if (!now.isAir() && !blocks.contains(now.getBlock())) out.add(name(now) + " at " + pos.toShortString());
        });
        return out;
    }

    private static String backup(MinecraftServer server, Site site) throws IOException {
        BlockPlan plan = design(server);
        Map<BlockState, Integer> index = new HashMap<>();
        List<CompoundTag> palette = new ArrayList<>();
        Map<Integer, CompoundTag> data = new HashMap<>();
        int[] cells = new int[plan.count() * 4];
        for (int i = 0; i < plan.count(); i++) {
            BlockPos pos = cell(site, plan, i);
            BlockState now = site.level.getBlockState(pos);
            Integer p = index.get(now);
            if (p == null) {
                p = palette.size();
                index.put(now, p);
                palette.add(NbtUtils.writeBlockState(now));
            }
            cells[i * 4] = plan.x(i);
            cells[i * 4 + 1] = plan.y(i);
            cells[i * 4 + 2] = plan.z(i);
            cells[i * 4 + 3] = p;
            BlockEntity held = site.level.getBlockEntity(pos);
            if (held != null) data.put(i, held.saveWithFullMetadata(site.level.registryAccess()));
        }
        CompoundTag tag = new BlockPlan(palette, cells, data).write(HubPlan.load().size(), SharedConstants.getCurrentVersion().getDataVersion().getVersion());
        String name = "before-" + System.currentTimeMillis() + ".nbt";
        Path file = folder(server).resolve(name);
        java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
        NbtIo.writeCompressed(tag, bytes);
        try (FileOutputStream out = new FileOutputStream(file.toFile())) {
            bytes.writeTo(out);
            out.getFD().sync();                             // on the disk before the first block changes
        }
        BlockPlan back = readBackup(server, name);
        if (back.count() != plan.count()) throw new IOException("The backup could not be read back. Nothing was changed.");
        return name;
    }

    static void tick(MinecraftServer server) {
        if (job == null) return;
        Job now = job;
        try {
            if (now.step()) return;
            job = null;
            ObservatoryStore store = ObservatoryStore.get(server);
            store.stage(now.placing ? ObservatoryStore.Stage.PLACED : ObservatoryStore.Stage.NONE);
            store.checkpoint(server);
            TowerLog.info("The Observatory is {}: {} blocks changed", now.placing ? "built" : "gone", now.changed);
            tell(server, now.who, (now.placing ? "The Observatory stands. " : "The Observatory is gone and the old blocks are back. ") + now.changed + " blocks changed.");
        } catch (RuntimeException ex) {
            job = null;
            TowerLog.error("The Observatory's building stopped; run place to go on or undo to take it back", ex);
            tell(server, now.who, "The building stopped because of an error (see the log). Run place to go on, or undo to take it back.");
        }
    }

    static void stop() {
        job = null;
        design = null;
    }

    private static void tell(MinecraftServer server, UUID who, String text) {
        ServerPlayer player = who == null ? null : server.getPlayerList().getPlayer(who);
        if (player != null) player.sendSystemMessage(Component.literal(text).withStyle(ChatFormatting.GOLD));
    }

    private static final class Job {
        final Site site;
        final BlockPlan plan;
        final BlockState[] states;
        final int[] order;
        final int speed;
        final UUID who;
        final boolean placing;
        int next, changed;

        Job(Site site, BlockPlan plan, int speed, UUID who, boolean placing) {
            this.site = site;
            this.plan = plan;
            this.speed = speed;
            this.who = who;
            this.placing = placing;
            states = states(site.level, plan);
            boolean[] loose = new boolean[states.length];
            for (int i = 0; i < loose.length; i++) loose[i] = !states[i].isAir() && !states[i].blocksMotion();
            int[] at = HubPlan.load().at();
            order = plan.order(site.corner.getX() + at[0], site.corner.getZ() + at[2], loose);
        }

        /** One tick's share: at most {@code speed} changes, and not more than some thousand looks. False when all is done. */
        boolean step() {
            int done = 0, looked = 0;
            while (next < order.length && done < speed && looked++ < speed * 16) {
                int i = order[next++];
                BlockPos pos = cell(site, plan, i);
                BlockState want = states[plan.state(i)], now = site.level.getBlockState(pos);
                CompoundTag data = plan.data(i);
                if (now == want && data == null) continue;
                if (now != want) {
                    if (now.hasBlockEntity()) site.level.removeBlockEntity(pos);       // so a chest drops nothing; what it held is in the backup
                    site.level.setBlock(pos, want, FLAGS);
                    changed++;
                    done++;
                }
                if (data != null) {
                    BlockEntity held = site.level.getBlockEntity(pos);
                    if (held != null) {
                        held.loadWithComponents(data, site.level.registryAccess());
                        held.setChanged();
                        site.level.sendBlockUpdated(pos, want, want, Block.UPDATE_CLIENTS);
                    }
                }
            }
            freePlayers();
            return next < order.length;
        }

        /** Nobody is walled in: whoever has a block in their body now is set down at a safe spot. */
        private void freePlayers() {
            AABB plot = box(site);
            for (ServerPlayer p : List.copyOf(site.level.players())) {
                if (p.isSpectator() || !plot.intersects(p.getBoundingBox()) || site.level.noBlockCollision(p, p.getBoundingBox().deflate(0.05))) continue;
                Vec3 to = refuge(site);
                p.teleportTo(site.level, to.x, to.y, to.z, p.getYRot(), p.getXRot());
            }
        }
    }

    /** The hub's warp pad when the plot is the hub's; otherwise the open ground in front of the door. */
    private static Vec3 refuge(Site site) {
        var hub = HubStore.get(site.level.getServer()).placed();
        if (hub.isPresent() && hub.get().dimension().equals(site.level.dimension().location())) {
            HubLayout l = HubLayout.load();
            BlockPos pad = hub.get().origin().offset(l.pad().x(), l.pad().y(), l.pad().z());
            return new Vec3(pad.getX() + 0.5, pad.getY(), pad.getZ() + 0.5);
        }
        int[] at = HubPlan.load().at(), size = HubPlan.load().size();
        BlockPos out = site.corner.offset(at[0] + size[0] + 2, 0, at[2] + size[2] + 2);
        return Vec3.atBottomCenterOf(site.level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, out));
    }
}
