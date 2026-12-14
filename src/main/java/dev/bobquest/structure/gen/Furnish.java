package dev.bobquest.structure.gen;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import dev.bobquest.registry.ModBlocks;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.BlastFurnaceBlock;
import net.minecraft.world.level.block.GrindstoneBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.SmokerBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.FurnaceBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Furnishes one floor of a room: furniture goes against the walls, beds with their heads to the
 * wall, and a piece is only kept if every piece placed so far can still be reached on foot from
 * the room's entrance. Cells are (x, z) on the floor at height {@code y}.
 */
final class Furnish {
    enum Item {
        BED, CHEST, CRAFTING_TABLE, BARREL, FURNACE, BOOKSHELF,
        ANVIL, SMITHING_TABLE, GRINDSTONE, BLAST_FURNACE, SMOKER, CAULDRON, BREWING_STAND, COOKING_POT, BOUNTY_BOARD
    }

    static final Block[] RUGS = {Blocks.RED_CARPET, Blocks.BROWN_CARPET, Blocks.GREEN_CARPET, Blocks.LIGHT_GRAY_CARPET, null};
    private static final Block[] BEDS = {Blocks.RED_BED, Blocks.WHITE_BED, Blocks.BROWN_BED, Blocks.BLUE_BED, Blocks.GREEN_BED};

    private final Blueprint b;
    private final RandomSource random;
    private final int y, x1, z1, x2, z2;
    private final Set<Long> reserved = new HashSet<>();
    /** Furniture by cell; each piece is one group of cells. */
    private final Map<Long, Integer> used = new HashMap<>();
    private final List<long[]> groups = new ArrayList<>();
    private long entrance;
    /** Loot table for chests and barrels placed here, or null to leave them to the structure's loot. */
    private String loot;

    Furnish(Blueprint b, RandomSource random, int y, int x1, int z1, int x2, int z2) {
        this.b = b;
        this.random = random;
        this.y = y;
        this.x1 = x1;
        this.z1 = z1;
        this.x2 = x2;
        this.z2 = z2;
    }

    static long key(int x, int z) {
        return ((long) x << 32) | (z & 0xFFFFFFFFL);
    }

    private static int kx(long key) {
        return (int) (key >> 32);
    }

    private static int kz(long key) {
        return (int) key;
    }

    void entrance(int x, int z) {
        entrance = key(x, z);
        reserved.add(entrance);
    }

    void loot(String lootTable) {
        loot = lootTable;
    }

    void reserve(Set<Long> cells) {
        reserved.addAll(cells);
    }

    /** Places a piece at a fixed cell, facing a direction, without checks. */
    void placeAt(int x, int z, Item item, Direction facing) {
        groups.add(new long[]{key(x, z)});
        used.put(key(x, z), groups.size() - 1);
        set(x, z, single(item, facing));
    }

    private void set(int x, int z, BlockState state) {
        b.set(x, y, z, state);
        if (loot != null && (state.is(Blocks.CHEST) || state.is(Blocks.BARREL))) {
            b.loot(new BlockPos(x, y, z), loot);
        }
    }

    /**
     * Up to {@code count} tables away from the walls, each a fence topped with a pressure plate
     * and a stair for a chair on two opposite sides, with a free cell all round so they can be
     * walked between. Tables go in before wall furniture so they get the middle of the room.
     */
    void tables(int count) {
        boolean alongX = x2 - x1 >= z2 - z1;
        Direction side = alongX ? Direction.NORTH : Direction.WEST;
        List<long[]> spots = new ArrayList<>();
        for (int x = x1 + 2; x <= x2 - 2; x++) {
            for (int z = z1 + 2; z <= z2 - 2; z++) {
                spots.add(new long[]{key(x, z)});
            }
        }
        shuffle(spots);
        int placed = 0;
        for (long[] spot : spots) {
            if (placed >= count) {
                break;
            }
            int tx = kx(spot[0]), tz = kz(spot[0]);
            long[] cells = {spot[0], key(tx + side.getStepX(), tz + side.getStepZ()),
                    key(tx - side.getStepX(), tz - side.getStepZ())};
            if (!fits(cells, true) || !claim(cells)) {
                continue;
            }
            b.set(tx, y, tz, Blocks.OAK_FENCE.defaultBlockState());
            b.set(tx, y + 1, tz, Blocks.OAK_PRESSURE_PLATE.defaultBlockState());
            for (Direction d : new Direction[]{side, side.getOpposite()}) {
                b.set(tx + d.getStepX(), y, tz + d.getStepZ(), Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, d));
            }
            placed++;
        }
    }

    /** Whether cells are inside, free and not reserved; with {@code apart}, no other furniture touches them either. */
    private boolean fits(long[] cells, boolean apart) {
        for (long c : cells) {
            if (!inside(c) || used.containsKey(c) || reserved.contains(c)) {
                return false;
            }
            if (apart) {
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (used.containsKey(key(kx(c) + dx, kz(c) + dz))) {
                            return false;
                        }
                    }
                }
            }
        }
        return true;
    }

    /** Takes cells for one piece if everything stays reachable afterwards. */
    private boolean claim(long[] cells) {
        groups.add(cells);
        for (long c : cells) {
            used.put(c, groups.size() - 1);
        }
        if (!allReachable()) {
            for (long c : cells) {
                used.remove(c);
            }
            groups.removeLast();
            return false;
        }
        return true;
    }

    private void shuffle(List<long[]> list) {
        for (int i = list.size() - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            long[] t = list.get(i);
            list.set(i, list.get(j));
            list.set(j, t);
        }
    }

    /** Places each item at the first free wall spot that keeps everything reachable; skips it if none does. */
    void place(List<Item> items) {
        for (Item item : items) {
            List<long[]> spots = new ArrayList<>();
            for (int x = x1; x <= x2; x++) {
                for (int z = z1; z <= z2; z++) {
                    for (Direction wall : walls(x, z)) {
                        spots.add(new long[]{key(x, z), wall.get2DDataValue()});
                    }
                }
            }
            shuffle(spots);
            for (long[] spot : spots) {
                if (tryPlace(item, spot[0], Direction.from2DDataValue((int) spot[1]))) {
                    break;
                }
            }
        }
    }

    private List<Direction> walls(int x, int z) {
        List<Direction> out = new ArrayList<>(2);
        if (z == z1) out.add(Direction.NORTH);
        if (z == z2) out.add(Direction.SOUTH);
        if (x == x1) out.add(Direction.WEST);
        if (x == x2) out.add(Direction.EAST);
        return out;
    }

    private boolean tryPlace(Item item, long cell, Direction wall) {
        Direction inward = wall.getOpposite();
        long[] cells = item == Item.BED
                ? new long[]{cell, key(kx(cell) + inward.getStepX(), kz(cell) + inward.getStepZ())}
                : new long[]{cell};
        if (!fits(cells, false) || !claim(cells)) {
            return false;
        }
        if (item == Item.BED) {
            Block bed = BEDS[random.nextInt(BEDS.length)];
            BlockState state = bed.defaultBlockState().setValue(BedBlock.FACING, wall);
            b.set(kx(cells[0]), y, kz(cells[0]), state.setValue(BedBlock.PART, BedPart.HEAD));
            b.set(kx(cells[1]), y, kz(cells[1]), state.setValue(BedBlock.PART, BedPart.FOOT));
        } else {
            set(kx(cell), kz(cell), single(item, inward));
        }
        return true;
    }

    private static BlockState single(Item item, Direction facing) {
        return switch (item) {
            case CHEST -> Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing);
            case BARREL -> Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP);
            case FURNACE -> Blocks.FURNACE.defaultBlockState().setValue(FurnaceBlock.FACING, facing);
            case CRAFTING_TABLE -> Blocks.CRAFTING_TABLE.defaultBlockState();
            case BOOKSHELF -> Blocks.BOOKSHELF.defaultBlockState();
            case ANVIL -> Blocks.ANVIL.defaultBlockState().setValue(AnvilBlock.FACING, facing.getClockWise());
            case SMITHING_TABLE -> Blocks.SMITHING_TABLE.defaultBlockState();
            case GRINDSTONE -> Blocks.GRINDSTONE.defaultBlockState().setValue(GrindstoneBlock.FACE, AttachFace.FLOOR)
                    .setValue(GrindstoneBlock.FACING, facing);
            case BLAST_FURNACE -> Blocks.BLAST_FURNACE.defaultBlockState().setValue(BlastFurnaceBlock.FACING, facing);
            case SMOKER -> Blocks.SMOKER.defaultBlockState().setValue(SmokerBlock.FACING, facing);
            case CAULDRON -> Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3);
            case BREWING_STAND -> Blocks.BREWING_STAND.defaultBlockState();
            case COOKING_POT -> ModBlocks.COOKING_POT.get().defaultBlockState();
            case BOUNTY_BOARD -> ModBlocks.BOUNTY_BOARD.get().defaultBlockState()
                    .setValue(dev.bobquest.bounty.BountyBoardBlock.FACING, facing);
            case BED -> throw new IllegalArgumentException("beds take two cells");
        };
    }

    private boolean inside(long c) {
        int x = kx(c), z = kz(c);
        return x >= x1 && x <= x2 && z >= z1 && z <= z2;
    }

    /** Free cells reachable from the entrance. */
    private Set<Long> reach() {
        Set<Long> seen = new HashSet<>();
        ArrayDeque<Long> queue = new ArrayDeque<>();
        seen.add(entrance);
        queue.add(entrance);
        while (!queue.isEmpty()) {
            long c = queue.poll();
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                long n = key(kx(c) + dir.getStepX(), kz(c) + dir.getStepZ());
                if (inside(n) && !used.containsKey(n) && seen.add(n)) {
                    queue.add(n);
                }
            }
        }
        return seen;
    }

    private boolean allReachable() {
        Set<Long> reached = reach();
        for (long[] group : groups) {
            boolean ok = false;
            for (long c : group) {
                for (Direction dir : Direction.Plane.HORIZONTAL) {
                    ok |= reached.contains(key(kx(c) + dir.getStepX(), kz(c) + dir.getStepZ()));
                }
            }
            if (!ok) {
                return false;
            }
        }
        return true;
    }

    /** A carpet in the middle of the room, on free floor; {@code null} for none. */
    void rug(Block carpet) {
        if (carpet == null) {
            return;
        }
        int cx = (x1 + x2) / 2, cz = (z1 + z2) / 2;
        for (int x = Math.max(x1 + 1, cx - 1); x <= Math.min(x2 - 1, cx + 1); x++) {
            for (int z = Math.max(z1 + 1, cz - 1); z <= Math.min(z2 - 1, cz + 1); z++) {
                if (!used.containsKey(key(x, z)) && Blueprint.isAirLike(b.get(x, y, z))) {
                    b.set(x, y, z, carpet.defaultBlockState());
                }
            }
        }
    }

    /** A lantern hanging from the ceiling (two blocks above the floor's headroom) in the middle. */
    void lantern(BlockState lantern) {
        int cx = (x1 + x2) / 2, cz = (z1 + z2) / 2;
        if (Blueprint.isAirLike(b.get(cx, y + 2, cz))) {
            b.set(cx, y + 2, cz, lantern);
        }
    }

    /** Marks the reachable free cell nearest the middle as a spot that must be reachable from the door. */
    void markReach() {
        int cx = (x1 + x2) / 2, cz = (z1 + z2) / 2;
        long best = entrance;
        int bestDist = Integer.MAX_VALUE;
        for (long c : reach()) {
            int dist = Math.abs(kx(c) - cx) + Math.abs(kz(c) - cz);
            if (dist < bestDist) {
                best = c;
                bestDist = dist;
            }
        }
        b.mark(Blueprint.REACH, new BlockPos(kx(best), y, kz(best)));
    }
}
