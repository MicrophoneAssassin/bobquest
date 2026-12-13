package dev.bobquest.artifact;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import dev.bobquest.Bobquest;
import dev.bobquest.discovery.Place;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.monster.ElderGuardian;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * The artifacts that lie in ordinary chests: the first unopened loot chest anyone opens in a likely
 * place is the server's search there, and whoever opens it gets the artifact. Monuments have no
 * chests, so there it's the first elder guardian killed. Which structures are likely is the tag
 * {@code bobquest:artifact/<id>}. The crown and the lantern are found elsewhere (see {@link ArtifactHunt}).
 */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class ArtifactPlaces {
    private static final List<Artifact> IN_CHESTS = List.of(Artifact.DROWNED_BELL, Artifact.WAYFARERS_BOOT,
            Artifact.CINDER_HEART, Artifact.HOLLOW_STAR);
    /** The Wayfarer's Boot lies in a far tower: at least this many blocks from the world's spawn. */
    public static final int FAR = 1000;

    /** A likely place and what it may hold. */
    public record Likely(Artifact artifact, Place place) {
    }

    private record Click(Likely likely, long time) {
    }

    private static final Map<UUID, Click> CLICKS = new HashMap<>();

    private ArtifactPlaces() {
    }

    private static TagKey<Structure> tag(Artifact artifact) {
        return TagKey.create(Registries.STRUCTURE, Bobquest.id("artifact/" + artifact.id()));
    }

    /**
     * The likely place at this spot, or null. Height doesn't matter: ocean ruins settle on the sea
     * floor only once they're placed, so their saved bounds can be too high.
     */
    public static Likely at(ServerLevel level, BlockPos pos) {
        var structures = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        for (Artifact artifact : IN_CHESTS) {
            if (artifact == Artifact.WAYFARERS_BOOT && !isFar(level, pos)) {
                continue;
            }
            TagKey<Structure> tag = tag(artifact);
            for (StructureStart start : level.structureManager().startsForStructure(new ChunkPos(pos),
                    structure -> structures.wrapAsHolder(structure).is(tag))) {
                if (start.isValid() && start.getPieces().stream()
                        .anyMatch(piece -> piece.getBoundingBox().intersects(pos.getX(), pos.getZ(), pos.getX(), pos.getZ()))) {
                    return new Likely(artifact, new Place(level.dimension(), structures.getKey(start.getStructure()), start.getChunkPos().toLong()));
                }
            }
        }
        return null;
    }

    private static boolean isFar(ServerLevel level, BlockPos pos) {
        BlockPos spawn = level.getSharedSpawnPos();
        return level.dimension() == Level.OVERWORLD && Math.hypot(pos.getX() - spawn.getX(), pos.getZ() - spawn.getZ()) >= FAR;
    }

    /** Notes a click on an unopened loot chest. Its loot table is gone once it opens, so this looks first. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onClick(PlayerInteractEvent.RightClickBlock event) {
        if (event.getEntity() instanceof ServerPlayer player && !player.isSpectator()
                && player.level().getBlockEntity(event.getPos()) instanceof RandomizableContainer chest && chest.getLootTable() != null) {
            Likely likely = at(player.serverLevel(), event.getPos());
            if (likely != null) {
                CLICKS.put(player.getUUID(), new Click(likely, player.level().getGameTime()));
            }
        }
    }

    @SubscribeEvent
    static void onOpen(PlayerContainerEvent.Open event) {
        Click click = CLICKS.remove(event.getEntity().getUUID());
        if (click != null && event.getEntity() instanceof ServerPlayer player && click.time == player.level().getGameTime()
                && ArtifactHunt.search(player.serverLevel(), click.likely.artifact, click.likely.place)) {
            player.getInventory().placeItemBackInInventory(new ItemStack(click.likely.artifact.item()));
        }
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        CLICKS.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ElderGuardian elder && elder.level() instanceof ServerLevel level) {
            Likely likely = at(level, elder.blockPosition());
            if (likely != null) {
                ArtifactHunt.searchBody(level, likely.artifact, likely.place, elder);
            }
        }
    }
}
