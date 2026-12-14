package dev.bobquest.network;

import dev.bobquest.Bobquest;
import dev.bobquest.bounty.Bounties;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client to server: a button for the job with this id. TAKE and TURN_IN need the player to be at
 * the board; ABANDON works anywhere, from the journal, and ignores {@code board}.
 */
public record BountyActionPayload(Action action, BlockPos board, String job) implements CustomPacketPayload {
    public static final Type<BountyActionPayload> TYPE = new Type<>(Bobquest.id("bounty_action"));

    public enum Action {
        TAKE, TURN_IN, ABANDON
    }

    public static final StreamCodec<FriendlyByteBuf, BountyActionPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeEnum(p.action);
                buf.writeBlockPos(p.board);
                buf.writeUtf(p.job);
            },
            buf -> new BountyActionPayload(buf.readEnum(Action.class), buf.readBlockPos(), buf.readUtf()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Registers the bounty payloads. */
    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToServer(TYPE, STREAM_CODEC, BountyActionPayload::handle);
        registrar.playToClient(BountyStatePayload.TYPE, BountyStatePayload.STREAM_CODEC, BountyStatePayload::handle);
    }

    private static void handle(BountyActionPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player) || player.isSpectator()) {
            return;
        }
        if (payload.action == Action.ABANDON) {
            Bounties.abandon(player, payload.job);
            Bounties.sync(player);
            return;
        }
        if (!player.isAlive() || !Bounties.atBoard(player, payload.board)) {
            return;
        }
        if (payload.action == Action.TAKE) {
            Bounties.take(player, payload.board, payload.job);
        } else {
            Bounties.turnIn(player, payload.job);
        }
        Bounties.showBoard(player, payload.board, false);
    }
}
