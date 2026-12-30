package com.cobbletowers.vendor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class WagonModelTest {

    private static final WagonModel WAGON = WagonModel.get();

    @Test
    void everyPartAndEveryGoodIsInTheJar() {
        for (WagonModel.Part part : WAGON.parts()) {
            assertNotNull(getClass().getResource("/assets/cobbletowers/models/" + part.model() + ".json"), part.model());
        }
        assertTrue(WAGON.relicModels().size() >= 47);
        for (String relic : WAGON.relicModels()) {
            for (String tone : new String[]{"common", "uncommon", "rare"}) good(relic, tone);
        }
        for (String supply : new String[]{"full_heal", "max_potion", "mystery_bag"}) good(supply, "supply");
    }

    private void good(String name, String tone) {
        for (String file : new String[]{"models/item/goods/" + name + ".json", "models/item/goods/rim/" + name + ".json",
            "models/item/goods/rim/" + name + "_" + tone + ".json", "textures/item/goods/" + name + ".png", "textures/item/goods/rim_" + tone + ".png.mcmeta"}) {
            assertNotNull(getClass().getResource("/assets/cobbletowers/" + file), file);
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
