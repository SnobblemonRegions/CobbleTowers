package com.cobbletowers.encounter;

import com.cobbletowers.definition.RulesetDefinition;
import java.util.Collection;
import java.util.OptionalInt;

/**
 * The level a tower opponent fights at, and the only place that decides one (TDS #45). {@link TowerLevelSnapshot}
 * owns the top-two mean over registered parties; this turns it into the spawn level. Taken once per floor.
 */
public final class TowerLevelPolicy {

    /** The floor that fights at the party's own level and full boss health, whoever the party is; above it each floor adds a level. */
    private static final int LEVEL_FLOOR = 6;

    /**
     * How gently floors 1 to 5 start, by the fighting party's experience ({@link RunExperience}): floor 1 fights {@code startBelow} levels under
     * the party with {@code startHealth} percent of the boss's health, and both close evenly to the party's level and full health at floor 6.
     * Live data (Nov 9 to Dec 3 2026): players with no clear lost 47% of their runs on floors 1 to 5, players with five or more lost 6%.
     * {@link #LEARNING} is the ramp every run had before. Bounded on purpose: every band meets the same floor 6, so experience only decides how
     * soon a run reaches the normal curve, never how far past it; harder than that is what Threat and challenge cards are for, which pay for it.
     */
    public enum Experience {
        NEWCOMER(14, 35), LEARNING(10, 50), VETERAN(5, 70);

        final int startBelow;
        final int startHealth;

        Experience(int startBelow, int startHealth) {
            this.startBelow = startBelow;
            this.startHealth = startHealth;
        }

        /** The band for a player's tower cycles cleared, every tower together: none, 1 to 4, 5 or more. */
        public static Experience ofClears(int cyclesCleared) {
            return cyclesCleared <= 0 ? NEWCOMER : cyclesCleared < 5 ? LEARNING : VETERAN;
        }

        /** The band a party fights at: the average of its players' bands, rounded down, so a veteran and a newcomer meet at LEARNING. */
        public static Experience ofParty(java.util.Collection<Experience> players) {
            if (players.isEmpty()) return LEARNING;
            int sum = 0;
            for (Experience player : players) sum += player.ordinal();
            return values()[sum / players.size()];
        }

        /** Never past {@code cap}: a run on a Threat band gets its difficulty from the band it chose, not from experience on top. */
        public Experience atMost(Experience cap) {
            return ordinal() > cap.ordinal() ? cap : this;
        }
    }

    /** What the floor adds to the party's level on the ramp every run had before experience counted. */
    public static int floorOffset(int floorIndex) {
        return floorOffset(floorIndex, Experience.LEARNING);
    }

    /** What the floor adds to the party's level: negative at the bottom (how far by experience), zero at floor 6, then +1 a floor. */
    public static int floorOffset(int floorIndex, Experience experience) {
        if (floorIndex > LEVEL_FLOOR) return floorIndex - LEVEL_FLOOR;
        return -Math.round(experience.startBelow * (LEVEL_FLOOR - floorIndex) / (float) (LEVEL_FLOOR - 1));
    }

    /** The boss's shared health on this floor on the ramp every run had before experience counted. */
    public static int bossHealthPercent(int floorIndex) {
        return bossHealthPercent(floorIndex, Experience.LEARNING);
    }

    /** The boss's shared health on this floor, as a percentage of its full pool (100 from floor 6). */
    public static int bossHealthPercent(int floorIndex, Experience experience) {
        int start = experience.startHealth;
        return Math.max(1, Math.min(100, start + (100 - start) * (floorIndex - 1) / (LEVEL_FLOOR - 1)));
    }

    private TowerLevelPolicy() {}

    /**
     * The level for one opponent.
     * @param partyLevels every registered Pokemon of every participant, fainted included
     * @param floorIndex 1-based
     * @param entryOffset the pool entry's own offset
     * @param ruleset supplies the bounds
     */
    public static OptionalInt levelFor(Collection<Integer> partyLevels, int floorIndex, int entryOffset,
                                       RulesetDefinition ruleset) {
        return levelFor(partyLevels, floorIndex, entryOffset, ruleset, Experience.LEARNING);
    }

    /** The level for one opponent, on the ramp the strongest fighting player's experience sets. */
    public static OptionalInt levelFor(Collection<Integer> partyLevels, int floorIndex, int entryOffset,
                                       RulesetDefinition ruleset, Experience experience) {
        OptionalInt mean = TowerLevelSnapshot.of(partyLevels);
        if (mean.isEmpty()) return OptionalInt.empty();

        int scaled = mean.getAsInt() + floorOffset(floorIndex, experience) + entryOffset;
        return OptionalInt.of(clamp(scaled, ruleset));
    }

    /**
     * Balance phase 2: the levels a boss asked for but the level cap took away (0 when nothing was clamped). They come
     * back as boss health ({@link com.cobbletowers.modifier.ModifierEffects#withClampedLevels}), so a level-100 party
     * still feels a drafted "+3 levels".
     */
    public static int levelsClampedAway(Collection<Integer> partyLevels, int floorIndex, int offset, int levelGiven) {
        return levelsClampedAway(partyLevels, floorIndex, offset, levelGiven, Experience.LEARNING);
    }

    /** The same, on the ramp {@code experience} sets. */
    public static int levelsClampedAway(Collection<Integer> partyLevels, int floorIndex, int offset, int levelGiven, Experience experience) {
        OptionalInt mean = TowerLevelSnapshot.of(partyLevels);
        if (mean.isEmpty()) return 0;
        return Math.max(0, mean.getAsInt() + floorOffset(floorIndex, experience) + offset - levelGiven);
    }

    /** Held inside the ruleset's bounds, then Cobblemon's. */
    public static int clamp(int level, RulesetDefinition ruleset) {
        int low = Math.max(ruleset.minEnemyLevel(), TowerLevelSnapshot.MIN_LEVEL);
        int high = Math.min(ruleset.maxEnemyLevel(), TowerLevelSnapshot.MAX_LEVEL);
        if (low > high) {
            // Content says min above max. Refusing would take a floor down over a typo, so the
            // ruleset's own minimum wins and the definition validator is what complains about it.
            return Math.max(TowerLevelSnapshot.MIN_LEVEL, Math.min(low, TowerLevelSnapshot.MAX_LEVEL));
        }
        return Math.max(low, Math.min(high, level));
    }
}
