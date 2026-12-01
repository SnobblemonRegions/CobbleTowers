package com.cobbletowers.modifier;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Every seeded draw in the modifier package has its own ordinal space, so no two draws are correlated. */
class OrdinalBasesTest {

    @Test
    @DisplayName("the draft, relic, wheel and forced-modifier ordinal bases are all distinct")
    void basesAreDistinct() {
        List<Integer> bases = List.of(DraftDraw.DRAFT_ORDINAL_BASE, DraftDraw.RELIC_ORDINAL_BASE,
                CustomEffects.WHEEL_ORDINAL_BASE, ForcedModifiers.FORCED_ORDINAL_BASE);
        assertEquals(bases.size(), Set.copyOf(bases).size(), "ordinal bases collide: " + bases);
    }
}
