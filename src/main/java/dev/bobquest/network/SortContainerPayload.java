package dev.bobquest.network;

import dev.bobquest.Bobquest;
import dev.bobquest.inventory.ContainerSort;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Sent by the sort button on a chest screen. The server sorts only the menu the player has open. */
public record SortContainerPayload(int containerId) implements CustomPacketPayload {
    public static final Type<SortContainerPayload> TYPE = new Type<>(Bobquest.id("sort_container"));
    public static final StreamCodec<ByteBuf, SortContainerPayload> STREAM_CODEC =
            ByteBufCodecs.VAR_INT.map(SortContainerPayload::new, SortContainerPayload::containerId);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(TYPE, STREAM_CODEC, SortContainerPayload::handle);
    }

    private static void handle(SortContainerPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            ContainerSort.sortOpen(player, payload.containerId());
        }
    }
}
