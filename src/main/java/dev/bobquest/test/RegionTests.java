package dev.bobquest.test;

import java.util.HashSet;
import java.util.Set;

import dev.bobquest.Bobquest;
import dev.bobquest.Config;
import dev.bobquest.region.Region;
import dev.bobquest.region.RegionBorders;
import dev.bobquest.region.Regions;
import dev.bobquest.registry.ModDataMaps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biomes;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Regions and their danger levels. Everything is looked up, so these need no blocks. */
@GameTestHolder(Bobquest.MODID)
@PrefixGameTestTemplate(false)
public class RegionTests {

    @GameTest(template = "empty")
    public static void dangerGrowsWithDistanceFromSpawn(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos spawn = level.getSharedSpawnPos();
        int step = Config.DANGER_DISTANCE_STEP.get();
        helper.assertValueEqual(Regions.danger(level, spawn), 1, "danger at spawn");
        helper.assertValueEqual(Regions.danger(level, spawn.east(1_000_000)), Config.DANGER_MAX.get(), "danger is capped");
        Region home = Regions.at(level, spawn);
        for (int blocks = 0; blocks < 6000; blocks += 100) {
            Region region = Regions.at(level, spawn.south(blocks));
            double distance = region.distance(spawn);
            int expected = region.equals(home) ? 1 : Math.min(Config.DANGER_MAX.get(), 1 + (int) (distance / step));
            helper.assertValueEqual(region.danger(), expected, "danger of a region " + (int) distance + " blocks out");
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void spotsBelongToTheNearestCenter(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        RandomSource random = RandomSource.create(11);
        for (int i = 0; i < 200; i++) {
            BlockPos pos = new BlockPos(random.nextInt(20_000) - 10_000, 64, random.nextInt(20_000) - 10_000);
            Region region = Regions.at(level, pos);
            helper.assertValueEqual(Regions.at(level, new BlockPos(region.centerX(), 0, region.centerZ())), region, "region at its own center");
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    Region other = Regions.at(level, pos.offset(dx * Regions.SIZE, 0, dz * Regions.SIZE));
                    helper.assertTrue(region.distance(pos) <= other.distance(pos), "a nearer center than its region's at " + pos);
                }
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void regionsKeepTheirNames(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Set<String> names = new HashSet<>();
        for (int i = 0; i < 20; i++) {
            BlockPos pos = new BlockPos(i * 2 * Regions.SIZE, 64, 0);
            String name = Regions.name(level, Regions.at(level, pos));
            helper.assertValueEqual(Regions.name(level, Regions.at(level, pos.above(50))), name, "the name, asked again");
            names.add(name);
        }
        helper.assertTrue(names.size() > 10, "names vary, got " + names);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void dimensionsStartHigher(GameTestHelper helper) {
        for (ResourceKey<Level> dimension : Set.of(Level.NETHER, Level.END)) {
            ServerLevel level = helper.getLevel().getServer().getLevel(dimension);
            helper.assertTrue(level != null, "the test server has " + dimension.location());
            int start = dimension == Level.NETHER ? 2 : 3;
            helper.assertValueEqual(Regions.at(level, BlockPos.ZERO).danger(), start, "danger in the middle of " + dimension.location());
            helper.assertValueEqual(Regions.at(level, new BlockPos(100_000, 64, 0)).danger(), Config.DANGER_MAX.get(), "danger far out in " + dimension.location());
        }
        helper.succeed();
    }

    /** The test world is plains all over, so this only checks that the file names real biomes. */
    @GameTest(template = "empty")
    public static void someBiomesSetTheirOwnDanger(GameTestHelper helper) {
        var biomes = helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
        helper.assertValueEqual(biomes.getHolderOrThrow(Biomes.DEEP_DARK).getData(ModDataMaps.BIOME_DANGER), 4, "deep dark");
        helper.assertValueEqual(biomes.getHolderOrThrow(Biomes.DARK_FOREST).getData(ModDataMaps.BIOME_DANGER), 2, "dark forest");
        helper.assertTrue(biomes.getHolderOrThrow(Biomes.PLAINS).getData(ModDataMaps.BIOME_DANGER) == null, "plains go by their region");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void bordersAreCrossedOnce(GameTestHelper helper) {
        Region west = new Region(Level.OVERWORLD, 0, 0, 0, 0, 1);
        Region east = new Region(Level.OVERWORLD, 1, 0, 800, 0, 2);
        BlockPos border = new BlockPos(400, 64, 0);
        helper.assertTrue(RegionBorders.crossed(null, west, border), "the first region counts");
        helper.assertFalse(RegionBorders.crossed(west, west, border), "staying doesn't");
        helper.assertFalse(RegionBorders.crossed(west, east, border.east(5)), "nor do a few steps over the border");
        helper.assertTrue(RegionBorders.crossed(west, east, border.east(20)), "well past it does");
        helper.assertTrue(RegionBorders.crossed(new Region(Level.NETHER, 0, 0, 0, 0, 2), west, BlockPos.ZERO), "another dimension does");
        helper.succeed();
    }
}
