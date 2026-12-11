package com.cobbletowers.trick;

import com.cobbletowers.intermission.IntermissionEvents;
import com.cobbletowers.route.RouteGraph;
import com.cobbletowers.route.RouteMap;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

/**
 * The event room an event tower offers on its route (P55, P60): one coin, a treat or a trick, the trick costing a relic and part of the loot up front
 * and given back if every fighter wins. The rules are {@link TrickRules}; what differs from one event to the next is here: the room's name, the odds,
 * who ambushes the party, and what the treat pays on top.
 *
 * @param stop          the route-map stop that stands for it
 * @param kind          the route kind that opens it
 * @param room          the intermission room it is
 * @param open          the vote card that opens it
 * @param leave         the vote card that refuses it
 * @param stopName      its name on the route map and book
 * @param propName      the thing in the room the party opens
 * @param trickPercent  the chance, in percent, that opening it is a trick
 * @param mimicSpecies  who fights the party on a trick
 * @param mimicAspects  the costume the ambusher wears (empty: none)
 * @param ambush        what a trick is called in messages ("the mimic")
 * @param hasProp       whether the room raises a model to click and stands its own door (art exists); without it the vote settles the coin at once
 * @param candyCorn     whether a treat also pays SpookySurge Candy Corn
 * @param hauntedRare   whether a treat may let the Haunted Rare out (Halloween's)
 */
public record EventRoom(
        RouteMap.Stop stop,
        RouteGraph.Kind kind,
        IntermissionEvents.Room room,
        IntermissionEvents.Option open,
        IntermissionEvents.Option leave,
        String stopName,
        String propName,
        int trickPercent,
        ResourceLocation mimicSpecies,
        List<String> mimicAspects,
        String ambush,
        boolean hasProp,
        boolean candyCorn,
        boolean hauntedRare) {

    /** Hollow's Eve (Halloween 2026): the Jack-o'-Lantern Vault, even odds, Mimikyu in its Halloween skin. */
    public static final EventRoom HOLLOWS_EVE = new EventRoom(RouteMap.Stop.TRICK_OR_TREAT, RouteGraph.Kind.TRICK_OR_TREAT,
            IntermissionEvents.Room.TRICK_OR_TREAT, IntermissionEvents.Option.TRICK_OPEN, IntermissionEvents.Option.TRICK_LEAVE,
            "Trick or Treat", "Jack-o'-Lantern Vault", TrickRules.TRICK_PERCENT, TrickRules.MIMIC_SPECIES, List.of(TrickRules.MIMIC_ASPECT),
            "the mimic", true, true, true);

    /**
     * Tinselpeak (Christmas 2026, owner 4 Dec): the Present Pile, 60% treat, a Delibird snowball ambush, no costume. The prop is the Gift Vault, a
     * wrapped present on the vault's machine (tools/vault/gift_build.py), and the lane's door is the gift-wrapped Split Seal, not the Hallowbound door.
     */
    public static final EventRoom TINSELPEAK = new EventRoom(RouteMap.Stop.PRESENT_PILE, RouteGraph.Kind.PRESENT_PILE,
            IntermissionEvents.Room.PRESENT_PILE, IntermissionEvents.Option.PRESENT_OPEN, IntermissionEvents.Option.PRESENT_LEAVE,
            "Present Pile", "Present Pile", 40, ResourceLocation.fromNamespaceAndPath("cobblemon", "delibird"), List.of(),
            "the snowball ambush", true, false, false);

    /** The look of the prop the party opens. */
    public com.cobbletowers.halloween.vault.VaultSkin vaultSkin() {
        return stop == RouteMap.Stop.PRESENT_PILE ? com.cobbletowers.halloween.vault.VaultSkin.GIFT : com.cobbletowers.halloween.vault.VaultSkin.JACK_O_LANTERN;
    }

    /** What players call the prop in short messages: "the vault", "the present". */
    public String noun() {
        return stop == RouteMap.Stop.PRESENT_PILE ? "present" : "vault";
    }

    /** Whether the room's own lane door is the Hallowbound door (Hollow's Eve); Tinselpeak keeps its gift-wrapped seal door. */
    public boolean trickDoor() {
        return stop == RouteMap.Stop.TRICK_OR_TREAT;
    }

    public static final List<EventRoom> ALL = List.of(HOLLOWS_EVE, TINSELPEAK);

    /**
     * The event room of a tower: Tinselpeak's for {@code cobbletowers:christmas}, the Jack-o'-Lantern Vault for any other event tower (one with a
     * window), none for a tower that is always open.
     */
    public static Optional<EventRoom> of(ResourceLocation towerId, boolean eventTower) {
        if (!eventTower) return Optional.empty();
        return Optional.of("christmas".equals(towerId.getPath()) ? TINSELPEAK : HOLLOWS_EVE);
    }

    /** The event room an intermission room belongs to, if it is one. */
    public static Optional<EventRoom> ofRoom(IntermissionEvents.Room room) {
        return ALL.stream().filter(e -> e.room == room).findFirst();
    }

    /** Whether a vote card opens one of the event rooms. */
    public static boolean opens(IntermissionEvents.Option option) {
        return ALL.stream().anyMatch(e -> e.open == option);
    }
}
