package dev.bobquest.structure.gen;

import dev.bobquest.structure.WeatheringProcessor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorList;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import java.util.Map;

/**
 * Puts a generated building into the world. The building is turned so its front faces
 * {@code front} and moved so the spot outside its door lands on {@code doorAt}; its floor layer
 * replaces the ground one block below that spot. Before placing, trees and hills inside its box
 * are cleared; afterwards its floor layer is extended down to solid ground, so a building on a
 * slope stands on a footing instead of floating.
 *
 * <p>World generation places a building one chunk at a time: pass the chunk's box as
 * {@code limit} and only blocks inside it are touched. The preview command passes no limit.
 */
public final class BuildingPlacer {
    /** Deepest a footing goes before giving up (over a ravine, say). */
    private static final int MAX_FOOTING = 24;
    /** How far round the building trees and hills are cleared, and how far above it. */
    public static final int MARGIN = 1, HEADROOM = 4;

    private BuildingPlacer() {
    }

    /** Where a blueprint goes: its template, rotation, lowest corner in the world and the template's box. */
    public record Layout(Blueprint blueprint, StructureTemplate template, Rotation rotation, BlockPos origin, BoundingBox box) {
        /** Where a local blueprint position ends up in the world. */
        public BlockPos world(BlockPos local) {
            return origin.offset(StructureTemplate.calculateRelativePosition(
                    new StructurePlaceSettings().setRotation(rotation), local.subtract(blueprint.min())));
        }

        /** The template's box plus the cleared margin and headroom. */
        public BoundingBox clearedBox() {
            return new BoundingBox(box.minX() - MARGIN, box.minY(), box.minZ() - MARGIN,
                    box.maxX() + MARGIN, box.maxY() + HEADROOM, box.maxZ() + MARGIN);
        }

        public int floorY() {
            return world(new BlockPos(blueprint.door().getX(), 0, blueprint.door().getZ())).getY();
        }
    }

    /** A building's blueprint; above 0.5 weathering its top is collapsed into a ruin. */
    public static Blueprint blueprint(BuildingType type, long seed, float weathering) {
        Blueprint b = type.generate(seed);
        Ruin.collapse(b, RandomSource.create(seed ^ 0x2A11L), weathering);
        return b;
    }

    public static Layout layout(Blueprint b, BlockPos doorAt, Direction front) {
        StructureTemplate template = b.toTemplate(BuiltInRegistries.BLOCK.asLookup());
        Rotation rotation = rotation(front);
        StructurePlaceSettings settings = new StructurePlaceSettings().setRotation(rotation);
        BlockPos origin = doorAt.subtract(StructureTemplate.calculateRelativePosition(settings, b.door().subtract(b.min())));
        return new Layout(b, template, rotation, origin, template.getBoundingBox(settings, origin));
    }

    /** Generates and places a whole building (the preview command). */
    public static Layout place(ServerLevel level, BuildingType type, long seed, BlockPos doorAt, Direction front, float weathering) {
        Layout layout = layout(blueprint(type, seed, weathering), doorAt, front);
        place(level, layout, type.processors(), weathering, seed, null);
        return layout;
    }

    /** Places a laid-out building, or the part of it inside {@code limit} when that isn't null. */
    public static void place(ServerLevelAccessor level, Layout layout, ResourceKey<StructureProcessorList> processorList,
            float weathering, long seed, BoundingBox limit) {
        StructurePlaceSettings settings = new StructurePlaceSettings().setRotation(layout.rotation());
        if (limit != null) {
            settings.setBoundingBox(limit);
        }
        StructureProcessorList list = level.registryAccess().registryOrThrow(Registries.PROCESSOR_LIST).get(processorList);
        if (list != null) {
            list.list().forEach(settings::addProcessor);
        }
        if (weathering > 0) {
            settings.addProcessor(new WeatheringProcessor(weathering, weathering));
        }
        clear(level, layout.clearedBox(), layout.floorY(), limit);
        layout.template().placeInWorld(level, layout.origin(), layout.origin(), settings, RandomSource.create(seed), Block.UPDATE_CLIENTS);
        if (limit != null) {
            restoreAttached(level, layout, limit);
        }
        for (Map.Entry<BlockPos, BlockState> e : layout.blueprint().blocks().entrySet()) {
            if (e.getKey().getY() == 0 && e.getValue().isSolid()) {
                BlockPos top = layout.world(e.getKey());
                if (limit == null || limit.isInside(top)) {
                    footing(level, top);
                }
            }
        }
    }

    /**
     * Puts back beds, ladders and wall banners that fell off because what they hang on, or their other
     * half, is across the border in a chunk that isn't built yet.
     */
    private static void restoreAttached(ServerLevelAccessor level, Layout layout, BoundingBox limit) {
        for (Map.Entry<BlockPos, BlockState> e : layout.blueprint().blocks().entrySet()) {
            Block block = e.getValue().getBlock();
            if (block instanceof BedBlock || block instanceof LadderBlock || block instanceof WallBannerBlock) {
                BlockPos pos = layout.world(e.getKey());
                if (limit.isInside(pos) && level.getBlockState(pos).isAir()) {
                    level.setBlock(pos, e.getValue().rotate(layout.rotation()), Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    /** The rotation that turns a blueprint's front (north) to face {@code front}. */
    public static Rotation rotation(Direction front) {
        return switch (front) {
            case EAST -> Rotation.CLOCKWISE_90;
            case SOUTH -> Rotation.CLOCKWISE_180;
            case WEST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
    }

    /** Clears everything above the floor inside the box. */
    private static void clear(ServerLevelAccessor level, BoundingBox box, int floorY, BoundingBox limit) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = box.minX(); x <= box.maxX(); x++) {
            for (int z = box.minZ(); z <= box.maxZ(); z++) {
                for (int y = floorY + 1; y <= box.maxY(); y++) {
                    pos.set(x, y, z);
                    if ((limit == null || limit.isInside(pos)) && !level.getBlockState(pos).isAir()) {
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
    }

    /** Extends the block at {@code top} downward until it meets solid ground. */
    private static void footing(ServerLevelAccessor level, BlockPos top) {
        BlockState state = level.getBlockState(top);
        if (!state.isSolid() || state.hasBlockEntity()) {
            return;
        }
        BlockPos.MutableBlockPos pos = top.mutable();
        for (int i = 0; i < MAX_FOOTING; i++) {
            pos.move(Direction.DOWN);
            if (pos.getY() < level.getMinBuildHeight() || !isLoose(level.getBlockState(pos))) {
                return;
            }
            level.setBlock(pos, state, Block.UPDATE_CLIENTS);
        }
    }

    static boolean isLoose(BlockState state) {
        return state.isAir() || state.canBeReplaced() || state.is(BlockTags.LEAVES) || state.is(BlockTags.LOGS)
                || !state.getFluidState().isEmpty();
    }
}
