package com.cobbletowers.intermission;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cobbletowers.network.IntermissionStatePayload;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class PedestalHoloTest {

    private static IntermissionStatePayload.Card card(int risk, String... lines) {
        return new IntermissionStatePayload.Card(ResourceLocation.fromNamespaceAndPath("cobbletowers", "x"), "No Retreat", 0, risk,
                "theme", List.of(lines));
    }

    @Test
    void thePayoutIsTheFirstPercentageOnTheCard() {
        assertEquals("+15%", PedestalHolo.payoutOf(card(2, "[+] Severe risk * +15% to your final payout", "[-] No switching")));
    }

    @Test
    void aRoomWithNoPayoutIsAnEventAndAnEmptyModifierIsADash() {
        assertEquals("EVENT", PedestalHolo.payoutOf(card(-1, "Library: study")));
        assertEquals("—", PedestalHolo.payoutOf(card(1, "[-] Foes rise")));
    }

    @Test
    void theDetailIsTheWholeDownside() {
        assertEquals("No switching: your lead stands or falls until the end",
                PedestalHolo.detailOf(card(2, "[+] +15%", "[-] No switching: your lead stands or falls until the end")));
    }

    @Test
    void aLongDownsideWrapsAtSpacesOntoTheSecondRow() {
        // the 28 Nov screenshot: one 30-character row cut this to "...enrages eve…"
        List<String> rows = PedestalHolo.wrap("Both sides enrage every 3 turns (+1 Attack and Sp. Atk)", 30, 2);
        assertEquals(List.of("Both sides enrage every 3", "turns (+1 Attack and Sp. Atk)"), rows);
    }

    @Test
    void aDownsideLongerThanTwoRowsEndsInAnEllipsisAtAWordBreak() {
        List<String> rows = PedestalHolo.wrap("No switching: your lead stands or falls until the very end of the whole floor", 30, 2);
        assertEquals(2, rows.size());
        for (String row : rows) assertTrue(row.length() <= 30, row);
        assertEquals("No switching: your lead stands", rows.get(0));
        assertTrue(rows.get(1).endsWith("…") && !rows.get(1).endsWith(" …"), rows.get(1));
    }

    @Test
    void aShortDetailKeepsBothRows() {
        assertEquals(List.of("No switching", " "), PedestalHolo.wrap("No switching", 30, 2));
        assertEquals(List.of(" ", " "), PedestalHolo.wrap("", 30, 2));
        assertEquals(List.of("abcdefghij", "klmnopqrs…"), PedestalHolo.wrap("abcdefghijklmnopqrstuvwxyz", 10, 2));
    }

    @Test
    void aCardWithNoDownsideShowsItsFirstNonUpsideLine() {
        assertEquals("Rain falls every battle.",
                PedestalHolo.detailOf(card(1, "[+] Moderate risk * +8% to your final payout", "Rain falls every battle.")));
    }

    @Test
    void aRoomShowsItsFirstLineAsTheDetailWhenItsNameHasNoColon() {
        IntermissionStatePayload.Card room = new IntermissionStatePayload.Card(ResourceLocation.fromNamespaceAndPath("cobbletowers", "x"),
                "Mystery", 0, -1, "theme", List.of("A quiet place"));
        assertEquals("A quiet place", PedestalHolo.detailOf(room));
    }

    @Test
    void aRoomNameIsSplitAtTheColonIntoATitleAndADetail() {
        IntermissionStatePayload.Card room = new IntermissionStatePayload.Card(ResourceLocation.fromNamespaceAndPath("cobbletowers", "x"),
                "Forge: every player pays 125 Tower Tokens for a battle", 0, -1, "theme", List.of("Forge: every player pays 125 Tower Tokens for a battle"));
        assertEquals("Forge", PedestalHolo.titleOf(room));
        assertEquals("every player pays 125 Tower Tokens for a battle", PedestalHolo.detailOf(room));
        String name = PedestalHolo.build(room, 0, 1, false, false).name().getString();
        assertTrue(name.length() <= PedestalHolo.MAX_NAME_CHARS + 2, name);
    }

    @Test
    void aLongModifierNameIsClippedToOneRow() {
        IntermissionStatePayload.Card long1 = new IntermissionStatePayload.Card(ResourceLocation.fromNamespaceAndPath("cobbletowers", "x"),
                "An extraordinarily long modifier name indeed", 0, 1, "theme", List.of("[-] x"));
        assertTrue(PedestalHolo.build(long1, 0, 1, false, false).name().getString().length() <= PedestalHolo.MAX_NAME_CHARS + 2);
    }

    @Test
    void pipsShowCastVotesOutOfTheElectorateAndNeverOverflow() {
        assertEquals("●○○", PedestalHolo.pips(1, 3));
        assertEquals("●●●", PedestalHolo.pips(9, 3));
        assertEquals("○", PedestalHolo.pips(0, 0));
        assertEquals("○○○○○○", PedestalHolo.pips(0, 40));
    }

    @Test
    void theBodyAlwaysHasTheSameNumberOfRowsSoThePiecesNeverMove() {
        for (int risk : new int[] {-1, 0, 1, 2}) {
            for (boolean settled : new boolean[] {false, true}) {
                String body = PedestalHolo.build(card(risk, "[+] +8% payout", "[-] Something"), 1, 3, settled, true).body().getString();
                assertEquals(PedestalRules.BODY_LINES, body.split("\n", -1).length, body);
            }
        }
    }

    @Test
    void aSettledCardSaysChosenOrNotChosen() {
        assertTrue(PedestalHolo.build(card(1, "[-] x"), 3, 3, true, true).body().getString().contains("CHOSEN"));
        assertTrue(PedestalHolo.build(card(1, "[-] x"), 0, 3, true, false).body().getString().contains("not chosen"));
        assertTrue(PedestalHolo.build(card(1, "[-] x"), 0, 3, false, false).body().getString().contains("Right-click"));
    }
}
