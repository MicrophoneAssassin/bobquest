package dev.bobquest.structure.gen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.bobquest.registry.ModStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorList;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * A town laid out by {@link TownPlanner} ({@code bobquest:town}): a square with a well, roads that
 * follow the ground, and buildings with roles along them. Each copy picks a seed and a weathering
 * amount; each building's weathering varies a little round the town's. When the ground at a
 * spot is no good for a town (see {@link TownPlanner#plan}), no copy generates there.
 *
 * <p>Pieces: one {@link GeneratedBuildingPiece} per building, then one {@link TownSurfacePiece}
 * for the square and each road, so roads are laid after the buildings beside them are placed.
 */
public class TownStructure extends Structure {
    public static final MapCodec<TownStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i),
            Codec.floatRange(0, 1).optionalFieldOf("min_weathering", 0f).forGetter(s -> s.minWeathering),
            Codec.floatRange(0, 1).optionalFieldOf("max_weathering", 0f).forGetter(s -> s.maxWeathering),
            Codec.intRange(0, 32).optionalFieldOf("max_slope", 3).forGetter(s -> s.maxSlope),
            Codec.intRange(0, TownPlanner.MAX_LOTS).optionalFieldOf("min_buildings", 4).forGetter(s -> s.minBuildings),
            ResourceKey.codec(Registries.PROCESSOR_LIST).fieldOf("processors").forGetter(s -> s.processors)
    ).apply(i, TownStructure::new));

    private final float minWeathering, maxWeathering;
    private final int maxSlope, minBuildings;
    private final ResourceKey<StructureProcessorList> processors;

    public TownStructure(StructureSettings settings, float minWeathering, float maxWeathering, int maxSlope, int minBuildings,
            ResourceKey<StructureProcessorList> processors) {
        super(settings);
        this.minWeathering = minWeathering;
        this.maxWeathering = maxWeathering;
        this.maxSlope = maxSlope;
        this.minBuildings = minBuildings;
        this.processors = processors;
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        WorldgenRandom random = context.random();
        long seed = random.nextLong();
        float weathering = Mth.lerp(random.nextFloat(), minWeathering, maxWeathering);
        ChunkPos chunk = context.chunkPos();
        TownPlanner.Town town = plan(seed, chunk.getMiddleBlockX(), chunk.getMiddleBlockZ(), new WorldgenGround(context), weathering);
        if (town == null) {
            return Optional.empty();
        }
        return Optional.of(new GenerationStub(town.center(), builder -> pieces(town).forEach(builder::addPiece)));
    }

    public TownPlanner.Town plan(long seed, int x, int z, TownPlanner.Ground ground, float weathering) {
        return TownPlanner.plan(seed, x, z, ground, weathering, maxSlope, minBuildings);
    }

    /** The town's pieces: buildings first, then the square and roads. */
    public List<StructurePiece> pieces(TownPlanner.Town town) {
        List<StructurePiece> pieces = new ArrayList<>();
        for (TownPlanner.Lot lot : town.lots()) {
            BuildingPlacer.Layout layout = BuildingPlacer.layout(BuildingPlacer.blueprint(lot.type(), lot.seed(), lot.weathering()),
                    lot.doorAt(), lot.front());
            pieces.add(new GeneratedBuildingPiece(lot.type(), lot.seed(), lot.doorAt(), lot.front(), lot.weathering(), processors, layout));
        }
        for (int i = 0; i < town.strips().size(); i++) {
            pieces.add(new TownSurfacePiece(town.strips().get(i), town.seed() + i, town.weathering()));
        }
        return pieces;
    }

    /** Builds a whole planned town at once (the preview command). */
    public void placeWhole(ServerLevel level, TownPlanner.Town town) {
        for (StructurePiece piece : pieces(town)) {
            if (piece instanceof GeneratedBuildingPiece building) {
                BuildingPlacer.place(level, building.layout(), processors, building.weathering(), building.seed(), null);
            } else if (piece instanceof TownSurfacePiece surface) {
                surface.place(level, BoundingBox.infinite());
            }
        }
    }

    /**
     * The ground of a world being generated, from its terrain noise (before trees and plants). One
     * noise column per x, z gives both its height and whether it is water.
     */
    static final class WorldgenGround implements TownPlanner.Ground {
        private final GenerationContext context;
        private final java.util.Map<Long, Column> columns = new java.util.HashMap<>();

        private record Column(int height, boolean wet) {
        }

        WorldgenGround(GenerationContext context) {
            this.context = context;
        }

        private Column column(int x, int z) {
            return columns.computeIfAbsent(TownPlanner.key(x, z), k -> {
                NoiseColumn column = context.chunkGenerator().getBaseColumn(x, z, context.heightAccessor(), context.randomState());
                int min = context.heightAccessor().getMinBuildHeight();
                for (int y = context.heightAccessor().getMaxBuildHeight() - 1; y >= min; y--) {
                    BlockState state = column.getBlock(y);
                    if (!state.isAir()) {
                        return new Column(y + 1, !state.getFluidState().isEmpty());
                    }
                }
                return new Column(min, false);
            });
        }

        @Override
        public int height(int x, int z) {
            return column(x, z).height();
        }

        @Override
        public boolean wet(int x, int z) {
            return column(x, z).wet();
        }
    }

    /** The ground of a world that already exists, for the preview command: skips trees, plants and snow. */
    public record LiveGround(ServerLevel level) implements TownPlanner.Ground {
        @Override
        public int height(int x, int z) {
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z), z);
            while (pos.getY() > level.getMinBuildHeight()) {
                BlockState below = level.getBlockState(pos.below());
                if (!BuildingPlacer.isLoose(below) || !below.getFluidState().isEmpty()) {
                    break;
                }
                pos.move(0, -1, 0);
            }
            return pos.getY();
        }

        @Override
        public boolean wet(int x, int z) {
            return !level.getBlockState(new BlockPos(x, height(x, z) - 1, z)).getFluidState().isEmpty();
        }
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.TOWN.get();
    }
}
