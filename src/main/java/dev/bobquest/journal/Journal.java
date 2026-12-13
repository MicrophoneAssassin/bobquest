package dev.bobquest.journal;

import dev.bobquest.Bobquest;
import dev.bobquest.network.JournalStatePayload;
import dev.bobquest.town.TownService;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The journal (J): discovered places, towns, travel points, and the player's own {@link Pages}. The server sends each player their
 * journal on login and whenever it changes, so map mods on the client can show it; opening the
 * journal at a travel point lets them travel. Once a second each player learns any travel point
 * they stand by and their held maps get markers.
 */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class Journal {
    private static final int CHECK_EVERY_TICKS = 20;

    private Journal() {
    }

    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % CHECK_EVERY_TICKS == 5 && !player.isSpectator()) {
            Travel.visit(player);
            MapMarkers.update(player);
        }
    }

    @SubscribeEvent
    static void onServerStarted(net.neoforged.neoforge.event.server.ServerStartedEvent event) {
        dev.bobquest.journal.compat.WebMaps.refresh(event.getServer());
    }

    /** Web maps may start after us, so their layers are also refreshed every five minutes. */
    @SubscribeEvent
    static void onServerTick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 6000 == 200) {
            dev.bobquest.journal.compat.WebMaps.refresh(event.getServer());
        }
    }

    @SubscribeEvent
    static void onLogIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            Pages.sync(player);
            sync(player);
        }
    }

    @SubscribeEvent
    static void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            sync(player);
        }
    }

    /** Re-sends this player's journal without opening it. */
    public static void sync(ServerPlayer player) {
        if (TownService.canSend(player)) {
            PacketDistributor.sendToPlayer(player, JournalStatePayload.of(player, JournalStatePayload.SYNC));
        }
    }

    public static void syncAll(MinecraftServer server) {
        server.getPlayerList().getPlayers().forEach(Journal::sync);
    }

    /** Opens the journal; on the travel tab when the player stands at a travel point. */
    public static void open(ServerPlayer player) {
        if (TownService.canSend(player)) {
            PacketDistributor.sendToPlayer(player, JournalStatePayload.of(player, JournalStatePayload.OPEN));
        }
    }
}
