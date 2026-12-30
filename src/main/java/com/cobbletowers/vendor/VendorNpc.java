package com.cobbletowers.vendor;

import com.cobbletowers.TowerLog;
import com.cobbletowers.definition.FloorLayout;
import com.cobbletowers.definition.TowerDefinitionRegistry;
import com.cobbletowers.instance.CellGrid;
import com.cobbletowers.instance.TowerDimension;
import com.cobbletowers.intermission.IntermissionService;
import com.cobbletowers.persistence.PersistedRun;
import com.cobbletowers.runtime.TowerRuns;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;

/**
 * The vendor as a mob (P28): a click box at the floor's exit anchor during an intermission (and, P59, at the preparation room's stand)
 * that opens the vendor screen on right-click, drawn as Grizelda on the Halloween tower and as the Gilded Merchant
 * ({@link MerchantDisplay}) everywhere else. Vanilla, no AI, invulnerable and silent. Spawned on arrival, discarded when the run
 * leaves that state or the cell is released.
 */
public final class VendorNpc {

    private VendorNpc() {}

    public static void install() {
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (!entity.getTags().contains(VendorNpcRules.VENDOR_TAG)) return InteractionResult.PASS;
            // Consume the click on both sides so the vanilla trading screen never opens.
            if (level.isClientSide || !(player instanceof ServerPlayer serverPlayer)) return InteractionResult.SUCCESS;
            use(serverPlayer, entity);
            return InteractionResult.SUCCESS;
        });
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (!level.dimension().equals(TowerDimension.LEVEL)) return;
            if (!entity.getTags().contains(VendorNpcRules.VENDOR_TAG)) return;
            if (!isLive(entity)) {
                // a vendor of a run that ended over a restart: its stall goes with it (its record was memory only)
                MerchantBooth.Style booth = boothOf(entity);
                if (booth != null) {
                    runOf(entity).ifPresent(runId -> MerchantBooth.takeDown(level, runId, entity.blockPosition(),
                            net.minecraft.core.Direction.fromYRot(entity.getYRot()), booth));
                }
                entity.discard();
                return;
            }
            // the goblin's model rides the witch, on a fresh spawn and after a restart alike
            if (entity instanceof Witch witch) GoblinDisplay.attach(witch);
            else if (entity instanceof Villager merchant) MerchantDisplay.attach(merchant);
            else if (entity instanceof net.minecraft.world.entity.Interaction wagon) runOf(wagon).ifPresent(runId -> WagonDisplay.attach(wagon, runId));
        });
        GoblinDisplay.bootstrap();
        MerchantDisplay.bootstrap();
        WagonDisplay.bootstrap();
    }

    private static Optional<UUID> runOf(Entity entity) {
        return entity.getTags().stream().map(VendorNpcRules::runOf).flatMap(Optional::stream).findFirst();
    }

    /** Whether the vendor's run still exists and its vendor is open (an intermission, or the preparation room). */
    private static boolean isLive(Entity entity) {
        return runOf(entity).flatMap(TowerRuns::get).flatMap(VendorNpc::openPlace).isPresent();
    }

    /** Where a run's vendor is open now, if anywhere. */
    public static Optional<com.cobbletowers.definition.VendorPlace> openPlace(PersistedRun run) {
        return VendorNpcRules.openPlace(run.state(), com.cobbletowers.prep.PrepRoomService.isInPrep(run.runId()));
    }

    /** Each click, at debug (TowerLog has no debug level), under TowerLog's logger name. */
    private static final org.slf4j.Logger CLICKS = org.slf4j.LoggerFactory.getLogger("CobbleTowers");

    public static void use(ServerPlayer player, Entity vendor) {
        Optional<UUID> vendorRun = runOf(vendor);
        if (vendorRun.isEmpty()) return;
        Optional<PersistedRun> playerRun = TowerRuns.forPlayer(player.getUUID());
        VendorNpcRules.Access access = VendorNpcRules.access(vendorRun.get(), playerRun.map(PersistedRun::runId),
                playerRun.flatMap(VendorNpc::openPlace).isPresent());
        CLICKS.debug("Vendor of run {}: {} used it ({})", vendorRun.get(), player.getGameProfile().getName(), access);
        if (access != VendorNpcRules.Access.ALLOWED) {
            player.displayClientMessage(Component.literal(VendorNpcRules.describe(access)), true);
            return;
        }
        // a click on the wagon is a click on him
        if (vendor.getTags().contains(VendorNpcRules.WAGON_TAG)) vendor = playerRun.flatMap(run -> vendorOf(player.server, run)).orElse(vendor);
        if (vendor instanceof Witch) {
            player.serverLevel().playSound(null, vendor.blockPosition(), SoundEvents.WITCH_CELEBRATE, SoundSource.NEUTRAL, 1f, 1f);
            player.sendSystemMessage(Component.literal(VendorNpcRules.WITCH_NAME + ": " + VendorNpcRules.witchGreeting(playerRun.map(PersistedRun::floorIndex).orElse(0) + 1)));
        }
        if (vendor instanceof Villager) {
            MerchantDisplay.greet(vendor);   // the bow
            player.serverLevel().playSound(null, vendor.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 1f, 1.2f);
        }
        if (playerRun.flatMap(VendorNpc::openPlace).filter(place -> place == com.cobbletowers.definition.VendorPlace.PREP).isPresent()) {
            // The preparation room's stand: no intermission screen behind it, only the catalog (run supplies).
            com.cobbletowers.network.TowerNetworking.sendVendorCatalog(player.server, player, playerRun.get());
            return;
        }
        String message = IntermissionService.vendor(player.server, player);
        if (!message.isEmpty()) player.displayClientMessage(Component.literal(message), true);
    }

    /** The yaw of the longest clear line from {@code spot} (the party walks in along it); {@code fallback} when none is open or the cell is not loaded. */
    static float openYaw(ServerLevel level, BlockPos spot, float fallback) {
        net.minecraft.core.Direction best = null;
        int bestRun = 2;
        for (net.minecraft.core.Direction side : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            int run = 0;
            for (int step = 1; step <= 16; step++) {
                BlockPos at = spot.relative(side, step);
                if (!level.isLoaded(at) || !level.getBlockState(at).getCollisionShape(level, at).isEmpty()
                        || !level.getBlockState(at.above()).getCollisionShape(level, at.above()).isEmpty()) break;
                run = step;
            }
            if (run > bestRun) {
                bestRun = run;
                best = side;
            }
        }
        return best == null ? fallback : best.toYRot();
    }

    /** Where he and his wagon fit between the walls: {@code spot}, or the nearest place to its left or right (up to four blocks) with room for both. */
    static BlockPos roomFor(ServerLevel level, BlockPos spot, net.minecraft.core.Direction front) {
        net.minecraft.core.Direction side = front.getClockWise();
        for (int shift : new int[] {0, -1, 1, -2, 2, -3, 3, -4, 4}) {
            BlockPos middle = spot.relative(side, shift);
            boolean free = true;
            for (int r = -3; r <= 4 && free; r++) {              // he takes the left end of this, the wagon and its awning the rest
                for (int f = -2; f <= 0 && free; f++) {
                    for (int up = 0; up <= 2 && free; up++) {
                        BlockPos at = middle.relative(side, r).relative(front, f).above(up);
                        free = level.isLoaded(at) && level.getBlockState(at).getCollisionShape(level, at).isEmpty();
                    }
                }
            }
            if (free) return middle;
        }
        return spot;
    }

    /** Puts a vendor at the run's exit anchor. Idempotent: a run never has two. Returns whether one stands there. */
    public static boolean spawn(MinecraftServer server, PersistedRun run) {
        if (run.cell().isEmpty()) return false;
        // A mode that closes the vendor (Hardcore, P32) has nobody standing there.
        if (com.cobbletowers.definition.PlaylistRegistry.vendorClosed(run)) return false;
        ServerLevel level = TowerDimension.level(server);
        Optional<FloorLayout> layout = com.cobbletowers.route.FloorLayouts.layoutOf(TowerDefinitionRegistry.content(), run, run.floorIndex());
        if (level == null || layout.isEmpty()) return false;
        if (!vendorsOf(server, run).isEmpty()) return true;

        // Anchors are relative to where the structure was pasted, not to the cell corner.
        Optional<BlockPos> pasted = com.cobbletowers.instance.CellPreparer.originFor(server, run.cell().getAsInt(), layout.get());
        if (pasted.isEmpty()) return false;
        BlockPos origin = pasted.get();
        BlockPos spot = layout.get().exit().in(origin);
        BlockPos entry = layout.get().entry().in(origin);
        return place(level, run, spot, VendorNpcRules.yawToward(spot.getX(), spot.getZ(), entry.getX(), entry.getZ()), true);
    }

    /** Puts the preparation room's vendor (P59) at {@code spot}, facing {@code yaw}. Idempotent like {@link #spawn}. */
    public static boolean spawnAt(MinecraftServer server, PersistedRun run, BlockPos spot, float yaw) {
        if (run.cell().isEmpty() || com.cobbletowers.definition.PlaylistRegistry.vendorClosed(run)) return false;
        ServerLevel level = TowerDimension.level(server);
        if (level == null) return false;
        if (!vendorsOf(server, run).isEmpty()) return true;
        return place(level, run, spot, yaw, false);
    }

    /** The merchant stands this many blocks left of the stand's middle; the wagon's middle is then this far to his right, and this far back. */
    private static final int MERCHANT_ASIDE = 2;
    private static final double WAGON_ASIDE = 3.35;
    private static final double WAGON_BEHIND = 0.95;

    /** {@code hall}: at a floor's exit anchor (a hall), not at the preparation room's built stand. */
    private static boolean place(ServerLevel level, PersistedRun run, BlockPos spot, float facing, boolean hall) {
        // The Halloween tower's vendor is a goblin witch (vanilla Witch: green skin, hooked nose); every other tower has the Gilded Merchant,
        // whose click box is an invisible cleric (MerchantDisplay draws him, at the atrium and at the preparation room's stand alike).
        boolean witch = VendorNpcRules.isGoblinWitch(run.towerId());
        Mob vendor;
        if (witch) {
            // A Witch is a Monster, which Peaceful difficulty removes: this one is a shopkeeper and stays.
            vendor = new Witch(EntityType.WITCH, level) {
                @Override
                public boolean shouldDespawnInPeaceful() {
                    return false;
                }
            };
        } else {
            Villager cleric = new Villager(EntityType.VILLAGER, level);
            cleric.setVillagerData(cleric.getVillagerData().setProfession(VillagerProfession.CLERIC));
            vendor = cleric;
        }
        // a LivingEntity recomputes its invisibility from its effects every tick, so setInvisible alone is undone at once
        vendor.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, MobEffectInstance.INFINITE_DURATION, 0, false, false, false));
        vendor.setNoAi(true);
        vendor.setInvulnerable(true);
        vendor.setSilent(true);
        vendor.setPersistenceRequired();
        vendor.setCustomName(Component.literal(witch ? VendorNpcRules.WITCH_NAME : VendorNpcRules.MERCHANT_NAME));
        // the merchant's name is a text display above his hood (his mob is invisible); Grizelda keeps the mob's own tag
        vendor.setCustomNameVisible(witch);
        vendor.addTag(VendorNpcRules.VENDOR_TAG);
        vendor.addTag(VendorNpcRules.runTag(run.runId()));
        // where no stall is built the vendor faces the longest open line: the way the party walks up to it. The Gilded Merchant brings his wagon
        // everywhere, in place of the stall the hall was built with, and stands beside it; Grizelda raises her own stall.
        MerchantBooth.Style booth = witch ? MerchantBooth.Style.GOBLIN : MerchantBooth.Style.WAGON;
        boolean built = !VendorNpcRules.raisesBooth(run.towerId(), hall);
        float yaw = built ? facing : openYaw(level, spot, facing);
        vendor.addTag(VendorNpcRules.BOOTH_TAG + booth.name());
        if (!witch) {
            net.minecraft.core.Direction front = net.minecraft.core.Direction.fromYRot(yaw);
            yaw = front.toYRot();        // square to the hall, as the wagon is
            net.minecraft.core.Direction side = front.getClockWise();
            if (built) MerchantBooth.clearBuiltStall(level, spot, front);
            else spot = roomFor(level, spot, front);
            spot = spot.relative(side, -MERCHANT_ASIDE);
            net.minecraft.world.phys.Vec3 at = spot.getBottomCenter()
                    .add(net.minecraft.world.phys.Vec3.atLowerCornerOf(side.getNormal()).scale(WAGON_ASIDE))
                    .add(net.minecraft.world.phys.Vec3.atLowerCornerOf(front.getNormal()).scale(-WAGON_BEHIND));
            if (!WagonDisplay.spawn(level, run.runId(), at.x, at.y, at.z, yaw)) TowerLog.warn("Run {}: the merchant's wagon could not be put at {}", run.runId(), spot);
        }
        vendor.moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, yaw, 0f);
        vendor.setYHeadRot(yaw);        // a player-shaped NPC shows its head and body turn: both face the customers
        vendor.setYBodyRot(yaw);
        if (!level.addFreshEntity(vendor)) {
            TowerLog.warn("Run {}: the vendor could not be spawned at {}", run.runId(), spot);
            return false;
        }
        MerchantBooth.raise(level, run.runId(), spot, net.minecraft.core.Direction.fromYRot(yaw), booth);
        return true;
    }

    /** The style of the stall a vendor raised, from its tag; a goblin from before the tag (6 Dec 2026) raised hers. Null: none. */
    private static MerchantBooth.Style boothOf(Entity vendor) {
        for (String tag : vendor.getTags()) {
            if (!tag.startsWith(VendorNpcRules.BOOTH_TAG)) continue;
            try {
                return MerchantBooth.Style.valueOf(tag.substring(VendorNpcRules.BOOTH_TAG.length()));
            } catch (IllegalArgumentException ex) {
                return null;
            }
        }
        return vendor instanceof Witch ? MerchantBooth.Style.GOBLIN : null;
    }

    /** Removes the run's vendor, if it has one. Safe to call at any time and more than once. */
    public static void despawn(MinecraftServer server, PersistedRun run) {
        ServerLevel level = TowerDimension.level(server);
        for (Entity wagon : tagged(server, run, true)) wagon.discard();
        for (Entity vendor : vendorsOf(server, run)) {
            // found from the vendor itself, so a stall raised before a restart comes down too
            MerchantBooth.Style booth = boothOf(vendor);
            if (booth != null && level != null) {
                MerchantBooth.takeDown(level, run.runId(), vendor.blockPosition(), net.minecraft.core.Direction.fromYRot(vendor.getYRot()), booth);
            }
            vendor.discard();
        }
        if (level != null) MerchantBooth.takeDown(level, run.runId());
    }

    /** The Gilded Merchant bows after a sale (P59); Grizelda and a run with no merchant standing are left alone. */
    public static void bowFor(MinecraftServer server, PersistedRun run) {
        for (Entity vendor : vendorsOf(server, run)) {
            if (vendor instanceof Villager) MerchantDisplay.greet(vendor);
        }
    }

    /** How many vendors the run has standing; a test seam, and the reason {@link #spawn} is idempotent. */
    public static int count(MinecraftServer server, PersistedRun run) {
        return vendorsOf(server, run).size();
    }

    /** Searched inside the run's own cell, so a lookup never walks the whole dimension. */
    /** Where the run's vendor stands, if one is out (tower cues: the arrow toward the Gilded Merchant). */
    public static Optional<net.minecraft.world.phys.Vec3> standOf(MinecraftServer server, PersistedRun run) {
        return vendorOf(server, run).map(Entity::position);
    }

    /** The run's vendor mob, if one stands (the tower cues hang the Black Market's "!" on him). */
    public static Optional<Entity> vendorOf(MinecraftServer server, PersistedRun run) {
        return vendorsOf(server, run).stream().findFirst();
    }

    private static List<Entity> vendorsOf(MinecraftServer server, PersistedRun run) {
        return tagged(server, run, false);
    }

    /** The run's vendor, or its wagon. */
    private static List<Entity> tagged(MinecraftServer server, PersistedRun run, boolean wagon) {
        ServerLevel level = TowerDimension.level(server);
        if (level == null || run.cell().isEmpty()) return List.of();
        String tag = VendorNpcRules.runTag(run.runId());
        return level.getEntities((Entity) null, CellGrid.boundsOf(run.cell().getAsInt()),
                entity -> entity.getTags().contains(tag) && entity.getTags().contains(VendorNpcRules.WAGON_TAG) == wagon);
    }
}
