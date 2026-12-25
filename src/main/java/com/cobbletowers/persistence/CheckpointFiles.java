package com.cobbletowers.persistence;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.zip.CRC32;

/**
 * Writes a group of files so that a server killed at any moment has either all of the group or none of it. No file is ever written over: it is
 * written beside and moved into place. A group of more than one goes into a journal first; the journal's own move is the moment the group counts,
 * and whatever was not yet in place after a kill is put there from it at the next start ({@link #recover}). One thread at a time.
 */
final class CheckpointFiles {

    static final String JOURNAL = "cobbletowers_checkpoint.journal";
    private static final int MAGIC = 0x43544a31;
    private static final Pattern NAME = Pattern.compile("[a-z0-9_]+\\.dat");

    /** What is asked of the disk; a test puts a power cut in its place. */
    interface Disk {
        /** Writes a whole file and returns when it is really on the disk. */
        void put(Path file, byte[] bytes) throws IOException;

        /** Moves a file over another in one step. */
        void move(Path from, Path to) throws IOException;

        void delete(Path file) throws IOException;
    }

    private final Path folder;
    private final Disk disk;
    /** What the journal on the disk holds and may not all be in place yet. While there is any, every write goes through the journal again. */
    private Map<String, byte[]> owed = Map.of();

    CheckpointFiles(Path folder, Disk disk) {
        this.folder = folder;
        this.disk = disk;
    }

    /**
     * Puts the group in place. An exception means that nothing of it counts; false that it counts, but some file could not be replaced yet: the
     * journal keeps it for the next write or the next start.
     *
     * @param kept run at the moment the group can no longer be lost
     */
    boolean write(Map<String, byte[]> files, Runnable kept) throws IOException {
        if (files.isEmpty() && owed.isEmpty()) return true;
        if (owed.isEmpty() && files.size() == 1) {
            var only = files.entrySet().iterator().next();
            replace(only.getKey(), only.getValue());
            kept.run();
            return true;
        }
        Map<String, byte[]> all = new LinkedHashMap<>(owed);
        all.putAll(files);
        replace(JOURNAL, pack(all));
        owed = all;
        kept.run();
        return settle();
    }

    private boolean settle() {
        try {
            for (var e : owed.entrySet()) replace(e.getKey(), e.getValue());
            disk.delete(folder.resolve(JOURNAL));
        } catch (IOException ex) {
            return false;
        }
        owed = Map.of();
        return true;
    }

    private void replace(String name, byte[] bytes) throws IOException {
        Path beside = folder.resolve(name + ".tmp");
        disk.put(beside, bytes);
        disk.move(beside, folder.resolve(name));
    }

    /**
     * Before anything is read: finishes a group the last server was killed in. Returns how many files it put in place, -1 when the journal could not
     * be read (it is kept aside; then no file of its group had been touched, as the journal is on the disk before the first of them moves).
     */
    int recover() throws IOException {
        Path journal = folder.resolve(JOURNAL);
        if (!Files.exists(journal)) return 0;
        Map<String, byte[]> found;
        try {
            found = unpack(Files.readAllBytes(journal));
        } catch (NoSuchFileException ex) {
            return 0;
        } catch (BadJournal ex) {
            disk.move(journal, folder.resolve(JOURNAL + ".corrupt-" + System.currentTimeMillis()));
            return -1;
        }
        owed = found;
        if (!settle()) throw new IOException("The checkpoint journal " + journal + " could not be put in place");
        return found.size();
    }

    static byte[] pack(Map<String, byte[]> files) {
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(bytes);
            out.writeInt(MAGIC);
            out.writeInt(files.size());
            for (var e : files.entrySet()) {
                out.writeUTF(e.getKey());
                out.writeInt(e.getValue().length);
                out.write(e.getValue());
            }
            CRC32 sum = new CRC32();
            sum.update(bytes.toByteArray());
            out.writeLong(sum.getValue());
            return bytes.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException(ex);             // memory only
        }
    }

    private static final class BadJournal extends IOException {
        BadJournal(String why) {
            super(why);
        }
    }

    static Map<String, byte[]> unpack(byte[] bytes) throws IOException {
        if (bytes.length < 16) throw new BadJournal("too short");
        CRC32 sum = new CRC32();
        sum.update(bytes, 0, bytes.length - 8);
        if (ByteBuffer.wrap(bytes, bytes.length - 8, 8).getLong() != sum.getValue()) throw new BadJournal("damaged");
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes, 0, bytes.length - 8));
        if (in.readInt() != MAGIC) throw new BadJournal("not a journal");
        Map<String, byte[]> files = new LinkedHashMap<>();
        for (int i = in.readInt(); i > 0; i--) {
            String name = in.readUTF();
            if (!NAME.matcher(name).matches()) throw new BadJournal("a file named " + name);
            files.put(name, in.readNBytes(in.readInt()));
        }
        return files;
    }

    /** The real disk. */
    static final Disk REAL = new Disk() {

        private static final int TRIES = 5;

        @Override
        public void put(Path file, byte[] bytes) throws IOException {
            Files.createDirectories(file.getParent());
            try (FileChannel out = FileChannel.open(file, StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING)) {
                ByteBuffer left = ByteBuffer.wrap(bytes);
                while (left.hasRemaining()) out.write(left);
                out.force(true);
            }
        }

        /** A backup or a virus scanner may hold a file for a moment on Windows. */
        @Override
        public void move(Path from, Path to) throws IOException {
            for (int i = 1; ; i++) {
                try {
                    try {
                        Files.move(from, to, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                    } catch (AtomicMoveNotSupportedException ex) {
                        Files.move(from, to, StandardCopyOption.REPLACE_EXISTING);
                    }
                    break;
                } catch (FileSystemException ex) {
                    if (i >= TRIES) throw ex;
                    try {
                        Thread.sleep(20L * i);
                    } catch (InterruptedException stop) {
                        Thread.currentThread().interrupt();
                        throw ex;
                    }
                }
            }
            sync(to.getParent());
        }

        @Override
        public void delete(Path file) throws IOException {
            Files.deleteIfExists(file);
            sync(file.getParent());
        }

        /** The folder's own list of names, where the system lets one ask (not on Windows, which writes it in order by itself). */
        private void sync(Path folder) {
            try (FileChannel names = FileChannel.open(folder, StandardOpenOption.READ)) {
                names.force(true);
            } catch (IOException ignored) {
                // nothing more can be done
            }
        }
    };
}
