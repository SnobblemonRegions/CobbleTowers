package com.cobbletowers.persistence;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CheckpointFilesTest {

    @TempDir Path folder;

    /** Thrown where the power goes: nothing after it may touch the disk, not even a catch block. */
    private static final class PowerCut extends Error { }

    /** The real disk until the {@code last}-th operation, which is cut short: a half-written file, or a move that did not happen. */
    private static final class Failing implements CheckpointFiles.Disk {
        int left;
        final boolean power;

        Failing(int left, boolean power) {
            this.left = left;
            this.power = power;
        }

        private boolean stops() {
            return left-- <= 0;
        }

        private void stop() throws IOException {
            if (power) throw new PowerCut();
            throw new IOException("disk full");
        }

        @Override public void put(Path file, byte[] bytes) throws IOException {
            if (stops()) {
                Files.write(file, java.util.Arrays.copyOf(bytes, bytes.length / 2));
                stop();
            }
            CheckpointFiles.REAL.put(file, bytes);
        }

        @Override public void move(Path from, Path to) throws IOException {
            if (stops()) stop();
            CheckpointFiles.REAL.move(from, to);
        }

        @Override public void delete(Path file) throws IOException {
            if (stops()) stop();
            CheckpointFiles.REAL.delete(file);
        }
    }

    private static Map<String, byte[]> group(String... namesAndTexts) {
        Map<String, byte[]> files = new LinkedHashMap<>();
        for (int i = 0; i < namesAndTexts.length; i += 2) files.put(namesAndTexts[i] + ".dat", namesAndTexts[i + 1].getBytes(StandardCharsets.UTF_8));
        return files;
    }

    private String text(String name) throws IOException {
        return Files.readString(folder.resolve(name + ".dat"));
    }

    private CheckpointFiles real() {
        return new CheckpointFiles(folder, CheckpointFiles.REAL);
    }

    @Test
    void aGroupIsWholeAfterAKillAtAnyMoment() throws IOException {
        int committed = 0, old = 0;
        boolean finished = false;
        for (int at = 0; !finished; at++) {
            assertTrue(real().write(group("runs", "old", "wallet", "old", "keys", "old"), () -> { }));
            boolean[] kept = {false};
            try {
                new CheckpointFiles(folder, new Failing(at, true)).write(group("runs", "new", "wallet", "new", "keys", "new"), () -> kept[0] = true);
                finished = true;
            } catch (PowerCut cut) {
                // the next server starts
            }
            real().recover();
            String found = text("runs");
            assertEquals(found, text("wallet"), "killed at step " + at);
            assertEquals(found, text("keys"), "killed at step " + at);
            if (kept[0]) assertEquals("new", found, "what was reported as kept is there, killed at step " + at);
            if (found.equals("new")) committed++;
            else old++;
            assertFalse(Files.exists(folder.resolve(CheckpointFiles.JOURNAL)));
        }
        assertTrue(old >= 2 && committed >= 7, old + " old, " + committed + " new");
    }

    @Test
    void aKillDuringTheRecoveryIsRecoveredFromToo() throws IOException {
        for (int at = 0; at < 7; at++) {
            real().write(group("runs", "old", "wallet", "old"), () -> { });
            assertThrows(PowerCut.class, () -> new CheckpointFiles(folder, new Failing(2, true)).write(group("runs", "new", "wallet", "new"), () -> { }));
            try {
                new CheckpointFiles(folder, new Failing(at, true)).recover();
            } catch (PowerCut cut) {
                // and once more
            }
            real().recover();
            assertEquals("new", text("runs"));
            assertEquals("new", text("wallet"));
        }
    }

    @Test
    void oneFileIsNeverHalfWritten() throws IOException {
        for (int at = 0; at < 2; at++) {
            real().write(group("runs", "old"), () -> { });
            int cut = at;
            assertThrows(PowerCut.class, () -> new CheckpointFiles(folder, new Failing(cut, true)).write(group("runs", "new and longer"), () -> { }));
            assertEquals(0, real().recover());
            assertEquals("old", text("runs"));
        }
    }

    @Test
    void whatCouldNotBeReplacedGoesAlongWithTheNextWrite() throws IOException {
        real().write(group("runs", "1", "wallet", "1"), () -> { });
        Failing disk = new Failing(4, false);                  // the journal and the first file, then nothing more
        CheckpointFiles files = new CheckpointFiles(folder, disk);
        boolean[] kept = {false};
        assertFalse(files.write(group("runs", "2", "wallet", "2"), () -> kept[0] = true));
        assertTrue(kept[0]);
        assertEquals("1", text("wallet"));
        disk.left = 100;
        assertTrue(files.write(group("runs", "3"), () -> { }));
        assertEquals("3", text("runs"));
        assertEquals("2", text("wallet"));
        assertFalse(Files.exists(folder.resolve(CheckpointFiles.JOURNAL)));
    }

    @Test
    void aFailureBeforeTheJournalChangesNothing() throws IOException {
        real().write(group("runs", "1", "wallet", "1"), () -> { });
        CheckpointFiles files = new CheckpointFiles(folder, new Failing(0, false));
        assertThrows(IOException.class, () -> files.write(group("runs", "2", "wallet", "2"), () -> fail("not kept")));
        assertEquals("1", text("runs"));
        assertEquals(0, real().recover());
    }

    @Test
    void aDamagedJournalIsKeptAsideAndTouchesNothing() throws IOException {
        real().write(group("runs", "1"), () -> { });
        byte[] journal = CheckpointFiles.pack(group("runs", "2", "wallet", "2"));
        journal[20] ^= 1;
        Files.write(folder.resolve(CheckpointFiles.JOURNAL), journal);
        assertEquals(-1, real().recover());
        assertEquals("1", text("runs"));
        assertFalse(Files.exists(folder.resolve("wallet.dat")));
        try (var all = Files.list(folder)) {
            assertEquals(1, all.filter(p -> p.getFileName().toString().contains(".corrupt-")).count());
        }
    }

    @Test
    void aJournalCannotNameAFileElsewhere() {
        Map<String, byte[]> files = Map.of("../level.dat", new byte[1]);
        assertThrows(IOException.class, () -> CheckpointFiles.unpack(CheckpointFiles.pack(files)));
    }
}
