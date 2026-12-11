package dev.bobquest.network;

import java.util.Map;
import java.util.UUID;

import dev.bobquest.Bobquest;
import dev.bobquest.town.CharterBlock;
import dev.bobquest.town.Town;
import dev.bobquest.town.TownLevel;
import dev.bobquest.town.TownService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ChestMenu;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client to server: a button on the charter screen. {@code text} is the new town name (RENAME)
 * or the player to nickname (NICK, with the nickname in {@code text2}). TRAVEL opens the
 * journal at this charter. The server checks the player stands by the charter and may do it.
 */
public record CharterActionPayload(BlockPos pos, Action action, String text, String text2, int arg) implements CustomPacketPayload {
    public static final Type<CharterActionPayload> TYPE = new Type<>(Bobquest.id("charter_action"));

    public enum Action {
        RENAME, DELIVER, CHEST, TRAVEL, NICK
    }

    public static final StreamCodec<FriendlyByteBuf, CharterActionPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeBlockPos(p.pos);
                buf.writeEnum(p.action);
                buf.writeUtf(p.text, 64);
                buf.writeUtf(p.text2, 64);
                buf.writeVarInt(p.arg);
            },
            buf -> new CharterActionPayload(buf.readBlockPos(), buf.readEnum(Action.class), buf.readUtf(64), buf.readUtf(64), buf.readVarInt()));

    public static CharterActionPayload of(BlockPos pos, Action action) {
        return new CharterActionPayload(pos, action, "", "", 0);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Registers the charter and nickname payloads. */
    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToServer(TYPE, STREAM_CODEC, CharterActionPayload::handle);
        registrar.playToClient(CharterStatePayload.TYPE, CharterStatePayload.STREAM_CODEC, CharterStatePayload::handle);
        registrar.playToClient(NicknamePayload.TYPE, NicknamePayload.STREAM_CODEC, NicknamePayload::handle);
    }

    private static void handle(CharterActionPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)
                || player.distanceToSqr(payload.pos.getCenter()) > TownService.USE_RANGE * TownService.USE_RANGE) {
            return;
        }
        Town town = TownService.towns(player.server).byCharter(player.level().dimension(), payload.pos);
        if (town == null || !(player.level().getBlockState(payload.pos).getBlock() instanceof CharterBlock)) {
            return;
        }
        switch (payload.action) {
            case RENAME -> TownService.rename(player, town, payload.text);
            case DELIVER -> {
                int taken = TownService.deliver(player, town);
                if (taken == 0) {
                    player.displayClientMessage(Component.translatable("bobquest.town.nothing_to_deliver").withStyle(ChatFormatting.GRAY), true);
                }
            }
            case CHEST -> {
                if (town.has(TownLevel.CHEST)) {
                    player.openMenu(new SimpleMenuProvider((id, inventory, p) -> ChestMenu.threeRows(id, inventory, town.chest()),
                            Component.translatable("bobquest.town.chest", town.name())));
                    return;
                }
            }
            case TRAVEL -> {
                // Town travel is the journal's: at a level 3 charter it opens on the travel tab.
                if (town.has(TownLevel.WAYPOINT)) {
                    dev.bobquest.journal.Travel.visit(player);
                    dev.bobquest.journal.Journal.open(player);
                    return;
                }
            }
            case NICK -> {
                UUID target = findPlayer(player, town, payload.text);
                if (target == null) {
                    player.displayClientMessage(Component.translatable("bobquest.town.no_such_player", payload.text).withStyle(ChatFormatting.RED), true);
                } else {
                    TownService.setNickname(player, town, target, nameOf(player, town, target, payload.text), payload.text2);
                }
            }
        }
        PacketDistributor.sendToPlayer(player, CharterStatePayload.of(player, town, CharterStatePayload.REFRESH));
    }

    /** An online player by name, or someone the town already nicknamed (so offline players can lose theirs). */
    private static UUID findPlayer(ServerPlayer player, Town town, String name) {
        ServerPlayer online = player.server.getPlayerList().getPlayerByName(name.trim());
        if (online != null) {
            return online.getUUID();
        }
        for (Map.Entry<UUID, String> e : town.nicknames().entrySet()) {
            if (town.nicknamedName(e.getKey()).equalsIgnoreCase(name.trim())) {
                return e.getKey();
            }
        }
        return null;
    }

    private static String nameOf(ServerPlayer player, Town town, UUID id, String typed) {
        ServerPlayer online = player.server.getPlayerList().getPlayer(id);
        return online != null ? online.getGameProfile().getName() : town.nicknamedName(id);
    }
}
