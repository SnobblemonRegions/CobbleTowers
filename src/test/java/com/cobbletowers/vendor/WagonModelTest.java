package com.cobbletowers.vendor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class WagonModelTest {

    private static final WagonModel WAGON = WagonModel.get();

    @Test
    void everyPartAndEveryRelicPictureIsInTheJar() {
        for (WagonModel.Part part : WAGON.parts()) {
            assertNotNull(getClass().getResource("/assets/cobbletowers/models/" + part.model() + ".json"), part.model());
        }
        assertTrue(WAGON.relicModels().size() >= 47);
        for (String relic : WAGON.relicModels()) {
            assertNotNull(getClass().getResource("/assets/cobbletowers/textures/item/relic/" + relic + ".png"), relic);
        }
    }

    @Test
    void thereIsAPlaceForEveryGood() {
        assertEquals(4, WAGON.relics().size());
        assertEquals(3, WAGON.supplies().size());
    }

    @Test
    void theShelfTurnsWithTheWagon() {
        // the leftmost relic, as the customer sees it: west of a wagon that faces south, north of one that faces west
        Vector3f south = WAGON.good(WAGON.relics().get(0), 1, 0).transformPosition(new Vector3f());
        Vector3f west = WAGON.good(WAGON.relics().get(0), 1, 90).transformPosition(new Vector3f());
        assertEquals(WAGON.relics().get(0).x / 16, south.x, 1e-4);
        assertEquals(WAGON.relics().get(0).x / 16, west.z, 1e-4);
        assertEquals(south.y, west.y, 1e-4);
    }
}
