package dev.bobquest.skill;

import com.mojang.serialization.Codec;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;

/**
 * Positions in a chunk where a player placed a block, or where fluids made one
 * (stone generators). Breaking a block at one of these positions gives no skill XP.
 */
public class PlacedBlocks {
    public static final Codec<PlacedBlocks> CODEC = Codec.LONG.listOf()
            .xmap(list -> {
                PlacedBlocks placed = new PlacedBlocks();
                placed.positions.addAll(list);
                return placed;
            }, placed -> placed.positions.longStream().boxed().toList());

    private final LongOpenHashSet positions = new LongOpenHashSet();

    public boolean add(BlockPos pos) {
        return positions.add(pos.asLong());
    }

    public boolean remove(BlockPos pos) {
        return positions.remove(pos.asLong());
    }

    public boolean contains(BlockPos pos) {
        return positions.contains(pos.asLong());
    }

    public boolean isEmpty() {
        return positions.isEmpty();
    }
}
