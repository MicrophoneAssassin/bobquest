package dev.bobquest.structure.gen;

import dev.bobquest.registry.ModStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

import java.util.List;

/**
 * A town's square or one of its roads. Each cell replaces the top block of the ground, wherever
 * the ground is when its chunk generates, so roads follow the terrain; plants, logs and leaves
 * just above are cleared, and water gets a plank bridge. Weathered towns have cells left grassy.
 */
public class TownSurfacePiece extends StructurePiece {
    private static final int HEADROOM = 4;
    /** x, z and surface kind of each cell, three ints per cell. */
    private final int[] cells;
    private final long seed;
    private final float weathering;

    public TownSurfacePiece(TownPlanner.Strip strip, long seed, float weathering) {
        super(ModStructures.TOWN_SURFACE.get(), 0, box(strip));
        this.cells = new int[strip.cells().size() * 3];
        for (int i = 0; i < strip.cells().size(); i++) {
            TownPlanner.Cell c = strip.cells().get(i);
            cells[3 * i] = c.x();
            cells[3 * i + 1] = c.z();
            cells[3 * i + 2] = c.kind().ordinal();
        }
        this.seed = seed;
        this.weathering = weathering;
    }

    public TownSurfacePiece(StructurePieceSerializationContext context, CompoundTag tag) {
        super(ModStructures.TOWN_SURFACE.get(), tag);
        this.cells = tag.getIntArray("cells");
        this.seed = tag.getLong("seed");
        this.weathering = tag.getFloat("weathering");
    }

    private static BoundingBox box(TownPlanner.Strip strip) {
        List<TownPlanner.Cell> cells = strip.cells();
        int x0 = Integer.MAX_VALUE, z0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, z1 = Integer.MIN_VALUE;
        for (TownPlanner.Cell c : cells) {
            x0 = Math.min(x0, c.x());
            z0 = Math.min(z0, c.z());
            x1 = Math.max(x1, c.x());
            z1 = Math.max(z1, c.z());
        }
        return new BoundingBox(x0, strip.minY() - 2, z0, x1, strip.maxY() + HEADROOM, z1);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putIntArray("cells", cells);
        tag.putLong("seed", seed);
        tag.putFloat("weathering", weathering);
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
            BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pivot) {
        place(level, chunkBox);
    }

    /** Paves the cells inside {@code limit}. */
    public void place(WorldGenLevel level, BoundingBox limit) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < cells.length; i += 3) {
            int x = cells[i], z = cells[i + 1];
            if (x < limit.minX() || x > limit.maxX() || z < limit.minZ() || z > limit.maxZ()) {
                continue;
            }
            TownPlanner.Surface kind = TownPlanner.Surface.byId(cells[i + 2]);
            RandomSource r = RandomSource.create(seed ^ (x * 341873128712L + z * 132897987541L));
            int y = groundAt(level, x, z);
            pos.set(x, y, z);
            boolean water = !level.getBlockState(pos).getFluidState().isEmpty();
            if (!water && kind != TownPlanner.Surface.LAMP && r.nextFloat() < weathering * 0.35f) {
                continue;
            }
            level.setBlock(pos, water ? Blocks.OAK_PLANKS.defaultBlockState() : paving(kind, r), Block.UPDATE_CLIENTS);
            for (int dy = 1; dy <= HEADROOM; dy++) {
                pos.set(x, y + dy, z);
                BlockState above = level.getBlockState(pos);
                if (!above.isAir() && BuildingPlacer.isLoose(above)) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
            if (kind == TownPlanner.Surface.LAMP) {
                level.setBlock(pos.set(x, y + 1, z), Blocks.OAK_FENCE.defaultBlockState(), Block.UPDATE_CLIENTS);
                level.setBlock(pos.set(x, y + 2, z), Blocks.OAK_FENCE.defaultBlockState(), Block.UPDATE_CLIENTS);
                level.setBlock(pos.set(x, y + 3, z), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false),
                        Block.UPDATE_CLIENTS);
            }
        }
    }

    private BlockState paving(TownPlanner.Surface kind, RandomSource r) {
        if (kind == TownPlanner.Surface.ROAD) {
            int roll = r.nextInt(10);
            return roll == 0 ? Blocks.COARSE_DIRT.defaultBlockState() : roll == 1 ? Blocks.GRAVEL.defaultBlockState()
                    : Blocks.DIRT_PATH.defaultBlockState();
        }
        if (r.nextFloat() < weathering * 0.6f) {
            return r.nextBoolean() ? Blocks.MOSSY_COBBLESTONE.defaultBlockState() : Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
        }
        return r.nextInt(3) == 0 ? Blocks.STONE_BRICKS.defaultBlockState() : Blocks.COBBLESTONE.defaultBlockState();
    }

    /**
     * The top block of the ground (or of water) at x, z, under any plants, logs or leaves, looking
     * no higher than the top of this piece's box.
     */
    private int groundAt(WorldGenLevel level, int x, int z) {
        int top = Math.min(level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1, boundingBox.maxY());
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, top, z);
        while (pos.getY() > level.getMinBuildHeight()) {
            BlockState state = level.getBlockState(pos);
            if (!BuildingPlacer.isLoose(state) || !state.getFluidState().isEmpty()) {
                break;
            }
            pos.move(0, -1, 0);
        }
        return pos.getY();
    }
}
