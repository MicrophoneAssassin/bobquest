package dev.bobquest.network;

import java.util.List;

import dev.bobquest.Bobquest;
import dev.bobquest.region.RegionMap;
import dev.bobquest.region.Regions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server to client: the regions around the player, for JourneyMap. {@link RegionMap} decides when to send it. */
public record RegionMapPayload(ResourceKey<Level> dimension, List<Entry> regions) implements CustomPacketPayload {
    public static final Type<RegionMapPayload> TYPE = new Type<>(Bobquest.id("region_map"));

    /** One region; its cell tells it apart from the dimension's others. {@code outline}: the corners of its border. */
    public record Entry(int cellX, int cellZ, String name, int danger, List<BlockPos> outline) {
        private static void write(FriendlyByteBuf buf, Entry e) {
            buf.writeVarInt(e.cellX);
            buf.writeVarInt(e.cellZ);
            buf.writeUtf(e.name, 64);
            buf.writeVarInt(e.danger);
            buf.writeCollection(e.outline, (b, pos) -> {
                b.writeInt(pos.getX());
                b.writeInt(pos.getZ());
            });
        }

        private static Entry read(FriendlyByteBuf buf) {
            return new Entry(buf.readVarInt(), buf.readVarInt(), buf.readUtf(64), buf.readVarInt(),
                    buf.readList(b -> new BlockPos(b.readInt(), 0, b.readInt())));
        }
    }

    public static final StreamCodec<FriendlyByteBuf, RegionMapPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeResourceKey(p.dimension);
                buf.writeCollection(p.regions, Entry::write);
            },
            buf -> new RegionMapPayload(buf.readResourceKey(Registries.DIMENSION), buf.readList(Entry::read)));

    public static RegionMapPayload around(ServerLevel level, BlockPos pos) {
        return new RegionMapPayload(level.dimension(), Regions.around(level, pos, RegionMap.REACH).stream()
                .map(r -> new Entry(r.cellX(), r.cellZ(), Regions.name(level, r), r.danger(), Regions.outline(level, r))).toList());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, STREAM_CODEC, RegionMapPayload::handle);
    }

    private static void handle(RegionMapPayload payload, IPayloadContext context) {
        if (FMLEnvironment.dist.isClient() && ModList.get().isLoaded("journeymap")) {
            dev.bobquest.journal.compat.JourneyMapRegions.show(payload);
        }
    }
}
