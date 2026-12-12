package dev.bobquest.structure.gen;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A generated build in local coordinates: x runs along the front, z goes back from it, y up. The
 * front faces north (towards -z). Coordinates may be negative (roof overhangs); {@link #toTemplate}
 * shifts everything so the lowest corner is 0,0,0. Positions never set are left as they are in
 * the world, like structure void.
 *
 * <p>Named points mark spots that matter: {@link #DOOR} is where you stand outside the front door,
 * and every {@link #REACH} point must be reachable on foot from there (the GameTests check this).
 */
public class Blueprint {
    public static final String DOOR = "door";
    public static final String REACH = "reach";
    /** Where a guarded place wants its stash (see the encounter package), if the generator cares. */
    public static final String STASH = "stash";

    private final Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();
    private final Map<String, List<BlockPos>> points = new HashMap<>();
    /** Block entity data for some blocks, such as a chest's own loot table. */
    private final Map<BlockPos, CompoundTag> data = new HashMap<>();

    public void set(int x, int y, int z, BlockState state) {
        blocks.put(new BlockPos(x, y, z), state);
    }

    public void set(BlockPos pos, BlockState state) {
        blocks.put(pos.immutable(), state);
    }

    public void fill(int x0, int y0, int z0, int x1, int y1, int z1, BlockState state) {
        for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) {
            for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++) {
                for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) {
                    set(x, y, z, state);
                }
            }
        }
    }

    /** Sets a block only where nothing is set yet. */
    public void setIfEmpty(int x, int y, int z, BlockState state) {
        blocks.putIfAbsent(new BlockPos(x, y, z), state);
    }

    public void remove(BlockPos pos) {
        blocks.remove(pos);
        data.remove(pos);
    }

    /**
     * Gives the container at a position its own loot table, which the structure's chest loot
     * processor then leaves alone.
     */
    public void loot(BlockPos pos, String lootTable) {
        CompoundTag tag = new CompoundTag();
        tag.putString("LootTable", lootTable);
        data.put(pos.immutable(), tag);
    }

    /** The loot table set on a container with {@link #loot}, or null. */
    public String lootAt(BlockPos pos) {
        CompoundTag tag = data.get(pos);
        return tag == null ? null : tag.getString("LootTable");
    }

    /** The block set at a position, or null if none is. */
    public BlockState get(BlockPos pos) {
        return blocks.get(pos);
    }

    public BlockState get(int x, int y, int z) {
        return blocks.get(new BlockPos(x, y, z));
    }

    public boolean isSet(int x, int y, int z) {
        return blocks.containsKey(new BlockPos(x, y, z));
    }

    public Map<BlockPos, BlockState> blocks() {
        return blocks;
    }

    public void mark(String name, BlockPos pos) {
        points.computeIfAbsent(name, k -> new ArrayList<>()).add(pos.immutable());
    }

    public List<BlockPos> points(String name) {
        return points.getOrDefault(name, List.of());
    }

    public BlockPos door() {
        return points(DOOR).getFirst();
    }

    /** The lowest corner of everything set. */
    public BlockPos min() {
        int x = Integer.MAX_VALUE, y = Integer.MAX_VALUE, z = Integer.MAX_VALUE;
        for (BlockPos p : blocks.keySet()) {
            x = Math.min(x, p.getX());
            y = Math.min(y, p.getY());
            z = Math.min(z, p.getZ());
        }
        return new BlockPos(x, y, z);
    }

    public BlockPos max() {
        int x = Integer.MIN_VALUE, y = Integer.MIN_VALUE, z = Integer.MIN_VALUE;
        for (BlockPos p : blocks.keySet()) {
            x = Math.max(x, p.getX());
            y = Math.max(y, p.getY());
            z = Math.max(z, p.getZ());
        }
        return new BlockPos(x, y, z);
    }

    public Vec3i size() {
        BlockPos lo = min(), hi = max();
        return new Vec3i(hi.getX() - lo.getX() + 1, hi.getY() - lo.getY() + 1, hi.getZ() - lo.getZ() + 1);
    }

    /** A structure template of this blueprint, with its lowest corner at 0,0,0 (see {@link #min()}). */
    public StructureTemplate toTemplate(HolderGetter<Block> blockLookup) {
        BlockPos lo = min();
        Vec3i size = size();
        Map<BlockState, Integer> index = new LinkedHashMap<>();
        ListTag palette = new ListTag();
        ListTag list = new ListTag();
        for (Map.Entry<BlockPos, BlockState> e : blocks.entrySet()) {
            int state = index.computeIfAbsent(e.getValue(), s -> {
                palette.add(NbtUtils.writeBlockState(s));
                return palette.size() - 1;
            });
            BlockPos p = e.getKey().subtract(lo);
            CompoundTag block = new CompoundTag();
            block.put("pos", intList(p.getX(), p.getY(), p.getZ()));
            block.putInt("state", state);
            CompoundTag nbt = data.get(e.getKey());
            if (nbt != null && e.getValue().hasBlockEntity()) {
                block.put("nbt", nbt.copy());
            }
            list.add(block);
        }
        CompoundTag tag = new CompoundTag();
        tag.putInt("DataVersion", SharedConstants.getCurrentVersion().getDataVersion().getVersion());
        tag.put("size", intList(size.getX(), size.getY(), size.getZ()));
        tag.put("palette", palette);
        tag.put("blocks", list);
        tag.put("entities", new ListTag());
        StructureTemplate template = new StructureTemplate();
        template.load(blockLookup, tag);
        return template;
    }

    private static ListTag intList(int... values) {
        ListTag list = new ListTag();
        for (int v : values) {
            list.add(IntTag.valueOf(v));
        }
        return list;
    }

    static boolean isAirLike(BlockState state) {
        return state == null || state.isAir() || state.is(Blocks.STRUCTURE_VOID);
    }
}
