package dev.bobquest.structure.gen;

import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * The materials of one building, picked by its seed. Oak and cobblestone/stone bricks are the
 * neutral materials the biome palettes swap (oak turns spruce in a taiga, cobblestone sandstone in
 * a desert), so most choices here use them; roofs may use spruce or dark oak for contrast.
 */
public final class Style {
    private final Block base, frame, wall, floor, roofStairs, roofSlab, roofBlock, door, fence;

    public Style(Block base, Block frame, Block wall, Block floor, Block roofStairs, Block roofSlab, Block roofBlock,
                 Block door, Block fence) {
        this.base = base;
        this.frame = frame;
        this.wall = wall;
        this.floor = floor;
        this.roofStairs = roofStairs;
        this.roofSlab = roofSlab;
        this.roofBlock = roofBlock;
        this.door = door;
        this.fence = fence;
    }

    private static final Block[] BASES = {Blocks.COBBLESTONE, Blocks.STONE_BRICKS};
    private static final Block[] FRAMES = {Blocks.OAK_LOG, Blocks.STRIPPED_OAK_LOG, Blocks.SPRUCE_LOG};
    private static final Block[] WALLS = {Blocks.OAK_PLANKS, Blocks.WHITE_TERRACOTTA, Blocks.OAK_PLANKS, Blocks.MUD_BRICKS};
    private static final Block[][] ROOFS = {
            {Blocks.SPRUCE_STAIRS, Blocks.SPRUCE_SLAB, Blocks.SPRUCE_PLANKS},
            {Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_SLAB, Blocks.DARK_OAK_PLANKS},
            {Blocks.OAK_STAIRS, Blocks.OAK_SLAB, Blocks.OAK_PLANKS},
    };

    public static Style random(RandomSource random) {
        Block[] roof = ROOFS[random.nextInt(ROOFS.length)];
        return new Style(pick(random, BASES), pick(random, FRAMES), pick(random, WALLS),
                random.nextInt(3) == 0 ? Blocks.SPRUCE_PLANKS : Blocks.OAK_PLANKS,
                roof[0], roof[1], roof[2], random.nextBoolean() ? Blocks.OAK_DOOR : Blocks.SPRUCE_DOOR, Blocks.OAK_FENCE);
    }

    private static Block pick(RandomSource random, Block[] blocks) {
        return blocks[random.nextInt(blocks.length)];
    }

    public Block door() {
        return door;
    }

    public Block fence() {
        return fence;
    }

    public BlockState base() {
        return base.defaultBlockState();
    }

    public BlockState wall() {
        return wall.defaultBlockState();
    }

    public BlockState floor() {
        return floor.defaultBlockState();
    }

    /** A frame log lying along an axis. */
    public BlockState frame(Direction.Axis axis) {
        BlockState state = frame.defaultBlockState();
        return state.hasProperty(RotatedPillarBlock.AXIS) ? state.setValue(RotatedPillarBlock.AXIS, axis) : state;
    }

    /** A roof stair that rises towards {@code up}. */
    public BlockState stairs(Direction up, boolean upsideDown) {
        return roofStairs.defaultBlockState().setValue(StairBlock.FACING, up).setValue(StairBlock.HALF, upsideDown ? Half.TOP : Half.BOTTOM);
    }

    public BlockState slab(boolean top) {
        return roofSlab.defaultBlockState().setValue(SlabBlock.TYPE, top ? SlabType.TOP : SlabType.BOTTOM);
    }

    public BlockState roofBlock() {
        return roofBlock.defaultBlockState();
    }
}
