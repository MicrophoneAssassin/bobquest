package dev.bobquest.dungeon;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import dev.bobquest.Bobquest;
import dev.bobquest.discovery.Place;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Each dungeon anyone has walked into: where every player came in, and who may take the trip back there. Saved with the overworld. */
public final class DungeonData extends SavedData {
    private static final String NAME = "bobquest_dungeons";

    /** One dungeon. Change it only through the methods here, so that it gets saved. */
    public final class Site {
        private final Map<UUID, BlockPos> entries = new HashMap<>();
        private final Set<UUID> offered = new HashSet<>();
        /** Chests whose opening counts, kept because a chest forgets its loot table once it's opened. */
        private final Set<BlockPos> chests = new HashSet<>();
        /** Who has had their roll for a unique here. */
        private final Set<UUID> rolled = new HashSet<>();

        /** Where the player came in, or null. */
        public BlockPos entry(UUID player) {
            return entries.get(player);
        }

        public boolean offered(UUID player) {
            return offered.contains(player);
        }

        public boolean isChest(BlockPos pos) {
            return chests.contains(pos);
        }

        /** A new visit: the trip has to be earned again. */
        void enter(UUID player, BlockPos spot) {
            entries.put(player, spot.immutable());
            offered.remove(player);
            setDirty();
        }

        boolean offer(UUID player) {
            setDirty();
            return offered.add(player);
        }

        /** Uses up the player's roll for a unique in this dungeon. Returns whether they still had it; new visits don't give another. */
        public boolean rollUnique(UUID player) {
            setDirty();
            return rolled.add(player);
        }

        void addChest(BlockPos pos) {
            if (chests.add(pos.immutable())) {
                setDirty();
            }
        }
    }

    private final Map<Place, Site> sites = new HashMap<>();

    public static DungeonData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(DungeonData::new, DungeonData::load), NAME);
    }

    /** The dungeon's record, or null if nobody has been inside. */
    public Site site(Place place) {
        return sites.get(place);
    }

    /** Dungeons where someone has opened a main chest. */
    public List<Place> openedPlaces() {
        return sites.entrySet().stream().filter(e -> !e.getValue().chests.isEmpty()).map(Map.Entry::getKey).toList();
    }

    Site orCreate(Place place) {
        return sites.computeIfAbsent(place, p -> new Site());
    }

    /** For GameTests: the test world is saved between runs. */
    public void forget(Place place) {
        sites.remove(place);
        setDirty();
    }

    public static DungeonData load(CompoundTag tag, HolderLookup.Provider registries) {
        DungeonData data = new DungeonData();
        for (Tag t : tag.getList("dungeons", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            Place place = Place.CODEC.parse(NbtOps.INSTANCE, c.get("place")).result().orElse(null);
            if (place == null) {
                Bobquest.LOGGER.warn("Dropped an unreadable dungeon: {}", c);
                continue;
            }
            Site site = data.orCreate(place);
            for (Tag p : c.getList("players", Tag.TAG_COMPOUND)) {
                CompoundTag player = (CompoundTag) p;
                UUID id = player.getUUID("player");
                NbtUtils.readBlockPos(player, "entry").ifPresent(pos -> site.entries.put(id, pos));
                if (player.getBoolean("offered")) {
                    site.offered.add(id);
                }
            }
            for (long chest : c.getLongArray("chests")) {
                site.chests.add(BlockPos.of(chest));
            }
            for (Tag id : c.getList("rolled", Tag.TAG_INT_ARRAY)) {
                site.rolled.add(NbtUtils.loadUUID(id));
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        sites.forEach((place, site) -> {
            CompoundTag c = new CompoundTag();
            c.put("place", Place.CODEC.encodeStart(NbtOps.INSTANCE, place).getOrThrow());
            ListTag players = new ListTag();
            site.entries.forEach((id, entry) -> {
                CompoundTag player = new CompoundTag();
                player.putUUID("player", id);
                player.put("entry", NbtUtils.writeBlockPos(entry));
                player.putBoolean("offered", site.offered.contains(id));
                players.add(player);
            });
            c.put("players", players);
            c.putLongArray("chests", site.chests.stream().mapToLong(BlockPos::asLong).toArray());
            ListTag rolled = new ListTag();
            site.rolled.forEach(id -> rolled.add(NbtUtils.createUUID(id)));
            c.put("rolled", rolled);
            list.add(c);
        });
        tag.put("dungeons", list);
        return tag;
    }
}
