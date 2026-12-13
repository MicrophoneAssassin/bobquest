package dev.bobquest.artifact;

import java.util.List;

import dev.bobquest.Bobquest;
import dev.bobquest.castle.Castle;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * What the artifacts on their pedestals do for every player, wherever they are. Neutral until each is
 * there. Four of them are transient attribute modifiers, checked often enough that they also come
 * back after respawning.
 */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class ArtifactPerks {
    /** Bandit King's Crown: coins from mobs are multiplied by this. */
    public static final double MOB_COINS = 1.5;
    /** Wayfarer's Boot: how much faster everyone walks on {@link #PATHS}. */
    public static final double PATH_SPEED = 0.2;
    /** The blocks that count as a path. */
    public static final TagKey<Block> PATHS = TagKey.create(Registries.BLOCK, Bobquest.id("paths"));
    /** Ticks between checks; short, so that the boot answers soon after stepping on a path. */
    private static final int INTERVAL = 5;

    private record Perk(Artifact artifact, Holder<Attribute> attribute, double amount, Operation operation) {
        ResourceLocation id() {
            return Bobquest.id("artifact." + artifact.id());
        }
    }

    private static final List<Perk> PERKS = List.of(
            // One more oxygen bonus is twice the breath, like Respiration I.
            new Perk(Artifact.DROWNED_BELL, Attributes.OXYGEN_BONUS, 1.0, Operation.ADD_VALUE),
            new Perk(Artifact.WAYFARERS_BOOT, Attributes.MOVEMENT_SPEED, PATH_SPEED, Operation.ADD_MULTIPLIED_BASE),
            // Multiplied last, so that these halve whatever armor and perks leave over and never reach zero.
            new Perk(Artifact.CINDER_HEART, Attributes.BURNING_TIME, -0.5, Operation.ADD_MULTIPLIED_TOTAL),
            new Perk(Artifact.HOLLOW_STAR, Attributes.FALL_DAMAGE_MULTIPLIER, -0.5, Operation.ADD_MULTIPLIED_TOTAL));

    private ArtifactPerks() {
    }

    private static boolean has(MinecraftServer server, Artifact artifact) {
        return server != null && Castle.get(server).has(artifact);
    }

    public static double mobCoins(MinecraftServer server) {
        return has(server, Artifact.BANDIT_KINGS_CROWN) ? MOB_COINS : 1.0;
    }

    /** Gravekeeper's Lantern: shrine blessings outlast death. */
    public static boolean keepsBlessings(MinecraftServer server) {
        return has(server, Artifact.GRAVEKEEPERS_LANTERN);
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % INTERVAL == 0) {
            event.getServer().getPlayerList().getPlayers().forEach(ArtifactPerks::refresh);
        }
    }

    /** Puts the player's modifiers in line with the statues that stand. */
    public static void refresh(ServerPlayer player) {
        for (Perk perk : PERKS) {
            AttributeInstance instance = player.getAttribute(perk.attribute);
            if (instance == null) {
                continue;
            }
            boolean has = instance.hasModifier(perk.id());
            boolean wanted = has(player.server, perk.artifact) && (perk.artifact != Artifact.WAYFARERS_BOOT || onPath(player, has));
            if (wanted && !has) {
                instance.addTransientModifier(new AttributeModifier(perk.id(), perk.amount, perk.operation));
            } else if (!wanted && has) {
                instance.removeModifier(perk.id());
            }
        }
    }

    /** In the air it stays as it was, so jumping along a road doesn't slow anyone down. */
    private static boolean onPath(ServerPlayer player, boolean before) {
        return player.onGround() ? player.getBlockStateOn().is(PATHS) : before;
    }
}
