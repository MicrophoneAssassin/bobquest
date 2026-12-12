package dev.bobquest.network;

import java.util.ArrayList;
import java.util.List;

import dev.bobquest.Bobquest;
import dev.bobquest.discovery.Discovery;
import dev.bobquest.discovery.Place;
import dev.bobquest.encounter.EncounterData;
import dev.bobquest.journal.Travel;
import dev.bobquest.journal.TravelPoint;
import dev.bobquest.journal.Waystones;
import dev.bobquest.town.Town;
import dev.bobquest.town.TownService;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server to client: one player's journal. Sent on login and whenever it changes ({@code open} 0,
 * which only refreshes an open screen and map mods) and when the player opens it ({@code open} 1).
 * {@code from} is the travel point the player stands at ("" if none); {@code canRename} says
 * they may rename that waystone.
 */
public record JournalStatePayload(int open, String from, boolean canRename, List<PlaceEntry> places, List<TownEntry> towns,
        List<PointEntry> points) implements CustomPacketPayload {
    public static final Type<JournalStatePayload> TYPE = new Type<>(Bobquest.id("journal_state"));
    public static final int SYNC = 0;
    public static final int OPEN = 1;
    public static final JournalStatePayload EMPTY = new JournalStatePayload(SYNC, "", false, List.of(), List.of(), List.of());

    /** A discovered place; its name comes from the structure id on the client. {@code cleared}: its guards' leader is dead. */
    public record PlaceEntry(ResourceLocation structure, ResourceLocation dimension, int x, int z, boolean cleared) {
    }

    public record TownEntry(int id, String name, int level, int radius, ResourceLocation dimension, BlockPos pos) {
    }

    public record PointEntry(String key, String name, TravelPoint.Kind kind, ResourceLocation dimension, BlockPos pos) {
    }

    /** The newest journal this client received. Only set on the client. */
    public static volatile JournalStatePayload latest = EMPTY;

    public static final StreamCodec<FriendlyByteBuf, JournalStatePayload> STREAM_CODEC = StreamCodec.of(
            JournalStatePayload::write, JournalStatePayload::read);

    public static JournalStatePayload of(ServerPlayer player, int open) {
        List<PlaceEntry> places = new ArrayList<>();
        EncounterData encounters = EncounterData.get(player.server);
        for (Place place : Discovery.data(player).places()) {
            BlockPos pos = place.approximatePos();
            places.add(new PlaceEntry(place.structure(), place.dimension().location(), pos.getX(), pos.getZ(), encounters.cleared(place)));
        }
        List<TownEntry> towns = new ArrayList<>();
        for (Town town : TownService.towns(player.server).all()) {
            towns.add(new TownEntry(town.id(), town.name(), town.level(), town.radius(), town.dimension().location(), town.charter()));
        }
        List<PointEntry> points = new ArrayList<>();
        for (TravelPoint p : Travel.known(player)) {
            points.add(new PointEntry(p.key(), p.name(), p.kind(), p.dimension().location(), p.pos()));
        }
        TravelPoint at = Travel.near(player, Travel.USE_RANGE);
        boolean canRename = false;
        if (at != null && at.kind() != TravelPoint.Kind.TOWN && at.kind() != TravelPoint.Kind.CASTLE) {
            Waystones.Waystone w = Travel.waystones(player.server).at(at.dimension(), at.pos());
            canRename = w != null && Travel.canManage(player, w);
        }
        return new JournalStatePayload(open, at == null ? "" : at.key(), canRename, places, towns, points);
    }

    private static void write(FriendlyByteBuf buf, JournalStatePayload s) {
        buf.writeVarInt(s.open);
        buf.writeUtf(s.from, 16);
        buf.writeBoolean(s.canRename);
        buf.writeVarInt(s.places.size());
        for (PlaceEntry p : s.places) {
            buf.writeResourceLocation(p.structure());
            buf.writeResourceLocation(p.dimension());
            buf.writeVarInt(p.x());
            buf.writeVarInt(p.z());
            buf.writeBoolean(p.cleared());
        }
        buf.writeVarInt(s.towns.size());
        for (TownEntry t : s.towns) {
            buf.writeVarInt(t.id());
            buf.writeUtf(t.name(), 64);
            buf.writeVarInt(t.level());
            buf.writeVarInt(t.radius());
            buf.writeResourceLocation(t.dimension());
            buf.writeBlockPos(t.pos());
        }
        buf.writeVarInt(s.points.size());
        for (PointEntry p : s.points) {
            buf.writeUtf(p.key(), 16);
            buf.writeUtf(p.name(), 64);
            buf.writeEnum(p.kind());
            buf.writeResourceLocation(p.dimension());
            buf.writeBlockPos(p.pos());
        }
    }

    private static JournalStatePayload read(FriendlyByteBuf buf) {
        int open = buf.readVarInt();
        String from = buf.readUtf(16);
        boolean canRename = buf.readBoolean();
        int n = buf.readVarInt();
        List<PlaceEntry> places = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            places.add(new PlaceEntry(buf.readResourceLocation(), buf.readResourceLocation(), buf.readVarInt(), buf.readVarInt(), buf.readBoolean()));
        }
        n = buf.readVarInt();
        List<TownEntry> towns = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            towns.add(new TownEntry(buf.readVarInt(), buf.readUtf(64), buf.readVarInt(), buf.readVarInt(), buf.readResourceLocation(), buf.readBlockPos()));
        }
        n = buf.readVarInt();
        List<PointEntry> points = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            points.add(new PointEntry(buf.readUtf(16), buf.readUtf(64), buf.readEnum(TravelPoint.Kind.class), buf.readResourceLocation(), buf.readBlockPos()));
        }
        return new JournalStatePayload(open, from, canRename, places, towns, points);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(JournalStatePayload state, IPayloadContext context) {
        latest = state;
        if (FMLEnvironment.dist.isClient()) {
            dev.bobquest.client.JournalScreen.received(state);
        }
    }
}
