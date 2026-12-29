package com.cobbletowers.persistence;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

@Timeout(60)
class CheckpointWriterTest {

    @TempDir Path folder;

    @BeforeAll
    static void version() {
        net.minecraft.SharedConstants.tryDetectVersion();
    }

    private static Map<String, Supplier<byte[]>> batch(String name, String value) {
        CompoundTag data = new CompoundTag();
        data.putString("value", value);
        byte[] bytes = TowerStore.bytes(data);
        return Map.of(name + ".dat", () -> bytes);
    }

    private String value(String name) throws IOException {
        CompoundTag read = NbtIo.readCompressed(folder.resolve(name + ".dat"), NbtAccounter.unlimitedHeap());
        assertEquals(net.minecraft.SharedConstants.getCurrentVersion().getDataVersion().getVersion(), read.getInt("DataVersion"));
        return read.getCompound("data").getString("value");
    }

    /** A disk that can be held and can fail. */
    private static final class Slow implements CheckpointFiles.Disk {
        final CountDownLatch open;
        final CountDownLatch reached = new CountDownLatch(1);
        final AtomicInteger puts = new AtomicInteger();
        volatile boolean broken;

        Slow(boolean held) {
            open = new CountDownLatch(held ? 1 : 0);
        }

        @Override public void put(Path file, byte[] bytes) throws IOException {
            reached.countDown();
            try {
                open.await();
            } catch (InterruptedException ex) {
                throw new IOException(ex);
            }
            puts.incrementAndGet();
            if (broken) throw new IOException("disk full");
            CheckpointFiles.REAL.put(file, bytes);
        }

        @Override public void move(Path from, Path to) throws IOException {
            CheckpointFiles.REAL.move(from, to);
        }

        @Override public void delete(Path file) throws IOException {
            CheckpointFiles.REAL.delete(file);
        }
    }

    @Test
    void theFileIsTheGamesOwnFormat() throws IOException {
        CheckpointWriter writer = new CheckpointWriter(new CheckpointFiles(folder, CheckpointFiles.REAL));
        writer.submit(batch("runs", "one"));
        assertTrue(writer.close(20_000));
        assertEquals("one", value("runs"));
    }

    @Test
    void checkpointsBehindASlowDiskGoOutTogetherAndTheNewestWins() throws Exception {
        Slow disk = new Slow(true);
        CheckpointWriter writer = new CheckpointWriter(new CheckpointFiles(folder, disk));
        writer.submit(batch("runs", "0"));
        disk.reached.await();
        for (int i = 1; i <= 50; i++) writer.submit(batch("runs", "" + i));
        assertFalse(writer.awaitKept(20), "nothing is on the disk yet");
        disk.open.countDown();
        assertTrue(writer.awaitKept(20_000));
        assertTrue(writer.close(20_000));
        assertEquals("50", value("runs"));
        assertEquals(2, disk.puts.get());
    }

    @Test
    void aStartAsksWithoutWaitingAndStartsShareOneWrite() throws Exception {
        Slow disk = new Slow(true);
        CheckpointWriter writer = new CheckpointWriter(new CheckpointFiles(folder, disk));
        writer.submit(batch("journal", "first"));
        long first = writer.last();
        disk.reached.await();
        writer.submit(batch("journal", "second"));
        long second = writer.last();
        writer.submit(batch("journal", "third"));
        long third = writer.last();
        assertEquals(StartWait.Written.NOT_YET, writer.written(first));
        assertEquals(StartWait.Written.NOT_YET, writer.written(third));
        disk.open.countDown();
        assertTrue(writer.awaitPlaced(20_000));
        for (long each : new long[] {first, second, third}) assertEquals(StartWait.Written.KEPT, writer.written(each));
        assertEquals(2, disk.puts.get(), "the two that came meanwhile went out together");
        writer.close(1_000);
    }

    @Test
    void aStartHearsThatItsCheckpointFailed() throws IOException {
        Slow disk = new Slow(false);
        disk.broken = true;
        CheckpointWriter writer = new CheckpointWriter(new CheckpointFiles(folder, disk));
        writer.submit(batch("journal", "one"));
        long asked = writer.last();
        assertFalse(writer.awaitKept(20_000));
        assertEquals(StartWait.Written.FAILED, writer.written(asked));
        disk.broken = false;
        writer.submit(batch("journal", "without it"));
        assertTrue(writer.awaitPlaced(20_000));
        assertEquals("without it", value("journal"), "what was called off does not come back");
        writer.close(1_000);
    }

    @Test
    void aStartGivesUpInTheEndButNeverOnAJournalThatIsThere() {
        assertEquals(StartWait.WAIT, StartWait.of(StartWait.Written.NOT_YET, 0));
        assertEquals(StartWait.WAIT, StartWait.of(StartWait.Written.NOT_YET, StartWait.PATIENCE_MILLIS - 1));
        assertEquals(StartWait.GIVE_UP, StartWait.of(StartWait.Written.NOT_YET, StartWait.PATIENCE_MILLIS));
        assertEquals(StartWait.GIVE_UP, StartWait.of(StartWait.Written.FAILED, 0));
        assertEquals(StartWait.GO, StartWait.of(StartWait.Written.KEPT, 2 * StartWait.PATIENCE_MILLIS));
    }

    @Test
    void whatFailedIsWrittenWithTheNextOne() throws IOException {
        Slow disk = new Slow(false);
        disk.broken = true;
        CheckpointWriter writer = new CheckpointWriter(new CheckpointFiles(folder, disk));
        writer.submit(batch("wallet", "paid"));
        assertFalse(writer.awaitKept(20_000), "it gives up waiting as soon as the writer does");
        disk.broken = false;
        writer.submit(batch("runs", "one"));
        assertTrue(writer.awaitPlaced(20_000));
        assertEquals("paid", value("wallet"));
        assertEquals("one", value("runs"));
        writer.close(1_000);
    }

    @Test
    void theAutosaveAndTheStopTryAgain() throws IOException {
        Slow disk = new Slow(false);
        disk.broken = true;
        CheckpointWriter writer = new CheckpointWriter(new CheckpointFiles(folder, disk));
        writer.submit(batch("wallet", "paid"));
        assertFalse(writer.awaitKept(20_000));
        disk.broken = false;
        assertTrue(writer.close(20_000));
        assertEquals("paid", value("wallet"));
    }

    @Test
    void whatIsAskedForWhileAnOlderOneFailsIsAnsweredToo() throws Exception {
        Slow disk = new Slow(true);
        disk.broken = true;
        CheckpointWriter writer = new CheckpointWriter(new CheckpointFiles(folder, disk));
        writer.submit(batch("wallet", "paid"));
        disk.reached.await();
        writer.submit(batch("runs", "one"));
        disk.open.countDown();
        long began = System.nanoTime();
        assertFalse(writer.awaitKept(30_000));
        assertTrue(System.nanoTime() - began < 20_000_000_000L, "nobody waits for a write that nobody is working on");
        disk.broken = false;
        assertTrue(writer.close(20_000));
        assertEquals("paid", value("wallet"));
        assertEquals("one", value("runs"));
    }

    @Test
    void aFileThatCannotBeMadeHoldsUpNoOther() throws IOException {
        CheckpointWriter writer = new CheckpointWriter(new CheckpointFiles(folder, CheckpointFiles.REAL));
        boolean[] broken = {true};
        Supplier<byte[]> good = batch("finished", "all").get("finished.dat");
        java.util.Map<String, Supplier<byte[]>> both = new java.util.LinkedHashMap<>();
        both.put("finished.dat", () -> {
            if (broken[0]) throw new IllegalStateException("a run that cannot be written");
            return good.get();
        });
        both.putAll(batch("runs", "one"));
        writer.submit(both);
        assertTrue(writer.awaitPlaced(20_000));
        assertEquals("one", value("runs"));
        assertFalse(Files.exists(folder.resolve("finished.dat")));
        broken[0] = false;
        writer.submit(batch("runs", "two"));
        assertTrue(writer.close(20_000));
        assertEquals("all", value("finished"));
    }

    @Test
    void waitingCostsNothingWhenNothingIsOnItsWay() {
        CheckpointWriter writer = new CheckpointWriter(new CheckpointFiles(folder, CheckpointFiles.REAL));
        assertTrue(writer.awaitKept(0));
        assertTrue(writer.close(0));
    }
}
