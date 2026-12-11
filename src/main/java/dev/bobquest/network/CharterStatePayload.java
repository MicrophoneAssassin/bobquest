package dev.bobquest.network;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import dev.bobquest.Bobquest;
import dev.bobquest.town.Town;
import dev.bobquest.town.TownLevel;
import dev.bobquest.town.TownService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server to client: one town as the charter screen shows it. Sent when a charter is used
 * ({@code open} 1, or 2 to start on the name box) and again after every action (0: only refresh
 * a screen that's already open).
 */
public record CharterStatePayload(int open, BlockPos pos, String name, String founder, boolean manage, int level, int radius,
        String claimed, List<Need> needs, int coinsHave, int coinsNeed, List<Waypoint> waypoints, List<Nick> nicknames)
        implements CustomPacketPayload {
    public static final Type<CharterStatePayload> TYPE = new Type<>(Bobquest.id("charter_state"));
    public static final int REFRESH = 0;
    public static final int OPEN = 1;
    public static final int OPEN_NAMING = 2;

    public record Need(String key, ResourceLocation icon, int have, int need) {
        public ItemStack iconStack() {
            Item item = BuiltInRegistries.ITEM.get(icon);
            return new ItemStack(item);
        }
    }

    public record Waypoint(int id, String name, String dimension, int x, int z) {
    }

    public record Nick(UUID player, String name, String nickname) {
    }

    /** The newest state this client received. Only set on the client. */
    public static volatile CharterStatePayload latest;

    public static final StreamCodec<FriendlyByteBuf, CharterStatePayload> STREAM_CODEC = StreamCodec.of(
            CharterStatePayload::write, CharterStatePayload::read);

    public static CharterStatePayload of(ServerPlayer player, Town town, int open) {
        List<Need> needs = new ArrayList<>();
        TownLevel next = town.tier().next();
        int coinsNeed = 0;
        if (next != null) {
            for (int i = 0; i < next.needs().size(); i++) {
                TownLevel.Need n = next.needs().get(i);
                needs.add(new Need(n.key(), BuiltInRegistries.ITEM.getKey(n.icon()), town.delivered(i), n.count()));
            }
            coinsNeed = next.coins();
        }
        List<Waypoint> waypoints = new ArrayList<>();
        if (town.has(TownLevel.WAYPOINT)) {
            for (Town other : TownService.towns(player.server).all()) {
                if (other != town && other.has(TownLevel.WAYPOINT)) {
                    waypoints.add(new Waypoint(other.id(), other.name(), other.dimension().location().toString(),
                            other.charter().getX(), other.charter().getZ()));
                }
            }
        }
        List<Nick> nicks = new ArrayList<>();
        town.nicknames().forEach((id, nick) -> nicks.add(new Nick(id, town.nicknamedName(id), nick)));
        nicks.sort((a, b) -> a.name().compareToIgnoreCase(b.name()));
        return new CharterStatePayload(open, town.charter(), town.name(), town.founderName(), TownService.canManage(player, town),
                town.level(), town.radius(), town.claimed() == null ? "" : town.claimed().toString(), needs,
                town.coinsDelivered(), coinsNeed, waypoints, nicks);
    }

    private static void write(FriendlyByteBuf buf, CharterStatePayload s) {
        buf.writeVarInt(s.open);
        buf.writeBlockPos(s.pos);
        buf.writeUtf(s.name, 64);
        buf.writeUtf(s.founder, 64);
        buf.writeBoolean(s.manage);
        buf.writeVarInt(s.level);
        buf.writeVarInt(s.radius);
        buf.writeUtf(s.claimed);
        buf.writeVarInt(s.needs.size());
        for (Need n : s.needs) {
            buf.writeUtf(n.key());
            buf.writeResourceLocation(n.icon());
            buf.writeVarInt(n.have());
            buf.writeVarInt(n.need());
        }
        buf.writeVarInt(s.coinsHave);
        buf.writeVarInt(s.coinsNeed);
        buf.writeVarInt(s.waypoints.size());
        for (Waypoint w : s.waypoints) {
            buf.writeVarInt(w.id());
            buf.writeUtf(w.name(), 64);
            buf.writeUtf(w.dimension());
            buf.writeVarInt(w.x());
            buf.writeVarInt(w.z());
        }
        buf.writeVarInt(s.nicknames.size());
        for (Nick n : s.nicknames) {
            UUIDUtil.STREAM_CODEC.encode(buf, n.player());
            buf.writeUtf(n.name(), 64);
            buf.writeUtf(n.nickname(), 64);
        }
    }

    private static CharterStatePayload read(FriendlyByteBuf buf) {
        int open = buf.readVarInt();
        BlockPos pos = buf.readBlockPos();
        String name = buf.readUtf(64);
        String founder = buf.readUtf(64);
        boolean manage = buf.readBoolean();
        int level = buf.readVarInt();
        int radius = buf.readVarInt();
        String claimed = buf.readUtf();
        int count = buf.readVarInt();
        List<Need> needs = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            needs.add(new Need(buf.readUtf(), buf.readResourceLocation(), buf.readVarInt(), buf.readVarInt()));
        }
        int coinsHave = buf.readVarInt();
        int coinsNeed = buf.readVarInt();
        count = buf.readVarInt();
        List<Waypoint> waypoints = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            waypoints.add(new Waypoint(buf.readVarInt(), buf.readUtf(64), buf.readUtf(), buf.readVarInt(), buf.readVarInt()));
        }
        count = buf.readVarInt();
        List<Nick> nicks = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            nicks.add(new Nick(UUIDUtil.STREAM_CODEC.decode(buf), buf.readUtf(64), buf.readUtf(64)));
        }
        return new CharterStatePayload(open, pos, name, founder, manage, level, radius, claimed, needs, coinsHave, coinsNeed, waypoints, nicks);
    }

    public boolean maxed() {
        return level >= TownLevel.max();
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(CharterStatePayload state, IPayloadContext context) {
        CharterStatePayload before = latest;
        latest = state;
        if (FMLEnvironment.dist.isClient()) {
            dev.bobquest.client.CharterScreen.received(state, before);
        }
    }
}
