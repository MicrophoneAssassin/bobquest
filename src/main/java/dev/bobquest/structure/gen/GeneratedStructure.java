package dev.bobquest.structure.gen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.bobquest.registry.ModStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorList;

import java.util.List;
import java.util.Optional;

/**
 * A structure made of one building generated from a seed ({@code bobquest:generated}). Each copy
 * picks a building type by weight, a seed, a facing and a weathering amount, then looks at the
 * ground: if the building's footprint is steeper than {@code max_slope} blocks, or any of it is
 * over water, no copy generates there. The building sits with its door at ground level.
 */
public class GeneratedStructure extends Structure {
    public record Choice(BuildingType type, int weight) {
        public static final Codec<Choice> CODEC = RecordCodecBuilder.create(i -> i.group(
                BuildingType.CODEC.fieldOf("type").forGetter(Choice::type),
                ExtraCodecs.POSITIVE_INT.optionalFieldOf("weight", 1).forGetter(Choice::weight)
        ).apply(i, Choice::new));
    }

    public static final MapCodec<GeneratedStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i),
            Choice.CODEC.listOf().fieldOf("buildings").forGetter(s -> s.buildings),
            Codec.floatRange(0, 1).optionalFieldOf("min_weathering", 0f).forGetter(s -> s.minWeathering),
            Codec.floatRange(0, 1).optionalFieldOf("max_weathering", 0f).forGetter(s -> s.maxWeathering),
            Codec.intRange(0, 32).optionalFieldOf("max_slope", 3).forGetter(s -> s.maxSlope),
            ResourceKey.codec(Registries.PROCESSOR_LIST).fieldOf("processors").forGetter(s -> s.processors)
    ).apply(i, GeneratedStructure::new));

    private final List<Choice> buildings;
    private final float minWeathering, maxWeathering;
    private final int maxSlope;
    private final ResourceKey<StructureProcessorList> processors;

    public GeneratedStructure(StructureSettings settings, List<Choice> buildings, float minWeathering, float maxWeathering,
            int maxSlope, ResourceKey<StructureProcessorList> processors) {
        super(settings);
        this.buildings = buildings;
        this.minWeathering = minWeathering;
        this.maxWeathering = maxWeathering;
        this.maxSlope = maxSlope;
        this.processors = processors;
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        WorldgenRandom random = context.random();
        BuildingType type = pick(random);
        ChunkPos chunk = context.chunkPos();
        int x = chunk.getMiddleBlockX(), z = chunk.getMiddleBlockZ();
        long seed = type == BuildingType.SHRINE ? Shrines.seed(random, new BlockPos(x, 0, z)) : random.nextLong();
        Direction front = Direction.Plane.HORIZONTAL.getRandomDirection(random);
        float weathering = Mth.lerp(random.nextFloat(), minWeathering, maxWeathering);

        Blueprint blueprint = BuildingPlacer.blueprint(type, seed, weathering);
        // Lay it out at height 0 to find its footprint, then check the ground under it.
        BuildingPlacer.Layout flat = BuildingPlacer.layout(blueprint, new BlockPos(x, 0, z), front);
        Site site = survey(context, flat);
        if (site.wet || site.highest - site.lowest > maxSlope) {
            return Optional.empty();
        }
        int doorY = height(context, x, z);
        BuildingPlacer.Layout layout = BuildingPlacer.layout(blueprint, new BlockPos(x, doorY, z), front);
        return Optional.of(new GenerationStub(layout.origin(), builder -> builder.addPiece(
                new GeneratedBuildingPiece(type, seed, new BlockPos(x, doorY, z), front, weathering, processors, layout))));
    }

    /** The lowest and highest ground under the footprint, and whether any of it is water. */
    record Site(int lowest, int highest, boolean wet) {
    }

    static Site survey(GenerationContext context, BuildingPlacer.Layout layout) {
        var box = layout.box();
        int lowest = Integer.MAX_VALUE, highest = Integer.MIN_VALUE;
        int[] xs = {box.minX(), (box.minX() + box.maxX()) / 2, box.maxX()};
        int[] zs = {box.minZ(), (box.minZ() + box.maxZ()) / 2, box.maxZ()};
        for (int sx : xs) {
            for (int sz : zs) {
                int y = height(context, sx, sz);
                NoiseColumn column = context.chunkGenerator().getBaseColumn(sx, sz, context.heightAccessor(), context.randomState());
                if (!column.getBlock(y - 1).getFluidState().isEmpty()) {
                    return new Site(y, y, true);
                }
                lowest = Math.min(lowest, y);
                highest = Math.max(highest, y);
            }
        }
        return new Site(lowest, highest, false);
    }

    /** The first open block above the ground (ignoring trees, which come later in generation). */
    private static int height(GenerationContext context, int x, int z) {
        return context.chunkGenerator().getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(), context.randomState());
    }

    private BuildingType pick(WorldgenRandom random) {
        int total = buildings.stream().mapToInt(Choice::weight).sum();
        int roll = random.nextInt(total);
        for (Choice choice : buildings) {
            roll -= choice.weight();
            if (roll < 0) {
                return choice.type();
            }
        }
        return buildings.getFirst().type();
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.GENERATED.get();
    }
}
