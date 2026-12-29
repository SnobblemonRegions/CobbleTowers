package com.cobbletowers.instance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class StructurePiecesTest {

    @Test
    @DisplayName("a block's piece is the chunk the sliced build pastes it in, whatever the origin's place in its chunk")
    void pieceMatchesTheChunkItIsPastedIn() {
        for (int originX : new int[]{0, 7, 15, 16, 1205, 1279, -9}) {
            int offset = originX & 15;
            for (int local = 0; local < 200; local++) {
                int world = originX + local;
                // what SlicedBuild looks up for the box of the chunk this block is in
                int pasted = (world >> 4) - (originX >> 4);
                assertEquals(pasted, StructurePieces.column(local, offset), "origin " + originX + ", local " + local);
            }
        }
    }

    @Test
    @DisplayName("every cell pastes a building at the same place in its chunk, so one cut serves them all")
    void everyCellSharesTheCut() {
        for (int width : new int[]{56, 66, 93, 150}) {
            BlockPos first = CellTickets.pasteOrigin(0, width, width + 10);
            for (int cell : new int[]{1, 63, 64, 4095}) {
                BlockPos other = CellTickets.pasteOrigin(cell, width, width + 10);
                assertEquals(first.getX() & 15, other.getX() & 15);
                assertEquals(first.getZ() & 15, other.getZ() & 15);
            }
        }
    }

    /** The cut as it was before 29 Dec: through the template's saved form, which copies every block. */
    private static Map<Long, StructureTemplate> cutThroughNbt(StructureTemplate template, int offsetX, int offsetZ) {
        CompoundTag whole = template.save(new CompoundTag());
        ListTag blocks = whole.getList("blocks", Tag.TAG_COMPOUND);
        Map<Long, ListTag> byColumn = new HashMap<>();
        for (int i = 0; i < blocks.size(); i++) {
            ListTag pos = blocks.getCompound(i).getList("pos", Tag.TAG_INT);
            long key = StructurePieces.index(StructurePieces.column(pos.getInt(0), offsetX), StructurePieces.column(pos.getInt(2), offsetZ));
            byColumn.computeIfAbsent(key, k -> new ListTag()).add(blocks.getCompound(i));
        }
        Map<Long, StructureTemplate> pieces = new HashMap<>();
        byColumn.forEach((key, list) -> {
            CompoundTag part = whole.copy();
            part.put("blocks", list);
            part.put("entities", new ListTag());
            StructureTemplate piece = new StructureTemplate();
            piece.load(BuiltInRegistries.BLOCK.asLookup(), part);
            pieces.put(key, piece);
        });
        return pieces;
    }

    @Test
    @DisplayName("a piece has the same blocks in the same order as before, and shares them with the whole building")
    void piecesShareTheBlocksOfTheWhole() throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        Path dir = Path.of("src/main/resources/data/cobbletowers/structure");
        for (String name : List.of("neutral_boss10", "duskvale_hall3")) {
            StructureTemplate whole = new StructureTemplate();
            whole.load(BuiltInRegistries.BLOCK.asLookup(), NbtIo.readCompressed(dir.resolve(name + ".nbt"), NbtAccounter.unlimitedHeap()));
            BlockPos origin = CellTickets.pasteOrigin(0, whole.getSize().getX(), whole.getSize().getZ());
            var before = cutThroughNbt(whole, origin.getX() & 15, origin.getZ() & 15);
            var now = StructurePieces.cut(whole, origin.getX() & 15, origin.getZ() & 15);
            assertEquals(before.keySet(), now.keySet(), name);
            Set<Object> own = Collections.newSetFromMap(new IdentityHashMap<>());
            whole.palettes.forEach(palette -> own.addAll(palette.blocks()));
            int blocks = 0;
            for (long key : before.keySet()) {
                StructureTemplate a = before.get(key), b = now.get(key);
                assertEquals(a.getSize(), b.getSize());
                assertEquals(a.palettes.size(), b.palettes.size());
                for (int i = 0; i < a.palettes.size(); i++) {
                    assertEquals(a.palettes.get(i).blocks(), b.palettes.get(i).blocks(), name + " piece " + key);
                    for (Object block : b.palettes.get(i).blocks()) assertTrue(own.contains(block), "a copied block");
                    blocks += b.palettes.get(i).blocks().size();
                }
            }
            assertEquals(own.size(), blocks, name);
            assertTrue(blocks > 10_000, name);
        }
    }

    @Test
    @DisplayName("piece keys never collide between columns")
    void keysAreDistinct() {
        assertNotEquals(StructurePieces.index(1, 0), StructurePieces.index(0, 1));
        assertNotEquals(StructurePieces.index(-1, 0), StructurePieces.index(0, -1));
        assertEquals(12_884_901_897L, StructurePieces.index(3, 9), "column in the high word, row in the low word");
        assertEquals(4_294_967_295L, StructurePieces.index(0, -1), "a negative row does not spill into the column");
        assertEquals(-1L, StructurePieces.index(-1, -1));
    }
}
