package com.cobbletowers.lobby;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class ElsewhereTest {

    private static ResourceLocation at(String id) {
        return ResourceLocation.parse(id);
    }

    @Test
    void aFreePlayerCanGo() {
        assertNull(Elsewhere.reason(false, at("minecraft:overworld"), false));
        assertNull(Elsewhere.reason(false, at("ascensionlib:other"), false));
    }

    @Test
    void theReasonIsNamed() {
        assertEquals("is in a battle", Elsewhere.reason(true, at("ascensionlib:atlas"), true));
        assertEquals("is on a Charter island", Elsewhere.reason(false, at("ascensionlib:atlas_dusk"), false));
        assertEquals("is in a raid or a raid lobby", Elsewhere.reason(false, at("minecraft:overworld"), true));
    }
}
