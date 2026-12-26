package com.cobbletowers.persistence;

import com.cobbletowers.TowerLog;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import java.util.zip.GZIPOutputStream;

/**
 * Packs and writes checkpoints on a thread of its own. What is handed over never changes again. Checkpoints that come while one is being written go
 * out together after it, the newest of each file only, so a slow disk makes them larger and not more.
 */
final class CheckpointWriter {

    private static final int TRIES = 3;

    private final CheckpointFiles files;
    private final ThreadPoolExecutor thread;
    private final Map<String, Supplier<byte[]>> waiting = new LinkedHashMap<>();
    /** Files whose bytes could not be made: they go along with the next checkpoint and hold up no other file. */
    private final Map<String, Supplier<byte[]>> unmade = new LinkedHashMap<>();
    /** Counted in checkpoints: asked for, sure to survive a kill, all in place, and given up on for now. */
    private long asked, kept, placed, failed;
    private boolean working, owing;

    CheckpointWriter(CheckpointFiles files) {
        this.files = files;
        // not a daemon: the last checkpoint is written even if nobody waits for it; it ends by itself when there is nothing to do
        thread = new ThreadPoolExecutor(1, 1, 5, TimeUnit.SECONDS, new LinkedBlockingQueue<>(), r -> new Thread(r, "CobbleTowers checkpoints"));
        thread.allowCoreThreadTimeOut(true);
    }

    /** The number of the last checkpoint asked for, to ask {@link #written} about later. */
    synchronized long last() {
        return asked;
    }

    /** What became of checkpoint {@code number}, without waiting. One that failed may still be written along with a later one. */
    synchronized StartWait.Written written(long number) {
        if (kept >= number) return StartWait.Written.KEPT;
        return failed >= number ? StartWait.Written.FAILED : StartWait.Written.NOT_YET;
    }

    /** @param batch file names and what makes their unpacked bytes, asked for on the writer's thread */
    synchronized void submit(Map<String, Supplier<byte[]>> batch) {
        if (batch.isEmpty()) return;
        waiting.putAll(unmade);
        unmade.clear();
        waiting.putAll(batch);
        asked++;
        if (working) return;
        working = true;
        thread.execute(this::work);
    }

    private void work() {
        for (int tries = 0; ; ) {
            Map<String, Supplier<byte[]>> batch;
            long upTo;
            synchronized (this) {
                if (waiting.isEmpty() && !(owing && placed < asked && failed < asked)) {
                    working = false;
                    notifyAll();
                    return;
                }
                batch = new LinkedHashMap<>(waiting);
                waiting.clear();
                upTo = asked;
            }
            try {
                Map<String, byte[]> packed = new LinkedHashMap<>();
                for (var e : batch.entrySet()) {
                    try {
                        packed.put(e.getKey(), gzip(e.getValue().get()));
                    } catch (RuntimeException ex) {
                        TowerLog.errorOnce("checkpoint-" + e.getKey(), "The tower file " + e.getKey() + " could not be made; the others are written without it", ex);
                        synchronized (this) {
                            unmade.put(e.getKey(), e.getValue());
                        }
                    }
                }
                boolean all = files.write(packed, () -> kept(upTo));
                if (!all) TowerLog.error("A tower checkpoint is safe in {}, but not every file could be replaced; that is done at the next checkpoint or start",
                        CheckpointFiles.JOURNAL);
                synchronized (this) {
                    owing = !all;
                    kept = upTo;
                    if (all) placed = upTo;
                    else failed = upTo;
                    notifyAll();
                }
                tries = 0;
            } catch (Throwable ex) {                         // nothing of it counts yet: it waits, under whatever came since
                synchronized (this) {
                    batch.forEach(waiting::putIfAbsent);
                    if (++tries >= TRIES) {
                        TowerLog.error("A tower checkpoint could not be written; it is tried again with the next one", ex);
                        failed = asked;                      // also what was asked for meanwhile: it lies with the rest until the next one
                        working = false;
                        notifyAll();
                        return;
                    }
                }
                try {
                    Thread.sleep(100L * tries);
                } catch (InterruptedException stop) {
                    // the next try fails or does not; either way it ends
                }
            }
        }
    }

    /** Tries again what failed, if there is any; the game's autosave asks, as long as nothing new comes. */
    synchronized void nudge() {
        if (working || waiting.isEmpty() && !owing) return;
        asked++;
        working = true;
        thread.execute(this::work);
    }

    private synchronized void kept(long upTo) {
        kept = upTo;
        notifyAll();
    }

    /** Whether everything asked for so far survives a kill now, after waiting for it so long at most. */
    boolean awaitKept(long millis) {
        return await(false, millis);
    }

    /** The same until every file is in its place. */
    boolean awaitPlaced(long millis) {
        return await(true, millis);
    }

    private synchronized boolean await(boolean all, long millis) {
        long want = asked, until = System.nanoTime() + millis * 1_000_000L;
        while ((all ? placed : kept) < want) {
            long left = (until - System.nanoTime()) / 1_000_000L;
            if (left <= 0 || failed >= want) return false;
            try {
                wait(left);
            } catch (InterruptedException stop) {
                Thread.currentThread().interrupt();
                return false;
            }
        }
        return true;
    }

    /** The server stops: one more try for what failed, then wait for all of it. */
    boolean close(long millis) {
        nudge();
        boolean all = awaitPlaced(millis);
        thread.shutdown();
        return all;
    }

    private static byte[] gzip(byte[] raw) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream(Math.max(64, raw.length / 4));
        try (GZIPOutputStream zip = new GZIPOutputStream(out)) {
            zip.write(raw);
        }
        return out.toByteArray();
    }
}
