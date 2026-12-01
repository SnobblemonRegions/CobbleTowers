package com.cobbletowers.instance;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import com.cobbletowers.hub.HubLayout;
import com.cobbletowers.hub.HubStore;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorStandItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BoatItem;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.EndCrystalItem;
import net.minecraft.world.item.FireChargeItem;
import net.minecraft.world.item.FlintAndSteelItem;
import net.minecraft.world.item.HangingEntityItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MinecartItem;
import net.minecraft.world.item.ShearsItem;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractCandleBlock;
import net.minecraft.world.level.block.AbstractCauldronBlock;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CakeBlock;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CandleCakeBlock;
import net.minecraft.world.level.block.CartographyTableBlock;
import net.minecraft.world.level.block.CaveVines;
import net.minecraft.world.level.block.ChiseledBookShelfBlock;
import net.minecraft.world.level.block.ComposterBlock;
import net.minecraft.world.level.block.CraftingTableBlock;
import net.minecraft.world.level.block.DaylightDetectorBlock;
import net.minecraft.world.level.block.DiodeBlock;
import net.minecraft.world.level.block.DragonEggBlock;
import net.minecraft.world.level.block.EnchantingTableBlock;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.GrindstoneBlock;
import net.minecraft.world.level.block.JukeboxBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.LoomBlock;
import net.minecraft.world.level.block.NoteBlock;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.SignBlock;
import net.minecraft.world.level.block.StonecutterBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Nobody changes the tower while they are in it. Minecraft only stops a survival player from breaking and placing blocks in adventure mode or inside the
 * overworld's spawn protection, so the tower dimension needs its own rule: in it, a player cannot break a block, place one, use a bucket, flint, a spawn egg,
 * a boat, a minecart, bone meal, an axe, shovel, hoe or shears on the world, or break, rotate or fill a painting, an item frame or an armor stand.
 *
 * <p>Nor can a player open anything that holds items: a barrel, chest, furnace, hopper or decorated pot is set dressing, and the cell is wiped when the
 * run ends, so whatever went in would be lost. The halls carry dozens of barrels each, all of which used to open with an empty hand.
 *
 * <p>What a player <em>can</em> still do is everything the tower is built on: the pedestals and the vendor are clicks on entities of their own, and a battle
 * is not touched. A button or a door is still used too, with one limit: a click on a block with one of the items above in hand is refused whole (so
 * the block's own use does not run either); with an empty hand or any other item it works. An operator in creative mode is exempt, so the arenas can still be built and mended by hand. Server and
 * client both run these rules, so the break animation never starts for a player who may not break the block.
 *
 * <p>Some blocks change when they are only clicked, and those clicks are refused too ({@link #changedByUse}): an anvil wears to chipped, damaged and then
 * nothing, so a forge room lost its anvil; a flower pot hands over its plant; a candle goes out; a sign opens for editing. And the workstations the tower's
 * command rules already shut ({@code /anvil}, {@code /craft}, {@code /grindstone}, {@code /smithingtable}) do not open as blocks in the tower either.
 *
 * <p>The Tower Hub gets the same rules inside the box it was built in (29 Nov 2026), except the workstations: it is a lasting build in an ordinary world,
 * and nothing stopped a player from taking it apart. The client has no hub record, so there the server alone refuses.
 */
public final class TowerBlockProtection {

    private TowerBlockProtection() {}

    /** Whether the world is the tower dimension and the player may not change it. */
    public static boolean protectedFor(Level level, Player player) {
        return level.dimension().equals(TowerDimension.LEVEL) && !exempt(player);
    }

    /** Whether the player may not change the block at {@code pos}: anywhere in the tower, or inside the built Tower Hub. */
    public static boolean protectedFor(Level level, Player player, BlockPos pos) {
        return protectedFor(level, player) || (!exempt(player) && inHub(level, pos));
    }

    private static boolean exempt(Player player) {
        return player.isCreative() && player.hasPermissions(2);
    }

    /** Whether {@code pos} lies inside the box the Tower Hub was pasted into, in its world. Server side only. */
    static boolean inHub(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel server)) return false;
        var placed = HubStore.get(server.getServer()).placed();
        if (placed.isEmpty() || !placed.get().dimension().equals(level.dimension().location())) return false;
        HubLayout layout = HubLayout.load();
        return inBox(pos, placed.get().origin(), layout.sizeX(), layout.sizeY(), layout.sizeZ());
    }

    static boolean inBox(BlockPos pos, BlockPos origin, int sizeX, int sizeY, int sizeZ) {
        int x = pos.getX() - origin.getX(), y = pos.getY() - origin.getY(), z = pos.getZ() - origin.getZ();
        return x >= 0 && x < sizeX && y >= 0 && y < sizeY && z >= 0 && z < sizeZ;
    }

    /**
     * A block that a plain click changes or empties: an anvil wears out, a pot gives up its plant, a candle or campfire goes out or takes food, a cake
     * is eaten, a cauldron is filled or drained, a sign is edited, a lectern gives up its book, a repeater or note block is retuned, cave vines and
     * berry bushes are picked, a bed or respawn anchor explodes outside the overworld, a dragon egg teleports.
     */
    public static boolean changedByUse(Block block) {
        return block instanceof AnvilBlock || block instanceof FlowerPotBlock || block instanceof AbstractCandleBlock || block instanceof CandleCakeBlock
                || block instanceof CakeBlock || block instanceof AbstractCauldronBlock || block instanceof ComposterBlock || block instanceof BeehiveBlock
                || block instanceof BedBlock || block instanceof RespawnAnchorBlock || block instanceof CaveVines || block instanceof SweetBerryBushBlock
                || block instanceof SignBlock || block instanceof LecternBlock || block instanceof ChiseledBookShelfBlock || block instanceof NoteBlock
                || block instanceof DiodeBlock || block instanceof DaylightDetectorBlock || block instanceof JukeboxBlock || block instanceof CampfireBlock
                || block instanceof DragonEggBlock;
    }

    /** A workstation whose portable command the tower already shuts (CommandRules): its block does not open in the tower either. */
    public static boolean workstation(Block block) {
        return block instanceof CraftingTableBlock || block instanceof GrindstoneBlock || block instanceof StonecutterBlock
                || block instanceof EnchantingTableBlock || block instanceof LoomBlock || block instanceof CartographyTableBlock;
    }

    /** An item whose use on a block changes the world around it (places something, replaces a block, lights it, grows it, or reshapes it). */
    public static boolean changesBlocks(ItemStack stack) {
        Item item = stack.getItem();
        return item instanceof BlockItem || item instanceof BucketItem || item instanceof FlintAndSteelItem || item instanceof FireChargeItem
                || item instanceof BoneMealItem || item instanceof DiggerItem || item instanceof ShearsItem || item instanceof SpawnEggItem
                || item instanceof HangingEntityItem || item instanceof ArmorStandItem || item instanceof MinecartItem || item instanceof BoatItem
                || item instanceof EndCrystalItem;
    }

    /** An item whose click puts something on the clicked face's far side: a block, a fluid, fire, an entity. */
    static boolean placesAgainst(ItemStack stack) {
        Item item = stack.getItem();
        return item instanceof BlockItem || item instanceof BucketItem || item instanceof FlintAndSteelItem || item instanceof FireChargeItem
                || item instanceof SpawnEggItem || item instanceof HangingEntityItem || item instanceof ArmorStandItem || item instanceof MinecartItem
                || item instanceof BoatItem || item instanceof EndCrystalItem;
    }

    /** A block entity that stores items: a player may not open it in the tower, because the cell's wipe would take what they put in. */
    public static boolean holdsItems(BlockEntity blockEntity) {
        return blockEntity instanceof Container;
    }

    /** An item that acts on what the player is looking at without a click on a block (a bucket fills, a boat is set on the water, an egg is thrown at it). */
    private static boolean usesTheWorldFromTheAir(ItemStack stack) {
        Item item = stack.getItem();
        return item instanceof BucketItem || item instanceof BoatItem || item instanceof SpawnEggItem;
    }

    public static void install() {
        // Breaking: the event the server asks, and the attack the client starts, so nothing is even begun.
        PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, blockEntity) -> !protectedFor(level, player, pos));
        AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) ->
                protectedFor(level, player, pos) ? InteractionResult.FAIL : InteractionResult.PASS);
        // Placing and reshaping: a click on a block with an item that would change it; a click that changes the block itself; a workstation in the tower.
        // Opening a container: refused whatever is in hand, so an empty hand does not open a barrel either. RouteMapItemService registers first, so the
        // route map's own click on a decorated pot still opens the map; PartyService registers first too, so the Gate Altar's clicks still work.
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            BlockPos pos = hit.getBlockPos();
            // A block placed by clicking the outer face of one just outside the Hub lands inside it (audit 1 Dec 2026).
            BlockPos against = pos.relative(hit.getDirection());
            if (!protectedFor(level, player, pos) && protectedFor(level, player, against) && placesAgainst(player.getItemInHand(hand))) {
                return InteractionResult.FAIL;
            }
            if (!protectedFor(level, player, pos)) return InteractionResult.PASS;
            Block block = level.getBlockState(pos).getBlock();
            boolean refused = changesBlocks(player.getItemInHand(hand)) || holdsItems(level.getBlockEntity(pos)) || changedByUse(block)
                    || (workstation(block) && protectedFor(level, player));
            return refused ? InteractionResult.FAIL : InteractionResult.PASS;
        });
        // A bucket, a boat or an egg works on what the player looks at, with no block click.
        UseItemCallback.EVENT.register((player, level, hand) -> {
            ItemStack stack = player.getItemInHand(hand);
            boolean here = protectedFor(level, player, player.blockPosition());
            return here && usesTheWorldFromTheAir(stack) ? InteractionResultHolder.fail(stack) : InteractionResultHolder.pass(stack);
        });
        // The forge rooms' hearth apron is magma beside the walkway: it glows, but in the tower it does not burn whoever steps on it.
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
                !(source.is(DamageTypes.HOT_FLOOR) && entity.level().dimension().equals(TowerDimension.LEVEL)));
        // Decorations: nothing is broken, turned or emptied. Pedestals, the vendor and Pokemon are other entities and are untouched.
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) ->
                (entity instanceof HangingEntity || entity instanceof ArmorStand) && protectedFor(level, player, entity.blockPosition())
                        ? InteractionResult.FAIL : InteractionResult.PASS);
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) ->
                (entity instanceof HangingEntity || entity instanceof ArmorStand) && protectedFor(level, player, entity.blockPosition())
                        ? InteractionResult.FAIL : InteractionResult.PASS);
    }
}
