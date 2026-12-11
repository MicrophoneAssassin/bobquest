package dev.bobquest.network;

import dev.bobquest.Bobquest;
import dev.bobquest.castle.CastleDecor;
import dev.bobquest.castle.CastleService;
import dev.bobquest.castle.CastleWing;
import net.minecraft.ChatFormatting;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client to server: a button on the steward's screen. DELIVER hands in what the wing with ordinal
 * {@code target} needs; FURNISH sets the furniture slot with ordinal {@code target} to
 * {@code option}. The server checks the player stands by the steward's table.
 */
public record CastleActionPayload(Action action, int target, int option) implements CustomPacketPayload {
    public static final Type<CastleActionPayload> TYPE = new Type<>(Bobquest.id("castle_action"));

    public enum Action {
        DELIVER, FURNISH
    }

    public static final StreamCodec<FriendlyByteBuf, CastleActionPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeEnum(p.action);
                buf.writeVarInt(p.target);
                buf.writeVarInt(p.option);
            },
            buf -> new CastleActionPayload(buf.readEnum(Action.class), buf.readVarInt(), buf.readVarInt()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Registers the castle payloads. */
    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToServer(TYPE, STREAM_CODEC, CastleActionPayload::handle);
        registrar.playToClient(CastleStatePayload.TYPE, CastleStatePayload.STREAM_CODEC, CastleStatePayload::handle);
    }

    private static void handle(CastleActionPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player) || player.isSpectator() || !CastleService.atSteward(player)) {
            return;
        }
        switch (payload.action) {
            case DELIVER -> {
                if (payload.target >= 0 && payload.target < CastleWing.values().length
                        && CastleService.deliver(player, CastleWing.values()[payload.target]) == 0) {
                    player.displayClientMessage(Component.translatable("bobquest.town.nothing_to_deliver").withStyle(ChatFormatting.GRAY), true);
                }
            }
            case FURNISH -> {
                if (payload.target >= 0 && payload.target < CastleDecor.values().length) {
                    CastleService.furnish(player, CastleDecor.values()[payload.target], payload.option);
                }
            }
        }
    }
}
