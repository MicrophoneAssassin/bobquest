package dev.bobquest.history;

import java.util.List;
import java.util.Optional;

import dev.bobquest.Bobquest;
import dev.bobquest.discovery.Discovery;
import dev.bobquest.discovery.Place;
import dev.bobquest.dungeon.DungeonData;
import dev.bobquest.encounter.EncounterData;
import dev.bobquest.history.BobquestEvent.PlaceCleared;
import dev.bobquest.history.BobquestEvent.PlaceDiscovered;
import dev.bobquest.history.BobquestEvent.TownLeveledUp;
import dev.bobquest.history.Milestone.Kind;
import dev.bobquest.history.ServerHistory.Reached;
import dev.bobquest.party.Parties;
import dev.bobquest.party.Parties.Party;
import dev.bobquest.party.PartyService;
import dev.bobquest.town.Town;
import dev.bobquest.town.Towns;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/** Records clears, and announces the {@link Milestone}s the server and its parties reach. */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class History {
    private History() {
    }

    // ---- Clears ----

    /**
     * The place's main challenge was beaten: its leader died, or its main chest was opened. Counts once
     * until {@link #ready} is called for the place, so calling this again is harmless. Returns whether
     * it counted. {@code players} get the credit, see {@link BobquestEvent#players}.
     */
    public static boolean clear(MinecraftServer server, Place place, List<ServerPlayer> players) {
        int times = ServerHistory.get(server).clear(place, server.overworld().getGameTime());
        if (times == 0) {
            return false;
        }
        NeoForge.EVENT_BUS.post(new PlaceCleared(server, place, times, players));
        return true;
    }

    /** The place's challenge is back, so it can be cleared again. Its earlier clears stay counted. */
    public static void ready(MinecraftServer server, Place place) {
        ServerHistory.get(server).ready(place);
    }

    // ---- Milestones ----

    @SubscribeEvent
    static void onDiscovered(PlaceDiscovered event) {
        ServerHistory history = ServerHistory.get(event.server());
        history.discovered(event.place());
        reach(event.server(), Kind.DISCOVERED, history.discoveredCount(), null, Component.empty());
    }

    @SubscribeEvent
    static void onCleared(PlaceCleared event) {
        ServerHistory history = ServerHistory.get(event.server());
        reach(event.server(), Kind.CLEARED, history.totalClears(), null, Component.empty());
        Party party = event.players().size() < 2 ? null : PartyService.party(event.players().getFirst());
        if (party != null) {
            reach(event.server(), Kind.PARTY_CLEARED, history.partyCleared(party.id()), party,
                    ComponentUtils.formatList(names(event.server(), party), Component::literal));
        }
    }

    @SubscribeEvent
    static void onTownLeveledUp(TownLeveledUp event) {
        reach(event.server(), Kind.TOWN, event.level(), null, Component.literal(event.town().name()).withStyle(ChatFormatting.GOLD));
    }

    private static List<String> names(MinecraftServer server, Party party) {
        Parties parties = PartyService.parties(server);
        return party.members().stream().map(parties::name).toList();
    }

    /** Saves the milestones this count is enough for, and announces the highest new one. */
    private static void reach(MinecraftServer server, Kind kind, int count, Party party, Component who) {
        Milestone highest = save(server, kind, count, party, server.overworld().getDayTime() / 24000 + 1);
        if (highest == null) {
            return;
        }
        server.getPlayerList().broadcastSystemMessage(
                Component.translatable("bobquest.milestone", highest.text(who)).withStyle(ChatFormatting.YELLOW), false);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            player.playNotifySound(SoundEvents.BELL_BLOCK, SoundSource.MASTER, 0.6f, 1.0f);
        }
    }

    /** Returns the highest milestone that was new, or null. */
    private static Milestone save(MinecraftServer server, Kind kind, int count, Party party, long day) {
        ServerHistory history = ServerHistory.get(server);
        Milestone highest = null;
        for (Milestone milestone : Milestone.values()) {
            if (milestone.kind() == kind && count >= milestone.count() && !history.has(milestone, party == null ? null : party.id())) {
                history.reach(new Reached(milestone, Optional.ofNullable(party).map(Party::id),
                        party == null ? List.of() : names(server, party), day));
                highest = milestone;
            }
        }
        return highest;
    }

    // ---- Worlds from before there was a history ----

    @SubscribeEvent
    static void onServerStarted(ServerStartedEvent event) {
        catchUp(event.getServer());
    }

    /**
     * Counts what was cleared and built before history was kept, without events or announcements: it's
     * not news. Does nothing in a world that is up to date.
     */
    public static void catchUp(MinecraftServer server) {
        ServerHistory history = ServerHistory.get(server);
        long now = server.overworld().getGameTime();
        for (List<Place> places : List.of(EncounterData.get(server).clearedPlaces(), DungeonData.get(server).openedPlaces())) {
            places.stream().filter(place -> history.clears(place) == null).forEach(place -> history.clear(place, now));
        }
        save(server, Kind.CLEARED, history.totalClears(), null, 0);
        save(server, Kind.TOWN, Towns.get(server).all().stream().mapToInt(Town::level).max().orElse(0), null, 0);
    }

    /** Discoveries are saved with each player, so older ones only turn up when the player does. */
    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ServerHistory history = ServerHistory.get(player.server);
            Discovery.data(player).places().forEach(history::discovered);
            save(player.server, Kind.DISCOVERED, history.discoveredCount(), null, 0);
        }
    }
}
