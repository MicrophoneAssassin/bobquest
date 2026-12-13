package dev.bobquest.discovery;

import dev.bobquest.Bobquest;
import dev.bobquest.castle.CastleGoal;
import dev.bobquest.castle.CastleService;
import dev.bobquest.history.BobquestEvent;
import dev.bobquest.registry.ModAttachments;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Discovering places. Once a second each player is checked: standing inside a piece of a
 * structure in the {@code bobquest:discoverable} tag that they haven't found before shows its
 * name as a title card with a chime, and records it in their {@link DiscoveryData}.
 */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class Discovery {
    /** Structures that count as places. Our own generated structures will join this tag. */
    public static final TagKey<Structure> DISCOVERABLE = TagKey.create(Registries.STRUCTURE, Bobquest.id("discoverable"));
    private static final int CHECK_EVERY_TICKS = 20;

    private Discovery() {
    }

    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % CHECK_EVERY_TICKS == 0 && !player.isSpectator()) {
            check(player);
        }
    }

    public static DiscoveryData data(ServerPlayer player) {
        return player.getData(ModAttachments.DISCOVERY);
    }

    /** Discovers the place the player is standing in, if any. Returns true if it was new. */
    public static boolean check(ServerPlayer player) {
        StructureStart start = player.serverLevel().structureManager()
                .getStructureWithPieceAt(player.blockPosition(), (Holder<Structure> holder) -> holder.is(DISCOVERABLE));
        if (!start.isValid()) {
            return false;
        }
        ResourceLocation id = player.serverLevel().registryAccess().registryOrThrow(Registries.STRUCTURE).getKey(start.getStructure());
        if (id == null) {
            return false;
        }
        return discover(player, new Place(player.level().dimension(), id, start.getChunkPos().toLong()));
    }

    /** Records a place for the player and shows the title card the first time. Returns true if it was new. */
    public static boolean discover(ServerPlayer player, Place place) {
        if (!data(player).add(place)) {
            return false;
        }
        player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 50, 20));
        player.connection.send(new ClientboundSetSubtitleTextPacket(
                Component.translatable("bobquest.discovery.discovered").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC)));
        player.connection.send(new ClientboundSetTitleTextPacket(place.name().copy().withStyle(ChatFormatting.GOLD)));
        player.playNotifySound(SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.MASTER, 0.7f, 0.8f);
        dev.bobquest.journal.Journal.sync(player);
        if (!place.structure().equals(CastleService.PLACE)) {
            CastleService.record(player.server, CastleGoal.Type.DISCOVER, 1);
        }
        NeoForge.EVENT_BUS.post(new BobquestEvent.PlaceDiscovered(player, place));
        return true;
    }
}
