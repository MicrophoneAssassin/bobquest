package dev.bobquest.network;

import java.util.List;

import dev.bobquest.Bobquest;
import dev.bobquest.journal.Pages;
import dev.bobquest.journal.PagesData;
import dev.bobquest.journal.PinColor;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server to client: the player's own pins and notes. Apart from {@link JournalStatePayload} because
 * that one is sent again whenever anyone's travel points change, and notes can be long.
 */
public record JournalPagesPayload(List<PagesData.Pin> pins, List<PagesData.Note> notes) implements CustomPacketPayload {
    public static final Type<JournalPagesPayload> TYPE = new Type<>(Bobquest.id("journal_pages"));

    /** The newest pages this client received. Only set on the client. */
    public static volatile JournalPagesPayload latest = new JournalPagesPayload(List.of(), List.of());

    public static final StreamCodec<FriendlyByteBuf, JournalPagesPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeCollection(p.pins, (b, pin) -> {
                    b.writeVarInt(pin.id());
                    b.writeUtf(pin.name(), PagesData.MAX_PIN_NAME);
                    b.writeEnum(pin.color());
                    b.writeResourceKey(pin.dimension());
                    b.writeBlockPos(pin.pos());
                });
                buf.writeCollection(p.notes, (b, note) -> {
                    b.writeVarInt(note.id());
                    b.writeUtf(note.text(), PagesData.MAX_NOTE);
                });
            },
            buf -> new JournalPagesPayload(
                    buf.readList(b -> new PagesData.Pin(b.readVarInt(), b.readUtf(PagesData.MAX_PIN_NAME), b.readEnum(PinColor.class),
                            b.readResourceKey(Registries.DIMENSION), b.readBlockPos())),
                    buf.readList(b -> new PagesData.Note(b.readVarInt(), b.readUtf(PagesData.MAX_NOTE)))));

    public static JournalPagesPayload of(ServerPlayer player) {
        PagesData data = Pages.data(player);
        return new JournalPagesPayload(List.copyOf(data.pins()), List.copyOf(data.notes()));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(JournalPagesPayload pages, IPayloadContext context) {
        latest = pages;
        if (FMLEnvironment.dist.isClient()) {
            dev.bobquest.client.JournalScreen.pagesReceived();
        }
    }
}
