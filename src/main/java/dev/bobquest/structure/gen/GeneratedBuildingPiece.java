package dev.bobquest.structure.gen;

import dev.bobquest.registry.ModStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorList;

/**
 * One generated building in a structure. It saves only what it needs to rebuild the same
 * building (type, seed, door spot, facing, weathering) and builds the part inside each chunk as
 * that chunk generates. Its box covers the building plus the ground cleared round it.
 */
public class GeneratedBuildingPiece extends StructurePiece {
    private final BuildingType type;
    private final long seed;
    private final BlockPos doorAt;
    private final Direction front;
    private final float weathering;
    private final ResourceKey<StructureProcessorList> processors;
    private BuildingPlacer.Layout layout;

    public GeneratedBuildingPiece(BuildingType type, long seed, BlockPos doorAt, Direction front, float weathering,
            ResourceKey<StructureProcessorList> processors, BuildingPlacer.Layout layout) {
        super(ModStructures.GENERATED_BUILDING.get(), 0, layout.clearedBox());
        this.type = type;
        this.seed = seed;
        this.doorAt = doorAt;
        this.front = front;
        this.weathering = weathering;
        this.processors = processors;
        this.layout = layout;
    }

    public GeneratedBuildingPiece(StructurePieceSerializationContext context, CompoundTag tag) {
        super(ModStructures.GENERATED_BUILDING.get(), tag);
        this.type = BuildingType.byId(tag.getString("building"));
        this.seed = tag.getLong("seed");
        this.doorAt = NbtUtils.readBlockPos(tag, "door").orElse(BlockPos.ZERO);
        this.front = Direction.from2DDataValue(tag.getInt("front"));
        this.weathering = tag.getFloat("weathering");
        this.processors = ResourceKey.create(Registries.PROCESSOR_LIST, ResourceLocation.parse(tag.getString("processors")));
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putString("building", type.id());
        tag.putLong("seed", seed);
        tag.put("door", NbtUtils.writeBlockPos(doorAt));
        tag.putInt("front", front.get2DDataValue());
        tag.putFloat("weathering", weathering);
        tag.putString("processors", processors.location().toString());
    }

    public BuildingPlacer.Layout layout() {
        if (layout == null) {
            layout = BuildingPlacer.layout(BuildingPlacer.blueprint(type, seed, weathering), doorAt, front);
        }
        return layout;
    }

    /** Where this building wants an encounter's stash, or null if it has no such place. */
    public BlockPos stashSpot() {
        var spots = layout().blueprint().points(Blueprint.STASH);
        return spots.isEmpty() ? null : layout().world(spots.getFirst());
    }

    public BuildingType buildingType() {
        return type;
    }

    public long seed() {
        return seed;
    }

    public float weathering() {
        return weathering;
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
            BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pivot) {
        BuildingPlacer.place(level, layout(), processors, weathering, seed, chunkBox);
    }
}
