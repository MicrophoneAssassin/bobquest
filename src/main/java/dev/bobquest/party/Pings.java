package dev.bobquest.party;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import dev.bobquest.Bobquest;
import dev.bobquest.network.PingActionPayload;
import dev.bobquest.network.PingPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.InfestedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Pings: a player marks what they're looking at, and party members nearby see it. The client finds
 * the target ({@code client/PingMarkers}, which also draws pings); this checks, names and shares it.
 */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class Pings {
    /** How far away a target can be, and how near party members must be to get the ping, in blocks. */
    public static final double RANGE = 256;
    /** Allowance for the player or target moving before the ping arrives. */
    private static final double SLACK = 16;
    /** Ticks between one player's pings. */
    private static final int COOLDOWN = 10;

    /** The server tick of each online player's last ping. */
    private static final Map<UUID, Integer> LAST = new HashMap<>();

    private Pings() {
    }

    /** Checks a ping and shows it to the player and party members nearby. */
    public static void send(ServerPlayer player, PingActionPayload action) {
        PingPayload ping = ping(player, action);
        if (ping == null) {
            return;
        }
        for (ServerPlayer to : receivers(player)) {
            if (to.connection.hasChannel(PingPayload.TYPE)) {
                PacketDistributor.sendToPlayer(to, ping);
                to.playNotifySound(SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 0.7f, ping.hostile() ? 0.7f : 1.4f);
            }
        }
    }

    /** The player and the party members near enough to get their pings. */
    public static List<ServerPlayer> receivers(ServerPlayer player) {
        List<ServerPlayer> out = new ArrayList<>(PartyService.near(player, RANGE));
        out.add(player);
        return out;
    }

    /** The ping to show for what a player's client asked for, or null if it isn't allowed. */
    public static PingPayload ping(ServerPlayer player, PingActionPayload action) {
        if (!player.isAlive() || player.isSpectator()) {
            return null;
        }
        if (PartyService.party(player) == null) {
            player.displayClientMessage(Component.translatable("bobquest.party.not_in").withStyle(ChatFormatting.RED), true);
            return null;
        }
        int now = player.server.getTickCount();
        Integer last = LAST.get(player.getUUID());
        if (last != null && now - last < COOLDOWN) {
            return null;
        }
        PingPayload ping = action.entity() == PingActionPayload.NO_ENTITY ? block(player, action) : entity(player, action.entity());
        if (ping != null) {
            LAST.put(player.getUUID(), now);
        }
        return ping;
    }

    private static PingPayload block(ServerPlayer player, PingActionPayload action) {
        Vec3 pos = action.pos();
        // Written so that a position that isn't a number fails too. The loaded check keeps clients from loading chunks.
        if (!(pos.distanceTo(player.getEyePosition()) <= RANGE + SLACK) || !(pos.distanceTo(action.block().getCenter()) <= 2)
                || !player.level().isLoaded(action.block())) {
            return null;
        }
        BlockState state = player.level().getBlockState(action.block());
        if (state.isAir()) {
            return null;
        }
        // Don't give away silverfish.
        Block block = state.getBlock() instanceof InfestedBlock infested ? infested.getHostBlock() : state.getBlock();
        return new PingPayload(player.getUUID(), player.level().dimension(), pos, PingActionPayload.NO_ENTITY, block.getName(), false);
    }

    private static PingPayload entity(ServerPlayer player, int id) {
        Entity entity = player.level().getEntity(id);
        if (entity == null || entity == player || !entity.isAlive() || entity.isSpectator() || entity.isInvisibleTo(player)
                || entity.distanceTo(player) > RANGE + SLACK) {
            return null;
        }
        return new PingPayload(player.getUUID(), player.level().dimension(), entity.position().add(0, entity.getBbHeight(), 0), id,
                label(entity), entity instanceof Enemy);
    }

    private static Component label(Entity entity) {
        if (entity instanceof ItemEntity item) {
            ItemStack stack = item.getItem();
            return stack.getCount() == 1 ? stack.getHoverName()
                    : Component.translatable("bobquest.ping.items", stack.getHoverName(), stack.getCount());
        }
        return entity.getDisplayName();
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        LAST.remove(event.getEntity().getUUID());
    }
}
