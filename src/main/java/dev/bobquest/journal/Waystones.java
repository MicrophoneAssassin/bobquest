package dev.bobquest.journal;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Every waystone on the server and who has visited each travel point, saved with the overworld.
 * Visitors are kept here (not on the player) so party members can use each other's visits while
 * offline. Visitor keys are {@link TravelPoint#key()}s, so towns' points share the same table.
 */
public final class Waystones extends SavedData {
    private static final String NAME = "bobquest_waystones";
    public static final int MAX_NAME = 32;

    /** One placed waystone. {@code owner} is null for the tavern's, which only operators can take down. */
    public static final class Waystone {
        final int id;
        String name;
        final ResourceKey<Level> dimension;
        final BlockPos pos;
        final UUID owner;
        final boolean tavern;

        Waystone(int id, String name, ResourceKey<Level> dimension, BlockPos pos, UUID owner, boolean tavern) {
            this.id = id;
            this.name = name;
            this.dimension = dimension;
            this.pos = pos;
            this.owner = owner;
            this.tavern = tavern;
        }

        public int id() {
            return id;
        }

        public String name() {
            return name;
        }

        public ResourceKey<Level> dimension() {
            return dimension;
        }

        public BlockPos pos() {
            return pos;
        }

        public UUID owner() {
            return owner;
        }

        public boolean tavern() {
            return tavern;
        }

        public String key() {
            return TravelPoint.waystoneKey(id);
        }
    }

    private final List<Waystone> waystones = new ArrayList<>();
    private final Map<String, Set<UUID>> visitors = new HashMap<>();
    private int nextId = 1;

    public static Waystones get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(Waystones::new, Waystones::load), NAME);
    }

    public List<Waystone> all() {
        return List.copyOf(waystones);
    }

    public Waystone byId(int id) {
        for (Waystone w : waystones) {
            if (w.id == id) {
                return w;
            }
        }
        return null;
    }

    public Waystone at(ResourceKey<Level> dim, BlockPos pos) {
        for (Waystone w : waystones) {
            if (w.dimension.equals(dim) && w.pos.equals(pos)) {
                return w;
            }
        }
        return null;
    }

    public Waystone tavern() {
        for (Waystone w : waystones) {
            if (w.tavern) {
                return w;
            }
        }
        return null;
    }

    Waystone add(String name, ResourceKey<Level> dim, BlockPos pos, UUID owner, boolean tavern) {
        Waystone w = new Waystone(nextId++, name, dim, pos.immutable(), owner, tavern);
        waystones.add(w);
        setDirty();
        return w;
    }

    void remove(Waystone w) {
        waystones.remove(w);
        visitors.remove(w.key());
        setDirty();
    }

    void rename(Waystone w, String name) {
        w.name = name;
        setDirty();
    }

    /** Records a visit. Returns true if this player hadn't been there before. */
    boolean visit(String key, UUID player) {
        if (visitors.computeIfAbsent(key, k -> new HashSet<>()).add(player)) {
            setDirty();
            return true;
        }
        return false;
    }

    public boolean visited(String key, UUID player) {
        Set<UUID> set = visitors.get(key);
        return set != null && set.contains(player);
    }

    void forget(String key) {
        if (visitors.remove(key) != null) {
            setDirty();
        }
    }

    /** For GameTests: the test world is saved between runs. */
    public void clear() {
        waystones.clear();
        visitors.clear();
        setDirty();
    }

    static Waystones load(CompoundTag tag, HolderLookup.Provider registries) {
        Waystones data = new Waystones();
        data.nextId = Math.max(1, tag.getInt("next_id"));
        for (Tag t : tag.getList("waystones", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            ResourceLocation dim = ResourceLocation.tryParse(c.getString("dimension"));
            if (dim == null) {
                continue;
            }
            BlockPos pos = NbtUtils.readBlockPos(c, "pos").orElse(BlockPos.ZERO);
            UUID owner = c.hasUUID("owner") ? c.getUUID("owner") : null;
            Waystone w = new Waystone(c.getInt("id"), c.getString("name"), ResourceKey.create(Registries.DIMENSION, dim), pos, owner, c.getBoolean("tavern"));
            data.waystones.add(w);
            data.nextId = Math.max(data.nextId, w.id + 1);
        }
        CompoundTag v = tag.getCompound("visitors");
        for (String key : v.getAllKeys()) {
            Set<UUID> set = new HashSet<>();
            for (Tag t : v.getList(key, Tag.TAG_INT_ARRAY)) {
                set.add(NbtUtils.loadUUID(t));
            }
            data.visitors.put(key, set);
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("next_id", nextId);
        ListTag list = new ListTag();
        for (Waystone w : waystones) {
            CompoundTag c = new CompoundTag();
            c.putInt("id", w.id);
            c.putString("name", w.name);
            c.putString("dimension", w.dimension.location().toString());
            c.put("pos", NbtUtils.writeBlockPos(w.pos));
            if (w.owner != null) {
                c.putUUID("owner", w.owner);
            }
            c.putBoolean("tavern", w.tavern);
            list.add(c);
        }
        tag.put("waystones", list);
        CompoundTag v = new CompoundTag();
        visitors.forEach((key, set) -> {
            ListTag ids = new ListTag();
            set.forEach(id -> ids.add(NbtUtils.createUUID(id)));
            v.put(key, ids);
        });
        tag.put("visitors", v);
        return tag;
    }
}
