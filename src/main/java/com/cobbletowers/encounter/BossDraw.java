package com.cobbletowers.encounter;

import com.cobbletowers.definition.BossPoolDefinition;
import com.cobbletowers.definition.RulesetDefinition;
import java.util.Collection;
import java.util.Optional;
import java.util.OptionalInt;
import net.minecraft.resources.ResourceLocation;

/**
 * Which CobbleRaids boss finishes a floor and at what level. Deterministic from the run seed (TDS #29), drawn from a
 * separate ordinal space so the first opponent does not reveal the boss.
 */
public final class BossDraw {

    /** Far outside any ordinal a floor's opponents use (at most four). */
    private static final int BOSS_ORDINAL = 1_000_003;

    /** The slot the draw log files a floor's boss under: after every ordinary opponent of that floor. */
    public static final int LOG_ORDINAL = BOSS_ORDINAL;

    private BossDraw() {}

    /** What this floor's boss is, and the level it fights at. */
    public record Boss(ResourceLocation definition, int level) {}

    /** The boss for one floor of one run. @param handpicked a milestone's own definition; used as is when present */
    public static Optional<Boss> draw(Optional<BossPoolDefinition> pool, Optional<ResourceLocation> handpicked,
                                      long runSeed, int floorIndex, Collection<Integer> partyLevels,
                                      RulesetDefinition ruleset) {
        return draw(pool, handpicked, runSeed, floorIndex, partyLevels, ruleset, 0);
    }

    /** The same draw, with a run's drafted modifiers folded into the level it is asked for. */
    public static Optional<Boss> draw(Optional<BossPoolDefinition> pool, Optional<ResourceLocation> handpicked,
                                      long runSeed, int floorIndex, Collection<Integer> partyLevels,
                                      RulesetDefinition ruleset, int modifierLevelOffset) {
        return draw(pool, handpicked, runSeed, floorIndex, partyLevels, ruleset, modifierLevelOffset, java.util.Set.of());
    }

    /** The same draw, skipping the bosses the run has already met (by name; ignored if that would empty the pool). */
    public static Optional<Boss> draw(Optional<BossPoolDefinition> pool, Optional<ResourceLocation> handpicked,
                                      long runSeed, int floorIndex, Collection<Integer> partyLevels,
                                      RulesetDefinition ruleset, int modifierLevelOffset, java.util.Set<String> seen) {
        return draw(pool, handpicked, runSeed, floorIndex, partyLevels, ruleset, modifierLevelOffset, seen, TowerLevelPolicy.Experience.LEARNING);
    }

    /** The same draw, on the floor ramp the strongest fighting player's experience sets (TowerLevelPolicy.Experience). */
    public static Optional<Boss> draw(Optional<BossPoolDefinition> pool, Optional<ResourceLocation> handpicked,
                                      long runSeed, int floorIndex, Collection<Integer> partyLevels,
                                      RulesetDefinition ruleset, int modifierLevelOffset, java.util.Set<String> seen,
                                      TowerLevelPolicy.Experience experience) {
        if (handpicked.isPresent()) {
            // Floors 5 and 10: special through content, not through a second code path.
            return TowerLevelPolicy.levelFor(partyLevels, floorIndex, modifierLevelOffset, ruleset, experience).stream()
                    .mapToObj(level -> new Boss(handpicked.get(), level))
                    .findFirst();
        }
        if (pool.isEmpty()) return Optional.empty();

        BossPoolDefinition.Entry entry = pick(pool.get().without(seen), EncounterSeed.of(runSeed, floorIndex, BOSS_ORDINAL));
        OptionalInt level = TowerLevelPolicy.levelFor(partyLevels, floorIndex,
                entry.levelOffset() + modifierLevelOffset, ruleset, experience);
        return level.stream().mapToObj(value -> new Boss(entry.definition(), value)).findFirst();
    }

    /** The same walk the encounter pool uses; see EncounterDraw.pick for why it is written this way. */
    static BossPoolDefinition.Entry pick(BossPoolDefinition pool, long seed) {
        int roll = (int) Math.floorMod(seed, pool.totalWeight());
        for (BossPoolDefinition.Entry entry : pool.entries()) {
            roll -= entry.weight();
            if (roll < 0) return entry;
        }
        return pool.entries().get(pool.entries().size() - 1);
    }
}
