package com.cobbletowers.battle.cobblemon;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class StorageGateTest {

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
