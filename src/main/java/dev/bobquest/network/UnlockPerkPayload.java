package dev.bobquest.network;

import dev.bobquest.Bobquest;
import dev.bobquest.perk.Perk;
import dev.bobquest.perk.Perks;
import dev.bobquest.skill.SkillService;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Sent by the perk tree screen when a player confirms a perk. The server checks everything again. */
public record UnlockPerkPayload(String perkId) implements CustomPacketPayload {
    public static final Type<UnlockPerkPayload> TYPE = new Type<>(Bobquest.id("unlock_perk"));
    public static final StreamCodec<ByteBuf, UnlockPerkPayload> STREAM_CODEC =
            ByteBufCodecs.stringUtf8(64).map(UnlockPerkPayload::new, UnlockPerkPayload::perkId);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(TYPE, STREAM_CODEC, UnlockPerkPayload::handle);
    }

    private static void handle(UnlockPerkPayload payload, IPayloadContext context) {
        Perk perk = Perks.byId(payload.perkId());
        if (perk != null && context.player() instanceof ServerPlayer player) {
            SkillService.unlockPerk(player, perk);
        }
    }
}
