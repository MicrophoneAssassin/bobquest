package dev.bobquest.network;

import java.util.List;
import java.util.UUID;

import dev.bobquest.Bobquest;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server to client: where the player's other online party members are, for the party compass. Sent
 * twice a second, since clients only know about players near them.
 */
public record PartyPositionsPayload(List<Spot> spots) implements CustomPacketPayload {
    public static final Type<PartyPositionsPayload> TYPE = new Type<>(Bobquest.id("party_positions"));

    public record Spot(UUID id, GlobalPos pos) {
        static final StreamCodec<ByteBuf, Spot> STREAM_CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Spot::id, GlobalPos.STREAM_CODEC, Spot::pos, Spot::new);
    }

    public static final StreamCodec<ByteBuf, PartyPositionsPayload> STREAM_CODEC =
            Spot.STREAM_CODEC.apply(ByteBufCodecs.list()).map(PartyPositionsPayload::new, PartyPositionsPayload::spots);

    public static final PartyPositionsPayload EMPTY = new PartyPositionsPayload(List.of());

    /** The newest positions this client received. Only set on the client. */
    public static volatile PartyPositionsPayload latest = EMPTY;

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
