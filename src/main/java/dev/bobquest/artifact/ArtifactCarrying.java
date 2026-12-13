package dev.bobquest.artifact;

import java.util.Set;

import dev.bobquest.Bobquest;
import io.redspace.ironsspellbooks.api.events.SpellPreCastEvent;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The trip home with an artifact. Whoever carries one walks: no waystones, no spells that cross the
 * map, and no ender chest to send it ahead. On the ground it lasts forever, glows and can't be
 * destroyed, except by the void, and then it can be found again.
 */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class ArtifactCarrying {
    /** Iron's spells that take the caster far away, or somewhere an artifact could wait for them. */
    private static final Set<String> FAR_SPELLS = Set.of("irons_spellbooks:recall", "irons_spellbooks:portal", "irons_spellbooks:pocket_dimension");

    private ArtifactCarrying() {
    }

    public static boolean carries(Player player, Artifact artifact) {
        return player.getInventory().contains(stack -> Artifact.of(stack) == artifact);
    }

    /** Whether the player carries any artifact and so can't fast travel. Tells them if so. */
    public static boolean refuseTravel(Player player) {
        if (!player.getInventory().contains(stack -> Artifact.of(stack) != null)) {
            return false;
        }
        player.displayClientMessage(Component.translatable("bobquest.artifact.no_travel").withStyle(ChatFormatting.RED), true);
        return true;
    }

    @SubscribeEvent
    static void onCast(SpellPreCastEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && FAR_SPELLS.contains(event.getSpellId()) && refuseTravel(player)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onClose(PlayerContainerEvent.Close event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            emptyEnderChest(player);
        }
    }

    /** An ender chest would carry it across the world, so it comes straight back out. */
    public static void emptyEnderChest(ServerPlayer player) {
        Container chest = player.getEnderChestInventory();
        for (int slot = 0; slot < chest.getContainerSize(); slot++) {
            if (Artifact.of(chest.getItem(slot)) != null) {
                ItemStack stack = chest.removeItemNoUpdate(slot);
                player.displayClientMessage(Component.translatable("bobquest.artifact.no_ender_chest").withStyle(ChatFormatting.RED), true);
                player.getInventory().placeItemBackInInventory(stack);
            }
        }
    }

    @SubscribeEvent
    static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel() instanceof ServerLevel level && event.getEntity() instanceof ItemEntity item) {
            Artifact artifact = Artifact.of(item.getItem());
            if (artifact != null) {
                item.setUnlimitedLifetime();
                item.setInvulnerable(true);
                item.setGlowingTag(true);
                ArtifactHunt.get(level.getServer()).lies(artifact, level, item.blockPosition());
            }
        }
    }

    /** Picking an item up empties it first, so one that goes with an artifact still in it fell into the void or was removed. */
    @SubscribeEvent
    static void onLeave(EntityLeaveLevelEvent event) {
        if (event.getLevel() instanceof ServerLevel level && event.getEntity() instanceof ItemEntity item) {
            Artifact artifact = Artifact.of(item.getItem());
            Entity.RemovalReason reason = item.getRemovalReason();
            if (artifact != null && (reason == Entity.RemovalReason.DISCARDED || reason == Entity.RemovalReason.KILLED)) {
                MinecraftServer server = level.getServer();
                if (server.getPlayerList().getPlayers().stream().noneMatch(p -> carries(p, artifact))) {
                    ArtifactHunt.get(server).lose(server, artifact);
                }
            }
        }
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 20 == 5 && !server.getPlayerList().getPlayers().isEmpty()) {
            for (Artifact artifact : Artifact.values()) {
                ArtifactHunt.get(server).follow(server, artifact, 1);
            }
        }
    }
}
