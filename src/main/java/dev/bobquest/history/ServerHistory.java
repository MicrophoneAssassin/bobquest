package dev.bobquest.history;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.bobquest.Bobquest;
import dev.bobquest.discovery.Place;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * What the server has done: every place's clears, the places anyone has discovered, and the
 * milestones reached. Saved with the overworld. {@link History} is what changes it.
 */
public final class ServerHistory extends SavedData {
    private static final String NAME = "bobquest_history";

    /**
     * One place's clears. {@code last} is the overworld's game time at the latest one. {@code cleared}
     * is false again once the place was made ready for another clear.
     */
    public record Clears(int times, long last, boolean cleared) {
        static final Codec<Clears> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("times").forGetter(Clears::times),
                Codec.LONG.fieldOf("last").forGetter(Clears::last),
                Codec.BOOL.fieldOf("cleared").forGetter(Clears::cleared)
        ).apply(instance, Clears::new));
    }

    /**
     * A milestone that was reached: by which party (empty for the server's), with its members' names
     * then, and on which day of the world. Day 0 means it was already reached when history began.
     */
    public record Reached(Milestone milestone, Optional<UUID> party, List<String> names, long day) {
        static final Codec<Reached> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Milestone.CODEC.fieldOf("milestone").forGetter(Reached::milestone),
                UUIDUtil.CODEC.optionalFieldOf("party").forGetter(Reached::party),
                Codec.STRING.listOf().optionalFieldOf("names", List.of()).forGetter(Reached::names),
                Codec.LONG.fieldOf("day").forGetter(Reached::day)
        ).apply(instance, Reached::new));
    }

    private record PlaceClears(Place place, Clears clears) {
        static final Codec<PlaceClears> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Place.CODEC.fieldOf("place").forGetter(PlaceClears::place),
                Clears.CODEC.fieldOf("clears").forGetter(PlaceClears::clears)
        ).apply(instance, PlaceClears::new));
    }

    private record PartyClears(UUID party, int times) {
        static final Codec<PartyClears> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.CODEC.fieldOf("party").forGetter(PartyClears::party),
                Codec.INT.fieldOf("times").forGetter(PartyClears::times)
        ).apply(instance, PartyClears::new));
    }

    private final Map<Place, Clears> clears = new HashMap<>();
    private final Set<Place> discovered = new HashSet<>();
    private final Map<UUID, Integer> partyClears = new HashMap<>();
    private final List<Reached> reached = new ArrayList<>();

    public static ServerHistory get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(ServerHistory::new, ServerHistory::load), NAME);
    }

    /** The place's clears, or null if it was never cleared. */
    public Clears clears(Place place) {
        return clears.get(place);
    }

    /** Whether the place was cleared and hasn't been made ready since. */
    public boolean cleared(Place place) {
        Clears c = clears.get(place);
        return c != null && c.cleared;
    }

    /** Every clear of every place. */
    public int totalClears() {
        return clears.values().stream().mapToInt(Clears::times).sum();
    }

    /** How many different places anyone has discovered. */
    public int discoveredCount() {
        return discovered.size();
    }

    /** Clears by this party with at least two members there. */
    public int partyClears(UUID party) {
        return partyClears.getOrDefault(party, 0);
    }

    /** Every milestone reached, oldest first. */
    public List<Reached> reached() {
        return List.copyOf(reached);
    }

    /** {@code party} is null for the server's milestones. */
    public boolean has(Milestone milestone, UUID party) {
        return reached.stream().anyMatch(r -> r.milestone == milestone && r.party.equals(Optional.ofNullable(party)));
    }

    /** Counts a clear and returns how many there are now, or 0 if the place is cleared already. */
    int clear(Place place, long time) {
        Clears old = clears.get(place);
        if (old != null && old.cleared) {
            return 0;
        }
        int times = old == null ? 1 : old.times + 1;
        clears.put(place, new Clears(times, time, true));
        setDirty();
        return times;
    }

    void ready(Place place) {
        Clears old = clears.get(place);
        if (old != null && old.cleared) {
            clears.put(place, new Clears(old.times, old.last, false));
            setDirty();
        }
    }

    /** For testing: as if every place lying cleared was cleared at this time. Returns how many there are. */
    public int clearedBy(long time) {
        List<Place> places = clears.keySet().stream().filter(this::cleared).toList();
        places.forEach(place -> clears.put(place, new Clears(clears.get(place).times, time, true)));
        setDirty();
        return places.size();
    }

    void discovered(Place place) {
        if (discovered.add(place)) {
            setDirty();
        }
    }

    int partyCleared(UUID party) {
        setDirty();
        return partyClears.merge(party, 1, Integer::sum);
    }

    void reach(Reached milestone) {
        reached.add(milestone);
        setDirty();
    }

    /** For GameTests: the test world is saved between runs. */
    public void forget(Place place) {
        clears.remove(place);
        discovered.remove(place);
        setDirty();
    }

    /** For GameTests. */
    public void forgetAll() {
        clears.clear();
        discovered.clear();
        partyClears.clear();
        reached.clear();
        setDirty();
    }

    public static ServerHistory load(CompoundTag tag, HolderLookup.Provider registries) {
        ServerHistory history = new ServerHistory();
        read(tag, "clears", PlaceClears.CODEC).forEach(c -> history.clears.put(c.place, c.clears));
        history.discovered.addAll(read(tag, "discovered", Place.CODEC));
        read(tag, "party_clears", PartyClears.CODEC).forEach(c -> history.partyClears.put(c.party, c.times));
        history.reached.addAll(read(tag, "reached", Reached.CODEC));
        return history;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        write(tag, "clears", PlaceClears.CODEC, clears.entrySet().stream().map(e -> new PlaceClears(e.getKey(), e.getValue())).toList());
        write(tag, "discovered", Place.CODEC, List.copyOf(discovered));
        write(tag, "party_clears", PartyClears.CODEC, partyClears.entrySet().stream().map(e -> new PartyClears(e.getKey(), e.getValue())).toList());
        write(tag, "reached", Reached.CODEC, reached);
        return tag;
    }

    private static <T> void write(CompoundTag tag, String key, Codec<T> codec, List<T> values) {
        ListTag list = new ListTag();
        values.forEach(value -> list.add(codec.encodeStart(NbtOps.INSTANCE, value).getOrThrow()));
        tag.put(key, list);
    }

    /** One unreadable entry doesn't cost the rest. */
    private static <T> List<T> read(CompoundTag tag, String key, Codec<T> codec) {
        List<T> out = new ArrayList<>();
        for (Tag t : tag.getList(key, Tag.TAG_COMPOUND)) {
            codec.parse(NbtOps.INSTANCE, t)
                    .resultOrPartial(error -> Bobquest.LOGGER.warn("Dropped unreadable history in {}: {}", key, error))
                    .ifPresent(out::add);
        }
        return out;
    }
}
