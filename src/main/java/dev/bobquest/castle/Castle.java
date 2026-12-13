package dev.bobquest.castle;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.saveddata.SavedData;

import dev.bobquest.artifact.Artifact;
import dev.bobquest.structure.gen.BuildingPlacer;

/**
 * The server's one castle, in the overworld and saved with it: where it stands, whether anyone has
 * found it, how far each wing is restored and what furniture the group owns. Everything the
 * players do to it goes through {@link CastleService}.
 */
public final class Castle extends SavedData {
    private static final String NAME = "bobquest_castle";
    /** How far past its walls the castle is protected. */
    public static final int MARGIN = 12;
    /** How far below its ground the castle is protected. */
    private static final int DEPTH = 16;
    public static final int VAULT_SIZE = 54;

    /** A new world is owed a castle, built once the server has started. */
    boolean pending;
    /** Where {@link CastleBuilds#GATE} is in the world, or null while there's no castle. */
    BlockPos gate;
    Direction front = Direction.NORTH;
    boolean found;
    String foundBy = "";
    /** The map everyone gets a copy of, or -1. */
    int mapId = -1;
    final Set<UUID> mapGiven = new HashSet<>();
    private final Map<CastleWing, Progress> wings = new EnumMap<>(CastleWing.class);
    final Map<CastleDecor, Set<String>> owned = new EnumMap<>(CastleDecor.class);
    final Map<CastleDecor, Integer> chosen = new EnumMap<>(CastleDecor.class);
    /** The artifacts that stand on their pedestals. */
    private final Map<Artifact, Brought> artifacts = new EnumMap<>(Artifact.class);
    /** Whether the courtyard has its pedestals; castles from before there were artifacts get them at server start. */
    boolean pedestals;
    private BoundingBox area;
    /** The treasury's vault, shared by everyone. */
    private final SimpleContainer vault = new SimpleContainer(VAULT_SIZE);

    public Castle() {
        vault.addListener(v -> setDirty());
    }

    /** Who set an artifact on its pedestal, who else was at the castle, and on which day of the world. */
    public record Brought(String by, List<String> with, long day) {
    }

    static final class Progress {
        int stage;
        int[] counts = new int[0];
    }

    public static Castle get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(Castle::new, Castle::load), NAME);
    }

    public boolean exists() {
        return gate != null;
    }

    public boolean found() {
        return found;
    }

    public String foundBy() {
        return foundBy;
    }

    public Direction front() {
        return front;
    }

    /** Where a spot of the castle's design is in the world. Only while it exists. */
    public BlockPos world(BlockPos local) {
        return world(gate, front, local);
    }

    static BlockPos world(BlockPos gate, Direction front, BlockPos local) {
        Rotation rotation = BuildingPlacer.rotation(front);
        return gate.offset(StructureTemplate.calculateRelativePosition(
                new StructurePlaceSettings().setRotation(rotation), local.subtract(CastleBuilds.GATE)));
    }

    /** Everything from the castle's outermost corners, at ground level and up. */
    static BoundingBox footprint(BlockPos gate, Direction front) {
        return BoundingBox.fromCorners(world(gate, front, CastleBuilds.MIN), world(gate, front, CastleBuilds.MAX));
    }

    /** Whether a spot is on the castle grounds: its footprint and {@link #MARGIN} blocks round it. */
    public boolean contains(Level level, BlockPos pos) {
        if (gate == null || level.dimension() != Level.OVERWORLD) {
            return false;
        }
        if (area == null) {
            BoundingBox box = footprint(gate, front);
            area = new BoundingBox(box.minX() - MARGIN, box.minY() - DEPTH, box.minZ() - MARGIN,
                    box.maxX() + MARGIN, level.getMaxBuildHeight(), box.maxZ() + MARGIN);
        }
        return area.isInside(pos);
    }

    /** The castle whose grounds hold this spot, or null. */
    public static Castle at(Level level, BlockPos pos) {
        if (level instanceof ServerLevel server) {
            Castle castle = get(server.getServer());
            return castle.contains(level, pos) ? castle : null;
        }
        return null;
    }

    void moveTo(BlockPos gate, Direction front) {
        this.gate = gate == null ? null : gate.immutable();
        this.front = front;
        area = null;
        setDirty();
    }

    /** Forgets everything, as if the world never had a castle. The blocks stay. */
    public void clear() {
        moveTo(null, Direction.NORTH);
        pending = false;
        found = false;
        foundBy = "";
        mapId = -1;
        mapGiven.clear();
        wings.clear();
        owned.clear();
        chosen.clear();
        artifacts.clear();
        pedestals = false;
        vault.clearContent();
    }

    public SimpleContainer vault() {
        return vault;
    }

    // ---- Wings ----

    /** How many stages of the wing are done: 0 is the ruin. */
    public int stage(CastleWing wing) {
        Progress p = wings.get(wing);
        return p == null ? 0 : p.stage;
    }

    public boolean restored(CastleWing wing) {
        return wing.open() && stage(wing) >= wing.stages().size();
    }

    /** Whether every wing is restored, which puts the rest of the walls back up too. */
    public boolean whole() {
        return Arrays.stream(CastleWing.values()).allMatch(this::restored);
    }

    /** Whether the group can work on the wing yet: all but the gatehouse wait until the grounds are cleared. */
    public boolean workable(CastleWing wing) {
        return wing == CastleWing.GATEHOUSE || stage(CastleWing.GATEHOUSE) >= CastleWing.CLEARED;
    }

    /** The stage being worked on, or null if the wing is restored or can't be yet. */
    public CastleWing.Stage current(CastleWing wing) {
        int stage = stage(wing);
        return stage < wing.stages().size() ? wing.stages().get(stage) : null;
    }

    /** How far along goal {@code index} of the current stage is. */
    public int count(CastleWing wing, int index) {
        Progress p = wings.get(wing);
        return p == null || index >= p.counts.length ? 0 : p.counts[index];
    }

    void add(CastleWing wing, int index, int amount) {
        Progress p = wings.computeIfAbsent(wing, w -> new Progress());
        if (p.counts.length <= index) {
            p.counts = Arrays.copyOf(p.counts, index + 1);
        }
        p.counts[index] += amount;
        setDirty();
    }

    void setStage(CastleWing wing, int stage) {
        Progress p = wings.computeIfAbsent(wing, w -> new Progress());
        p.stage = Math.max(0, Math.min(wing.stages().size(), stage));
        p.counts = new int[0];
        setDirty();
    }

    // ---- Furniture ----

    public boolean owns(CastleDecor slot, int option) {
        return option == 0 || owned.getOrDefault(slot, Set.of()).contains(slot.option(option).id());
    }

    public int chosen(CastleDecor slot) {
        return chosen.getOrDefault(slot, 0);
    }

    // ---- Artifacts ----

    /** Who brought an artifact, or null while its pedestal is empty. */
    public Brought brought(Artifact artifact) {
        return artifacts.get(artifact);
    }

    /** Whether an artifact stands in the courtyard, which is what its bonus for everyone will depend on. */
    public boolean has(Artifact artifact) {
        return artifacts.containsKey(artifact);
    }

    public int artifactCount() {
        return artifacts.size();
    }

    /** Remembers an artifact as brought, or as missing again if {@code brought} is null. */
    void setArtifact(Artifact artifact, Brought brought) {
        if (brought == null) {
            artifacts.remove(artifact);
        } else {
            artifacts.put(artifact, brought);
        }
        setDirty();
    }

    // ---- Saving ----

    public static Castle load(CompoundTag tag, HolderLookup.Provider registries) {
        Castle c = new Castle();
        c.pending = tag.getBoolean("pending");
        c.gate = NbtUtils.readBlockPos(tag, "gate").orElse(null);
        Direction front = Direction.byName(tag.getString("front"));
        c.front = front == null ? Direction.NORTH : front;
        c.found = tag.getBoolean("found");
        c.foundBy = tag.getString("found_by");
        c.mapId = tag.contains("map") ? tag.getInt("map") : -1;
        for (Tag t : tag.getList("map_given", Tag.TAG_INT_ARRAY)) {
            c.mapGiven.add(NbtUtils.loadUUID(t));
        }
        CompoundTag wings = tag.getCompound("wings");
        for (CastleWing wing : CastleWing.values()) {
            if (wings.contains(wing.id())) {
                CompoundTag w = wings.getCompound(wing.id());
                Progress p = new Progress();
                p.stage = Math.max(0, Math.min(wing.stages().size(), w.getInt("stage")));
                p.counts = w.getIntArray("counts");
                c.wings.put(wing, p);
            }
        }
        NonNullList<ItemStack> items = NonNullList.withSize(VAULT_SIZE, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag.getCompound("vault"), items, registries);
        for (int i = 0; i < VAULT_SIZE; i++) {
            c.vault.setItem(i, items.get(i));
        }
        c.setDirty(false);
        CompoundTag decor = tag.getCompound("decor");
        for (CastleDecor slot : CastleDecor.values()) {
            if (decor.contains(slot.id())) {
                CompoundTag d = decor.getCompound(slot.id());
                Set<String> owned = new HashSet<>();
                for (Tag t : d.getList("owned", Tag.TAG_STRING)) {
                    owned.add(t.getAsString());
                }
                c.owned.put(slot, owned);
                c.chosen.put(slot, slot.indexOf(d.getString("chosen")));
            }
        }
        c.pedestals = tag.getBoolean("pedestals");
        CompoundTag artifacts = tag.getCompound("artifacts");
        for (Artifact artifact : Artifact.values()) {
            if (artifacts.contains(artifact.id())) {
                CompoundTag a = artifacts.getCompound(artifact.id());
                List<String> with = a.getList("with", Tag.TAG_STRING).stream().map(Tag::getAsString).toList();
                c.artifacts.put(artifact, new Brought(a.getString("by"), with, a.getLong("day")));
            }
        }
        return c;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putBoolean("pending", pending);
        if (gate != null) {
            tag.put("gate", NbtUtils.writeBlockPos(gate));
        }
        tag.putString("front", front.getName());
        tag.putBoolean("found", found);
        tag.putString("found_by", foundBy);
        tag.putInt("map", mapId);
        ListTag given = new ListTag();
        mapGiven.forEach(id -> given.add(NbtUtils.createUUID(id)));
        tag.put("map_given", given);
        CompoundTag w = new CompoundTag();
        wings.forEach((wing, p) -> {
            CompoundTag t = new CompoundTag();
            t.putInt("stage", p.stage);
            t.putIntArray("counts", p.counts);
            w.put(wing.id(), t);
        });
        tag.put("wings", w);
        CompoundTag d = new CompoundTag();
        for (CastleDecor slot : CastleDecor.values()) {
            CompoundTag t = new CompoundTag();
            ListTag list = new ListTag();
            owned.getOrDefault(slot, Set.of()).forEach(id -> list.add(StringTag.valueOf(id)));
            t.put("owned", list);
            t.putString("chosen", slot.option(chosen(slot)).id());
            d.put(slot.id(), t);
        }
        tag.put("decor", d);
        tag.putBoolean("pedestals", pedestals);
        CompoundTag placed = new CompoundTag();
        artifacts.forEach((artifact, brought) -> {
            CompoundTag a = new CompoundTag();
            ListTag with = new ListTag();
            brought.with().forEach(name -> with.add(StringTag.valueOf(name)));
            a.putString("by", brought.by());
            a.put("with", with);
            a.putLong("day", brought.day());
            placed.put(artifact.id(), a);
        });
        tag.put("artifacts", placed);
        NonNullList<ItemStack> items = NonNullList.withSize(VAULT_SIZE, ItemStack.EMPTY);
        for (int i = 0; i < VAULT_SIZE; i++) {
            items.set(i, vault.getItem(i));
        }
        tag.put("vault", ContainerHelper.saveAllItems(new CompoundTag(), items, registries));
        return tag;
    }
}
