package dev.bobquest.test;

import dev.bobquest.Bobquest;
import dev.bobquest.structure.gen.Blueprint;
import dev.bobquest.structure.gen.BuildingPlacer;
import dev.bobquest.structure.gen.BuildingType;
import dev.bobquest.structure.gen.Ruin;
import net.minecraft.util.RandomSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.BarrelBlock;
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

    /** Every building type, over many seeds: a door, and every room and piece of furniture reachable on foot from it. */
    @GameTest(template = "empty")
    public static void buildingsCanBeWalkedThrough(GameTestHelper helper) {
        List<String> problems = new ArrayList<>();
        for (BuildingType type : BuildingType.values()) {
            for (long seed = 1; seed <= SEEDS; seed++) {
                Blueprint b = type.generate(seed);
                String where = type.id() + " " + seed + ": ";
                BlockState door = b.get(b.door().south());
                if (door == null || !(door.getBlock() instanceof DoorBlock)) {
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
                    if (isFurniture(e.getValue()) && !nextTo(reached, e.getKey(), e.getValue())) {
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

    // Walking: a spot is standable if it and the block above are open and there is floor or a ladder.

    private static Set<BlockPos> walk(Blueprint b) {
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
                || state.getBlock() instanceof FurnaceBlock || state.getBlock() instanceof CraftingTableBlock;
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
