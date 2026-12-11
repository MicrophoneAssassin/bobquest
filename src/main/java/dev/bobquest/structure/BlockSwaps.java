package dev.bobquest.structure;

import java.util.Map;
import java.util.Optional;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/**
 * Swaps blocks by the words in their id. A swap {@code oak -> spruce} turns oak_planks into
 * spruce_planks and oak_stairs into spruce_stairs, keeping the stairs' facing. Words are the
 * underscore-separated parts of an id, so {@code stone_bricks} matches mossy_stone_bricks but not
 * stone_brick_stairs. When the swapped id isn't a block, the block is left alone.
 */
public final class BlockSwaps {
    private BlockSwaps() {
    }

    /** Applies the first swap whose words appear in the block's id. */
    public static BlockState swap(BlockState state, Map<String, String> swaps) {
        for (Map.Entry<String, String> swap : swaps.entrySet()) {
            Optional<BlockState> swapped = swapWord(state, swap.getKey(), swap.getValue());
            if (swapped.isPresent()) {
                return swapped.get();
            }
        }
        return state;
    }

    /** The block with {@code from} replaced by {@code to} in its id, if the id has those words and the result exists. */
    public static Optional<BlockState> swapWord(BlockState state, String from, String to) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        String padded = "_" + id.getPath() + "_";
        String needle = "_" + from + "_";
        int at = padded.indexOf(needle);
        if (at < 0) {
            return Optional.empty();
        }
        String path = padded.substring(0, at) + "_" + to + "_" + padded.substring(at + needle.length());
        path = path.substring(1, path.length() - 1);
        ResourceLocation swappedId = ResourceLocation.tryBuild(id.getNamespace(), path);
        if (swappedId == null) {
            return Optional.empty();
        }
        return BuiltInRegistries.BLOCK.getOptional(swappedId).map(block -> copyProperties(state, block));
    }

    /** {@code block}'s default state with every property it shares with {@code from} copied over. */
    public static BlockState copyProperties(BlockState from, Block block) {
        BlockState to = block.defaultBlockState();
        for (Property<?> property : from.getProperties()) {
            to = copy(from, to, property);
        }
        return to;
    }

    private static <T extends Comparable<T>> BlockState copy(BlockState from, BlockState to, Property<T> property) {
        return to.hasProperty(property) ? to.setValue(property, from.getValue(property)) : to;
    }
}
