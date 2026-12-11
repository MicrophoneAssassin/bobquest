package dev.bobquest.structure.gen;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Things in a town that aren't buildings you walk into: a well for the square and fenced fields.
 * Like buildings they face north, with the spot in front of their way in marked {@link Blueprint#DOOR}.
 */
public final class Yards {
    private static final Block[] CROPS = {Blocks.WHEAT, Blocks.CARROTS, Blocks.POTATOES, Blocks.BEETROOTS};

    private Yards() {
    }

    /** A 5 by 5 well: a stone rim round a shaft of water, four posts and a little roof. */
    public static Blueprint well(RandomSource random) {
        Blueprint b = new Blueprint();
        Style s = Style.random(random);
        b.fill(0, 0, 0, 4, 0, 4, s.base());
        b.fill(1, -2, 1, 3, -1, 3, s.base());
        b.fill(2, -2, 2, 2, 0, 2, Blocks.WATER.defaultBlockState());
        for (int x = 1; x <= 3; x++) {
            for (int z = 1; z <= 3; z++) {
                if (x != 2 || z != 2) {
                    b.set(x, 1, z, Blocks.COBBLESTONE.defaultBlockState());
                }
            }
        }
        b.set(2, 1, 2, Blocks.AIR.defaultBlockState());
        b.fill(1, 2, 1, 3, 2, 3, Blocks.AIR.defaultBlockState());
        for (int x : new int[]{1, 3}) {
            for (int z : new int[]{1, 3}) {
                b.set(x, 2, z, s.fence().defaultBlockState());
            }
        }
        b.fill(1, 3, 1, 3, 3, 3, s.slab(false));
        b.fill(2, 1, 0, 2, 2, 0, Blocks.AIR.defaultBlockState());
        b.mark(Blueprint.DOOR, new BlockPos(2, 1, 0));
        return b;
    }

    /**
     * A field of one crop, 7 or 9 wide and 5 to 9 deep: farmland watered by a channel down the
     * middle, a log edge with a fence on it, and a gate at the front.
     */
    public static Blueprint field(RandomSource random) {
        Blueprint b = new Blueprint();
        int w = Houses.odd(random, 7, 9), d = Houses.odd(random, 5, 9);
        Block crop = CROPS[random.nextInt(CROPS.length)];
        int mid = (d - 1) / 2;
        BlockState fence = Blocks.OAK_FENCE.defaultBlockState();
        BlockState logX = Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        BlockState logZ = Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z);
        b.fill(0, 0, 0, w - 1, 0, 0, logX);
        b.fill(0, 0, d - 1, w - 1, 0, d - 1, logX);
        b.fill(0, 0, 1, 0, 0, d - 2, logZ);
        b.fill(w - 1, 0, 1, w - 1, 0, d - 2, logZ);
        Houses.perimeter(b, w, d, 1, 1, fence);
        for (int x = 1; x <= w - 2; x++) {
            for (int z = 1; z <= d - 2; z++) {
                if (z == mid) {
                    b.set(x, 0, z, Blocks.WATER.defaultBlockState());
                    b.set(x, 1, z, Blocks.AIR.defaultBlockState());
                } else {
                    b.set(x, 0, z, Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, FarmBlock.MAX_MOISTURE));
                    int age = 2 + random.nextInt(((CropBlock) crop).getMaxAge() - 1);
                    b.set(x, 1, z, ((CropBlock) crop).getStateForAge(age));
                }
            }
        }
        int gate = w / 2;
        b.set(gate, 1, 0, Blocks.OAK_FENCE_GATE.defaultBlockState().setValue(FenceGateBlock.FACING, Direction.NORTH));
        b.set(gate, 0, -1, Blocks.DIRT_PATH.defaultBlockState());
        b.fill(gate, 1, -1, gate, 2, -1, Blocks.AIR.defaultBlockState());
        b.mark(Blueprint.DOOR, new BlockPos(gate, 1, -1));
        if (random.nextBoolean()) {
            b.set(0, 1, d - 1, Blocks.COMPOSTER.defaultBlockState());
        }
        return b;
    }
}
