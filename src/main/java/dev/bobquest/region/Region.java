package dev.bobquest.region;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/**
 * One region of a dimension: everywhere that is closer to its center than to any other region's.
 * {@code danger} is the region's own level, from 1 up. Some biomes are more dangerous than the region
 * around them, so for a spot use {@link Regions#danger(net.minecraft.server.level.ServerLevel, BlockPos)}.
 */
public record Region(ResourceKey<Level> dimension, int cellX, int cellZ, int centerX, int centerZ, int danger) {
    public double distance(BlockPos pos) {
        return Math.hypot(pos.getX() - centerX, pos.getZ() - centerZ);
    }
}
