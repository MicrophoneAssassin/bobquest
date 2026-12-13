package dev.bobquest.region;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import dev.bobquest.Bobquest;
import dev.bobquest.network.RegionMapPayload;
import dev.bobquest.town.TownService;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Sends players the regions around them for map mods, since borders and names come from the world's seed,
 * which clients don't know. They get them on joining, in another dimension, and after moving on a good way.
 */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class RegionMap {
    private static final int CHECK_EVERY_TICKS = 20;
    /** How many squares of {@link Regions#SIZE} blocks to send in each direction. */
    public static final int REACH = 5;
    /** Send again once a player is this many squares from where they last got them. */
    private static final int MOVED = 2;

    private record Sent(ResourceKey<Level> dimension, BlockPos pos) {
    }

    private static final Map<UUID, Sent> LAST = new HashMap<>();

    private RegionMap() {
    }

    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % CHECK_EVERY_TICKS != 15 || !TownService.canSend(player)) {
            return;
        }
        Sent last = LAST.get(player.getUUID());
        BlockPos pos = player.blockPosition();
        if (last != null && last.dimension() == player.level().dimension() && Math.abs(last.pos().getX() - pos.getX()) < MOVED * Regions.SIZE
                && Math.abs(last.pos().getZ() - pos.getZ()) < MOVED * Regions.SIZE) {
            return;
        }
        LAST.put(player.getUUID(), new Sent(player.level().dimension(), pos));
        RegionMapPayload payload = RegionMapPayload.around(player.serverLevel(), pos);
        if (!payload.regions().isEmpty()) {
            PacketDistributor.sendToPlayer(player, payload);
        }
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        LAST.remove(event.getEntity().getUUID());
    }
}
