package dev.bobquest.party;

import java.util.ArrayList;
import java.util.List;

import dev.bobquest.Bobquest;
import dev.bobquest.network.PartyPositionsPayload;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** The party compass's server side and its angles; {@code client/PartyCompassOverlay} draws it. */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class PartyCompass {
    /** Ticks between position updates. */
    private static final int INTERVAL = 10;

    private PartyCompass() {
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % INTERVAL != 0) {
            return;
        }
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            // Sent with nobody to show too, so a member who starts spectating disappears.
            if (!PartyService.others(player).isEmpty() && player.connection.hasChannel(PartyPositionsPayload.TYPE)) {
                PacketDistributor.sendToPlayer(player, new PartyPositionsPayload(spots(player)));
            }
        }
    }

    /** Where the player's online party members are, in any dimension, leaving out spectators. */
    public static List<PartyPositionsPayload.Spot> spots(ServerPlayer player) {
        List<PartyPositionsPayload.Spot> out = new ArrayList<>();
        for (ServerPlayer other : PartyService.others(player)) {
            if (!other.isSpectator()) {
                out.add(new PartyPositionsPayload.Spot(other.getUUID(), GlobalPos.of(other.level().dimension(), other.blockPosition())));
            }
        }
        return out;
    }

    /** The yaw a player has to face to look along a vector: 0 is south (positive z), 90 west, as in vanilla. */
    public static float bearing(double dx, double dz) {
        return (float) Math.toDegrees(Math.atan2(-dx, dz));
    }

    /** How far to turn from one yaw to another, from -180 (left) to 180 (right). */
    public static float turn(float yaw, float bearing) {
        return Mth.wrapDegrees(bearing - yaw);
    }
}
