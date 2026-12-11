package dev.bobquest.test;

import dev.bobquest.Bobquest;
import dev.bobquest.discovery.Discovery;
import dev.bobquest.structure.gen.BuildingPlacer;
import dev.bobquest.structure.gen.GeneratedBuildingPiece;
import dev.bobquest.structure.gen.TownPlanner;
import dev.bobquest.structure.gen.TownStructure;
import dev.bobquest.structure.gen.TownSurfacePiece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

// Run with: gradlew runGameTestServer
@GameTestHolder(Bobquest.MODID)
@PrefixGameTestTemplate(false)
public class TownTests {
    private static final int SEEDS = 40;

    /** Flat dry ground at y 64, except where {@code wet} says. */
    private record TestGround(java.util.function.BiPredicate<Integer, Integer> wetAt,
            java.util.function.IntBinaryOperator heightAt) implements TownPlanner.Ground {
        public int height(int x, int z) {
            return heightAt.applyAsInt(x, z);
        }

        public boolean wet(int x, int z) {
            return wetAt.test(x, z);
        }
    }

    private static final TownPlanner.Ground FLAT = new TestGround((x, z) -> false, (x, z) -> 64);

    private static TownPlanner.Town plan(long seed, TownPlanner.Ground ground) {
        return TownPlanner.plan(seed, 0, 0, ground, 0.2f, 3, 4);
    }

    /** On flat ground, over many seeds: a tavern and a smithy, buildings that never overlap roads or each other, every door on a road. */
    @GameTest(template = "empty")
    public static void townsAreLaidOutSoundly(GameTestHelper helper) {
        List<String> problems = new ArrayList<>();
        for (long seed = 1; seed <= SEEDS; seed++) {
            TownPlanner.Town town = plan(seed, FLAT);
            String where = "town " + seed + ": ";
            if (town == null) {
                problems.add(where + "didn't plan on flat ground");
                continue;
            }
            if (town.count(TownPlanner.Role.WELL) != 1 || town.count(TownPlanner.Role.TAVERN) != 1
                    || town.count(TownPlanner.Role.SMITHY) != 1) {
                problems.add(where + "needs one well, tavern and smithy, has " + town.lots().stream().map(l -> l.role().id()).toList());
            }
            if (town.buildings() < 6) {
                problems.add(where + "only " + town.buildings() + " buildings on flat ground");
            }
            Set<Long> paved = new HashSet<>();
            town.strips().forEach(strip -> strip.cells().forEach(c -> paved.add(TownPlanner.key(c.x(), c.z()))));
            Map<Long, Integer> taken = new HashMap<>();
            for (int i = 0; i < town.lots().size(); i++) {
                TownPlanner.Lot lot = town.lots().get(i);
                var layout = BuildingPlacer.layout(BuildingPlacer.blueprint(lot.type(), lot.seed(), lot.weathering()), lot.doorAt(), lot.front());
                int[] box = TownPlanner.footprint(layout.blueprint(), lot.doorAt().getX(), lot.doorAt().getZ(), lot.front());
                BoundingBox real = layout.box();
                if (box[0] != real.minX() || box[1] != real.minZ() || box[2] != real.maxX() || box[3] != real.maxZ()) {
                    problems.add(where + lot.role().id() + " footprint " + List.of(box[0], box[1], box[2], box[3]) + " isn't where it's placed " + real);
                }
                for (int x = box[0]; x <= box[2]; x++) {
                    for (int z = box[1]; z <= box[3]; z++) {
                        long key = TownPlanner.key(x, z);
                        if (paved.contains(key)) {
                            problems.add(where + lot.role().id() + " covers road at " + x + "," + z);
                        }
                        Integer other = taken.put(key, i);
                        if (other != null) {
                            problems.add(where + lot.role().id() + " overlaps " + town.lots().get(other).role().id());
                        }
                    }
                }
                BlockPos front = lot.doorAt().relative(lot.front());
                if (lot.role() != TownPlanner.Role.WELL && !paved.contains(TownPlanner.key(front.getX(), front.getZ()))) {
                    problems.add(where + lot.role().id() + " door at " + lot.doorAt().toShortString() + " doesn't open onto a road");
                }
            }
            TownPlanner.Town again = plan(seed, FLAT);
            if (!town.lots().equals(again.lots())) {
                problems.add(where + "differs when planned again");
            }
        }
        helper.assertTrue(problems.isEmpty(), problems.size() + " problems, first: " + problems.stream().limit(5).toList());
        helper.succeed();
    }

    /** A river through town: no building or road stands in it. A steep hillside gets no town at all. */
    @GameTest(template = "empty")
    public static void townsKeepOutOfWaterAndOffSteepGround(GameTestHelper helper) {
        TownPlanner.Ground river = new TestGround((x, z) -> x >= 12 && x <= 16, (x, z) -> 64);
        int towns = 0;
        for (long seed = 1; seed <= SEEDS; seed++) {
            TownPlanner.Town town = plan(seed, river);
            if (town == null) {
                continue;
            }
            towns++;
            for (TownPlanner.Strip strip : town.strips()) {
                for (TownPlanner.Cell c : strip.cells()) {
                    helper.assertFalse(c.x() >= 12 && c.x() <= 16, "road in the river at " + c.x() + "," + c.z());
                }
            }
            for (TownPlanner.Lot lot : town.lots()) {
                var b = BuildingPlacer.blueprint(lot.type(), lot.seed(), lot.weathering());
                int[] box = TownPlanner.footprint(b, lot.doorAt().getX(), lot.doorAt().getZ(), lot.front());
                helper.assertFalse(box[0] <= 16 && box[2] >= 12, lot.role().id() + " stands in the river");
            }
        }
        helper.assertTrue(towns > SEEDS / 2, "towns still fit beside a river, " + towns + " of " + SEEDS);
        TownPlanner.Ground hillside = new TestGround((x, z) -> false, (x, z) -> 64 + x);
        helper.assertTrue(plan(1, hillside) == null, "no town on a steep hillside");
        helper.succeed();
    }

    /** The hamlet in world generation is a town: buildings, then the square and roads, and a place to discover. */
    @GameTest(template = "empty")
    public static void hamletIsAGeneratedTown(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        ResourceKey<Structure> key = ResourceKey.create(Registries.STRUCTURE, Bobquest.id("hamlet"));
        Structure structure = registry.getOrThrow(key);
        helper.assertTrue(structure instanceof TownStructure, "the hamlet is a town");
        ChunkGenerator generator = level.getChunkSource().getGenerator();
        ChunkPos here = new ChunkPos(helper.absolutePos(BlockPos.ZERO));
        int valid = 0;
        for (int i = 0; i < 6; i++) {
            StructureStart start = structure.generate(level.registryAccess(), generator, generator.getBiomeSource(),
                    level.getChunkSource().randomState(), level.getStructureManager(), level.getSeed(),
                    new ChunkPos(here.x + i * 16, here.z), 0, level, biome -> true);
            if (!start.isValid()) {
                continue;
            }
            valid++;
            long buildings = start.getPieces().stream().filter(p -> p instanceof GeneratedBuildingPiece).count();
            long surfaces = start.getPieces().stream().filter(p -> p instanceof TownSurfacePiece).count();
            helper.assertTrue(buildings >= 5 && surfaces >= 2, "a town has buildings (" + buildings + ") and roads (" + surfaces + ")");
            int lastBuilding = -1, firstSurface = Integer.MAX_VALUE;
            for (int p = 0; p < start.getPieces().size(); p++) {
                if (start.getPieces().get(p) instanceof GeneratedBuildingPiece) lastBuilding = p;
                else firstSurface = Math.min(firstSurface, p);
            }
            helper.assertTrue(lastBuilding < firstSurface, "roads are laid after the buildings");
        }
        helper.assertTrue(valid > 0, "hamlets generate on flat ground");
        helper.assertTrue(registry.getHolderOrThrow(key).is(Discovery.DISCOVERABLE), "hamlets are discoverable places");
        helper.succeed();
    }

    /** Road cells replace the top of the ground, clear plants and logs above, bridge water, and lamp posts stand on the square. */
    @GameTest(template = "empty_building")
    public static void roadsPaveTheGround(GameTestHelper helper) {
        helper.forEveryBlockInStructure(pos -> {
            if (pos.getY() <= 2) {
                helper.setBlock(pos, pos.getY() == 2 ? Blocks.GRASS_BLOCK : Blocks.STONE);
            }
        });
        helper.setBlock(new BlockPos(5, 3, 5), Blocks.SHORT_GRASS);
        helper.setBlock(new BlockPos(6, 3, 5), Blocks.OAK_LOG);
        helper.setBlock(new BlockPos(6, 4, 5), Blocks.OAK_LOG);
        helper.setBlock(new BlockPos(8, 2, 5), Blocks.WATER);
        List<TownPlanner.Cell> cells = new ArrayList<>();
        for (int x = 3; x <= 10; x++) {
            BlockPos p = helper.absolutePos(new BlockPos(x, 0, 5));
            cells.add(new TownPlanner.Cell(p.getX(), p.getZ(), TownPlanner.Surface.ROAD));
        }
        BlockPos lamp = helper.absolutePos(new BlockPos(12, 0, 12));
        cells.add(new TownPlanner.Cell(lamp.getX(), lamp.getZ(), TownPlanner.Surface.LAMP));
        int ground = helper.absolutePos(new BlockPos(0, 3, 0)).getY();
        new TownSurfacePiece(new TownPlanner.Strip(cells, ground, ground), 9, 0).place(helper.getLevel(), BoundingBox.infinite());
        for (int x = 3; x <= 10; x++) {
            var state = helper.getBlockState(new BlockPos(x, 2, 5));
            if (x == 8) {
                helper.assertTrue(state.is(Blocks.OAK_PLANKS), "water bridged with planks, got " + state);
            } else {
                helper.assertTrue(state.is(Blocks.DIRT_PATH) || state.is(Blocks.COARSE_DIRT) || state.is(Blocks.GRAVEL),
                        "road at " + x + ", got " + state);
            }
        }
        helper.assertBlockPresent(Blocks.AIR, new BlockPos(5, 3, 5));
        helper.assertBlockPresent(Blocks.AIR, new BlockPos(6, 3, 5));
        helper.assertBlockPresent(Blocks.AIR, new BlockPos(6, 4, 5));
        helper.assertBlockPresent(Blocks.OAK_FENCE, new BlockPos(12, 3, 12));
        helper.assertBlockPresent(Blocks.LANTERN, new BlockPos(12, 5, 12));
        helper.succeed();
    }
}
