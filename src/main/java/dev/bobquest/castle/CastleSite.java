package dev.bobquest.castle;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

import dev.bobquest.town.Town;
import dev.bobquest.town.TownService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/**
 * Where the castle goes, and getting the ground ready. Sites are judged from the terrain noise,
 * so nothing is generated until one is picked: dry and level is best. A site is passed over if a
 * village or other surface structure is in the way, a town is near, or players have spent time there.
 */
public final class CastleSite {
    /** How far from spawn the castle may be. */
    public static final int MIN_DISTANCE = 500, MAX_DISTANCE = 1000;
    /** How far the ground slopes back to the land around it. */
    static final int SLOPE = 10;
    /** Player time in a chunk, in ticks, that marks it as lived in. */
    private static final long LIVED_IN = 5 * 60 * 20;
    private static final int ANGLES = 20;
    /** How many of the spots get a closer look. Each height read takes over a millisecond, so samples are few. */
    private static final int FINALISTS = 12;
    private static final int[] RADII = {620, 780, 930};
    /** Scores from here up are mostly water. */
    private static final double WET = 100;

    /** A place for the castle: where {@link CastleBuilds#GATE} goes and which way the gate faces. */
    public record Site(BlockPos gate, Direction front) {
    }

    /** A spot's middle, its usual ground height and how rough and wet it is (lower is better). */
    public record Candidate(int x, int z, int ground, double score) {
    }

    private CastleSite() {
    }

    /** The best free site round the world's spawn, its gate facing spawn. Null if every one is taken or under water. */
    public static Site find(ServerLevel level, RandomSource random) {
        BlockPos spawn = level.getSharedSpawnPos();
        for (Candidate c : rank(level.getChunkSource().getGenerator(), level.getChunkSource().randomState(), level, spawn, random)) {
            if (c.score < WET && free(level, c)) {
                return siteAt(c.x, c.z, c.ground, towards(c.x, c.z, spawn));
            }
        }
        return null;
    }

    /** Spots in rings round spawn, best land first. Only reads terrain noise. */
    public static List<Candidate> rank(ChunkGenerator generator, RandomState state, LevelHeightAccessor heights, BlockPos spawn, RandomSource random) {
        List<Candidate> candidates = new ArrayList<>();
        double turn = random.nextDouble() * Math.PI * 2;
        for (int radius : RADII) {
            for (int i = 0; i < ANGLES; i++) {
                double angle = turn + Math.PI * 2 * i / ANGLES;
                int x = spawn.getX() + (int) Math.round(Math.cos(angle) * radius);
                int z = spawn.getZ() + (int) Math.round(Math.sin(angle) * radius);
                candidates.add(judge(generator, state, heights, x, z, 3));
            }
        }
        candidates.sort(Comparator.comparingDouble(Candidate::score));
        // Look closer at the most promising ones.
        List<Candidate> best = new ArrayList<>();
        for (Candidate c : candidates.subList(0, FINALISTS)) {
            best.add(judge(generator, state, heights, c.x, c.z, 5));
        }
        best.sort(Comparator.comparingDouble(Candidate::score));
        best.addAll(candidates.subList(FINALISTS, candidates.size()));
        return best;
    }

    /** The site whose middle is at x, z, with its ground layer at {@code ground}. */
    static Site siteAt(int x, int z, int ground, Direction front) {
        BlockPos middle = Castle.world(BlockPos.ZERO, front, CastleBuilds.CENTER);
        return new Site(new BlockPos(x - middle.getX(), ground + 1, z - middle.getZ()), front);
    }

    /** The side of the castle that faces a spot. */
    static Direction towards(int x, int z, BlockPos spot) {
        return Direction.getNearest(spot.getX() - x, 0, spot.getZ() - z);
    }

    /** Scores the land round a spot (lower is better) from a grid of terrain heights. */
    private static Candidate judge(ChunkGenerator generator, RandomState state, LevelHeightAccessor level, int x, int z, int grid) {
        int half = 42;
        int[] heights = new int[grid * grid];
        int wet = 0;
        for (int i = 0; i < heights.length; i++) {
            int px = x - half + 2 * half * (i % grid) / (grid - 1);
            int pz = z - half + 2 * half * (i / grid) / (grid - 1);
            heights[i] = generator.getBaseHeight(px, pz, Heightmap.Types.OCEAN_FLOOR_WG, level, state);
            if (heights[i] < generator.getSeaLevel()) {
                wet++;
            }
        }
        int[] sorted = heights.clone();
        Arrays.sort(sorted);
        int median = sorted[sorted.length / 2];
        double off = 0;
        for (int h : heights) {
            off += Math.pow(h - median, 2);
        }
        double score = Math.sqrt(off / heights.length) + 400.0 * wet / heights.length;
        return new Candidate(x, z, median - 1, score);
    }

    private static boolean free(ServerLevel level, Candidate c) {
        for (Town town : TownService.towns(level.getServer()).all()) {
            if (town.dimension().equals(level.dimension())
                    && town.charter().distSqr(new BlockPos(c.x, town.charter().getY(), c.z)) < 220 * 220) {
                return false;
            }
        }
        BoundingBox area = new BoundingBox(c.x - 50, level.getMinBuildHeight(), c.z - 50, c.x + 50, level.getMaxBuildHeight(), c.z + 50);
        // Structures start up to eight chunks from where they reach.
        int cx = SectionPos.blockToSectionCoord(c.x), cz = SectionPos.blockToSectionCoord(c.z);
        for (int dx = -11; dx <= 11; dx++) {
            for (int dz = -11; dz <= 11; dz++) {
                ChunkAccess chunk = level.getChunk(cx + dx, cz + dz, ChunkStatus.STRUCTURE_STARTS);
                if (Math.abs(dx) <= 4 && Math.abs(dz) <= 4 && chunk.getInhabitedTime() > LIVED_IN) {
                    return false;
                }
                for (StructureStart start : chunk.getAllStarts().values()) {
                    if (start.isValid() && start.getStructure().step() == GenerationStep.Decoration.SURFACE_STRUCTURES
                            && start.getBoundingBox().intersects(area)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    // ---- Ground ----

    /**
     * Levels the ground under the castle and slopes it into the land around: trees and hills go,
     * dips are filled. The top keeps the kind of ground it had (grass, sand).
     */
    static void level(ServerLevel level, BlockPos gate, Direction front) {
        BoundingBox box = Castle.footprint(gate, front);
        int floor = gate.getY() - 1;
        // Generate one chunk further than we build, so no tree from a later neighbour grows into it.
        int cx0 = SectionPos.blockToSectionCoord(box.minX() - SLOPE) - 1, cx1 = SectionPos.blockToSectionCoord(box.maxX() + SLOPE) + 1;
        int cz0 = SectionPos.blockToSectionCoord(box.minZ() - SLOPE) - 1, cz1 = SectionPos.blockToSectionCoord(box.maxZ() + SLOPE) + 1;
        for (int cx = cx0; cx <= cx1; cx++) {
            for (int cz = cz0; cz <= cz1; cz++) {
                level.getChunk(cx, cz);
            }
        }
        for (int x = box.minX() - SLOPE; x <= box.maxX() + SLOPE; x++) {
            for (int z = box.minZ() - SLOPE; z <= box.maxZ() + SLOPE; z++) {
                int outX = Math.max(box.minX() - x, x - box.maxX());
                int outZ = Math.max(box.minZ() - z, z - box.maxZ());
                column(level, x, z, floor, Math.max(0, Math.max(outX, outZ)));
            }
        }
    }

    /** Brings one column within {@code slack} blocks of the floor height. */
    private static void column(ServerLevel level, int x, int z, int floor, int slack) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
        int ground = top - 1;
        while (ground > level.getMinBuildHeight() && loose(level.getBlockState(pos.set(x, ground, z)))) {
            ground--;
        }
        int wanted = Math.max(floor - slack, Math.min(floor + slack, ground));
        if (slack > 0 && wanted == ground) {
            return;
        }
        BlockState surface = surface(level.getBlockState(pos.set(x, ground, z)));
        for (int y = Math.max(top, wanted + 1); y > wanted; y--) {
            set(level, pos.set(x, y, z), Blocks.AIR.defaultBlockState());
        }
        set(level, pos.set(x, wanted, z), surface);
        BlockState under = surface.is(BlockTags.SAND) ? surface : Blocks.DIRT.defaultBlockState();
        // Three layers of soil, then stone down to the first solid block.
        for (int y = wanted - 1; y > level.getMinBuildHeight(); y--) {
            boolean soil = y >= wanted - 3;
            if (!soil && !loose(level.getBlockState(pos.set(x, y, z)))) {
                return;
            }
            set(level, pos.set(x, y, z), soil ? under : Blocks.STONE.defaultBlockState());
        }
    }

    private static void set(ServerLevel level, BlockPos pos, BlockState state) {
        if (level.getBlockState(pos) != state) {
            level.setBlock(pos, state, CastleService.PLACE_FLAGS);
        }
    }

    private static BlockState surface(BlockState was) {
        if (was.is(BlockTags.SAND)) {
            return was.is(Blocks.RED_SAND) ? was : Blocks.SAND.defaultBlockState();
        }
        return was.is(Blocks.PODZOL) || was.is(Blocks.MYCELIUM) ? was : Blocks.GRASS_BLOCK.defaultBlockState();
    }

    private static boolean loose(BlockState state) {
        return state.isAir() || state.canBeReplaced() || state.is(BlockTags.LEAVES) || state.is(BlockTags.LOGS)
                || !state.getFluidState().isEmpty() || !state.isSolid();
    }
}
