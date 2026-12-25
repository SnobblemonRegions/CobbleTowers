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
import java.util.List;
import java.util.Map;
import java.util.Objects;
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
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.HangingEntity;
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
 * it back, both from wherever it stopped, because every step only sets what is not right yet. What somebody put there since is saved to a second file
 * first or left alone ({@link CellRules}), and a block that changes between the look and its turn is left alone too. Server thread only.
 */
final class ObservatoryBuilder {

    /** No neighbour updates, like the hub's own paste: nothing pops off, water stands still, slabs stay dry. */
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    /** Where the building goes: its world and the point the plan is counted from. */
    record Site(ServerLevel level, BlockPos corner) {}

    /** What stands in the plot now. {@code foreign}: blocks that are not what the hub's own file has there; outside the hub that is
     * every block that would go, because nobody but the operator knows whose it is. */
    record Survey(int cells, int change, Map<String, Integer> replaced, List<String> data, int foreign, List<String> foreignAt, Map<String, Integer> entities) {
        boolean clean() {
            return data.isEmpty() && foreign == 0 && entities.isEmpty();
        }
    }

    /** One block to set: what it becomes, and what was seen there when the work was planned. */
    private record Step(BlockPos pos, BlockState want, CompoundTag data, BlockState seen, CompoundTag held) {}

    /**
     * What a second {@code place} or an {@code undo} would do.
     *
     * @param saved   blocks somebody put there that would go, after a copy of them is written
     * @param left    blocks that stay because something is inside, or because they stand where the building has air
     * @param hanging pictures, frames and stands in the plot, which are never moved or saved
     * @param unknown kinds of block in the file that no installed mod has any more; they would become air
     */
    record Work(Site site, int[] at, List<Step> steps, List<BlockPos> aside, List<BlockPos> added, List<String> saved, List<String> left, List<String> hanging,
                List<String> unknown) {
        int change() {
            return steps.size();
        }

        boolean clean() {
            return saved.isEmpty() && left.isEmpty() && hanging.isEmpty() && unknown.isEmpty();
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
            site = new Site(level, hub.origin().offset(config.x(), config.y(), config.z()));
        } else {
            ResourceLocation id = ResourceLocation.tryParse(config.dimension());
            ServerLevel level = id == null ? null : level(server, id);
            if (level == null) throw new IOException("There is no world " + config.dimension() + ".");
            site = new Site(level, new BlockPos(config.x() - at[0], config.y() - at[1], config.z() - at[2]));
        }
        int low = site.corner.getY() + at[1];
        if (low < site.level.getMinBuildHeight() || low + size[1] > site.level.getMaxBuildHeight()) {
            throw new IOException("The Observatory is " + size[1] + " blocks tall and does not fit between the world's floor and ceiling there.");
        }
        return site;
    }

    /** The place of the building that stands, is being built or stood last, whatever the config says today. */
    static Site standing(MinecraftServer server) {
        ObservatoryStore store = ObservatoryStore.get(server);
        ServerLevel level = store.dimension().map(d -> level(server, d)).orElse(null);
        return level == null ? null : new Site(level, store.corner());
    }

    private static BlockPos cell(Site site, int[] at, BlockPlan plan, int i) {
        return site.corner.offset(at[0] + plan.x(i), at[1] + plan.y(i), at[2] + plan.z(i));
    }

    private static String name(BlockState state) {
        return BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
    }

    // ---- the dry run -------------------------------------------------------------------------------------------------------------------------

    static Survey survey(MinecraftServer server, Site site) throws IOException {
        BlockPlan plan = design(server);
        BlockState[] want = states(site.level, plan);
        Hub hub = hub(server, site.level);
        Map<String, Integer> replaced = new TreeMap<>();
        List<String> data = new ArrayList<>(), foreignAt = new ArrayList<>();
        int change = 0, foreign = 0;
        int[] at = HubPlan.load().at();
        for (int i : plan.order(site.corner.getX() + at[0], site.corner.getZ() + at[2], new boolean[want.length])) {
            BlockPos pos = cell(site, at, plan, i);
            BlockState now = site.level.getBlockState(pos);
            if (!now.isAir() && want[plan.state(i)].getBlock() != now.getBlock()) {
                BlockState old = hub == null ? null : hub.at(pos);
                if (old == null || old.getBlock() != now.getBlock()) {
                    foreign++;
                    if (foreignAt.size() < 200) foreignAt.add(name(now) + " at " + pos.toShortString() + (old == null ? "" : " (the hub has " + name(old) + ")"));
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

    /** The hub as it was built. {@code at} is null outside its box. */
    private record Hub(BlockPos origin, HubLayout layout, Map<Long, BlockState> blocks) {
        BlockState at(BlockPos pos) {
            int x = pos.getX() - origin.getX(), y = pos.getY() - origin.getY(), z = pos.getZ() - origin.getZ();
            if (x < 0 || y < 0 || z < 0 || x >= layout.sizeX() || y >= layout.sizeY() || z >= layout.sizeZ()) return null;
            return blocks.getOrDefault(BlockPos.asLong(x, y, z), Blocks.AIR.defaultBlockState());
        }
    }

    /** The hub in this world, or null. */
    private static Hub hub(MinecraftServer server, ServerLevel level) throws IOException {
        var placed = HubStore.get(server).placed();
        if (placed.isEmpty() || !placed.get().dimension().equals(level.dimension().location())) return null;
        HubLayout layout = HubLayout.load();
        BlockPlan hub = structure(server, layout.structure());
        BlockState[] states = states(level, hub);
        Map<Long, BlockState> out = new HashMap<>();
        for (int i = 0; i < hub.count(); i++) out.put(BlockPos.asLong(hub.x(i), hub.y(i), hub.z(i)), states[hub.state(i)]);
        return new Hub(placed.get().origin(), layout, out);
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
        return job == null ? 100 : (int) (100L * job.next / Math.max(1, job.steps.size()));
    }

    /** Starts the building. The backup is written, forced to the disk and read back before the first block. */
    static void place(MinecraftServer server, Site site, FallenStarConfig config, UUID who) throws IOException {
        ObservatoryStore store = ObservatoryStore.get(server);
        BlockPlan plan = design(server);
        BlockState[] want = states(site.level, plan);
        int[] at = HubPlan.load().at();
        List<BlockPos> all = new ArrayList<>();
        for (int i = 0; i < plan.count(); i++) all.add(cell(site, at, plan, i));
        String file = write(server, "before", capture(site, at, all));
        List<Step> steps = new ArrayList<>();
        for (int i : order(site, at, plan, want)) {
            Step step = step(site.level, all.get(i), want[plan.state(i)], plan.data(i));
            if (step.seen != step.want) steps.add(step);
        }
        store.begin(site.level.dimension().location(), site.corner, at, file);
        if (!store.kept(server)) {
            store.stage(ObservatoryStore.Stage.NONE);
            throw new IOException("The world folder cannot be written. Nothing was changed.");
        }
        job = new Job(site, steps, config.blocksPerTick(), who, true);
        TowerLog.info("Building the Observatory at {} in {}; backup {}", site.corner.toShortString(), site.level.dimension().location(), file);
    }

    /** What is not right in a building that has begun, and what a second {@code place} would do about it. */
    static Work repair(MinecraftServer server) throws IOException {
        ObservatoryStore store = ObservatoryStore.get(server);
        Site site = stood(server);
        BlockPlan plan = design(server), old = readBackup(server, store.backup());
        BlockState[] want = states(site.level, plan), before = states(site.level, old);
        Map<Long, Integer> kept = index(site, store.at(), old);
        Map<Long, Set<BlockState>> lamps = lamps(site);
        boolean halfway = store.stage() != ObservatoryStore.Stage.PLACED;
        int[] at = HubPlan.load().at();
        Work work = new Work(site, store.at(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), List.of(), unknown(plan, want));
        for (int i : order(site, at, plan, want)) {
            BlockPos pos = cell(site, at, plan, i);
            Step step = step(site.level, pos, want[plan.state(i)], plan.data(i));
            Integer k = kept.get(pos.asLong());
            boolean right = step.seen == step.want || lamps.getOrDefault(pos.asLong(), Set.of()).contains(step.seen);
            boolean saved = k != null && step.seen == before[old.state(k)] && Objects.equals(step.held, old.data(k));
            boolean ours = step.seen.getBlock() == step.want.getBlock() && !CellRules.items(step.held);
            file(work, step, CellRules.repair(new CellRules.Cell(right, ours, saved, step.seen.isAir(), step.held != null), !step.want.isAir(), halfway), k == null);
        }
        return work;
    }

    /** What an {@code undo} would do; after a finished one, only what is still left of the building. */
    static Work removal(MinecraftServer server) throws IOException {
        ObservatoryStore store = ObservatoryStore.get(server);
        Site site = stood(server);
        BlockPlan old = readBackup(server, store.backup()), plan = design(server);
        BlockState[] before = states(site.level, old), built = states(site.level, plan);
        Map<Long, Integer> design = index(site, HubPlan.load().at(), plan);
        Map<Long, Set<BlockState>> lamps = lamps(site);
        boolean again = store.stage() == ObservatoryStore.Stage.NONE;
        Work work = new Work(site, store.at(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), hanging(site), unknown(old, before));
        for (int i : order(site, store.at(), old, before)) {
            BlockPos pos = cell(site, store.at(), old, i);
            Step step = step(site.level, pos, before[old.state(i)], old.data(i));
            Integer k = design.get(pos.asLong());
            BlockState mine = k == null ? null : built[plan.state(k)];
            boolean ours = mine != null && !CellRules.items(step.held) && (kin(step.seen, mine) || lamps.getOrDefault(pos.asLong(), Set.of()).contains(step.seen));
            boolean right = step.seen == step.want && Objects.equals(step.held, step.data);
            file(work, step, CellRules.undo(new CellRules.Cell(right, ours, right, step.seen.isAir(), step.held != null), again), false);
        }
        return work;
    }

    private static void file(Work work, Step step, CellRules.Do what, boolean added) {
        String said = name(step.seen) + (CellRules.items(step.held) ? " with something inside" : "") + " at " + step.pos.toShortString();
        switch (what) {
            case NOTHING -> { return; }
            case LEAVE -> {
                work.left.add(said);
                return;
            }
            case SAVE_THEN_SET -> {
                work.aside.add(step.pos);
                work.saved.add(said);
            }
            case SET -> { }
        }
        work.steps.add(step);
        if (added) work.added.add(step.pos);
    }

    /** Goes on with a building that has begun, or mends one that stands. */
    static void place(MinecraftServer server, Work work, FallenStarConfig config, UUID who) throws IOException {
        start(server, work, ObservatoryStore.Stage.PLACING, config, who);
    }

    /** Puts the replaced blocks back from the backup. */
    static void undo(MinecraftServer server, Work work, FallenStarConfig config, UUID who) throws IOException {
        start(server, work, ObservatoryStore.Stage.REMOVING, config, who);
    }

    /** First what would be lost goes to the disk, then the stage, then the blocks. */
    private static void start(MinecraftServer server, Work work, ObservatoryStore.Stage stage, FallenStarConfig config, UUID who) throws IOException {
        ObservatoryStore store = ObservatoryStore.get(server);
        ObservatoryStore.Stage was = store.stage();
        String first = store.backup(), aside = work.aside.isEmpty() ? "" : write(server, "aside", capture(work.site, work.at, work.aside));
        if (!work.added.isEmpty()) store.backup(write(server, "before", readBackup(server, first).and(capture(work.site, work.at, work.added))));
        store.stage(stage);
        if (!store.kept(server)) {
            store.backup(first);
            store.stage(was);
            throw new IOException("The world folder cannot be written. Nothing was changed.");
        }
        job = new Job(work.site, work.steps, config.blocksPerTick(), who, stage == ObservatoryStore.Stage.PLACING);
        TowerLog.info("{} the Observatory at {}: {} blocks; backup {}{}", stage == ObservatoryStore.Stage.PLACING ? "Going on with" : "Taking away",
                work.site.corner.toShortString(), work.steps.size(), store.backup(), aside.isEmpty() ? "" : ", what others had put there is in " + aside);
    }

    private static Site stood(MinecraftServer server) throws IOException {
        Site site = standing(server);
        if (site == null) throw new IOException("The Observatory's world is not loaded.");
        return site;
    }

    private static Step step(ServerLevel level, BlockPos pos, BlockState want, CompoundTag data) {
        return new Step(pos, want, data, level.getBlockState(pos), held(level, pos));
    }

    private static CompoundTag held(ServerLevel level, BlockPos pos) {
        BlockEntity e = level.getBlockEntity(pos);
        return e == null ? null : e.saveWithFullMetadata(level.registryAccess());
    }

    /** The same kind of block; grass that lost its light is still the grass. */
    private static boolean kin(BlockState now, BlockState was) {
        return now.getBlock() == was.getBlock() || now.is(Blocks.DIRT) && was.is(Blocks.GRASS_BLOCK);
    }

    private static Map<Long, Integer> index(Site site, int[] at, BlockPlan plan) {
        Map<Long, Integer> out = new HashMap<>();
        for (int i = 0; i < plan.count(); i++) out.put(cell(site, at, plan, i).asLong(), i);
        return out;
    }

    private static Map<Long, Set<BlockState>> lamps(Site site) {
        Map<Long, Set<BlockState>> out = new HashMap<>();
        for (HubPlan.Lamp lamp : HubPlan.load().lamps()) for (LampBlocks.Swap s : LampBlocks.of(lamp)) out.put(site.corner.offset(s.at()).asLong(), Set.of(s.dark(), s.lit()));
        return out;
    }

    private static int[] order(Site site, int[] at, BlockPlan plan, BlockState[] states) {
        boolean[] loose = new boolean[states.length];
        for (int i = 0; i < loose.length; i++) loose[i] = !states[i].isAir() && !states[i].blocksMotion();
        return plan.order(site.corner.getX() + at[0], site.corner.getZ() + at[2], loose);
    }

    private static List<String> unknown(BlockPlan plan, BlockState[] states) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < states.length; i++) {
            String name = plan.palette().get(i).getString("Name");
            if (states[i].is(Blocks.AIR) && !name.equals("minecraft:air")) out.add(name);
        }
        return out.stream().distinct().toList();
    }

    private static List<String> hanging(Site site) {
        List<String> out = new ArrayList<>();
        for (Entity e : site.level.getEntities((Entity) null, box(site), e -> e instanceof HangingEntity || e instanceof ArmorStand)) {
            out.add(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()) + " at " + e.blockPosition().toShortString());
        }
        return out;
    }

    static boolean hasBackup(MinecraftServer server) throws IOException {
        String name = ObservatoryStore.get(server).backup();
        return !name.isEmpty() && Files.isRegularFile(folder(server).resolve(name));
    }

    private static BlockPlan readBackup(MinecraftServer server, String name) throws IOException {
        Path file = folder(server).resolve(name);
        if (name.isEmpty() || !Files.isRegularFile(file)) throw new IOException("The backup " + file + " is missing. Nothing was changed.");
        try (InputStream in = Files.newInputStream(file)) {
            return BlockPlan.read(in);
        }
    }

    /** These places as they are now, with everything inside them. */
    private static BlockPlan capture(Site site, int[] at, List<BlockPos> where) {
        Map<BlockState, Integer> index = new HashMap<>();
        List<CompoundTag> palette = new ArrayList<>();
        Map<Integer, CompoundTag> data = new HashMap<>();
        int[] cells = new int[where.size() * 4];
        for (int i = 0; i < where.size(); i++) {
            BlockPos pos = where.get(i);
            BlockState now = site.level.getBlockState(pos);
            Integer p = index.get(now);
            if (p == null) {
                p = palette.size();
                index.put(now, p);
                palette.add(NbtUtils.writeBlockState(now));
            }
            cells[i * 4] = pos.getX() - site.corner.getX() - at[0];
            cells[i * 4 + 1] = pos.getY() - site.corner.getY() - at[1];
            cells[i * 4 + 2] = pos.getZ() - site.corner.getZ() - at[2];
            cells[i * 4 + 3] = p;
            CompoundTag held = held(site.level, pos);
            if (held != null) data.put(i, held);
        }
        return new BlockPlan(palette, cells, data);
    }

    private static String write(MinecraftServer server, String kind, BlockPlan plan) throws IOException {
        CompoundTag tag = plan.write(HubPlan.load().size(), SharedConstants.getCurrentVersion().getDataVersion().getVersion());
        long stamp = System.currentTimeMillis();
        while (Files.exists(folder(server).resolve(kind + "-" + stamp + ".nbt"))) stamp++;
        String name = kind + "-" + stamp + ".nbt";
        java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
        NbtIo.writeCompressed(tag, bytes);
        try (FileOutputStream out = new FileOutputStream(folder(server).resolve(name).toFile())) {
            bytes.writeTo(out);
            out.getFD().sync();                             // on the disk before the first block changes
        }
        if (readBackup(server, name).count() != plan.count()) throw new IOException("The backup could not be read back. Nothing was changed.");
        return name;
    }

    static void tick(MinecraftServer server) {
        if (job == null) return;
        Job now = job;
        try {
            if (now.step()) return;
            job = null;
            now.site.level.save(null, true, false);         // the blocks first, so that the stage on the disk never says more than the world does
            ObservatoryStore store = ObservatoryStore.get(server);
            if (now.placing || now.left.isEmpty()) store.stage(now.placing ? ObservatoryStore.Stage.PLACED : ObservatoryStore.Stage.NONE);
            store.checkpoint(server);
            TowerLog.info("The Observatory is {}: {} blocks changed, left alone: {}", now.placing ? "built" : "gone", now.changed, now.left);
            tell(server, now.who, (now.placing ? "The Observatory stands. " : now.left.isEmpty() ? "The Observatory is gone and the old blocks are back. "
                    : "The Observatory is almost gone. ") + now.changed + " blocks changed.");
            if (!now.left.isEmpty()) {
                tell(server, now.who, now.left.size() + " places changed while I worked and were left alone, such as " + now.left.get(0) + ". Look, then run "
                        + (now.placing ? "place force" : "undo force") + " again.");
            }
        } catch (RuntimeException | LinkageError ex) {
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
        final List<Step> steps;
        final int speed;
        final UUID who;
        final boolean placing;
        final List<String> left = new ArrayList<>();
        int next, changed;

        Job(Site site, List<Step> steps, int speed, UUID who, boolean placing) {
            this.site = site;
            this.steps = steps;
            this.speed = speed;
            this.who = who;
            this.placing = placing;
        }

        /** One tick's share. False when all is done. */
        boolean step() {
            for (int done = 0; next < steps.size() && done < speed; done++) {
                Step s = steps.get(next++);
                ServerLevel level = site.level;
                BlockState now = level.getBlockState(s.pos);
                CompoundTag held = held(level, s.pos);
                if (now == s.want && s.data == null) continue;
                boolean asSeen = now.isAir() || kin(now, s.seen) && (Objects.equals(held, s.held) || !CellRules.items(held) && !CellRules.items(s.held) && s.held != null);
                if (!asSeen) {
                    left.add(name(now) + " at " + s.pos.toShortString());
                    continue;
                }
                if (now != s.want) {
                    if (held != null) level.removeBlockEntity(s.pos);                 // so a chest drops nothing; what it held is in a backup
                    level.setBlock(s.pos, s.want, FLAGS);
                }
                changed++;
                BlockEntity fresh = s.data == null ? null : level.getBlockEntity(s.pos);
                if (fresh != null) {
                    fresh.loadWithComponents(s.data, level.registryAccess());
                    fresh.setChanged();
                    level.sendBlockUpdated(s.pos, s.want, s.want, Block.UPDATE_CLIENTS);
                }
            }
            freePlayers();
            return next < steps.size();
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
