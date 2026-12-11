package dev.bobquest.structure.gen;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;

/**
 * Stone watchtowers: a square shaft with a ladder up the back wall, arrow slits, an optional
 * middle floor, and a lookout platform that overhangs the shaft on stone corbels. The top is
 * either battlements or a pyramid roof on posts.
 */
public final class Towers {
    private Towers() {
    }

    public static Blueprint watchtower(RandomSource random) {
        Blueprint b = new Blueprint();
        Style s = Style.random(random);
        boolean bricks = s.base() == Blocks.STONE_BRICKS.defaultBlockState();
        Block wallTop = bricks ? Blocks.STONE_BRICK_WALL : Blocks.COBBLESTONE_WALL;
        Block corbel = bricks ? Blocks.STONE_BRICK_STAIRS : Blocks.COBBLESTONE_STAIRS;
        int size = random.nextBoolean() ? 5 : 7;
        int height = 10 + random.nextInt(6);
        int c = size / 2;
        BlockState air = Blocks.AIR.defaultBlockState();

        // Footing one block wider than the shaft, the shaft, and its hollow inside.
        b.fill(-1, 0, -1, size, 0, size, s.base());
        b.fill(1, 0, 1, size - 2, 0, size - 2, s.floor());
        Houses.perimeter(b, size, size, 1, height - 1, s.base());
        b.fill(1, 1, 1, size - 2, height - 1, size - 2, air);

        // Door and the spot in front of it.
        b.set(c, 1, 0, s.door().defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH).setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        b.set(c, 2, 0, s.door().defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH).setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        b.fill(c, 1, -1, c, 2, -1, air);
        b.mark(Blueprint.DOOR, new BlockPos(c, 1, -1));

        // Arrow slits on three sides (the ladder needs the back wall), two levels.
        for (int y : new int[]{height / 2, height - 3}) {
            b.set(c, y, 0, air);
            b.set(0, y, c, air);
            b.set(size - 1, y, c, air);
        }

        // A middle floor in tall towers.
        if (height >= 13) {
            int mid = height / 2 - 1;
            b.fill(1, mid, 1, size - 2, mid, size - 2, s.floor());
            b.set(size - 2, mid + 1, 1, Blocks.BARREL.defaultBlockState());
            b.mark(Blueprint.REACH, new BlockPos(c, mid + 1, c));
        }

        // Lookout platform, overhanging by one on upside-down stair corbels.
        b.fill(-1, height, -1, size, height, size, s.base());
        b.fill(0, height, 0, size - 1, height, size - 1, s.floor());
        for (int i = -1; i <= size; i++) {
            b.set(i, height - 1, -1, corbel.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH).setValue(StairBlock.HALF, Half.TOP));
            b.set(i, height - 1, size, corbel.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH).setValue(StairBlock.HALF, Half.TOP));
            b.set(-1, height - 1, i, corbel.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST).setValue(StairBlock.HALF, Half.TOP));
            b.set(size, height - 1, i, corbel.defaultBlockState().setValue(StairBlock.FACING, Direction.WEST).setValue(StairBlock.HALF, Half.TOP));
        }
        b.fill(-1, height + 1, -1, size, height + 4, size, air);

        // Ladder up the back wall, through any middle floor and the platform.
        b.fill(c, 1, size - 2, c, height, size - 2, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH));

        // Ground floor: a chest and a crafting table by the door.
        b.set(1, 1, 1, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.EAST));
        b.set(size - 2, 1, 1, Blocks.CRAFTING_TABLE.defaultBlockState());
        b.mark(Blueprint.REACH, new BlockPos(c, 1, c));

        if (random.nextBoolean()) {
            // Battlements: a wall around the edge, with a chest in a corner.
            for (int i = -1; i <= size; i++) {
                b.set(i, height + 1, -1, wallTop.defaultBlockState());
                b.set(i, height + 1, size, wallTop.defaultBlockState());
                b.set(-1, height + 1, i, wallTop.defaultBlockState());
                b.set(size, height + 1, i, wallTop.defaultBlockState());
            }
            for (int x : new int[]{-1, size}) {
                for (int z : new int[]{-1, size}) {
                    b.set(x, height + 2, z, Blocks.LANTERN.defaultBlockState());
                }
            }
        } else {
            // Corner posts, a railing, and a pyramid roof with a lantern under the peak.
            for (int i = -1; i <= size; i++) {
                b.set(i, height + 1, -1, s.fence().defaultBlockState());
                b.set(i, height + 1, size, s.fence().defaultBlockState());
                b.set(-1, height + 1, i, s.fence().defaultBlockState());
                b.set(size, height + 1, i, s.fence().defaultBlockState());
            }
            for (int x : new int[]{-1, size}) {
                for (int z : new int[]{-1, size}) {
                    b.fill(x, height + 1, z, x, height + 4, z, s.frame(Direction.Axis.Y));
                }
            }
            int peak = height + 4;
            for (int k = 0; ; k++) {
                int lo = -2 + k, hi = size + 1 - k, y = height + 4 + k;
                if (lo > hi) {
                    break;
                }
                if (lo == hi) {
                    b.set(lo, y, lo, s.roofBlock());
                    peak = y;
                    break;
                }
                for (int i = lo; i <= hi; i++) {
                    b.set(i, y, lo, s.stairs(Direction.SOUTH, false));
                    b.set(i, y, hi, s.stairs(Direction.NORTH, false));
                    b.set(lo, y, i, s.stairs(Direction.EAST, false));
                    b.set(hi, y, i, s.stairs(Direction.WEST, false));
                }
                for (int x = lo + 1; x <= hi - 1; x++) {
                    for (int z = lo + 1; z <= hi - 1; z++) {
                        b.setIfEmpty(x, y, z, air);
                    }
                }
                peak = y + 1;
            }
            int center = (size - 1) / 2;
            b.set(center, peak - 1, center, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }
        b.set(0, height + 1, 0, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH));
        b.mark(Blueprint.REACH, new BlockPos(c, height + 1, c - 1));
        return b;
    }
}
