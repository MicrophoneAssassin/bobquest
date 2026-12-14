package dev.bobquest.region;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import dev.bobquest.Bobquest;
import dev.bobquest.network.RegionEnteredPayload;
import dev.bobquest.town.TownService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Tells players the name and danger of the region they walk into, and of the one they join in. {@code client/RegionBanner} shows it. */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class RegionBorders {
    private static final int CHECK_EVERY_TICKS = 20;
    /** A new region's center must be this much closer than the old one's, so walking along a border isn't a string of messages. */
    private static final int CLEARLY_CLOSER = 24;

    /** The region each online player was last told about. */
    private static final Map<UUID, Region> LAST = new HashMap<>();

    private RegionBorders() {
    }

    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % CHECK_EVERY_TICKS != 5 || player.isSpectator()) {
            return;
        }
        RegionEnteredPayload entered = entered(player, player.blockPosition());
        if (entered != null && TownService.canSend(player)) {
            PacketDistributor.sendToPlayer(player, entered);
        }
    }

    /** What to tell a player who is now at {@code pos}, or null if they already know. Remembers that they were told. */
    @Nullable
    public static RegionEnteredPayload entered(ServerPlayer player, BlockPos pos) {
        Region now = Regions.at(player.serverLevel(), pos);
        if (now == null) {
            LAST.remove(player.getUUID());
        } else if (crossed(LAST.get(player.getUUID()), now, pos)) {
            LAST.put(player.getUUID(), now);
            return new RegionEnteredPayload(Regions.name(player.serverLevel(), now), now.danger());
        }
        return null;
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        LAST.remove(event.getEntity().getUUID());
    }

    /** Whether someone at {@code pos} has really left the region they were last told about (null for none) for this one. */
    public static boolean crossed(Region last, Region now, BlockPos pos) {
        return last == null || last.dimension() != now.dimension() || last.distance(pos) - now.distance(pos) > CLEARLY_CLOSER;
    }

    /** A danger level as text, colored from calm to deadly. */
    public static MutableComponent danger(int danger) {
        return Component.translatable("bobquest.region.danger", danger).withStyle(color(danger));
    }

    public static ChatFormatting color(int danger) {
        return switch (danger) {
            case 1 -> ChatFormatting.GREEN;
            case 2 -> ChatFormatting.YELLOW;
            case 3 -> ChatFormatting.RED;
            default -> ChatFormatting.DARK_RED;
        };
    }
}
