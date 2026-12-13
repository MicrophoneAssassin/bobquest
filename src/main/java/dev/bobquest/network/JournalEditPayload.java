package dev.bobquest.network;

import dev.bobquest.Bobquest;
import dev.bobquest.journal.Pages;
import dev.bobquest.journal.PagesData;
import dev.bobquest.journal.PinColor;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client to server: a change to the player's own pins and notes. {@code id} is the pin or note (0 for
 * a new one), {@code text} its name or text, and {@code color} only matters for pins. A new pin goes
 * where the server says the player is.
 */
public record JournalEditPayload(Action action, int id, String text, PinColor color) implements CustomPacketPayload {
    public static final Type<JournalEditPayload> TYPE = new Type<>(Bobquest.id("journal_edit"));

    public enum Action {
        SAVE_PIN, REMOVE_PIN, SAVE_NOTE, REMOVE_NOTE
    }

    public static final StreamCodec<FriendlyByteBuf, JournalEditPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeEnum(p.action);
                buf.writeVarInt(p.id);
                buf.writeUtf(p.text, PagesData.MAX_NOTE);
                buf.writeEnum(p.color);
            },
            buf -> new JournalEditPayload(buf.readEnum(Action.class), buf.readVarInt(), buf.readUtf(PagesData.MAX_NOTE), buf.readEnum(PinColor.class)));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(JournalEditPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }
        switch (payload.action) {
            case SAVE_PIN -> {
                if (payload.id == 0) {
                    Pages.addPin(player, payload.text, payload.color);
                } else {
                    Pages.editPin(player, payload.id, payload.text, payload.color);
                }
            }
            case REMOVE_PIN -> Pages.removePin(player, payload.id);
            case SAVE_NOTE -> Pages.saveNote(player, payload.id, payload.text);
            case REMOVE_NOTE -> Pages.removeNote(player, payload.id);
        }
    }
}
