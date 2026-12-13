package dev.bobquest.network;

import dev.bobquest.Bobquest;
import dev.bobquest.journal.Journal;
import dev.bobquest.journal.Travel;
import dev.bobquest.journal.TravelPoint;
import dev.bobquest.journal.Waystones;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client to server: the journal key or a journal button. OPEN asks for the journal; TRAVEL goes
 * to the point {@code text} names from the one the player stands at; RENAME renames the waystone
 * the player stands at to {@code text}. The server works out which point the player is at.
 */
public record JournalActionPayload(Action action, String text) implements CustomPacketPayload {
    public static final Type<JournalActionPayload> TYPE = new Type<>(Bobquest.id("journal_action"));

    public enum Action {
        OPEN, TRAVEL, RENAME
    }

    public static final StreamCodec<FriendlyByteBuf, JournalActionPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeEnum(p.action);
                buf.writeUtf(p.text, 64);
            },
            buf -> new JournalActionPayload(buf.readEnum(Action.class), buf.readUtf(64)));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Registers the journal payloads. */
    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToServer(TYPE, STREAM_CODEC, JournalActionPayload::handle);
        registrar.playToClient(JournalStatePayload.TYPE, JournalStatePayload.STREAM_CODEC, JournalStatePayload::handle);
        registrar.playToServer(JournalEditPayload.TYPE, JournalEditPayload.STREAM_CODEC, JournalEditPayload::handle);
        registrar.playToClient(JournalPagesPayload.TYPE, JournalPagesPayload.STREAM_CODEC, JournalPagesPayload::handle);
    }

    private static void handle(JournalActionPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }
        switch (payload.action) {
            case OPEN -> Journal.open(player);
            case TRAVEL -> {
                if (!Travel.travel(player, payload.text)) {
                    Journal.sync(player);
                }
            }
            case RENAME -> {
                TravelPoint at = Travel.near(player, Travel.USE_RANGE);
                Waystones.Waystone w = at == null ? null : Travel.waystones(player.server).at(at.dimension(), at.pos());
                if (w == null || at.kind() == TravelPoint.Kind.TOWN || !Travel.rename(player, w, payload.text)) {
                    Journal.sync(player);
                }
            }
        }
    }
}
