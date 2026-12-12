package dev.bobquest.network;

import dev.bobquest.Bobquest;
import dev.bobquest.party.Pings;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client to server: the player pinged what they're looking at. {@code entity} is the entity's id, or
 * {@link #NO_ENTITY} for a ping on {@code block}, at {@code pos}. The server checks everything.
 */
public record PingActionPayload(int entity, BlockPos block, Vec3 pos) implements CustomPacketPayload {
    public static final Type<PingActionPayload> TYPE = new Type<>(Bobquest.id("ping_action"));
    public static final int NO_ENTITY = -1;

    public static final StreamCodec<FriendlyByteBuf, PingActionPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeVarInt(p.entity);
                buf.writeBlockPos(p.block);
                buf.writeVec3(p.pos);
            },
            buf -> new PingActionPayload(buf.readVarInt(), buf.readBlockPos(), buf.readVec3()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(PingActionPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            Pings.send(player, payload);
        }
    }
}
