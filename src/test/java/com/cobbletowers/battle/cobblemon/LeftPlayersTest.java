package com.cobbletowers.battle.cobblemon;

import static org.junit.jupiter.api.Assertions.*;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(30)
class LeftPlayersTest {

    @Test
    void nothingIsDoneWithAPlayerWhoHasLeft() {
        LeftPlayers left = new LeftPlayers();
        assertEquals("done", left.whileHere(7, "not", () -> "done"));
        left.leave(7);
        assertTrue(left.has(7));
        assertEquals("not", left.whileHere(7, "not", () -> fail("their storage is unloaded")));
        assertEquals("done", left.whileHere(8, "not", () -> "done"), "the same person's next login has another id");
    }

    @Test
    void theUnloadWaitsForASwapThatIsUnderWay() throws Exception {
        LeftPlayers left = new LeftPlayers();
        CountDownLatch half = new CountDownLatch(1);
        AtomicBoolean whole = new AtomicBoolean(), seen = new AtomicBoolean();
        Thread network = new Thread(() -> {
            try {
                half.await();
            } catch (InterruptedException ex) {
                return;
            }
            left.leave(7);
            seen.set(whole.get());                           // what Cobblemon, next in line, would save
        });
        network.start();
        left.whileHere(7, null, () -> {
            half.countDown();
            try {
                network.join(200);
            } catch (InterruptedException ex) {
                fail(ex);
            }
            assertTrue(network.isAlive(), "it waits");
            return left.whileHere(7, null, () -> {           // a swap reads and moves inside itself
                whole.set(true);
                return null;
            });
        });
        network.join(TimeUnit.SECONDS.toMillis(10));
        assertTrue(seen.get());
    }

    /** One way in, so that a new call cannot forget to ask. */
    @Test
    void storageIsOnlyAskedForInsideTheGate() throws Exception {
        java.util.regex.Pattern ask = java.util.regex.Pattern.compile("getStorage\\(\\)\\s*\\.get(Party|PC)\\(");
        java.util.Set<String> gated = java.util.Set.of("StorageGate.java", "PartyStorage.java", "RentalStorage.java", "PartyReader.java",
                "CobblemonBattleAdapter.java", "RentalAdmin.java", "HauntedRare.java", "Treats.java");
        try (var files = java.nio.file.Files.walk(java.nio.file.Path.of("src/main/java"))) {
            for (var file : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                String text = java.nio.file.Files.readString(file);
                if (ask.matcher(text).find()) assertTrue(gated.contains(file.getFileName().toString()), file + " asks Cobblemon past StorageGate");
            }
        }
    }
}
