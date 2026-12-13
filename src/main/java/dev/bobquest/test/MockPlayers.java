package dev.bobquest.test;

import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import com.mojang.authlib.GameProfile;

import dev.bobquest.Bobquest;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.neoforged.neoforge.network.registration.ChannelAttributes;
import net.neoforged.neoforge.network.registration.NetworkPayloadSetup;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

/**
 * Stand-in players, like {@link GameTestHelper#makeMockServerPlayerInLevel}, which can't be used any more: Iron's Spells
 * sends packets to everyone who logs in without asking whether they can take them, and that throws for a stand-in. These
 * take other mods' packets and drop them. They still can't take Bobquest's or NeoForge's own, which is how Bobquest
 * tells them from real players (nobody puts them in the shared party, for one).
 */
public final class MockPlayers {
    private MockPlayers() {
    }

    public static ServerPlayer join(GameTestHelper helper) {
        return join(helper, true);
    }

    /** {@code creative} is what {@code isCreative()} answers. Iron's goes by it: casting is free when it's true. */
    @SuppressWarnings("UnstableApiUsage")
    public static ServerPlayer join(GameTestHelper helper, boolean creative) {
        var server = helper.getLevel().getServer();
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "test-mock-player"), false);
        ServerPlayer player = new ServerPlayer(server, helper.getLevel(), cookie.gameProfile(), cookie.clientInformation()) {
            @Override
            public boolean isSpectator() {
                return false;
            }

            @Override
            public boolean isCreative() {
                return creative;
            }
        };
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        NetworkRegistry.configureMockConnection(connection);
        ChannelAttributes.setPayloadSetup(connection, withoutOurs(ChannelAttributes.getPayloadSetup(connection)));
        server.getPlayerList().placeNewPlayer(connection, player, cookie);
        return player;
    }

    private static NetworkPayloadSetup withoutOurs(NetworkPayloadSetup all) {
        return new NetworkPayloadSetup(all.channels().entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey,
                protocol -> protocol.getValue().entrySet().stream().filter(channel -> !ours(channel.getKey()))
                        .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue)))));
    }

    private static boolean ours(ResourceLocation channel) {
        return channel.getNamespace().equals(Bobquest.MODID) || channel.getNamespace().equals("neoforge");
    }
}
