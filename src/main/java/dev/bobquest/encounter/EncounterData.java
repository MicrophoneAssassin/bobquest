package dev.bobquest.encounter;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import dev.bobquest.Bobquest;
import dev.bobquest.discovery.Place;
import dev.bobquest.refill.Tries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

/** Every guarded place met so far and how it stands, saved with the overworld. */
public final class EncounterData extends SavedData {
    private static final String NAME = "bobquest_encounters";
    public static final int STASH_SIZE = 27;

    public enum Status {
        /** The leader lives and the stash is sealed. */
        GUARDED,
        /** The leader is dead and the stash is open. */
        CLEARED,
        /** Nowhere to stand was found inside, so nothing was placed. */
        SKIPPED
    }

    /** One guarded place. {@code leader} is null when the leader vanished without dying and must be put back. */
    public final class Site {
        final Place place;
        final ResourceLocation encounter;
        Status status;
        BlockPos stash = BlockPos.ZERO;
        BlockPos leaderPos = BlockPos.ZERO;
        String leaderName = "";
        UUID leader;
        /** Game time before which refilling isn't tried again, after there was no room. Not saved. */
        long retryAt;
        /** Who has had loot since the guards were last put here, and who found a unique. Call {@code setDirty} after changing it. */
        final Tries tries = new Tries();
        /** Each player's own share of the stash. New loot comes in the first time they open it after each clear. */
        private final Map<UUID, SimpleContainer> shares = new HashMap<>();

        Site(Place place, ResourceLocation encounter, Status status) {
            this.place = place;
            this.encounter = encounter;
            this.status = status;
        }

        public Place place() {
            return place;
        }

        public Status status() {
            return status;
        }

        public BlockPos stash() {
            return stash;
        }

        public String leaderName() {
            return leaderName;
        }

        public UUID leader() {
            return leader;
        }

        public Tries tries() {
            return tries;
        }

        public SimpleContainer share(UUID player) {
            return shares.get(player);
        }

        SimpleContainer addShare(UUID player) {
            SimpleContainer share = new SimpleContainer(STASH_SIZE) {
                @Override
                public boolean stillValid(Player p) {
                    return p.canInteractWithBlock(stash, 4.0);
                }
            };
            share.addListener(c -> setDirty());
            shares.put(player, share);
            setDirty();
            return share;
        }
    }

    private final Map<Place, Site> sites = new HashMap<>();

    public static EncounterData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(EncounterData::new, EncounterData::load), NAME);
    }

    public Site site(Place place) {
        return sites.get(place);
    }

    public boolean cleared(Place place) {
        Site site = sites.get(place);
        return site != null && site.status == Status.CLEARED;
    }

    public List<Place> clearedPlaces() {
        return sites.values().stream().filter(site -> site.status == Status.CLEARED).map(Site::place).toList();
    }

    /** The place whose stash is this block, or null. */
    public Site withStash(ResourceKey<Level> dimension, BlockPos pos) {
        for (Site site : sites.values()) {
            if (site.status != Status.SKIPPED && site.stash.equals(pos) && site.place.dimension().equals(dimension)) {
                return site;
            }
        }
        return null;
    }

    /** The guarded place this entity leads, or null. */
    Site ledBy(UUID entity) {
        for (Site site : sites.values()) {
            if (entity.equals(site.leader) && site.status == Status.GUARDED) {
                return site;
            }
        }
        return null;
    }

    Site add(Place place, ResourceLocation encounter, Status status) {
        Site site = new Site(place, encounter, status);
        sites.put(place, site);
        setDirty();
        return site;
    }

    /** For GameTests: the test world is saved between runs. */
    public void forget(Place place) {
        sites.remove(place);
        setDirty();
    }

    public static EncounterData load(CompoundTag tag, HolderLookup.Provider registries) {
        EncounterData data = new EncounterData();
        for (Tag t : tag.getList("sites", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            Place place = Place.CODEC.parse(NbtOps.INSTANCE, c.get("place")).result().orElse(null);
            ResourceLocation encounter = ResourceLocation.tryParse(c.getString("encounter"));
            if (place == null || encounter == null) {
                Bobquest.LOGGER.warn("Dropped an unreadable encounter: {}", c);
                continue;
            }
            Site site = data.add(place, encounter, Status.values()[Math.clamp(c.getInt("status"), 0, Status.values().length - 1)]);
            site.stash = NbtUtils.readBlockPos(c, "stash").orElse(BlockPos.ZERO);
            site.leaderPos = NbtUtils.readBlockPos(c, "leader_pos").orElse(site.stash);
            site.leaderName = c.getString("leader_name");
            site.leader = c.hasUUID("leader") ? c.getUUID("leader") : null;
            for (Tag s : c.getList("shares", Tag.TAG_COMPOUND)) {
                CompoundTag share = (CompoundTag) s;
                NonNullList<ItemStack> items = NonNullList.withSize(STASH_SIZE, ItemStack.EMPTY);
                ContainerHelper.loadAllItems(share, items, registries);
                SimpleContainer container = site.addShare(share.getUUID("player"));
                for (int i = 0; i < STASH_SIZE; i++) {
                    container.setItem(i, items.get(i));
                }
                if (!c.contains("rolled")) {
                    site.tries.take(share.getUUID("player")); // Saved before places refilled.
                }
            }
            site.tries.load(c);
        }
        data.setDirty(false);
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Site site : sites.values()) {
            CompoundTag c = new CompoundTag();
            c.put("place", Place.CODEC.encodeStart(NbtOps.INSTANCE, site.place).getOrThrow());
            c.putString("encounter", site.encounter.toString());
            c.putInt("status", site.status.ordinal());
            c.put("stash", NbtUtils.writeBlockPos(site.stash));
            c.put("leader_pos", NbtUtils.writeBlockPos(site.leaderPos));
            c.putString("leader_name", site.leaderName);
            if (site.leader != null) {
                c.putUUID("leader", site.leader);
            }
            ListTag shares = new ListTag();
            site.shares.forEach((player, container) -> {
                CompoundTag share = new CompoundTag();
                share.putUUID("player", player);
                ContainerHelper.saveAllItems(share, container.getItems(), registries);
                shares.add(share);
            });
            c.put("shares", shares);
            site.tries.save(c);
            list.add(c);
        }
        tag.put("sites", list);
        return tag;
    }
}
