package dev.bobquest.town;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

/** Every claimed town on the server, saved with the overworld. There are only ever a handful, so lookups just walk the list. */
public final class Towns extends SavedData {
    private static final String NAME = "bobquest_towns";

    private final List<Town> towns = new ArrayList<>();
    private int nextId = 1;

    public static Towns get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(Towns::new, Towns::load), NAME);
    }

    public List<Town> all() {
        return List.copyOf(towns);
    }

    public Town byId(int id) {
        for (Town town : towns) {
            if (town.id == id) {
                return town;
            }
        }
        return null;
    }

    public Town byCharter(ResourceKey<Level> dim, BlockPos pos) {
        for (Town town : towns) {
            if (town.dimension.equals(dim) && town.charter.equals(pos)) {
                return town;
            }
        }
        return null;
    }

    /** The town whose border holds this spot, or null. */
    public Town at(ResourceKey<Level> dim, double x, double z) {
        for (Town town : towns) {
            if (town.contains(dim, x, z)) {
                return town;
            }
        }
        return null;
    }

    public Town at(ResourceKey<Level> dim, BlockPos pos) {
        return at(dim, pos.getX() + 0.5, pos.getZ() + 0.5);
    }

    /** The nearest other charter's town in the same dimension closer than {@code distance} sideways, or null. */
    public Town within(ResourceKey<Level> dim, BlockPos pos, int distance) {
        for (Town town : towns) {
            if (town.dimension.equals(dim)) {
                long dx = town.charter.getX() - pos.getX();
                long dz = town.charter.getZ() - pos.getZ();
                if (dx * dx + dz * dz < (long) distance * distance) {
                    return town;
                }
            }
        }
        return null;
    }

    Town add(String name, UUID founder, String founderName, ResourceKey<Level> dim, BlockPos charter, ResourceLocation claimed) {
        Town town = new Town(nextId++, name, founder, founderName, dim, charter, claimed);
        town.chest.addListener(c -> setDirty());
        towns.add(town);
        setDirty();
        return town;
    }

    void remove(Town town) {
        towns.remove(town);
        setDirty();
    }

    /** For GameTests: the test world is saved between runs, so each town test starts from none. */
    public void clear() {
        towns.clear();
        setDirty();
    }

    public static Towns load(CompoundTag tag, HolderLookup.Provider registries) {
        Towns data = new Towns();
        data.nextId = Math.max(1, tag.getInt("next_id"));
        for (Tag t : tag.getList("towns", Tag.TAG_COMPOUND)) {
            Town town = Town.load((CompoundTag) t, registries);
            town.chest.addListener(c -> data.setDirty());
            data.towns.add(town);
            data.nextId = Math.max(data.nextId, town.id + 1);
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("next_id", nextId);
        ListTag list = new ListTag();
        for (Town town : towns) {
            list.add(town.save(registries));
        }
        tag.put("towns", list);
        return tag;
    }
}
