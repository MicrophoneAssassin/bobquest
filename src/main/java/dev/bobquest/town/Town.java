package dev.bobquest.town;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import dev.bobquest.Bobquest;
import dev.bobquest.townspeople.TownJob;
import dev.bobquest.townspeople.Townsperson;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * A claimed town. Every player shares it; the founder is remembered because only they give out
 * nicknames. The border is a circle round the charter, all heights, whose radius grows with the
 * level. {@code delivered} counts what has been brought for the next level's project.
 */
public final class Town {
    public static final int CHEST_SIZE = 27;
    public static final int MAX_NAME = 32;
    public static final int MAX_NICKNAME = 24;

    final int id;
    String name;
    final UUID founder;
    String founderName;
    final ResourceKey<Level> dimension;
    final BlockPos charter;
    /** The structure the charter was placed in (a village or Bobquest town), or null for new land. */
    final ResourceLocation claimed;
    int level = 1;
    int[] delivered = new int[3];
    int coinsDelivered;
    /** Player to nickname, and player to their name when the nickname was given (for the list). */
    final Map<UUID, String> nicknames = new LinkedHashMap<>();
    final Map<UUID, String> nicknamed = new LinkedHashMap<>();
    final SimpleContainer chest = new SimpleContainer(CHEST_SIZE);
    /** Who lives here, see {@link dev.bobquest.townspeople.Townspeople}. */
    final List<Townsperson> people = new ArrayList<>();
    /** Game time the last golem was sent; not saved. */
    long lastGolem;

    Town(int id, String name, UUID founder, String founderName, ResourceKey<Level> dimension, BlockPos charter, ResourceLocation claimed) {
        this.id = id;
        this.name = name;
        this.founder = founder;
        this.founderName = founderName;
        this.dimension = dimension;
        this.charter = charter.immutable();
        this.claimed = claimed;
    }

    public int id() {
        return id;
    }

    public String name() {
        return name;
    }

    public UUID founder() {
        return founder;
    }

    public String founderName() {
        return founderName;
    }

    public ResourceKey<Level> dimension() {
        return dimension;
    }

    public BlockPos charter() {
        return charter;
    }

    public ResourceLocation claimed() {
        return claimed;
    }

    public int level() {
        return level;
    }

    public TownLevel tier() {
        return TownLevel.of(level);
    }

    public int radius() {
        return tier().radius();
    }

    public boolean has(int levelNeeded) {
        return level >= levelNeeded;
    }

    /** How much of need {@code index} of the next project has been delivered. */
    public int delivered(int index) {
        return index < delivered.length ? delivered[index] : 0;
    }

    public int coinsDelivered() {
        return coinsDelivered;
    }

    public String nickname(UUID player) {
        return nicknames.get(player);
    }

    public Map<UUID, String> nicknames() {
        return Map.copyOf(nicknames);
    }

    public String nicknamedName(UUID player) {
        return nicknamed.getOrDefault(player, "?");
    }

    public SimpleContainer chest() {
        return chest;
    }

    public List<Townsperson> people() {
        return List.copyOf(people);
    }

    /** Whoever has this job here, or null. */
    public Townsperson person(TownJob job) {
        return people.stream().filter(p -> p.job() == job).findFirst().orElse(null);
    }

    /** Takes someone in, or replaces whoever had their job. Call {@code Towns.setDirty} after. */
    public void putPerson(Townsperson person) {
        people.removeIf(p -> p.job() == person.job());
        people.add(person);
    }

    /** Whether a spot is inside the border: same dimension, within the radius sideways, any height. */
    public boolean contains(ResourceKey<Level> dim, double x, double z) {
        if (!dimension.equals(dim)) {
            return false;
        }
        double dx = x - (charter.getX() + 0.5);
        double dz = z - (charter.getZ() + 0.5);
        int r = radius();
        return dx * dx + dz * dz <= (double) r * r;
    }

    public boolean contains(ResourceKey<Level> dim, BlockPos pos) {
        return contains(dim, pos.getX() + 0.5, pos.getZ() + 0.5);
    }

    CompoundTag save(HolderLookup.Provider registries) {
        CompoundTag t = new CompoundTag();
        t.putInt("id", id);
        t.putString("name", name);
        t.putUUID("founder", founder);
        t.putString("founder_name", founderName);
        t.putString("dimension", dimension.location().toString());
        t.put("charter", NbtUtils.writeBlockPos(charter));
        if (claimed != null) {
            t.putString("claimed", claimed.toString());
        }
        t.putInt("level", level);
        t.putIntArray("delivered", delivered);
        t.putInt("coins", coinsDelivered);
        CompoundTag nicks = new CompoundTag();
        nicknames.forEach((player, nick) -> {
            CompoundTag n = new CompoundTag();
            n.putString("nick", nick);
            n.putString("name", nicknamed.getOrDefault(player, "?"));
            nicks.put(player.toString(), n);
        });
        t.put("nicknames", nicks);
        Townsperson.CODEC.listOf().encodeStart(NbtOps.INSTANCE, people()).ifSuccess(list -> t.put("people", list));
        NonNullList<ItemStack> items = NonNullList.withSize(CHEST_SIZE, ItemStack.EMPTY);
        for (int i = 0; i < CHEST_SIZE; i++) {
            items.set(i, chest.getItem(i));
        }
        t.put("chest", ContainerHelper.saveAllItems(new CompoundTag(), items, registries));
        return t;
    }

    static Town load(CompoundTag t, HolderLookup.Provider registries) {
        ResourceKey<Level> dim = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(t.getString("dimension")));
        BlockPos charter = NbtUtils.readBlockPos(t, "charter").orElse(BlockPos.ZERO);
        ResourceLocation claimed = t.contains("claimed") ? ResourceLocation.tryParse(t.getString("claimed")) : null;
        Town town = new Town(t.getInt("id"), t.getString("name"), t.getUUID("founder"), t.getString("founder_name"), dim, charter, claimed);
        town.level = Math.max(1, Math.min(TownLevel.max(), t.getInt("level")));
        int[] delivered = t.getIntArray("delivered");
        town.delivered = delivered.length >= 3 ? delivered : new int[3];
        town.coinsDelivered = t.getInt("coins");
        CompoundTag nicks = t.getCompound("nicknames");
        for (String key : nicks.getAllKeys()) {
            CompoundTag n = nicks.getCompound(key);
            UUID player = UUID.fromString(key);
            town.nicknames.put(player, n.getString("nick"));
            town.nicknamed.put(player, n.getString("name"));
        }
        if (t.contains("people")) {
            Townsperson.CODEC.listOf().parse(NbtOps.INSTANCE, t.get("people"))
                    .resultOrPartial(error -> Bobquest.LOGGER.error("Lost some townspeople of {}: {}", town.name, error))
                    .ifPresent(town.people::addAll);
        }
        NonNullList<ItemStack> items = NonNullList.withSize(CHEST_SIZE, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(t.getCompound("chest"), items, registries);
        for (int i = 0; i < CHEST_SIZE; i++) {
            town.chest.setItem(i, items.get(i));
        }
        return town;
    }
}
