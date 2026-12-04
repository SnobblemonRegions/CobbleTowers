package com.cobbletowers.blackmarket;

import com.cobbletowers.TowerLog;
import com.cobbletowers.api.tower.RunState;
import com.cobbletowers.definition.ModifierDefinition;
import com.cobbletowers.definition.TowerContent;
import com.cobbletowers.definition.TowerDefinition;
import com.cobbletowers.definition.TowerDefinitionRegistry;
import com.cobbletowers.encounter.EncounterSeed;
import com.cobbletowers.modifier.DraftService;
import com.cobbletowers.persistence.PersistedRun;
import com.cobbletowers.persistence.RunModifierState;
import com.cobbletowers.persistence.TowerWalletStore;
import com.cobbletowers.route.RouteGraph;
import com.cobbletowers.runtime.TowerRuns;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/**
 * The Black Market (owner, 30 Nov 2026): a stop on the route. Once the party takes its door, the Gilded Merchant in that hall lays four relics on his
 * counter ({@link BlackMarketOffers}). A relic is the party's, so the party buys it together: one player picks it, every other player agrees in their own
 * shop, and only then does each pay their share and the run take the relic. One relic per Black Market. Main thread only.
 */
public final class BlackMarket {

    /** The seed ordinal of the shelf, apart from every other draw on the floor. */
    static final int SHELF_ORDINAL = 7_731;

    /** A purchase waiting for the party: which card, who asked, who has agreed. */
    public record Pending(int floorIndex, int offer, UUID buyer, Set<UUID> agreed) {}

    /** One card as a shop shows it. */
    public record Card(ResourceLocation id, String name, String about, String rarity, int price, int fullPrice, boolean deal) {}

    private static final Map<UUID, Pending> PENDING = new ConcurrentHashMap<>();

    private BlackMarket() {}

    // ---- where and when --------------------------------------------------------------------------------------------------------

    /** Whether a run may meet the Black Market: a regional tower (not an event tower), outside a Trial, with its vendor open. */
    public static boolean allowed(PersistedRun run) {
        TowerDefinition tower = TowerDefinitionRegistry.content().towers().get(run.towerId());
        return tower != null && tower.window().isEmpty() && !run.options().isTrial()
                && !com.cobbletowers.definition.PlaylistRegistry.vendorClosed(run);
    }

    /** Whether the run stands in the hall where it just took the Black Market's door. */
    public static boolean open(PersistedRun run) {
        return run.state() == RunState.INTERMISSION && allowed(run)
                && RouteGraph.Kind.BLACK_MARKET.name().equals(run.modifiers().routeKindAtFloor(run.floorIndex()));
    }

    // ---- the shelf -------------------------------------------------------------------------------------------------------------

    /** The relic this Black Market already sold, if any: one the run took on this floor that was on the shelf. */
    public static Optional<ResourceLocation> sold(PersistedRun run) {
        RunModifierState state = run.modifiers();
        List<ResourceLocation> shelfIds = offers(run).stream().map(BlackMarketOffers.Offer::id).toList();
        for (int i = 0; i < state.relics().size() && i < state.relicFloors().size(); i++) {
            if (state.relicFloors().get(i) == run.floorIndex() + 1 && shelfIds.contains(state.relics().get(i))) return Optional.of(state.relics().get(i));
        }
        return Optional.empty();
    }

    /**
     * The shelf for the run's floor. Drawn from the relics the run could take before anything was bought here, so a purchase never reshuffles the
     * cards that are left.
     */
    public static List<BlackMarketOffers.Offer> offers(PersistedRun run) {
        TowerContent content = TowerDefinitionRegistry.content();
        RunModifierState before = run.modifiers();
        for (int i = 0; i < before.relics().size() && i < before.relicFloors().size(); i++) {
            if (before.relicFloors().get(i) == run.floorIndex() + 1) before = before.withoutRelic(before.relics().get(i));
        }
        List<BlackMarketOffers.Candidate> pool = new ArrayList<>();
        for (ModifierDefinition relic : com.cobbletowers.intermission.IntermissionEvents.relicsTheRunCanTake(content, before)) {
            pool.add(new BlackMarketOffers.Candidate(relic.id(), relic.weight()));
        }
        pool.sort(java.util.Comparator.comparing(c -> c.id().toString()));        // a stable order: the draw depends on the seed alone
        return BlackMarketOffers.draw(pool, EncounterSeed.of(run.seed(), run.floorIndex(), SHELF_ORDINAL), run.floorIndex());
    }

    /** The shelf as a shop shows it. */
    public static List<Card> cards(PersistedRun run) {
        TowerContent content = TowerDefinitionRegistry.content();
        List<Card> out = new ArrayList<>();
        for (BlackMarketOffers.Offer o : offers(run)) {
            Optional<ModifierDefinition> m = content.modifier(o.id());
            // what it does, in the menu's words; a bare tag line ("offense") says nothing to a buyer
            String about = m.map(d -> String.join(" ", com.cobbletowers.menu.ModifierMenuText.lines(d).stream()
                    .map(com.cobbletowers.menu.ModifierMenuText::plain).filter(line -> !line.matches("[a-z, ]+")).toList())).orElse("");
            out.add(new Card(o.id(), m.map(ModifierDefinition::displayName).orElse(o.id().getPath()), about,
                    o.rarity().name().charAt(0) + o.rarity().name().substring(1).toLowerCase(java.util.Locale.ROOT), o.price(), o.fullPrice(), o.deal()));
        }
        return List.copyOf(out);
    }

    public static Optional<Pending> pending(PersistedRun run) {
        Pending p = PENDING.get(run.runId());
        if (p == null || p.floorIndex() != run.floorIndex()) return Optional.empty();
        return Optional.of(p);
    }

    // ---- buying ----------------------------------------------------------------------------------------------------------------

    /** {@code player} picks card {@code index} for the party; with nobody else to agree it is bought at once. Returns what to tell them. */
    public static String buy(MinecraftServer server, ServerPlayer player, int index) {
        Optional<PersistedRun> found = TowerRuns.forPlayer(player.getUUID());
        if (found.isEmpty() || !open(found.get())) return "The Black Market is not open here.";
        PersistedRun run = found.get();
        if (sold(run).isPresent()) return "The merchant has already sold your party a relic here.";
        List<BlackMarketOffers.Offer> shelf = offers(run);
        if (index < 0 || index >= shelf.size()) return "That relic is not on the counter.";
        if (!run.modifiers().hasRelicRoom()) return "Your party cannot carry another relic.";
        List<UUID> voters = DraftService.voters(run);
        if (!voters.contains(player.getUUID())) return "Only a player still climbing can buy.";
        Pending before = pending(run).orElse(null);
        if (before != null && !before.buyer().equals(player.getUUID())) return "Another purchase is waiting for the party first.";
        Set<UUID> agreed = new LinkedHashSet<>();
        agreed.add(player.getUUID());
        Pending p = new Pending(run.floorIndex(), index, player.getUUID(), agreed);
        PENDING.put(run.runId(), p);
        String name = cards(run).get(index).name();
        int price = shelf.get(index).price();
        TowerLog.info("Run {}: {} asks to buy {} at the Black Market ({} each)", run.runId(), player.getGameProfile().getName(), shelf.get(index).id(), price);
        if (agreed.containsAll(voters)) return complete(server, run, p);
        tellOthers(server, run, player.getUUID(), player.getGameProfile().getName() + " wants " + name + " for the party: " + price
                + " Tower Tokens each. Right-click the Gilded Merchant to agree.");
        refreshShops(server, run, player.getUUID());
        return "Waiting for your party to agree to " + name + ".";
    }

    /** {@code player} agrees to whatever purchase is waiting (the operator command); the last agreement buys it. */
    public static String agree(MinecraftServer server, ServerPlayer player) {
        return agree(server, player, -1);
    }

    /**
     * {@code player} agrees to the waiting purchase of card {@code offer}, the card their shop showed; the last agreement buys
     * it. A negative {@code offer} is not checked. An agreement sent for a card the buyer has since replaced is refused, so it
     * never buys a different, pricier relic.
     */
    public static String agree(MinecraftServer server, ServerPlayer player, int offer) {
        Optional<PersistedRun> found = TowerRuns.forPlayer(player.getUUID());
        if (found.isEmpty() || !open(found.get())) return "The Black Market is not open here.";
        PersistedRun run = found.get();
        Optional<Pending> p = pending(run);
        if (p.isEmpty()) return "Nothing is waiting to be bought.";
        if (!agreesTo(p.get(), offer)) return "The purchase changed. Look at the counter again.";
        List<UUID> voters = DraftService.voters(run);
        if (!voters.contains(player.getUUID())) return "Only a player still climbing can agree.";
        p.get().agreed().add(player.getUUID());
        if (p.get().agreed().containsAll(voters)) return complete(server, run, p.get());
        refreshShops(server, run, player.getUUID());
        return "You agreed. " + p.get().agreed().size() + " of " + voters.size() + " have.";
    }

    /** Whether an agreement sent for card {@code offer} (negative: unchecked) is for the purchase waiting now. */
    static boolean agreesTo(Pending pending, int offer) {
        return offer < 0 || pending.offer() == offer;
    }

    /** {@code player} says no (or the buyer takes it back): the waiting purchase is dropped. Only a player still climbing has a say. */
    public static String decline(MinecraftServer server, ServerPlayer player) {
        Optional<PersistedRun> found = TowerRuns.forPlayer(player.getUUID());
        if (found.isEmpty() || !open(found.get())) return "The Black Market is not open here.";
        Optional<Pending> p = pending(found.get());
        if (p.isEmpty()) return "Nothing is waiting to be bought.";
        if (!DraftService.voters(found.get()).contains(player.getUUID())) return "Only a player still climbing can say no.";
        PENDING.remove(found.get().runId());
        String who = player.getGameProfile().getName();
        tellOthers(server, found.get(), player.getUUID(), p.get().buyer().equals(player.getUUID())
                ? who + " took back the Black Market purchase." : who + " said no to the Black Market purchase.");
        refreshShops(server, found.get(), player.getUUID());
        return p.get().buyer().equals(player.getUUID()) ? "You took it back." : "You said no.";
    }

    /** Everyone agreed: check again, then the run takes the relic first and each player pays their share. */
    private static String complete(MinecraftServer server, PersistedRun run, Pending p) {
        PENDING.remove(run.runId());
        Optional<PersistedRun> fresh = TowerRuns.get(run.runId());
        if (fresh.isEmpty() || !open(fresh.get()) || sold(fresh.get()).isPresent()) return "The merchant has nothing more to sell here.";
        run = fresh.get();
        List<BlackMarketOffers.Offer> shelf = offers(run);
        if (p.offer() >= shelf.size() || !run.modifiers().hasRelicRoom()) return "Your party cannot carry another relic.";
        BlackMarketOffers.Offer offer = shelf.get(p.offer());
        List<UUID> voters = DraftService.voters(run);
        TowerWalletStore wallets = TowerWalletStore.get(server);
        for (UUID id : voters) {
            if (wallets.balanceOf(id) < offer.price()) {
                String reply = nameOf(server, id) + " cannot pay " + offer.price() + " Tower Tokens, so nobody is charged.";
                tellOthers(server, run, null, reply);
                refreshShops(server, run, null);
                return reply;
            }
        }
        // the run is saved first: a crash between the two leaves a free relic, never a paid-for nothing (as the Forge does)
        TowerRuns.save(server, run.withModifiers(run.modifiers().withRelic(offer.id(), run.floorIndex() + 1), System.currentTimeMillis()), true);
        for (UUID id : voters) wallets.debit(id, offer.price());
        wallets.checkpoint(server);
        String name = cards(run).get(p.offer()).name();
        TowerLog.info("Run {} bought {} at the Black Market: {} Tower Tokens from each of {}", run.runId(), offer.id(), offer.price(), voters.size());
        String line = "The Gilded Merchant hands over " + name + ". Each of you paid " + offer.price() + " Tower Tokens.";
        for (UUID id : voters) {
            ServerPlayer member = server.getPlayerList().getPlayer(id);
            if (member == null) continue;
            member.sendSystemMessage(Component.literal(line));
            member.playNotifySound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.MASTER, 0.6f, 1.3f);
        }
        TowerRuns.get(run.runId()).ifPresent(saved -> refreshShops(server, saved, null));
        return line;
    }

    // ---- telling the party -------------------------------------------------------------------------------------------------------

    private static void tellOthers(MinecraftServer server, PersistedRun run, UUID except, String line) {
        for (UUID id : DraftService.voters(run)) {
            if (id.equals(except)) continue;
            ServerPlayer member = server.getPlayerList().getPlayer(id);
            if (member == null) continue;
            member.sendSystemMessage(Component.literal(line));
            member.playNotifySound(SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 0.6f, 1.2f);
        }
    }

    /** Brings every open shop in step: the player who acted always, the others only while their tower page is up (a shop never pops open on them). */
    static void refreshShops(MinecraftServer server, PersistedRun run, UUID actor) {
        for (UUID id : DraftService.voters(run)) {
            ServerPlayer member = server.getPlayerList().getPlayer(id);
            if (member == null) continue;
            boolean pageUp = "cobbletowers".equals(com.cobbletowers.webgui.WebGuiBridge.openPage(member));
            if (id.equals(actor) || pageUp) com.cobbletowers.network.TowerNetworking.sendVendorCatalog(server, member, run);
        }
    }

    private static String nameOf(MinecraftServer server, UUID id) {
        return com.cobbletowers.hub.PlayerNames.orElse(server, id, "A party member");
    }

    /** Who has opened the merchant's shop while this run's Black Market was open (tower cues: the arrow and the last-chance warning). */
    private static final Map<UUID, java.util.Set<UUID>> VISITORS = new ConcurrentHashMap<>();

    public static void visited(UUID runId, UUID player) {
        VISITORS.computeIfAbsent(runId, id -> ConcurrentHashMap.newKeySet()).add(player);
    }

    public static java.util.Set<UUID> visitors(UUID runId) {
        return VISITORS.getOrDefault(runId, java.util.Set.of());
    }

    /** The run has left the hall or ended: anything waiting goes. */
    public static void forget(UUID runId) {
        PENDING.remove(runId);
        VISITORS.remove(runId);
    }
}
