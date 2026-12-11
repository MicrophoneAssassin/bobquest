package dev.bobquest.structure.gen;

import dev.bobquest.structure.WeatheringProcessor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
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
 */
public final class BuildingPlacer {
    /** Deepest a footing goes before giving up (over a ravine, say). */
    private static final int MAX_FOOTING = 24;

    private BuildingPlacer() {
    }

    public record Placed(BlockPos origin, BoundingBox box, StructurePlaceSettings settings, Blueprint blueprint) {
        /** Where a local blueprint position ended up in the world. */
        public BlockPos world(BlockPos local) {
            return origin.offset(StructureTemplate.calculateRelativePosition(settings, local.subtract(blueprint.min())));
        }
    }

    /** Generates and places a building; above 0.5 weathering it is also partly collapsed. */
    public static Placed place(ServerLevel level, BuildingType type, long seed, BlockPos doorAt, Direction front, float weathering) {
        Blueprint b = type.generate(seed);
        Ruin.collapse(b, RandomSource.create(seed ^ 0x2A11L), weathering);
        return place(level, b, type.processors(), doorAt, front, weathering, seed);
    }

    public static Placed place(ServerLevel level, Blueprint b, ResourceKey<StructureProcessorList> processorList,
            BlockPos doorAt, Direction front, float weathering, long seed) {
        StructureTemplate template = b.toTemplate(level.holderLookup(Registries.BLOCK));
        StructurePlaceSettings settings = new StructurePlaceSettings().setRotation(rotation(front))
                .addProcessor(BlockIgnoreProcessor.STRUCTURE_BLOCK);
        StructureProcessorList list = level.registryAccess().registryOrThrow(Registries.PROCESSOR_LIST).get(processorList);
        if (list != null) {
            list.list().forEach(settings::addProcessor);
        }
        if (weathering > 0) {
            settings.addProcessor(new WeatheringProcessor(weathering, weathering));
        }
        BlockPos min = b.min();
        BlockPos origin = doorAt.subtract(StructureTemplate.calculateRelativePosition(settings, b.door().subtract(min)));
        Placed placed = new Placed(origin, template.getBoundingBox(settings, origin), settings, b);
        int floorY = placed.world(new BlockPos(b.door().getX(), 0, b.door().getZ())).getY();

        clear(level, placed.box(), floorY);
        template.placeInWorld(level, origin, origin, settings, RandomSource.create(seed), Block.UPDATE_CLIENTS);
        for (Map.Entry<BlockPos, BlockState> e : b.blocks().entrySet()) {
            if (e.getKey().getY() == 0 && e.getValue().isSolid()) {
                footing(level, placed.world(e.getKey()));
            }
        }
        return placed;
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

    /** Clears everything above the floor inside the box (plus one block round it), and a few blocks higher for treetops. */
    private static void clear(ServerLevel level, BoundingBox box, int floorY) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = box.minX() - 1; x <= box.maxX() + 1; x++) {
            for (int z = box.minZ() - 1; z <= box.maxZ() + 1; z++) {
                for (int y = floorY + 1; y <= box.maxY() + 4; y++) {
                    pos.set(x, y, z);
                    if (!level.getBlockState(pos).isAir()) {
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
    }

    /** Extends the block at {@code top} downward until it meets solid ground. */
    private static void footing(ServerLevel level, BlockPos top) {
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
