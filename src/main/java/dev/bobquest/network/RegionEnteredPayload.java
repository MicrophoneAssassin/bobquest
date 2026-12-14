package dev.bobquest.network;

import org.jetbrains.annotations.Nullable;

import dev.bobquest.Bobquest;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Server to client: the player joined in or walked into this region. The client decides when to show it,
 * since the server can't tell when the loading screen is gone.
 */
public record RegionEnteredPayload(String name, int danger) implements CustomPacketPayload {
    public static final Type<RegionEnteredPayload> TYPE = new Type<>(Bobquest.id("region_entered"));

    public static final StreamCodec<ByteBuf, RegionEnteredPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(64), RegionEnteredPayload::name, ByteBufCodecs.VAR_INT, RegionEnteredPayload::danger,
            RegionEnteredPayload::new);

    /** The region this client still has to show, or null. Only set on the client. */
    @Nullable
    public static volatile RegionEnteredPayload latest;

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, STREAM_CODEC, (payload, context) -> latest = payload);
    }
}
