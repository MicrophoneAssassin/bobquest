package dev.bobquest.test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import dev.bobquest.Bobquest;
import dev.bobquest.Config;
import dev.bobquest.network.RegionEnteredPayload;
import dev.bobquest.network.RegionMapPayload;
import dev.bobquest.region.Region;
import dev.bobquest.region.RegionBorders;
import dev.bobquest.region.RegionMap;
import dev.bobquest.region.Regions;
import dev.bobquest.registry.ModDataMaps;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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

    @GameTest(template = "empty")
    public static void playersAreToldOncePerRegion(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.join(helper);
        BlockPos home = new BlockPos(0, 64, 0);
        BlockPos away = new BlockPos(5000, 64, 0);
        Region region = Regions.at(helper.getLevel(), home);
        RegionEnteredPayload first = RegionBorders.entered(player, home);
        helper.assertValueEqual(first, new RegionEnteredPayload(Regions.name(helper.getLevel(), region), region.danger()), "told on joining");
        helper.assertTrue(RegionBorders.entered(player, home) == null, "staying says nothing");
        helper.assertTrue(RegionBorders.entered(player, away) != null, "told in the next region");
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        RegionEnteredPayload.STREAM_CODEC.encode(buf, first);
        helper.assertValueEqual(RegionEnteredPayload.STREAM_CODEC.decode(buf), first, "the message after the trip to the client");
        helper.succeed();
    }

    /** What the map draws: every spot is inside its own region's border and outside the others'. */
    @GameTest(template = "empty")
    public static void outlinesMatchTheRegions(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        RandomSource random = RandomSource.create(12);
        int checked = 0;
        for (int i = 0; i < 200; i++) {
            BlockPos pos = new BlockPos(random.nextInt(20_000) - 10_000, 0, random.nextInt(20_000) - 10_000);
            Region own = Regions.at(level, pos);
            for (Region region : Regions.around(level, pos, 1)) {
                double inside = inside(Regions.outline(level, region), pos);
                if (Math.abs(inside) > 2) { // corners are whole blocks, so skip spots right on a border
                    helper.assertValueEqual(inside > 0, region.equals(own), pos + " inside the border of " + region);
                    checked++;
                }
            }
        }
        helper.assertTrue(checked > 1500, "most spots were checked, got " + checked);
        helper.succeed();
    }

    /** Blocks to the nearest side of a counterclockwise outline, below 0 outside it. */
    private static double inside(List<BlockPos> outline, BlockPos pos) {
        double least = Double.MAX_VALUE;
        for (int i = 0; i < outline.size(); i++) {
            BlockPos a = outline.get(i);
            BlockPos b = outline.get((i + 1) % outline.size());
            double dx = b.getX() - a.getX();
            double dz = b.getZ() - a.getZ();
            least = Math.min(least, (dz * (pos.getX() - a.getX()) - dx * (pos.getZ() - a.getZ())) / Math.hypot(dx, dz));
        }
        return least;
    }

    @GameTest(template = "empty")
    public static void mapGetsTheRegionsAround(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = new BlockPos(-3000, 64, 1700);
        RegionMapPayload sent = RegionMapPayload.around(level, pos);
        int across = 2 * RegionMap.REACH + 1;
        helper.assertValueEqual(sent.regions().size(), across * across, "regions sent");
        Region here = Regions.at(level, pos);
        helper.assertTrue(sent.regions().stream().anyMatch(e -> e.cellX() == here.cellX() && e.cellZ() == here.cellZ()
                && e.danger() == here.danger() && e.name().equals(Regions.name(level, here))), "the region at the spot, with its name and danger");
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        RegionMapPayload.STREAM_CODEC.encode(buf, sent);
        helper.assertValueEqual(RegionMapPayload.STREAM_CODEC.decode(buf), sent, "the regions after the trip to the client");
        helper.succeed();
    }
}
