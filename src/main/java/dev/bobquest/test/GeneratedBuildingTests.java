package dev.bobquest.test;

import dev.bobquest.Bobquest;
import dev.bobquest.structure.gen.Blueprint;
import dev.bobquest.structure.gen.BuildingPlacer;
import dev.bobquest.structure.gen.BuildingType;
import dev.bobquest.structure.gen.GeneratedBuildingPiece;
import dev.bobquest.discovery.Discovery;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import dev.bobquest.structure.gen.Ruin;
import net.minecraft.util.RandomSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.EmptyBlockGetter;
import dev.bobquest.registry.ModBlocks;
import net.minecraft.world.level.block.AbstractCauldronBlock;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.BrewingStandBlock;
import net.minecraft.world.level.block.GrindstoneBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.CraftingTableBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FurnaceBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

// Run with: gradlew runGameTestServer
@GameTestHolder(Bobquest.MODID)
@PrefixGameTestTemplate(false)
public class GeneratedBuildingTests {
    private static final int SEEDS = 60;

    /** Every building type (and shrines), over many seeds: a door, and every room and piece of furniture reachable on foot from it. */
    @GameTest(template = "empty")
    public static void buildingsCanBeWalkedThrough(GameTestHelper helper) {
        List<String> problems = new ArrayList<>();
        for (BuildingType type : BuildingType.values()) {
            if (!type.walkIn() && type != BuildingType.SHRINE) {
                continue;
            }
            for (long seed = 1; seed <= SEEDS; seed++) {
                Blueprint b = type.generate(seed);
                String where = type.id() + " " + seed + ": ";
                BlockState door = b.get(b.door().south());
                if (type.walkIn() && (door == null || !(door.getBlock() instanceof DoorBlock))) {
                    problems.add(where + "no door behind the door spot");
                    continue;
                }
                Set<BlockPos> reached = walk(b);
                for (BlockPos p : b.points(Blueprint.REACH)) {
                    if (!reached.contains(p)) {
                        problems.add(where + "can't reach " + p.toShortString());
                    }
                }
                for (Map.Entry<BlockPos, BlockState> e : b.blocks().entrySet()) {
                    boolean table = e.getValue().is(Blocks.OAK_FENCE) && b.get(e.getKey().above()) != null
                            && b.get(e.getKey().above()).is(Blocks.OAK_PRESSURE_PLATE);
                    if ((table || isFurniture(e.getValue())) && !nextTo(reached, e.getKey(), e.getValue())) {
                        problems.add(where + "can't reach the " + e.getValue().getBlock().getName().getString()
                                + " at " + e.getKey().toShortString());
                    }
                }
            }
        }
        helper.assertTrue(problems.isEmpty(), problems.size() + " problems, first: " + problems.stream().limit(5).toList());
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void sameSeedSameBuildingAndSeedsDiffer(GameTestHelper helper) {
        for (BuildingType type : BuildingType.values()) {
            helper.assertTrue(type.generate(7).blocks().equals(type.generate(7).blocks()), type.id() + " repeats for a seed");
            Set<String> shapes = new HashSet<>();
            for (long seed = 1; seed <= 20; seed++) {
                Blueprint b = type.generate(seed);
                shapes.add(b.size().toShortString() + b.blocks().values().stream().map(s -> s.getBlock().toString()).distinct().sorted().toList());
            }
            helper.assertTrue(shapes.size() >= 5, type.id() + " has variety, got " + shapes.size() + " kinds in 20 seeds");
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void ruinsLoseTheirTopButKeepTheirFloor(GameTestHelper helper) {
        for (BuildingType type : BuildingType.values()) {
            if (!type.walkIn()) {
                continue;
            }
            Blueprint b = type.generate(11);
            int top = b.max().getY();
            long floor = b.blocks().keySet().stream().filter(p -> p.getY() == 0).count();
            Ruin.collapse(b, RandomSource.create(11), 1.0f);
            helper.assertTrue(b.max().getY() <= top * 0.7, type.id() + " collapses from " + top + " to " + b.max().getY());
            helper.assertValueEqual(b.blocks().keySet().stream().filter(p -> p.getY() == 0).count(), floor, type.id() + " keeps its floor");
            Blueprint intact = type.generate(11);
            Ruin.collapse(intact, RandomSource.create(11), 0.5f);
            helper.assertTrue(intact.blocks().equals(type.generate(11).blocks()), type.id() + " stays whole at half weathering");
        }
        helper.succeed();
    }

    /** A cottage turned to face east, over a pit: it stands on a footing, its door is in place and its chests have loot. */
    @GameTest(template = "empty_building")
    public static void cottageStandsOnAFootingAndHasLoot(GameTestHelper helper) {
        helper.forEveryBlockInStructure(pos -> {
            if (pos.getY() <= 2) {
                helper.setBlock(pos, Blocks.STONE);
            }
        });
        for (int x = 14; x <= 17; x++) {
            for (int z = 10; z <= 14; z++) {
                helper.setBlock(new BlockPos(x, 0, z), Blocks.AIR);
                helper.setBlock(new BlockPos(x, 1, z), Blocks.AIR);
            }
        }
        BlockPos doorAt = helper.absolutePos(new BlockPos(20, 3, 12));
        long seed = 3;
        var placed = BuildingPlacer.place(helper.getLevel(), BuildingType.COTTAGE, seed, doorAt, Direction.EAST, 0);
        var level = helper.getLevel();
        helper.assertTrue(level.getBlockState(doorAt.west()).getBlock() instanceof DoorBlock, "door behind the door spot");
        helper.assertTrue(level.getBlockState(doorAt).isAir() && level.getBlockState(doorAt.above()).isAir(), "room in front of the door");
        for (int x = 15; x <= 16; x++) {
            for (int z = 11; z <= 13; z++) {
                helper.assertFalse(helper.getBlockState(new BlockPos(x, 0, z)).isAir(), "footing fills the pit at " + x + "," + z);
            }
        }
        int chests = 0;
        ResourceKey<LootTable> loot = ResourceKey.create(Registries.LOOT_TABLE, Bobquest.id("chests/hamlet"));
        for (Map.Entry<BlockPos, BlockState> e : placed.blueprint().blocks().entrySet()) {
            if (e.getValue().is(Blocks.CHEST)) {
                var chest = (ChestBlockEntity) level.getBlockEntity(placed.world(e.getKey()));
                helper.assertTrue(chest != null, "chest placed");
                helper.assertValueEqual(chest.getLootTable(), loot, "chest loot");
                chests++;
            }
        }
        helper.assertTrue(chests > 0, "the cottage has a chest");
        helper.succeed();
    }

    /** A smithy placed with the hamlet's processors (as in a town) keeps the smithy loot in its chests. */
    @GameTest(template = "empty_building")
    public static void roleChestsKeepTheirLootInTowns(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos doorAt = helper.absolutePos(new BlockPos(20, 1, 12));
        var layout = BuildingPlacer.layout(BuildingPlacer.blueprint(BuildingType.SMITHY, 5, 0), doorAt, Direction.EAST);
        BuildingPlacer.place(level, layout, ResourceKey.create(Registries.PROCESSOR_LIST, Bobquest.id("hamlet")), 0, 5, null);
        ResourceKey<LootTable> loot = ResourceKey.create(Registries.LOOT_TABLE, Bobquest.id("chests/smithy"));
        int chests = 0;
        for (Map.Entry<BlockPos, BlockState> e : layout.blueprint().blocks().entrySet()) {
            if (e.getValue().is(Blocks.CHEST)) {
                var chest = (ChestBlockEntity) level.getBlockEntity(layout.world(e.getKey()));
                helper.assertTrue(chest != null, "chest placed");
                helper.assertValueEqual(chest.getLootTable(), loot, "smithy chest loot");
                chests++;
            }
        }
        helper.assertTrue(chests > 0, "the smithy has a chest");
        helper.succeed();
    }

    /** Generated places in world generation: one building each, its floor at the ground under its door, on gentle ground. */
    @GameTest(template = "empty")
    public static void generatedPlacesStandOnGoodSites(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        ChunkGenerator generator = level.getChunkSource().getGenerator();
        ChunkPos here = new ChunkPos(helper.absolutePos(BlockPos.ZERO));
        for (String name : List.of("homestead", "ruined_watchtower", "bandit_camp")) {
            ResourceKey<Structure> key = ResourceKey.create(Registries.STRUCTURE, Bobquest.id(name));
            Structure structure = registry.getOrThrow(key);
            int valid = 0, tried = 60;
            for (int i = 0; i < tried; i++) {
                StructureStart start = structure.generate(level.registryAccess(), generator, generator.getBiomeSource(),
                        level.getChunkSource().randomState(), level.getStructureManager(), level.getSeed(),
                        new ChunkPos(here.x + i * 5, here.z - i * 4), 0, level, biome -> true);
                if (!start.isValid()) {
                    continue;
                }
                valid++;
                helper.assertValueEqual(start.getPieces().size(), 1, name + " is one building");
                var piece = (GeneratedBuildingPiece) start.getPieces().getFirst();
                var layout = piece.layout();
                BlockPos door = layout.world(layout.blueprint().door());
                int ground = generator.getBaseHeight(door.getX(), door.getZ(), Heightmap.Types.WORLD_SURFACE_WG, level,
                        level.getChunkSource().randomState());
                helper.assertValueEqual(layout.floorY(), ground - 1, name + " floor replaces the ground at its door");
                helper.assertTrue(registry.getHolderOrThrow(key).is(Discovery.DISCOVERABLE), name + " is a discoverable place");
            }
            helper.assertTrue(valid > 0, name + " finds somewhere to stand in " + tried + " tries");
        }
        helper.succeed();
    }

    /** World generation builds a piece one chunk at a time; the result matches building it whole. */
    @GameTest(template = "empty_pair")
    public static void chunkByChunkMatchesWhole(GameTestHelper helper) {
        helper.forEveryBlockInStructure(pos -> {
            if (pos.getY() <= 2) {
                helper.setBlock(pos, Blocks.STONE);
            }
        });
        ServerLevel level = helper.getLevel();
        long seed = 5;
        BlockPos doorA = helper.absolutePos(new BlockPos(10, 3, 2)), doorB = helper.absolutePos(new BlockPos(30, 3, 2));
        GeneratedBuildingPiece a = piece(BuildingType.HOUSE, seed, doorA), b = piece(BuildingType.HOUSE, seed, doorB);
        ChunkGenerator generator = level.getChunkSource().getGenerator();
        a.postProcess(level, level.structureManager(), generator, level.getRandom(), BoundingBox.infinite(), new ChunkPos(doorA), doorA);
        int splitX = doorB.getX(), splitZ = doorB.getZ() + 4, big = 30_000_000;
        for (int qx = 0; qx < 2; qx++) {
            for (int qz = 0; qz < 2; qz++) {
                BoundingBox quarter = new BoundingBox(qx == 0 ? -big : splitX, level.getMinBuildHeight(), qz == 0 ? -big : splitZ,
                        qx == 0 ? splitX - 1 : big, level.getMaxBuildHeight(), qz == 0 ? splitZ - 1 : big);
                b.postProcess(level, level.structureManager(), generator, level.getRandom(), quarter, new ChunkPos(doorB), doorB);
            }
        }
        List<String> differences = new ArrayList<>();
        for (int x = 0; x < 20; x++) {
            for (int y = 0; y < 26; y++) {
                for (int z = 0; z < 20; z++) {
                    var inA = helper.getBlockState(new BlockPos(x, y, z)).getBlock();
                    var inB = helper.getBlockState(new BlockPos(x + 20, y, z)).getBlock();
                    if (inA != inB && inA != Blocks.STRUCTURE_BLOCK) {
                        differences.add(x + "," + y + "," + z + " " + inA + " vs " + inB);
                    }
                }
            }
        }
        helper.assertTrue(differences.isEmpty(), differences.size() + " differences, first: " + differences.stream().limit(5).toList());
        helper.assertTrue(helper.getBlockState(new BlockPos(10, 3, 3)).getBlock() instanceof DoorBlock, "the house is there");
        helper.succeed();
    }

    private static GeneratedBuildingPiece piece(BuildingType type, long seed, BlockPos doorAt) {
        var layout = BuildingPlacer.layout(BuildingPlacer.blueprint(type, seed, 0), doorAt, Direction.NORTH);
        return new GeneratedBuildingPiece(type, seed, doorAt, Direction.NORTH, 0, type.processors(), layout);
    }

    // Walking: a spot is standable if it and the block above are open and there is floor or a ladder.

    static Set<BlockPos> walk(Blueprint b) {
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        seen.add(b.door());
        queue.add(b.door());
        while (!queue.isEmpty()) {
            BlockPos p = queue.poll();
            List<BlockPos> next = new ArrayList<>();
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                BlockPos n = p.relative(dir);
                if (standable(b, n)) {
                    next.add(n);
                } else if (standable(b, n.above()) && open(b, p.above(2))) {
                    next.add(n.above());
                } else if (standable(b, n.below()) && open(b, n.above())) {
                    next.add(n.below());
                }
            }
            if (ladder(b, p) && standable(b, p.above())) {
                next.add(p.above());
            }
            if (ladder(b, p.below()) && standable(b, p.below())) {
                next.add(p.below());
            }
            for (BlockPos n : next) {
                if (seen.add(n)) {
                    queue.add(n);
                }
            }
        }
        return seen;
    }

    private static boolean standable(Blueprint b, BlockPos p) {
        return open(b, p) && open(b, p.above()) && (solid(b, p.below()) || ladder(b, p) || ladder(b, p.below()));
    }

    private static boolean open(Blueprint b, BlockPos p) {
        BlockState state = b.get(p);
        if (state == null || state.getBlock() instanceof DoorBlock || state.getBlock() instanceof LadderBlock) {
            return true;
        }
        VoxelShape shape = state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
        return shape.isEmpty() || shape.max(Direction.Axis.Y) <= 0.125;
    }

    private static boolean solid(Blueprint b, BlockPos p) {
        return b.get(p) != null && !open(b, p);
    }

    private static boolean ladder(Blueprint b, BlockPos p) {
        BlockState state = b.get(p);
        return state != null && state.getBlock() instanceof LadderBlock;
    }

    private static boolean isFurniture(BlockState state) {
        return state.getBlock() instanceof ChestBlock || state.getBlock() instanceof BarrelBlock || state.getBlock() instanceof BedBlock
                || state.getBlock() instanceof AbstractFurnaceBlock || state.getBlock() instanceof CraftingTableBlock
                || state.getBlock() instanceof AnvilBlock || state.getBlock() instanceof GrindstoneBlock
                || state.getBlock() instanceof AbstractCauldronBlock || state.getBlock() instanceof BrewingStandBlock
                || state.is(ModBlocks.COOKING_POT.get());
    }

    /** Each role building, over many seeds, has the fittings its trade needs, and its chests carry its own loot. */
    @GameTest(template = "empty")
    public static void roleBuildingsHaveTheirFittings(GameTestHelper helper) {
        List<String> problems = new ArrayList<>();
        Map<BuildingType, List<net.minecraft.world.level.block.Block>> needs = Map.of(
                BuildingType.SMITHY, List.of(Blocks.ANVIL, Blocks.BLAST_FURNACE, Blocks.SMITHING_TABLE),
                BuildingType.TAVERN, List.of(ModBlocks.COOKING_POT.get(), Blocks.SMOKER, Blocks.OAK_FENCE, Blocks.OAK_STAIRS),
                BuildingType.ALCHEMIST, List.of(Blocks.BREWING_STAND, Blocks.WATER_CAULDRON));
        for (Map.Entry<BuildingType, List<net.minecraft.world.level.block.Block>> need : needs.entrySet()) {
            BuildingType type = need.getKey();
            String loot = "bobquest:chests/" + type.id();
            for (long seed = 1; seed <= SEEDS; seed++) {
                Blueprint b = type.generate(seed);
                for (net.minecraft.world.level.block.Block block : need.getValue()) {
                    if (b.blocks().values().stream().noneMatch(s -> s.is(block))) {
                        problems.add(type.id() + " " + seed + ": no " + block.getName().getString());
                    }
                }
                int containers = 0;
                for (Map.Entry<BlockPos, BlockState> e : b.blocks().entrySet()) {
                    if (e.getValue().is(Blocks.CHEST) || e.getValue().is(Blocks.BARREL)) {
                        containers++;
                        if (!loot.equals(b.lootAt(e.getKey()))) {
                            problems.add(type.id() + " " + seed + ": a container without " + loot);
                        }
                    }
                }
                if (containers == 0) {
                    problems.add(type.id() + " " + seed + ": no chest or barrel");
                }
            }
        }
        if (BuildingType.TAVERN.generate(3).blocks().values().stream().filter(s -> s.is(Blocks.OAK_FENCE)).count() < 2) {
            problems.add("tavern 3: fewer than two tables");
        }
        helper.assertTrue(problems.isEmpty(), problems.size() + " problems, first: " + problems.stream().limit(5).toList());
        helper.succeed();
    }

    private static boolean nextTo(Set<BlockPos> reached, BlockPos pos, BlockState state) {
        List<BlockPos> parts = new ArrayList<>(List.of(pos));
        if (state.getBlock() instanceof BedBlock) {
            parts.add(pos.relative(BedBlock.getConnectedDirection(state)));
        }
        for (BlockPos part : parts) {
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                if (reached.contains(part.relative(dir))) {
                    return true;
                }
            }
        }
        return false;
    }
}
