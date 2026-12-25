package com.cobbletowers.season.fallenstar;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cobbletowers.TestRuns;
import com.cobbletowers.api.tower.participant.ParticipantState;
import com.cobbletowers.persistence.PersistedParticipant;
import com.cobbletowers.persistence.PersistedRun;
import com.cobbletowers.season.fallenstar.CellRules.Cell;
import com.cobbletowers.season.fallenstar.CellRules.Do;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** What must never be lost, counted or reached. */
class SafetyRulesTest {

    private static final Cell ATLAS = new Cell(false, false, false, false, true), DIRT = new Cell(false, false, false, false, false),
            GAP = new Cell(false, false, false, true, false), OLD_CHEST = new Cell(false, false, true, false, true), TURNED = new Cell(false, true, false, false, false);

    @Test
    void mendingNeverTakesWhatSomebodyPutThere() {
        for (boolean building : new boolean[] {true, false}) for (boolean halfway : new boolean[] {true, false}) {
            assertEquals(Do.LEAVE, CellRules.repair(ATLAS, building, halfway));
            assertEquals(Do.SET, CellRules.repair(GAP, building, halfway));
        }
        assertEquals(Do.LEAVE, CellRules.repair(DIRT, false, false));
        assertEquals(Do.LEAVE, CellRules.repair(DIRT, false, true));
        assertEquals(Do.SAVE_THEN_SET, CellRules.repair(DIRT, true, false));
        assertEquals(Do.SAVE_THEN_SET, CellRules.repair(TURNED, true, false));
        assertEquals(Do.SET, CellRules.repair(OLD_CHEST, false, true), "a building that stopped half way still clears what the backup holds");
        assertEquals(Do.LEAVE, CellRules.repair(OLD_CHEST, false, false));
    }

    /** Every way a cell can be: something with contents goes only when the backup or a second file has it. */
    @Test
    void noContainerIsEverOverwrittenUnsaved() {
        for (int bits = 0; bits < 128; bits++) {
            Cell c = new Cell((bits & 1) != 0, false, (bits & 2) != 0, false, true);
            Do mend = CellRules.repair(c, (bits & 4) != 0, (bits & 8) != 0), undo = CellRules.undo(c, (bits & 16) != 0);
            if (mend == Do.SET) assertTrue(c.saved(), c.toString());
            assertFalse(undo == Do.SET, c.toString());
        }
    }

    @Test
    void anotherUndoTakesOnlyWhatIsLeftOfTheBuilding() {
        assertEquals(Do.SAVE_THEN_SET, CellRules.undo(ATLAS, false));
        assertEquals(Do.LEAVE, CellRules.undo(ATLAS, true));
        assertEquals(Do.LEAVE, CellRules.undo(DIRT, true));
        assertEquals(Do.SET, CellRules.undo(TURNED, true));
        assertEquals(Do.SET, CellRules.undo(TURNED, false));
    }

    @Test
    void itemsAreFoundHoweverDeep() {
        CompoundTag book = new CompoundTag(), lectern = new CompoundTag(), chest = new CompoundTag();
        lectern.putString("id", "minecraft:lectern");
        assertFalse(CellRules.items(lectern));
        assertFalse(CellRules.items(null));
        book.putString("id", "minecraft:written_book");
        book.putInt("count", 1);
        lectern.put("Book", book);
        assertTrue(CellRules.items(lectern));
        ListTag items = new ListTag();
        items.add(book.copy());
        chest.putString("id", "minecraft:chest");
        chest.put("Items", items);
        assertTrue(CellRules.items(chest));
    }

    @Test
    void aBackupGrowsWithoutLosingAnything() throws IOException {
        CompoundTag stone = new CompoundTag(), chest = new CompoundTag(), held = new CompoundTag();
        stone.putString("Name", "minecraft:stone");
        chest.putString("Name", "minecraft:chest");
        held.putString("mark", "mine");
        BlockPlan first = new BlockPlan(List.of(stone), new int[] {0, 0, 0, 0}, Map.of());
        BlockPlan both = BlockPlan.parse(first.and(new BlockPlan(List.of(chest), new int[] {-1, 2, 3, 0}, Map.of(0, held))).write(new int[] {1, 1, 1}, 3955));
        assertEquals(2, both.count());
        assertEquals("minecraft:stone", both.palette().get(both.state(0)).getString("Name"));
        assertEquals("minecraft:chest", both.palette().get(both.state(1)).getString("Name"));
        assertEquals(-1, both.x(1));
        assertNull(both.data(0));
        assertEquals("mine", both.data(1).getString("mark"));
    }

    private static PersistedRun party(PersistedRun run, UUID stays, UUID left) {
        return run.withParticipants(List.of(new PersistedParticipant(stays, ParticipantState.joined(), List.of()),
                new PersistedParticipant(left, ParticipantState.joined().left(), List.of())), TestRuns.NOW);
    }

    @Test
    void whoLeftTheRunIsNotCounted() {
        UUID stays = UUID.randomUUID(), left = UUID.randomUUID();
        PersistedRun run = party(TestRuns.fresh(UUID.randomUUID()), stays, left);
        assertEquals(List.of(stays), FallenStarBridge.players(run, List.of(stays, left)));
    }

    @Test
    void theTutorialIsNotCounted() {
        PersistedRun r = TestRuns.fresh(UUID.randomUUID());
        PersistedRun tutorial = new PersistedRun(r.runId(), r.schemaVersion(), TestRuns.id("tutorial"), r.towerRevision(), r.towerDigest(), r.rulesetRevision(),
                r.structureRevision(), r.seed(), r.floorIndex(), r.state(), r.participants(), r.lastCheckpoint(), r.committedTransactions(), r.updatedAt(), r.cell(), r.ledger(),
                r.modifiers(), r.lastBankedFloor(), r.vendorPurchases());
        assertEquals(List.of(TestRuns.PLAYER), FallenStarBridge.players(r, List.of(TestRuns.PLAYER)));
        assertEquals(List.of(), FallenStarBridge.players(tutorial, List.of(TestRuns.PLAYER)));
    }

    @Test
    void aThingBehindAWallCannotBeClicked() {
        AABB lamp = new AABB(-1.5, 0, 8, 1.5, 4.6, 11);
        Vec3 eye = new Vec3(0, 1.6, 4);
        assertTrue(Reach.seen(eye, lamp, (from, to) -> null));
        assertFalse(Reach.seen(eye, lamp, (from, to) -> new Vec3(0, 1.6, 6)), "a wall between");
        assertTrue(Reach.seen(eye, lamp, (from, to) -> new Vec3(0, 1.6, 8.02)), "its own glass");
        assertTrue(Reach.seen(eye, lamp, (from, to) -> to.y > 4 ? null : new Vec3(0, 1.6, 6)), "its top shows over a hedge");
        assertTrue(Reach.seen(new Vec3(0, 1, 9), lamp, (from, to) -> from), "standing in it");
    }

    @Test
    void aPartThatFailsTakesNoOtherAlong() {
        List<String> down = new ArrayList<>();
        Part comet = new Part("comet", () -> { down.add("comet"); throw new IllegalStateException("cannot even go"); }), lamps = new Part("lamps", () -> down.add("lamps"));
        int[] ran = {0, 0};
        for (int i = 0; i < 3; i++) {
            comet.run(() -> { ran[0]++; throw new IllegalStateException("broken"); });
            lamps.run(() -> ran[1]++);
        }
        assertEquals(1, ran[0]);
        assertEquals(3, ran[1]);
        assertEquals(List.of("comet"), down);
        assertTrue(comet.broken());
        assertFalse(lamps.broken());
        comet.reset();
        comet.run(() -> ran[0]++);
        assertEquals(2, ran[0]);
    }

    @Test
    void aRunThatEndsWhileSomebodyIsAwayIsNotTheirLeaving() {
        ClimbWatch w = new ClimbWatch();
        UUID p = UUID.randomUUID();
        w.begin(List.of(p));
        w.online(Set.of());
        assertEquals(ClimbWatch.Change.NONE, w.see(p, false));
        assertEquals(ClimbWatch.Change.ENTERED, w.see(p, true));
        w.online(Set.of());
        w.online(Set.of(p));
        assertEquals(ClimbWatch.Change.NONE, w.see(p, true));
        w.online(Set.of(p));
        assertEquals(ClimbWatch.Change.LEFT, w.see(p, false), "back in the run, then out by the door");
    }

    @Test
    void whatNatureDoesIsNobodysBuilding() {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        var air = Blocks.AIR.defaultBlockState();
        var stone = Blocks.STONE.defaultBlockState();
        var leaves = Blocks.OAK_LEAVES.defaultBlockState();
        var snow = Blocks.SNOW.defaultBlockState();
        var water = Blocks.WATER.defaultBlockState();
        java.util.function.Predicate<String> none = f -> false, vines = f -> f.equals("cave_vines");
        BlockState[][] yes = {{Blocks.DIRT.defaultBlockState(), Blocks.GRASS_BLOCK.defaultBlockState()}, {Blocks.GRASS_BLOCK.defaultBlockState(), Blocks.DIRT.defaultBlockState()},
                {Blocks.MYCELIUM.defaultBlockState(), Blocks.DIRT.defaultBlockState()}, {Blocks.DIRT.defaultBlockState(), Blocks.DIRT_PATH.defaultBlockState()},
                {leaves.setValue(LeavesBlock.DISTANCE, 3), leaves.setValue(LeavesBlock.PERSISTENT, true)}, {snow, air}, {snow.setValue(SnowLayerBlock.LAYERS, 4), snow},
                {water.setValue(LiquidBlock.LEVEL, 5), air}, {water.setValue(LiquidBlock.LEVEL, 5), water}, {Blocks.ICE.defaultBlockState(), water},
                {Blocks.EXPOSED_COPPER.defaultBlockState(), Blocks.COPPER_BLOCK.defaultBlockState()}, {Blocks.DEAD_FIRE_CORAL_BLOCK.defaultBlockState(), Blocks.FIRE_CORAL_BLOCK.defaultBlockState()},
                {Blocks.KELP_PLANT.defaultBlockState(), Blocks.KELP.defaultBlockState()}};
        for (BlockState[] p : yes) assertTrue(Nature.made(p[0], p[1], none), p[0] + " from " + p[1]);
        assertTrue(Nature.made(Blocks.CAVE_VINES.defaultBlockState(), air, vines));
        assertFalse(Nature.made(Blocks.CAVE_VINES.defaultBlockState(), air, none), "a vine with no vine near was set by a person");
        BlockState[][] no = {{stone, air}, {stone, Blocks.DIRT.defaultBlockState()}, {Blocks.DIRT.defaultBlockState(), air}, {Blocks.DIRT.defaultBlockState(), stone}, {water, air}, {leaves, air},
                {snow, stone}, {snow.setValue(SnowLayerBlock.LAYERS, 6), air}, {Blocks.CHEST.defaultBlockState(), air}, {Blocks.PODZOL.defaultBlockState(), Blocks.GRASS_BLOCK.defaultBlockState()},
                {Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, net.minecraft.core.Direction.EAST), Blocks.OAK_STAIRS.defaultBlockState()}};
        for (BlockState[] p : no) assertFalse(Nature.made(p[0], p[1], vines), p[0] + " from " + p[1]);
    }
}
