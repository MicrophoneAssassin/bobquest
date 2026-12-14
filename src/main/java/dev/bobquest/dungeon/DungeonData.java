package dev.bobquest.dungeon;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import dev.bobquest.Bobquest;
import dev.bobquest.discovery.Place;
import dev.bobquest.refill.Tries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;

/** Each dungeon anyone has walked into: where every player came in, and who may take the trip back there. Saved with the overworld. */
public final class DungeonData extends SavedData {
    private static final String NAME = "bobquest_dungeons";

    /** One dungeon. Change it only through the methods here, so that it gets saved. */
    public final class Site {
        private final Map<UUID, BlockPos> entries = new HashMap<>();
        private final Set<UUID> offered = new HashSet<>();
        /** Chests whose opening counts, kept because a chest forgets its loot table once it's opened. */
        private final Map<BlockPos, Chest> chests = new HashMap<>();
        /** Chests that get new loot the next time one opens them. They're left alone until then, so nothing in them is lost. */
        private final Set<BlockPos> fresh = new HashSet<>();
        /** Spawners players broke, to put back when the dungeon refills. */
        private final Map<BlockPos, Spawner> spawners = new HashMap<>();
        /** Chests and spawners to put back if they're gone, once their chunk is loaded. */
        private final Set<BlockPos> pending = new HashSet<>();
        /** Who has had their roll for a unique here since the last refill. */
        private final Tries tries = new Tries();

        /** Where the player came in, or null. */
        public BlockPos entry(UUID player) {
            return entries.get(player);
        }

        public boolean offered(UUID player) {
            return offered.contains(player);
        }

        public boolean isChest(BlockPos pos) {
            return chests.containsKey(pos);
        }

        /** The tries for a unique here. Use them up with {@link #rollUnique}, which also gets them saved. */
        public Tries tries() {
            return tries;
        }

        /** The chest if it's due new loot, or null. */
        Chest fresh(BlockPos pos) {
            return fresh.contains(pos) ? chests.get(pos) : null;
        }

        void filled(BlockPos pos) {
            if (fresh.remove(pos)) {
                setDirty();
            }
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

        /** Uses up the player's roll for a unique in this dungeon until it refills. Returns whether they still had it; new visits don't give another. */
        public boolean rollUnique(UUID player) {
            setDirty();
            return tries.take(player);
        }

        void addChest(BlockPos pos, ResourceLocation loot, BlockState state) {
            chests.put(pos.immutable(), new Chest(loot, state));
            setDirty();
        }

        void addSpawner(BlockPos pos, BlockState state, CompoundTag entity) {
            spawners.put(pos.immutable(), new Spawner(state, entity));
            setDirty();
        }

        /** New loot and another roll for everyone. Follow it with {@link #restore}. */
        void refill() {
            fresh.addAll(chests.keySet());
            pending.addAll(chests.keySet());
            pending.addAll(spawners.keySet());
            tries.next();
            setDirty();
        }

        /** Puts missing chests and spawners back where the chunk is loaded, unless something else stands there. */
        void restore(ServerLevel level) {
            List<BlockPos> loaded = pending.stream().filter(level::isLoaded).toList();
            if (!loaded.isEmpty()) {
                loaded.forEach(pos -> putBack(level, pos));
                pending.removeAll(loaded);
                setDirty();
            }
        }

        private void putBack(ServerLevel level, BlockPos pos) {
            if (!level.getBlockState(pos).canBeReplaced()) {
                return;
            }
            Spawner spawner = spawners.remove(pos);
            if (spawner != null) {
                level.setBlockAndUpdate(pos, spawner.state);
                BlockEntity entity = level.getBlockEntity(pos);
                if (entity != null) {
                    entity.loadWithComponents(spawner.entity, level.registryAccess());
                    entity.setChanged();
                }
            } else if (chests.containsKey(pos)) {
                level.setBlockAndUpdate(pos, chests.get(pos).state);
            }
        }
    }

    /** A main chest: its loot table, or null if it was opened before that was remembered, and how it stood. */
    record Chest(ResourceLocation loot, BlockState state) {
    }

    private record Spawner(BlockState state, CompoundTag entity) {
    }

    private final Map<Place, Site> sites = new HashMap<>();

    public static DungeonData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(DungeonData::new, DungeonData::load), NAME);
    }

    /** The dungeon's record, or null if nobody has been inside. */
    public Site site(Place place) {
        return sites.get(place);
    }

    Set<Place> places() {
        return Set.copyOf(sites.keySet());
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
        var blocks = registries.lookupOrThrow(Registries.BLOCK);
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
                site.chests.put(BlockPos.of(chest), new Chest(null, Blocks.CHEST.defaultBlockState()));
            }
            for (Tag s : c.getList("chest_loot", Tag.TAG_COMPOUND)) {
                CompoundTag chest = (CompoundTag) s;
                site.chests.put(BlockPos.of(chest.getLong("pos")), new Chest(ResourceLocation.tryParse(chest.getString("loot")),
                        NbtUtils.readBlockState(blocks, chest.getCompound("state"))));
            }
            for (Tag s : c.getList("spawners", Tag.TAG_COMPOUND)) {
                CompoundTag spawner = (CompoundTag) s;
                site.spawners.put(BlockPos.of(spawner.getLong("pos")),
                        new Spawner(NbtUtils.readBlockState(blocks, spawner.getCompound("state")), spawner.getCompound("entity")));
            }
            for (long pos : c.getLongArray("fresh")) {
                site.fresh.add(BlockPos.of(pos));
            }
            for (long pos : c.getLongArray("pending")) {
                site.pending.add(BlockPos.of(pos));
            }
            site.tries.load(c);
        }
        return data;
    }

    private static long[] longs(Set<BlockPos> positions) {
        return positions.stream().mapToLong(BlockPos::asLong).toArray();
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
            c.putLongArray("chests", longs(site.chests.keySet()));
            ListTag loot = new ListTag();
            site.chests.forEach((pos, chest) -> {
                if (chest.loot != null) {
                    CompoundTag saved = new CompoundTag();
                    saved.putLong("pos", pos.asLong());
                    saved.putString("loot", chest.loot.toString());
                    saved.put("state", NbtUtils.writeBlockState(chest.state));
                    loot.add(saved);
                }
            });
            c.put("chest_loot", loot);
            ListTag spawners = new ListTag();
            site.spawners.forEach((pos, spawner) -> {
                CompoundTag saved = new CompoundTag();
                saved.putLong("pos", pos.asLong());
                saved.put("state", NbtUtils.writeBlockState(spawner.state));
                saved.put("entity", spawner.entity);
                spawners.add(saved);
            });
            c.put("spawners", spawners);
            c.putLongArray("fresh", longs(site.fresh));
            c.putLongArray("pending", longs(site.pending));
            site.tries.save(c);
            list.add(c);
        });
        tag.put("dungeons", list);
        return tag;
    }
}
