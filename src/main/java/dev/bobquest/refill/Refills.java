package dev.bobquest.refill;

import java.util.List;

import dev.bobquest.Config;
import dev.bobquest.discovery.Place;
import dev.bobquest.history.ServerHistory;
import dev.bobquest.town.TownService;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/**
 * When a cleared place comes back, and how new loot gets into a container that may still hold things.
 * Bringing back the mobs and chests themselves is up to the kind of place:
 * {@code EncounterService} for guarded places, {@code DungeonWarp} for big dungeons.
 */
public final class Refills {
    private static final long DAY = 24000;
    /** A place doesn't refill while a player is inside, or this close to it. */
    public static final int CLEAR_OF_PLAYERS = 16;

    private Refills() {
    }

    /** Whether the place was cleared long enough ago to refill. It may still have to wait, see {@link #blocked}. */
    public static boolean due(MinecraftServer server, Place place) {
        int days = Config.REFILL_DAYS.get();
        ServerHistory history = ServerHistory.get(server);
        return days > 0 && history.cleared(place) && server.overworld().getGameTime() - history.clears(place).last() >= days * DAY;
    }

    /** For testing: every place lying cleared has waited long enough. Returns how many there are. */
    public static int skipWait(MinecraftServer server) {
        return ServerHistory.get(server).clearedBy(server.overworld().getGameTime() - Config.REFILL_DAYS.get() * DAY);
    }

    /** Whether something keeps a place from refilling now: players in or near it, a claimed town, or the bed of someone online. */
    public static boolean blocked(ServerLevel level, BoundingBox bounds) {
        BoundingBox near = bounds.inflatedBy(CLEAR_OF_PLAYERS);
        for (ServerPlayer player : level.players()) {
            if (!player.isSpectator() && near.isInside(player.blockPosition())) {
                return true;
            }
        }
        for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
            if (player.getRespawnPosition() != null && player.getRespawnDimension() == level.dimension()
                    && bounds.isInside(player.getRespawnPosition())) {
                return true;
            }
        }
        // Any height does: a town's border has none.
        return List.of(bounds.getCenter(), new BlockPos(bounds.minX(), 0, bounds.minZ()), new BlockPos(bounds.minX(), 0, bounds.maxZ()),
                new BlockPos(bounds.maxX(), 0, bounds.minZ()), new BlockPos(bounds.maxX(), 0, bounds.maxZ()))
                .stream().anyMatch(pos -> TownService.at(level, pos) != null);
    }

    /** The structure standing at a place, or null. Loads only the part of its chunk that remembers structures. */
    public static StructureStart structure(ServerLevel level, Place place) {
        Structure structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(place.structure());
        StructureStart[] found = new StructureStart[1];
        if (structure != null) {
            level.structureManager().fillStartsForStructure(structure, LongSet.of(place.startChunk()), start -> found[0] = start);
        }
        return found[0] != null && found[0].isValid() ? found[0] : null;
    }

    /**
     * Adds a loot table's loot to a container without touching what's in it. Whatever finds no room goes
     * to the player. {@code extra} goes into {@code slot}, unless it's empty.
     */
    public static void addLoot(Container container, ServerPlayer player, BlockPos pos, ResourceKey<LootTable> table, ItemStack extra, int slot) {
        ServerLevel level = player.serverLevel();
        SimpleContainer loot = new SimpleContainer(container.getContainerSize());
        if (!extra.isEmpty()) {
            loot.setItem(slot, extra);
        }
        LootParams params = new LootParams.Builder(level)
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos))
                .withParameter(LootContextParams.THIS_ENTITY, player)
                .withLuck(player.getLuck())
                .create(LootContextParamSets.CHEST);
        level.getServer().reloadableRegistries().getLootTable(table).fill(loot, params, level.getRandom().nextLong());
        for (int i = 0; i < loot.getContainerSize(); i++) {
            ItemStack stack = loot.getItem(i);
            if (!stack.isEmpty()) {
                int free = container.getItem(i).isEmpty() ? i : freeSlot(container);
                if (free >= 0) {
                    container.setItem(free, stack);
                } else {
                    player.getInventory().placeItemBackInInventory(stack);
                }
            }
        }
        container.setChanged();
    }

    private static int freeSlot(Container container) {
        for (int i = 0; i < container.getContainerSize(); i++) {
            if (container.getItem(i).isEmpty()) {
                return i;
            }
        }
        return -1;
    }
}
