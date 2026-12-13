package dev.bobquest.region;

import java.util.ArrayList;
import java.util.List;

import dev.bobquest.Config;
import dev.bobquest.registry.ModDataMaps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.WorldgenRandom;

/**
 * The regions of the world and how dangerous they are. Nothing is saved: centers and names come from the
 * world's seed, so any spot can be looked up, explored or not. Danger is 1 around spawn and goes up with the
 * distance of the region's center, starting higher in some dimensions ({@link ModDataMaps#DIMENSION_DANGER}).
 * Some biomes are never less dangerous than a level of their own ({@link ModDataMaps#BIOME_DANGER}).
 */
public final class Regions {
    /** Every square this wide holds one region's center, so regions are about this wide too. */
    public static final int SIZE = 800;
    /**
     * Centers keep this part of the square's width clear on each side. With at least 0.18 the nearest center
     * is always in the spot's own square or one next to it, which is all {@link #at} looks at.
     */
    private static final double MARGIN = 0.2;
    private static final int SALT = 80_417_233;

    private Regions() {
    }

    /** The region a spot is in, or null in a dimension that has none. */
    public static Region at(ServerLevel level, BlockPos pos) {
        Integer start = level.dimensionTypeRegistration().getData(ModDataMaps.DIMENSION_DANGER);
        if (start == null) {
            return null;
        }
        return graded(level, nearest(level, pos, start), start);
    }

    /** The regions up to this many squares ({@link #SIZE}) away from a spot in each direction; none in a dimension without regions. */
    public static List<Region> around(ServerLevel level, BlockPos pos, int squares) {
        Integer start = level.dimensionTypeRegistration().getData(ModDataMaps.DIMENSION_DANGER);
        if (start == null) {
            return List.of();
        }
        int cellX = Math.floorDiv(pos.getX(), SIZE);
        int cellZ = Math.floorDiv(pos.getZ(), SIZE);
        List<Region> regions = new ArrayList<>();
        for (int x = cellX - squares; x <= cellX + squares; x++) {
            for (int z = cellZ - squares; z <= cellZ + squares; z++) {
                regions.add(graded(level, cell(level, x, z, start), start));
            }
        }
        return regions;
    }

    /** The corners of a region's border, counterclockwise on a map with north up, at height 0. */
    public static List<BlockPos> outline(ServerLevel level, Region region) {
        // Start with the squares the region can reach, then cut off everything that is closer to another center.
        double west = (region.cellX() - 1) * SIZE;
        double east = (region.cellX() + 2) * SIZE;
        double north = (region.cellZ() - 1) * SIZE;
        double south = (region.cellZ() + 2) * SIZE;
        List<Corner> corners = List.of(new Corner(west, south), new Corner(east, south), new Corner(east, north), new Corner(west, north));
        for (int x = region.cellX() - 2; x <= region.cellX() + 2; x++) {
            for (int z = region.cellZ() - 2; z <= region.cellZ() + 2; z++) {
                if (x != region.cellX() || z != region.cellZ()) {
                    corners = cut(corners, region, cell(level, x, z, 1));
                }
            }
        }
        return corners.stream().map(c -> new BlockPos((int) Math.round(c.x()), 0, (int) Math.round(c.z()))).distinct().toList();
    }

    private record Corner(double x, double z) {
    }

    /** The part of a shape that is closer to one region's center than to the other's. */
    private static List<Corner> cut(List<Corner> corners, Region region, Region other) {
        double dx = other.centerX() - region.centerX();
        double dz = other.centerZ() - region.centerZ();
        double half = (dx * (other.centerX() + region.centerX()) + dz * (other.centerZ() + region.centerZ())) / 2;
        List<Corner> kept = new ArrayList<>();
        for (int i = 0; i < corners.size(); i++) {
            Corner a = corners.get(i);
            Corner b = corners.get((i + 1) % corners.size());
            // Above 0 is past the line halfway between the two centers.
            double pastA = a.x() * dx + a.z() * dz - half;
            double pastB = b.x() * dx + b.z() * dz - half;
            if (pastA <= 0) {
                kept.add(a);
            }
            if (pastA < 0 && pastB > 0 || pastA > 0 && pastB < 0) {
                double t = pastA / (pastA - pastB);
                kept.add(new Corner(a.x() + (b.x() - a.x()) * t, a.z() + (b.z() - a.z()) * t));
            }
        }
        return kept;
    }

    /** The region with its danger worked out from its distance. */
    private static Region graded(ServerLevel level, Region region, int start) {
        BlockPos middle = middle(level);
        Region home = nearest(level, middle, start);
        boolean isHome = region.cellX() == home.cellX() && region.cellZ() == home.cellZ();
        int steps = isHome ? 0 : (int) (region.distance(middle) / Config.DANGER_DISTANCE_STEP.get());
        return new Region(region.dimension(), region.cellX(), region.cellZ(), region.centerX(), region.centerZ(), capped(start + steps));
    }

    /** How dangerous a spot is, from 1 up to {@code dangerMax}: its region's level, or its biome's own if that is higher. */
    public static int danger(ServerLevel level, BlockPos pos) {
        Region region = at(level, pos);
        Integer biome = level.getBiome(pos).getData(ModDataMaps.BIOME_DANGER);
        return Math.max(region == null ? 1 : region.danger(), biome == null ? 1 : capped(biome));
    }

    /** The region's name, which suits the biome at its center. */
    public static String name(ServerLevel level, Region region) {
        // From the top of the world, since cave biomes lie under the one the region is known for.
        Holder<Biome> biome = level.getUncachedNoiseBiome(QuartPos.fromBlock(region.centerX()),
                QuartPos.fromBlock(level.getMaxBuildHeight() - 1), QuartPos.fromBlock(region.centerZ()));
        WorldgenRandom random = random(level, region.cellX(), region.cellZ());
        random.nextDouble(); // the center's x and z
        random.nextDouble();
        return RegionNames.pick(biome, random);
    }

    /** Where distance is counted from: the world's spawn, and the middle of other dimensions. */
    static BlockPos middle(ServerLevel level) {
        return level.dimension() == Level.OVERWORLD ? level.getSharedSpawnPos() : BlockPos.ZERO;
    }

    private static int capped(int danger) {
        return Math.min(danger, Config.DANGER_MAX.get());
    }

    private static Region nearest(ServerLevel level, BlockPos pos, int danger) {
        int cellX = Math.floorDiv(pos.getX(), SIZE);
        int cellZ = Math.floorDiv(pos.getZ(), SIZE);
        Region best = null;
        for (int x = cellX - 1; x <= cellX + 1; x++) {
            for (int z = cellZ - 1; z <= cellZ + 1; z++) {
                Region region = cell(level, x, z, danger);
                if (best == null || region.distance(pos) < best.distance(pos)) {
                    best = region;
                }
            }
        }
        return best;
    }

    private static Region cell(ServerLevel level, int x, int z, int danger) {
        WorldgenRandom random = random(level, x, z);
        return new Region(level.dimension(), x, z, center(x, random), center(z, random), danger);
    }

    private static int center(int cell, WorldgenRandom random) {
        return (int) Math.floor((cell + MARGIN + random.nextDouble() * (1 - 2 * MARGIN)) * SIZE);
    }

    private static WorldgenRandom random(ServerLevel level, int cellX, int cellZ) {
        WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(0));
        random.setLargeFeatureWithSalt(level.getSeed(), cellX, cellZ, SALT + level.dimension().location().hashCode());
        return random;
    }
}
