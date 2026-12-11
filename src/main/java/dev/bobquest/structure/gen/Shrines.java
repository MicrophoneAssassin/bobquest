package dev.bobquest.structure.gen;

import dev.bobquest.blessing.Blessing;
import dev.bobquest.blessing.Blessings;
import dev.bobquest.blessing.ShrineBlock;
import dev.bobquest.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * Shrines: a 5 by 5 stone platform with the altar ({@link ShrineBlock}) in the middle, under a
 * slab roof on four pillars or ringed by three standing stones. Like buildings they face north,
 * with {@link Blueprint#DOOR} in front. The blessing is the seed's first pick, so
 * {@link #blessingOf} can tell it without building.
 */
public final class Shrines {
    /** Where the altar stands in the blueprint. */
    public static final BlockPos ALTAR = new BlockPos(2, 1, 2);

    private Shrines() {
    }

    /** A shrine found in the world (BuildingType.SHRINE): any blessing but the three at spawn. */
    public static Blueprint wild(RandomSource random) {
        return build(random, Blessing.wild(random, true));
    }

    /** The blessing of a wild shrine built from this seed. */
    public static Blessing blessingOf(long seed) {
        return Blessing.wild(RandomSource.create(seed), true);
    }

    /**
     * A seed for a wild shrine at {@code where}: near spawn it is re-picked until its blessing
     * isn't a rare one (see {@link Blessings#RARE_DISTANCE}).
     */
    public static long seed(RandomSource random, BlockPos where) {
        long seed = random.nextLong();
        for (int i = 0; i < 16 && blessingOf(seed).rare() && !Blessings.farEnough(where); i++) {
            seed = random.nextLong();
        }
        return seed;
    }

    public static Blueprint build(RandomSource random, Blessing blessing) {
        Blueprint b = new Blueprint();
        Style s = Style.random(random);
        BlockState base = s.base();
        BlockState stoneSlab = Blocks.STONE_BRICK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
        b.fill(0, 0, 0, 4, 0, 4, base);
        b.fill(0, 1, 0, 4, 4, 4, Blocks.AIR.defaultBlockState());
        b.set(ALTAR, ModBlocks.SHRINE.get().defaultBlockState().setValue(ShrineBlock.BLESSING, blessing));
        if (random.nextInt(3) < 2) {
            // Four pillars and a slab roof, a lantern hanging over the altar.
            int height = 3;
            for (int x : new int[]{0, 4}) {
                for (int z : new int[]{0, 4}) {
                    b.fill(x, 1, z, x, height, z, base);
                }
            }
            b.fill(0, height + 1, 0, 4, height + 1, 4, random.nextBoolean() ? s.slab(false) : stoneSlab);
            b.set(2, height, 2, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        } else {
            // Three standing stones round the back and sides, lanterns on top.
            int[][] stones = {{0, 2}, {4, 2}, {2, 4}};
            for (int[] st : stones) {
                int height = 2 + random.nextInt(2);
                b.fill(st[0], 1, st[1], st[0], height, st[1], random.nextBoolean() ? base : Blocks.MOSSY_COBBLESTONE.defaultBlockState());
                b.set(st[0], height + 1, st[1], Blocks.LANTERN.defaultBlockState());
            }
        }
        b.set(2, 1, -1, Blocks.AIR.defaultBlockState());
        b.set(2, 2, -1, Blocks.AIR.defaultBlockState());
        b.mark(Blueprint.DOOR, new BlockPos(2, 1, -1));
        b.mark(Blueprint.REACH, new BlockPos(2, 1, 1));
        return b;
    }

    /** The altar's blessing in a blueprint, or null. */
    public static Blessing blessingIn(Blueprint b) {
        BlockState state = b.get(ALTAR);
        return state != null && state.is(ModBlocks.SHRINE.get()) ? state.getValue(ShrineBlock.BLESSING) : null;
    }
}
