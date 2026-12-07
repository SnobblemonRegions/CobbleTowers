package com.cobbletowers.modifier;

import com.cobbletowers.definition.ModifierDefinition;
import com.cobbletowers.definition.TowerContent;
import com.cobbletowers.persistence.RunModifierState;
import net.minecraft.resources.ResourceLocation;

/**
 * How hard a run is right now, as one number and a word (the Current Run tab). Each held challenge scores 1, 2 or 3 by its
 * risk tier (a locked-in copy scores again), and every Ascension scores 3. Relics are boons and score nothing. Pure.
 */
public record RunDifficulty(int points, String label, int challenges, int ascension) {

    static final int ASCENSION_POINTS = 3;

    public static RunDifficulty of(TowerContent content, RunModifierState state, int ascension) {
        int points = ascension * ASCENSION_POINTS;
        for (ResourceLocation id : state.accumulated()) points += pointsOf(content, id);
        for (ResourceLocation id : state.lockedIn()) points += pointsOf(content, id);
        return new RunDifficulty(points, labelOf(points), state.accumulated().size(), ascension);
    }

    /** The completion chest's score runs 0 to this: AscensionLib's tiers (Bronze 0, Silver 2, Gold 5, Mythic 8) are read on it. */
    public static final int COMPLETION_SCALE = 10;

    /**
     * The challenge part of a completion chest's score: the share of the risk on offer the party took, on a 0 to 10 scale, before AscensionLib
     * adds 2 a cycle and 2 for a flawless one. Drafts cannot be skipped, so counting cards or their raw risk measured run length and put nearly
     * every completion in the Mythic tier (live data, 12 Nov 2026: 13 of 15); what a party does choose is which card, so a party that took the
     * riskiest card in every draft scores 10, one that always took the safest 0, whatever the tower's length or card pool. A run whose drafts
     * offered no choice of risk (or that was saved before this was kept) scores 0.
     */
    public static int completionScore(RunModifierState state) {
        if (state.riskOffered() <= 0) return 0;
        return (int) Math.round((double) COMPLETION_SCALE * state.riskChosen() / state.riskOffered());
    }

    /** Risk above a minor card: minor 0, moderate 1, severe 2; a card no longer in content 0. */
    public static int excessOf(TowerContent content, ResourceLocation id) {
        return Math.max(0, pointsOf(content, id) - 1);
    }

    /** The most risk a draft offered: its riskiest card's {@link #excessOf}. */
    public static int mostOffered(TowerContent content, java.util.List<ResourceLocation> cards) {
        int most = 0;
        for (ResourceLocation card : cards) most = Math.max(most, excessOf(content, card));
        return most;
    }

    private static int pointsOf(TowerContent content, ResourceLocation id) {
        return content.modifier(id).map(ModifierDefinition::risk).map(risk -> risk.ordinal() + 1).orElse(0);
    }

    /** The word for a score: Standard, Challenging, Hard, Brutal, Nightmare. */
    public static String labelOf(int points) {
        if (points <= 0) return "Standard";
        if (points <= 3) return "Challenging";
        if (points <= 7) return "Hard";
        if (points <= 12) return "Brutal";
        return "Nightmare";
    }

    /** One line for the menu: "Hard (6): 3 challenges, Ascension 1". */
    public String line() {
        return label + " (" + points + "): " + challenges + (challenges == 1 ? " challenge" : " challenges")
                + (ascension > 0 ? ", Ascension " + ascension : "");
    }
}
