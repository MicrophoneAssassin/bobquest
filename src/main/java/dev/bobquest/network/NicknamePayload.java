package dev.bobquest.network;

import java.util.UUID;

import dev.bobquest.Bobquest;
import dev.bobquest.town.Nicknames;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server to client: the nickname a player shows now; empty means their own name again. */
public record NicknamePayload(UUID player, String nickname) implements CustomPacketPayload {
    public static final Type<NicknamePayload> TYPE = new Type<>(Bobquest.id("nickname"));

    public static final StreamCodec<FriendlyByteBuf, NicknamePayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                UUIDUtil.STREAM_CODEC.encode(buf, p.player);
                buf.writeUtf(p.nickname, 64);
            },
            buf -> new NicknamePayload(UUIDUtil.STREAM_CODEC.decode(buf), buf.readUtf(64)));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(NicknamePayload payload, IPayloadContext context) {
        if (payload.nickname.isEmpty()) {
            Nicknames.CLIENT.remove(payload.player);
        } else {
            Nicknames.CLIENT.put(payload.player, payload.nickname);
        }
        Player shown = context.player().level().getPlayerByUUID(payload.player);
        if (shown != null) {
            shown.refreshDisplayName();
        }
    }
}
