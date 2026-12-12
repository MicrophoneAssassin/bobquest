package dev.bobquest.network;

import java.util.UUID;

import dev.bobquest.Bobquest;
import dev.bobquest.party.PartyRole;
import dev.bobquest.party.PartyService;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client to server: a button pressed on the party screen. {@code target} is the other player
 * (invite, accept, decline, kick); {@code role} is used by ROLE. The server checks everything.
 */
public record PartyActionPayload(Action action, UUID target, int role) implements CustomPacketPayload {
    public static final Type<PartyActionPayload> TYPE = new Type<>(Bobquest.id("party_action"));
    private static final UUID NONE = new UUID(0, 0);

    public enum Action {
        INVITE, ACCEPT, DECLINE, LEAVE, KICK, ROLE
    }

    public static final StreamCodec<FriendlyByteBuf, PartyActionPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeEnum(p.action);
                UUIDUtil.STREAM_CODEC.encode(buf, p.target);
                buf.writeVarInt(p.role);
            },
            buf -> new PartyActionPayload(buf.readEnum(Action.class), UUIDUtil.STREAM_CODEC.decode(buf), buf.readVarInt()));

    public static PartyActionPayload on(Action action, UUID target) {
        return new PartyActionPayload(action, target, -1);
    }

    public static PartyActionPayload leave() {
        return new PartyActionPayload(Action.LEAVE, NONE, -1);
    }

    public static PartyActionPayload pick(PartyRole role) {
        return new PartyActionPayload(Action.ROLE, NONE, role.ordinal());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Registers the party payloads, pings included. */
    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToServer(TYPE, STREAM_CODEC, PartyActionPayload::handle);
        registrar.playToClient(PartyStatePayload.TYPE, PartyStatePayload.STREAM_CODEC,
                (state, context) -> PartyStatePayload.latest = state);
        registrar.playToClient(PartyPositionsPayload.TYPE, PartyPositionsPayload.STREAM_CODEC,
                (positions, context) -> PartyPositionsPayload.latest = positions);
        registrar.playToServer(PingActionPayload.TYPE, PingActionPayload.STREAM_CODEC, PingActionPayload::handle);
        registrar.playToClient(PingPayload.TYPE, PingPayload.STREAM_CODEC, (ping, context) -> ping.show());
    }

    private static void handle(PartyActionPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }
        switch (payload.action) {
            case INVITE -> {
                ServerPlayer to = player.server.getPlayerList().getPlayer(payload.target);
                if (to != null) {
                    PartyService.invite(player, to);
                }
            }
            case ACCEPT -> PartyService.accept(player, payload.target);
            case DECLINE -> PartyService.decline(player, payload.target);
            case LEAVE -> PartyService.leave(player);
            case KICK -> PartyService.kick(player, payload.target);
            case ROLE -> {
                if (payload.role >= 0 && payload.role < PartyRole.values().length) {
                    PartyService.setRole(player, PartyRole.values()[payload.role]);
                }
            }
        }
    }
}
