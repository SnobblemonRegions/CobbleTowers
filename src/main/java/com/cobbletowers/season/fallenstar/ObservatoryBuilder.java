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
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.stream.Collectors;
import net.minecraft.SharedConstants;
import net.minecraft.Util;
import net.minecraft.commands.CommandSourceStack;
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
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Builds the Observatory and takes it away again, only when an operator says so. Everything it replaces is written to a file, forced to the disk and
 * read back before the first block changes. What somebody put there since is saved to a second file first or left alone ({@link CellRules}), and a
 * block that changes between the look and its turn is left alone too.
 *
 * <p>No step holds the server up: files are read and written off the server thread, chunks are asked for and waited for, and looking and setting have
 * a few milliseconds a tick. After a crash nothing goes on by itself: {@code place} finishes the building, {@code undo} takes it back, both from
 * wherever it stopped, because every step only sets what is not right yet. Server thread only, but for {@link Sources}.
 */
final class ObservatoryBuilder {

    /** No neighbour updates, like the hub's own paste: nothing pops off, water stands still, slabs stay dry. */
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    /** A tick's share of looking and of setting, in nanoseconds. */
    private static final long LOOK = 8_000_000, SET = 15_000_000;
    /** Ticks: how often the chunks are held again, how long to wait for them, and how long the game needs to save them all by itself (it does so every ten seconds). */
    private static final int HOLD = 40, PATIENCE = 1200, SAVED = 600, WRITTEN = 60;
    private static final TicketType<ChunkPos> TICKET = TicketType.create("cobbletowers_observatory", java.util.Comparator.comparingLong(ChunkPos::toLong), 200);

    enum Kind {DRYRUN, PLACE, UNDO}

    /** Where the building goes: its world and the point the plan is counted from. */
    record Site(ServerLevel level, BlockPos corner) {}

    /** What is read before the look: the plan, the backup when there is one, and the hub as it was built. */
    private record Sources(BlockPlan design, BlockState[] built, Map<Long, Integer> designAt, BlockPlan old, BlockState[] before, Map<Long, Integer> oldAt, Hub hub, int[] order,
                           Set<ChunkPos> chunks, List<String> unknown) {}

    /** One block to set: what it becomes, and what was seen there when the work was planned. */
    private record Step(BlockPos pos, BlockState want, CompoundTag data, BlockState seen, CompoundTag held) {}

    private static Work job;
    private static String last = "";

    private ObservatoryBuilder() {}

    // ---- where -------------------------------------------------------------------------------------------------------------------------------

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

    private static BlockPos cell(BlockPos corner, int[] at, BlockPlan plan, int i) {
        return corner.offset(at[0] + plan.x(i), at[1] + plan.y(i), at[2] + plan.z(i));
    }

    private static String name(BlockState state) {
        return BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
    }

    static AABB box(Site site) {
        int[] at = HubPlan.load().at(), size = HubPlan.load().size();
        BlockPos low = site.corner.offset(at[0], at[1], at[2]);
        return new AABB(low.getX(), low.getY(), low.getZ(), low.getX() + size[0], low.getY() + size[1], low.getZ() + size[2]);
    }

    // ---- files, off the server thread --------------------------------------------------------------------------------------------------------

    private static BlockPlan structure(MinecraftServer server, ResourceLocation id) throws IOException {
        ResourceLocation file = id.withPath(p -> "structure/" + p + ".nbt");
        try (InputStream in = server.getResourceManager().open(file)) {
            return BlockPlan.read(in);
        }
    }

    private static BlockState[] states(BlockPlan plan) {
        return plan.palette().stream().map(t -> NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), t)).toArray(BlockState[]::new);
    }

    /** The hub as it was built, round the plot. */
    private record Hub(BlockPos origin, HubLayout layout, Map<Long, BlockState> blocks) {
        /** Null outside the hub's box. */
        BlockState at(BlockPos pos) {
            int x = pos.getX() - origin.getX(), y = pos.getY() - origin.getY(), z = pos.getZ() - origin.getZ();
            if (x < 0 || y < 0 || z < 0 || x >= layout.sizeX() || y >= layout.sizeY() || z >= layout.sizeZ()) return null;
            return blocks.getOrDefault(pos.asLong(), Blocks.AIR.defaultBlockState());
        }

        /** Whether a plant of this family stood close by when the hub was built. */
        boolean near(BlockPos pos, String family) {
            for (BlockPos p : BlockPos.betweenClosed(pos.offset(-4, -16, -4), pos.offset(4, 16, 4))) {
                BlockState b = blocks.get(p.asLong());
                if (b != null && family.equals(Nature.family(b.getBlock()))) return true;
            }
            return false;
        }
    }

    private static Hub hub(MinecraftServer server, HubLayout layout, BlockPos origin, AABB plot) throws IOException {
        BlockPlan hub = structure(server, layout.structure());
        BlockState[] states = states(hub);
        AABB round = plot.inflate(5, 17, 5);
        Map<Long, BlockState> out = new HashMap<>();
        for (int i = 0; i < hub.count(); i++) {
            int x = origin.getX() + hub.x(i), y = origin.getY() + hub.y(i), z = origin.getZ() + hub.z(i);
            if (round.contains(x, y, z)) out.put(BlockPos.asLong(x, y, z), states[hub.state(i)]);
        }
        return new Hub(origin, layout, out);
    }

    private static Map<Long, Integer> index(BlockPos corner, int[] at, BlockPlan plan) {
        Map<Long, Integer> out = new HashMap<>();
        for (int i = 0; i < plan.count(); i++) out.put(cell(corner, at, plan, i).asLong(), i);
        return out;
    }

    private static int[] order(BlockPos corner, int[] at, BlockPlan plan, BlockState[] states) {
        boolean[] loose = new boolean[states.length];
        for (int i = 0; i < loose.length; i++) loose[i] = !states[i].isAir() && !states[i].blocksMotion();
        return plan.order(corner.getX() + at[0], corner.getZ() + at[2], loose);
    }

    private static List<String> unknown(BlockPlan plan, BlockState[] states) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < states.length; i++) {
            String name = plan.palette().get(i).getString("Name");
            if (states[i].is(Blocks.AIR) && !name.equals("minecraft:air")) out.add(name);
        }
        return out.stream().distinct().toList();
    }

    private static Path folder(MinecraftServer server) throws IOException {
        return Files.createDirectories(server.getWorldPath(LevelResource.ROOT).resolve("cobbletowers").resolve("observatory"));
    }

    static boolean hasBackup(MinecraftServer server) throws IOException {
        String name = ObservatoryStore.get(server).backup();
        return !name.isEmpty() && Files.isRegularFile(folder(server).resolve(name));
    }

    private static BlockPlan readBackup(MinecraftServer server, String name) throws IOException {
        Path file = folder(server).resolve(name);
        if (name.isEmpty() || !Files.isRegularFile(file)) throw new IOException("The backup " + file + " is missing.");
        try (InputStream in = Files.newInputStream(file)) {
            return BlockPlan.read(in);
        }
    }

    /** These places as they were seen, with everything inside them. */
    private static BlockPlan plan(BlockPos corner, int[] at, List<Step> seen) {
        Map<BlockState, Integer> index = new HashMap<>();
        List<CompoundTag> palette = new ArrayList<>();
        Map<Integer, CompoundTag> data = new HashMap<>();
        int[] cells = new int[seen.size() * 4];
        for (int i = 0; i < seen.size(); i++) {
            Step s = seen.get(i);
            Integer p = index.get(s.seen);
            if (p == null) {
                p = palette.size();
                index.put(s.seen, p);
                palette.add(NbtUtils.writeBlockState(s.seen));
            }
            cells[i * 4] = s.pos.getX() - corner.getX() - at[0];
            cells[i * 4 + 1] = s.pos.getY() - corner.getY() - at[1];
            cells[i * 4 + 2] = s.pos.getZ() - corner.getZ() - at[2];
            cells[i * 4 + 3] = p;
            if (s.held != null) data.put(i, s.held);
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
        if (readBackup(server, name).count() != plan.count()) throw new IOException("The backup could not be read back.");
        return name;
    }

    private interface Reading<T> {
        T get() throws IOException;
    }

    private static <T> CompletableFuture<T> aside(Reading<T> work) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return work.get();
            } catch (IOException ex) {
                throw new CompletionException(ex);
            }
        }, Util.ioPool());
    }

    // ---- the work ----------------------------------------------------------------------------------------------------------------------------

    static boolean busy() {
        return job != null;
    }

    /** What is being done, or the last answer, for {@code status}. */
    static String doing() {
        return job == null ? last : job.doing();
    }

    /** Starts to look; the answer comes a little later. */
    static void begin(Kind kind, boolean force, FallenStarConfig config, CommandSourceStack source) throws IOException {
        if (busy()) throw new IOException("It is being worked on: " + doing());
        MinecraftServer server = source.getServer();
        ObservatoryStore store = ObservatoryStore.get(server);
        boolean fresh = store.stage() == ObservatoryStore.Stage.NONE && kind != Kind.UNDO;
        if (kind == Kind.UNDO && store.stage() == ObservatoryStore.Stage.NONE && !hasBackup(server)) throw new IOException("Not undone: the Observatory does not stand.");
        Site site = fresh ? site(server, config) : standing(server);
        if (site == null) throw new IOException("The Observatory's world is not loaded.");
        job = new Work(server, kind, force, config, source, site, store.stage(), store.backup());
    }

    static void startOfTick() {
        if (job != null) job.tickBegan = System.nanoTime();
    }

    static void tick(MinecraftServer server) {
        Work now = job;
        if (now == null) return;
        long began = System.nanoTime();
        String phase = now.phase.name();
        try {
            if (now.step()) job = null;
        } catch (IOException ex) {
            job = null;
            now.fail(ex.getMessage() + (now.setting ? "" : " Nothing was changed."));
        } catch (RuntimeException | LinkageError ex) {
            job = null;
            TowerLog.error("The Observatory's building stopped", ex);
            now.fail("it stopped because of an error (see the log)." + (now.setting ? " Run place to go on, or undo to take it back." : " Nothing was changed."));
        }
        long end = System.nanoTime();
        now.measure(phase, end - began, now.tickBegan == 0 ? end - began : end - now.tickBegan);
        if (job == null) now.times();
    }

    static void stop() {
        job = null;
        last = "";
    }

    private enum Phase {READ, CHUNKS, LOOK, WRITE, SET, SAVE}

    private static final class Work {
        final MinecraftServer server;
        final Kind kind;
        final boolean force, fresh, again, halfway;
        final FallenStarConfig config;
        final CommandSourceStack source;
        final Site site;
        final int[] at = HubPlan.load().at(), oldAt;
        final Set<ChunkPos> chunks = new HashSet<>();
        final ObservatoryStore.Stage was;
        final String backup;
        final Map<Long, Set<BlockState>> lamps = new HashMap<>();

        Phase phase = Phase.READ;
        CompletableFuture<Sources> reading;
        CompletableFuture<String[]> writing;
        Sources files;
        int[] order;
        int next, ticks, changed;
        boolean setting;
        long tickBegan, longest, own;
        String longestIn = "", ownIn = "";

        final List<Step> all = new ArrayList<>(), steps = new ArrayList<>(), save = new ArrayList<>(), add = new ArrayList<>();
        final Map<String, Integer> replaced = new TreeMap<>();
        final List<String> inside = new ArrayList<>(), foreign = new ArrayList<>(), saved = new ArrayList<>(), left = new ArrayList<>();
        List<String> standing = List.of(), unknown = List.of();
        final List<String> missed = new ArrayList<>();

        Work(MinecraftServer server, Kind kind, boolean force, FallenStarConfig config, CommandSourceStack source, Site site, ObservatoryStore.Stage was, String backup) {
            this.server = server;
            this.kind = kind;
            this.force = force;
            this.config = config;
            this.source = source;
            this.site = site;
            this.was = was;
            this.backup = backup;
            oldAt = ObservatoryStore.get(server).at();
            again = kind == Kind.UNDO && was == ObservatoryStore.Stage.NONE;
            fresh = kind != Kind.UNDO && was == ObservatoryStore.Stage.NONE;
            halfway = was == ObservatoryStore.Stage.PLACING || was == ObservatoryStore.Stage.REMOVING;
            HubPlan plan = HubPlan.load();
            for (HubPlan.Lamp lamp : plan.lamps()) for (LampBlocks.Swap s : LampBlocks.of(lamp)) lamps.put(site.corner.offset(s.at()).asLong(), Set.of(s.dark(), s.lit()));
            ResourceLocation design = ResourceLocation.parse(plan.structure());
            var placed = HubStore.get(server).placed().filter(h -> h.dimension().equals(site.level.dimension().location())).orElse(null);
            HubLayout layout = HubLayout.load();
            AABB plot = box(site);
            reading = aside(() -> {
                BlockPlan d = structure(server, design), old = fresh ? null : readBackup(server, backup);
                BlockState[] built = states(d), before = old == null ? null : states(old);
                boolean undo = kind == Kind.UNDO;
                BlockPlan walked = undo ? old : d;
                int[] from = undo ? oldAt : at;
                Set<ChunkPos> round = new HashSet<>();
                for (int i = 0; i < walked.count(); i++) {
                    round.add(new ChunkPos((site.corner.getX() + from[0] + walked.x(i)) >> 4, (site.corner.getZ() + from[2] + walked.z(i)) >> 4));
                }
                return new Sources(d, built, index(site.corner, at, d), old, before, old == null ? Map.of() : index(site.corner, oldAt, old),
                        placed == null ? null : hub(server, layout, placed.origin(), plot), order(site.corner, from, walked, undo ? before : built), round,
                        unknown(walked, undo ? before : built));
            });
        }

        String doing() {
            return switch (phase) {
                case READ, CHUNKS -> "getting ready";
                case LOOK -> "looking, " + 100 * next / Math.max(1, order.length) + "%";
                case WRITE -> "saving the old blocks";
                case SET -> (kind == Kind.UNDO ? "putting back, " : "building, ") + 100 * next / Math.max(1, steps.size()) + "%";
                case SAVE -> "done; the world is being saved";
            };
        }

        /** True when all is done. */
        boolean step() throws IOException {
            if (phase != Phase.READ && ticks % HOLD == 0) for (ChunkPos c : chunks) site.level.getChunkSource().addRegionTicket(TICKET, c, 1, c);
            ticks++;
            switch (phase) {
                case READ -> {
                    if (!reading.isDone()) return false;
                    files = result(reading);
                    order = files.order;
                    unknown = files.unknown;
                    chunks.addAll(files.chunks);
                    turn(Phase.CHUNKS);
                }
                case CHUNKS -> {
                    if (ticks > PATIENCE) throw new IOException("the chunks there do not load.");
                    for (ChunkPos c : chunks) if (site.level.getChunkSource().getChunkNow(c.x, c.z) == null || !site.level.areEntitiesLoaded(c.toLong())) return false;
                    turn(Phase.LOOK);
                }
                case LOOK -> {
                    long until = System.nanoTime() + LOOK;
                    while (next < order.length) {
                        look(order[next++]);
                        if ((next & 63) == 0 && System.nanoTime() > until) return false;
                    }
                    standing = entities();
                    return decide();
                }
                case WRITE -> {
                    if (!writing.isDone()) return false;
                    note(result(writing));
                    setting = true;
                    turn(Phase.SET);
                }
                case SET -> {
                    if (!set()) return false;
                    done();
                    turn(Phase.SAVE);
                }
                case SAVE -> {
                    if (!onDisk()) return false;
                    ObservatoryStore store = ObservatoryStore.get(server);
                    if (kind == Kind.PLACE || missed.isEmpty()) store.stage(kind == Kind.PLACE ? ObservatoryStore.Stage.PLACED : ObservatoryStore.Stage.NONE);
                    store.checkpoint(server);
                    say("The world is saved." + (kind == Kind.PLACE ? " Its lamps and Tamsin come with the season." : ""));
                    return true;
                }
            }
            return false;
        }

        private void turn(Phase to) {
            phase = to;
            next = 0;
            ticks = 0;
        }

        private static <T> T result(CompletableFuture<T> of) throws IOException {
            try {
                return of.join();
            } catch (CompletionException ex) {
                if (ex.getCause() instanceof IOException io) throw io;
                throw ex;
            }
        }

        // ---- looking

        private void look(int i) {
            ServerLevel level = site.level;
            boolean undo = kind == Kind.UNDO;
            BlockPlan walked = undo ? files.old : files.design;
            BlockPos pos = cell(site.corner, undo ? oldAt : at, walked, i);
            BlockState want = (undo ? files.before : files.built)[walked.state(i)];
            Step s = new Step(pos, want, walked.data(i), level.getBlockState(pos), held(level, pos));
            boolean items = CellRules.items(s.held);
            if (fresh) {
                all.add(s);
                if (!s.seen.isAir() && want.getBlock() != s.seen.getBlock()) {
                    BlockState old = files.hub == null ? null : files.hub.at(pos);
                    if (old == null || old.getBlock() != s.seen.getBlock() && !Nature.made(s.seen, old, f -> files.hub.near(pos, f))) {
                        foreign.add(name(s.seen) + " at " + pos.toShortString() + (old == null ? "" : " (the hub has " + name(old) + ")"));
                    }
                }
                if (s.seen == want) return;
                if (!s.seen.isAir()) replaced.merge(name(s.seen), 1, Integer::sum);
                if (s.held != null) inside.add(name(s.seen) + " at " + pos.toShortString());
                steps.add(s);
                return;
            }
            boolean lamp = lamps.getOrDefault(pos.asLong(), Set.of()).contains(s.seen);
            if (undo) {
                Integer k = files.designAt.get(pos.asLong());
                BlockState mine = k == null ? null : files.built[files.design.state(k)];
                boolean ours = !items && (lamp || mine != null && (s.seen.getBlock() == mine.getBlock() || natural(s.seen, mine, pos)) || !again && natural(s.seen, want, pos));
                boolean right = s.seen == want && Objects.equals(s.held, s.data);
                file(s, CellRules.undo(new CellRules.Cell(right, ours, right, s.seen.isAir(), s.held != null), again), false);
            } else {
                Integer k = files.oldAt.get(pos.asLong());
                boolean right = lamp || !items && natural(s.seen, want, pos) || s.seen == want;
                boolean kept = k != null && s.seen == files.before[files.old.state(k)] && Objects.equals(s.held, files.old.data(k));
                boolean ours = s.seen.getBlock() == want.getBlock() && !items;
                file(s, CellRules.repair(new CellRules.Cell(right, ours, kept, s.seen.isAir(), s.held != null), !want.isAir(), halfway), k == null);
            }
        }

        private boolean natural(BlockState now, BlockState was, BlockPos pos) {
            return Nature.made(now, was, f -> files.hub != null && files.hub.near(pos, f));
        }

        private void file(Step step, CellRules.Do what, boolean added) {
            String said = name(step.seen) + (CellRules.items(step.held) ? " with something inside" : "") + " at " + step.pos.toShortString();
            switch (what) {
                case NOTHING -> { return; }
                case LEAVE -> {
                    left.add(said);
                    return;
                }
                case SAVE_THEN_SET -> {
                    save.add(step);
                    saved.add(said);
                }
                case SET -> { }
            }
            steps.add(step);
            if (added) add.add(step);
        }

        /** What stands or hangs in the plot. A building that stands has people and Pokemon in it, so there only what hangs or was set counts. */
        private List<String> entities() {
            return site.level.getEntities((Entity) null, box(site), e -> fresh ? !(e instanceof net.minecraft.world.entity.player.Player) : e instanceof HangingEntity || e instanceof ArmorStand)
                    .stream().map(e -> BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()) + " at " + e.blockPosition().toShortString()).toList();
        }

        // ---- deciding

        private List<String> lines() {
            List<String> out = new ArrayList<>();
            if (fresh) {
                AABB b = box(site);
                out.add("Observatory: " + (int) b.minX + " " + (int) b.minY + " " + (int) b.minZ + " to " + ((int) b.maxX - 1) + " " + ((int) b.maxY - 1) + " " + ((int) b.maxZ - 1)
                        + " in " + site.level.dimension().location() + ". " + steps.size() + " blocks would change.");
                if (!replaced.isEmpty()) out.add("Most replaced: " + most().limit(12).map(e -> e.getValue() + " " + e.getKey().replace("minecraft:", "")).collect(Collectors.joining(", ")));
            } else {
                out.add(steps.size() + " blocks would change.");
            }
            if (!inside.isEmpty()) out.add("Blocks with something inside: " + first(inside));
            if (!foreign.isEmpty()) out.add("Set by somebody, not the hub's own (" + foreign.size() + "): " + first(foreign));
            if (!saved.isEmpty()) out.add("Not the building's; they would go, after a copy is saved (" + saved.size() + "): " + first(saved));
            if (!left.isEmpty()) out.add("Not the building's; they would stay (" + left.size() + "): " + first(left));
            if (!standing.isEmpty()) out.add("Standing or hanging there, not moved and not saved: " + first(standing));
            if (!unknown.isEmpty()) out.add("No installed mod has these any more, so they would be empty places: " + first(unknown));
            return out;
        }

        private java.util.stream.Stream<Map.Entry<String, Integer>> most() {
            return replaced.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed());
        }

        /** True when it ends here. */
        private boolean decide() {
            boolean clean = inside.isEmpty() && foreign.isEmpty() && saved.isEmpty() && left.isEmpty() && standing.isEmpty() && unknown.isEmpty();
            if (kind == Kind.DRYRUN) {
                lines().forEach(this::say);
                StringBuilder text = new StringBuilder(String.join("\n", lines())).append("\n\nReplaced:\n");
                most().forEach(e -> text.append("  ").append(e.getValue()).append("  ").append(e.getKey()).append('\n'));
                for (var part : List.of(Map.entry("With something inside", inside), Map.entry("Not the hub's own", foreign), Map.entry("Would go, saved first", saved),
                        Map.entry("Would stay", left), Map.entry("Standing or hanging there", standing))) {
                    text.append('\n').append(part.getKey()).append(": ").append(part.getValue().size()).append('\n');
                    part.getValue().forEach(l -> text.append("  ").append(l).append('\n'));
                }
                aside(() -> Files.writeString(folder(server).resolve("dryrun.txt"), text, StandardCharsets.UTF_8))
                        .whenComplete((f, ex) -> server.execute(() -> say(ex == null ? "The whole list: " + f : "The list could not be written.")));
                return true;
            }
            boolean undo = kind == Kind.UNDO, stands = !undo && was == ObservatoryStore.Stage.PLACED;
            if (steps.isEmpty() && (stands || again)) {
                say(stands ? "The Observatory stands and nothing is to be mended." : "Nothing is left of the Observatory.");
                if (!left.isEmpty()) lines().stream().skip(1).forEach(this::say);
                return true;
            }
            if (!force && (stands || again || !clean)) {
                String why = stands ? "the Observatory already stands. To mend it: " : again ? "it was taken away before, and some of its blocks stand there. To take those: "
                        : undo ? "something there is not the building's. To go on all the same: " : "something stands in the way. To go on all the same: ";
                fail(why + "/cobbletowers observatory " + (undo ? "undo" : "place") + " force");
                lines().forEach(this::say);
                return true;
            }
            say(undo ? "Putting the old blocks back." : "Building.");
            writing = aside(() -> {
                String first = backup, extra = save.isEmpty() ? "" : write(server, "aside", plan(site.corner, oldAt, save));
                if (fresh) first = write(server, "before", plan(site.corner, at, all));
                else if (!add.isEmpty()) first = write(server, "before", files.old.and(plan(site.corner, oldAt, add)));
                return new String[] {first, extra};
            });
            turn(Phase.WRITE);
            return false;
        }

        /** The stage goes to the disk before the first block. */
        private void note(String[] names) throws IOException {
            ObservatoryStore store = ObservatoryStore.get(server);
            if (fresh) store.begin(site.level.dimension().location(), site.corner, at, names[0]);
            else store.backup(names[0]);
            store.stage(kind == Kind.UNDO ? ObservatoryStore.Stage.REMOVING : ObservatoryStore.Stage.PLACING);
            if (!store.kept(server)) {
                if (!fresh) store.backup(backup);
                store.stage(was);
                throw new IOException("the world folder cannot be written.");
            }
            FallenStar.clear();                             // what hangs there is drawn anew when the building stands
            say("The old blocks are saved in the world folder: cobbletowers/observatory/" + names[0] + (names[1].isEmpty() ? "" : "; what others had put there: " + names[1]));
        }

        // ---- setting

        /** One tick's share. True when all is set. */
        private boolean set() {
            long until = System.nanoTime() + SET;
            for (int done = 0; next < steps.size() && done < config.blocksPerTick() && System.nanoTime() < until; done++) put(steps.get(next++));
            freePlayers();
            return next >= steps.size();
        }

        private void put(Step s) {
            ServerLevel level = site.level;
            BlockState now = level.getBlockState(s.pos);
            CompoundTag held = held(level, s.pos);
            if (now == s.want && s.data == null) return;
            boolean plain = !CellRules.items(held) && !CellRules.items(s.held) && s.held != null;
            boolean asSeen = now.isAir() || (now.getBlock() == s.seen.getBlock() || natural(now, s.seen, s.pos)) && (Objects.equals(held, s.held) || plain);
            if (!asSeen) {
                missed.add(name(now) + " at " + s.pos.toShortString());
                return;
            }
            if (now != s.want) {
                if (held != null) level.removeBlockEntity(s.pos);                     // so a chest drops nothing; what it held is in a backup
                level.setBlock(s.pos, s.want, FLAGS);
            }
            changed++;
            BlockEntity fresh = s.data == null ? null : level.getBlockEntity(s.pos);
            if (fresh == null) return;
            fresh.loadWithComponents(s.data, level.registryAccess());
            fresh.setChanged();
            level.sendBlockUpdated(s.pos, s.want, s.want, Block.UPDATE_CLIENTS);
        }

        private void done() {
            say((kind == Kind.PLACE ? "The Observatory is built. " : missed.isEmpty() ? "The Observatory is gone and the old blocks are back. " : "The Observatory is almost gone. ")
                    + changed + " blocks changed. The world is being saved, up to half a minute.");
            if (!missed.isEmpty()) {
                say(missed.size() + " places changed while I worked and were left alone: " + first(missed) + ". Look, then run " + (kind == Kind.PLACE ? "place" : "undo") + " force again.");
            }
            if (kind == Kind.PLACE) {
                int[] atlas = HubPlan.load().atlas();
                BlockPos spot = site.corner.offset(atlas[0], atlas[1], atlas[2]);
                if (site.level.getBlockState(spot).isAir()) say("Set the Charting Atlas by hand at " + spot.toShortString() + ".");
            }
        }

        /** The game saves each loaded chunk by itself within ten seconds of a change; the stage changes only after that, so it never says more than the world does. */
        private boolean onDisk() {
            if (site.level.noSave()) {
                ticks = 0;                                  // save-off: the stage waits
                return false;
            }
            chunks.removeIf(c -> {
                LevelChunk chunk = site.level.getChunkSource().getChunkNow(c.x, c.z);
                return ticks > 1 && chunk != null && !chunk.isUnsaved();
            });
            if (ticks > SAVED) chunks.clear();
            if (!chunks.isEmpty()) return false;
            return ++next > WRITTEN;                        // what the game has handed to its writing thread has a moment to land
        }

        // ---- telling

        void say(String text) {
            last = text;
            tell(Component.literal(text), false);
        }

        void fail(String why) {
            String text = (kind == Kind.UNDO ? "Not undone: " : kind == Kind.PLACE ? "Not placed: " : "Not looked at: ") + why;
            last = text;
            tell(Component.literal(text), true);
        }

        /** To whoever asked, and to the log, because an answer that comes later does not reach every console. */
        private void tell(Component text, boolean failure) {
            if (!source.getTextName().equals("Server")) TowerLog.info("Observatory: {}", text.getString());
            if (failure) source.sendFailure(text);
            else source.sendSuccess(() -> text, false);
        }

        void measure(String phase, long mine, long whole) {
            if (mine > own) {
                own = mine;
                ownIn = phase;
            }
            if (whole > longest) {
                longest = whole;
                longestIn = phase;
            }
        }

        void times() {
            TowerLog.info("Observatory: longest tick {} ms (in {}), of which this work at most {} ms (in {})", longest / 1_000_000, longestIn, own / 1_000_000, ownIn);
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

    private static CompoundTag held(ServerLevel level, BlockPos pos) {
        BlockEntity e = level.getBlockEntity(pos);
        return e == null ? null : e.saveWithFullMetadata(level.registryAccess());
    }

    private static String first(List<String> all) {
        return String.join(", ", all.subList(0, Math.min(6, all.size()))) + (all.size() > 6 ? " and " + (all.size() - 6) + " more" : "");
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
