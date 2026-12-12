package dev.bobquest.encounter;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import it.unimi.dsi.fastutil.longs.Long2IntLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Finds where things can stand inside a building nobody planned for it. It walks in from the edge of
 * the structure the way a player would (steps, short drops, ladders, wooden doors), so everything it
 * returns can be reached on foot: no sealed rooms, and no roofs without a way up. A structure with
 * no way in from its edge, like a buried one, falls back to every spot with a floor and headroom.
 */
public final class SpotFinder {
    /** How far around the pieces the walk starts and guards may stand. */
    public static final int MARGIN = 3;
    private static final int MAX_DROP = 3;
    private static final int MAX_NODES = 60_000;

    /** A floor with room to stand. {@code steps} counts from the edge; {@code inside} is within a piece's own box. */
    public record Spot(BlockPos pos, int steps, boolean inside) {
    }

    private final BlockGetter level;
    private final List<BoundingBox> pieces;
    private final LongSet columns = new LongOpenHashSet();
    private final int minY;
    private final int maxY;
    /** Treated as solid: where the stash is about to go. */
    private BlockPos blocked;

    public SpotFinder(BlockGetter level, Collection<BoundingBox> pieces) {
        this.level = level;
        this.pieces = List.copyOf(pieces);
        int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
        for (BoundingBox box : pieces) {
            for (int x = box.minX() - MARGIN; x <= box.maxX() + MARGIN; x++) {
                for (int z = box.minZ() - MARGIN; z <= box.maxZ() + MARGIN; z++) {
                    columns.add(BlockPos.asLong(x, 0, z));
                }
            }
            low = Math.min(low, box.minY() - MARGIN);
            high = Math.max(high, box.maxY() + 2);
        }
        minY = low;
        maxY = high;
    }

    /** Every spot to stand, as if {@code blocked} (may be null) were filled in. */
    public List<Spot> find(BlockPos blocked) {
        this.blocked = blocked;
        Long2IntLinkedOpenHashMap steps = walk();
        List<Spot> spots = new ArrayList<>();
        steps.long2IntEntrySet().fastForEach(e -> addIfRoomy(spots, BlockPos.of(e.getLongKey()), e.getIntValue()));
        if (spots.stream().noneMatch(Spot::inside)) {
            spots.clear();
            for (long column : columns) {
                for (int y = minY; y <= maxY; y++) {
                    BlockPos pos = new BlockPos(BlockPos.getX(column), y, BlockPos.getZ(column));
                    if (walkable(pos)) {
                        addIfRoomy(spots, pos, 0);
                    }
                }
            }
        }
        return spots;
    }

    private Long2IntLinkedOpenHashMap walk() {
        Long2IntLinkedOpenHashMap steps = new Long2IntLinkedOpenHashMap();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        for (long column : columns) {
            int x = BlockPos.getX(column), z = BlockPos.getZ(column);
            if (columns.contains(BlockPos.asLong(x + 1, 0, z)) && columns.contains(BlockPos.asLong(x - 1, 0, z))
                    && columns.contains(BlockPos.asLong(x, 0, z + 1)) && columns.contains(BlockPos.asLong(x, 0, z - 1))) {
                continue;
            }
            // The ground here: the spot nearest the structure's own floor, and the highest one in case that is a cave.
            BlockPos nearest = null, highest = null;
            int floorY = minY + MARGIN + 1;
            for (int y = minY; y <= maxY; y++) {
                BlockPos pos = new BlockPos(x, y, z);
                if (walkable(pos)) {
                    highest = pos;
                    if (nearest == null || Math.abs(y - floorY) < Math.abs(nearest.getY() - floorY)) {
                        nearest = pos;
                    }
                }
            }
            if (nearest != null) {
                visit(nearest, 0, steps, queue);
                visit(highest, 0, steps, queue);
            }
        }
        while (!queue.isEmpty() && steps.size() < MAX_NODES) {
            BlockPos at = queue.poll();
            int next = steps.get(at.asLong()) + 1;
            // Up a ladder, or a jump to one that starts above a gap.
            if (climbable(at) || climbable(at.above())) {
                visit(at.above(), next, steps, queue);
            }
            if (climbable(at.below())) {
                visit(at.below(), next, steps, queue);
            }
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos to = at.relative(side);
                if (open(at.above(2))) {
                    visit(to.above(), next, steps, queue);
                }
                // Fall until something holds; the way over the edge must be clear at head height too.
                for (int drop = 0; drop <= MAX_DROP && open(to.below(drop)) && open(to.above()); drop++) {
                    if (walkable(to.below(drop))) {
                        visit(to.below(drop), next, steps, queue);
                        break;
                    }
                }
            }
        }
        return steps;
    }

    private void visit(BlockPos pos, int step, Long2IntLinkedOpenHashMap steps, ArrayDeque<BlockPos> queue) {
        if (pos.getY() >= minY && pos.getY() <= maxY && columns.contains(BlockPos.asLong(pos.getX(), 0, pos.getZ()))
                && !steps.containsKey(pos.asLong()) && walkable(pos)) {
            steps.put(pos.asLong(), step);
            queue.add(pos);
        }
    }

    private void addIfRoomy(List<Spot> spots, BlockPos pos, int steps) {
        if (roomy(pos)) {
            spots.add(new Spot(pos, steps, pieces.stream().anyMatch(b -> b.isInside(pos) || b.isInside(pos.below()))));
        }
    }

    /** Good for a mob or a stash: a full floor, and nothing at all in the way. */
    private boolean roomy(BlockPos pos) {
        BlockState feet = level.getBlockState(pos);
        BlockState floor = level.getBlockState(pos.below());
        return floor.isFaceSturdy(level, pos.below(), Direction.UP) && !feet.is(BlockTags.CLIMBABLE) && !floor.is(Blocks.MAGMA_BLOCK)
                && feet.getCollisionShape(level, pos).isEmpty() && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()
                && !openable(feet) && !openable(level.getBlockState(pos.above()));
    }

    /** A player could be here: room for their body, and a floor or a ladder to hold them. */
    private boolean walkable(BlockPos pos) {
        if (!open(pos) || !open(pos.above())) {
            return false;
        }
        if (climbable(pos)) {
            return true;
        }
        BlockPos below = pos.below();
        BlockState floor = level.getBlockState(below);
        return !below.equals(blocked) && (climbable(below) || !floor.getCollisionShape(level, below).isEmpty())
                && !floor.is(BlockTags.LEAVES) && !floor.is(BlockTags.FENCES) && !floor.is(BlockTags.WALLS) && !floor.is(BlockTags.FENCE_GATES)
                && !floor.is(BlockTags.CAMPFIRES) && !floor.is(Blocks.CACTUS);
    }

    private boolean open(BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (pos.equals(blocked) || !state.getFluidState().isEmpty() || harmful(state)) {
            return false;
        }
        if (openable(state) || climbable(pos)) {
            return true;
        }
        VoxelShape shape = state.getCollisionShape(level, pos);
        return shape.isEmpty() || shape.max(Direction.Axis.Y) <= 0.2;
    }

    private boolean climbable(BlockPos pos) {
        return level.getBlockState(pos).is(BlockTags.CLIMBABLE);
    }

    private static boolean openable(BlockState state) {
        return state.is(BlockTags.WOODEN_DOORS) || state.is(BlockTags.FENCE_GATES) || state.is(BlockTags.WOODEN_TRAPDOORS);
    }

    private static boolean harmful(BlockState state) {
        Block block = state.getBlock();
        return state.is(BlockTags.FIRE) || block == Blocks.SWEET_BERRY_BUSH || block == Blocks.WITHER_ROSE || block == Blocks.POWDER_SNOW
                || block == Blocks.COBWEB || block == Blocks.CACTUS;
    }
}
