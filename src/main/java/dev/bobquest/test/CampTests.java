package dev.bobquest.test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import dev.bobquest.Bobquest;
import dev.bobquest.discovery.Place;
import dev.bobquest.economy.CoinLootModifier;
import dev.bobquest.encounter.Encounter;
import dev.bobquest.encounter.EncounterData;
import dev.bobquest.encounter.EncounterData.Site;
import dev.bobquest.encounter.EncounterData.Status;
import dev.bobquest.encounter.EncounterService;
import dev.bobquest.encounter.Encounters;
import dev.bobquest.encounter.SpotFinder;
import dev.bobquest.registry.ModBlocks;
import dev.bobquest.structure.gen.Blueprint;
import dev.bobquest.structure.gen.BuildingPlacer;
import dev.bobquest.structure.gen.BuildingType;
import dev.bobquest.structure.gen.Camps;
import dev.bobquest.structure.gen.GeneratedBuildingPiece;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

// Run with: gradlew runGameTestServer
@GameTestHolder(Bobquest.MODID)
@PrefixGameTestTemplate(false)
public class CampTests {
    private static final ResourceLocation CAMP = Bobquest.id("bandit_camp");
    private static final ResourceKey<LootTable> LOOT = ResourceKey.create(Registries.LOOT_TABLE, Bobquest.id("chests/bandit_camp"));
    private static final int SEEDS = 300;

    /** Over many seeds: a way in, everything reachable, and all the parts of a camp. */
    @GameTest(template = "empty")
    public static void campsAreWholeAndWalkable(GameTestHelper helper) {
        List<String> problems = new ArrayList<>();
        int lookouts = 0, gaps = 0;
        Map<Integer, Integer> tentCounts = new HashMap<>();
        for (long seed = 1; seed <= SEEDS; seed++) {
            Blueprint b = BuildingType.BANDIT_CAMP.generate(seed);
            String where = "camp " + seed + ": ";
            var size = b.size();
            if (size.getX() > 25 || size.getZ() > 26 || size.getY() > 7 || b.min().getY() != 0) {
                problems.add(where + "too big, " + size.toShortString());
            }
            Set<BlockPos> reached = GeneratedBuildingTests.walk(b);
            for (BlockPos p : b.points(Blueprint.REACH)) {
                if (!reached.contains(p)) {
                    problems.add(where + "can't reach " + p.toShortString());
                }
            }
            BlockPos platform = b.points(Blueprint.REACH).stream().filter(p -> p.getY() > 1).findFirst().orElse(null);
            lookouts += platform == null ? 0 : 1;
            // The fire, the leader's tent twice, and the lookout; the rest are tents.
            int tents = b.points(Blueprint.REACH).size() - 3 - (platform == null ? 0 : 1);
            tentCounts.merge(tents, 1, Integer::sum);
            int containers = 0;
            for (Map.Entry<BlockPos, BlockState> e : b.blocks().entrySet()) {
                BlockState state = e.getValue();
                BlockPos p = e.getKey();
                if (p.getY() == 0 && state.is(BlockTags.DIRT)) {
                    problems.add(where + "ground trees could grow on at " + p.toShortString());
                }
                if (state.is(Blocks.CHEST) || state.is(Blocks.BARREL)) {
                    containers++;
                    if (Direction.Plane.HORIZONTAL.stream().noneMatch(side -> reached.contains(p.relative(side)))) {
                        problems.add(where + "can't reach the container at " + p.toShortString());
                    }
                }
            }
            if (containers < 1 || containers > 8) {
                problems.add(where + containers + " containers");
            }
            if (b.blocks().values().stream().filter(s -> s.is(Blocks.CAMPFIRE)).count() != 1
                    || b.blocks().values().stream().filter(s -> s.is(BlockTags.BEDS)).count() != 2) {
                problems.add(where + "the campfire or the leader's bed is missing");
            }
            boolean closed = reached.stream().noneMatch(p -> p.getX() == b.min().getX() || p.getX() == b.max().getX());
            gaps += closed ? 0 : 1;
        }
        helper.assertTrue(problems.isEmpty(), problems.size() + " problems, first: " + problems.stream().limit(8).toList());
        helper.assertTrue(lookouts == SEEDS, "every camp has a lookout, got " + lookouts);
        helper.assertTrue(gaps > SEEDS / 5 && gaps < SEEDS / 2, "some camps have a gap, got " + gaps);
        helper.assertTrue(tentCounts.keySet().stream().allMatch(n -> n >= 2 && n <= 5) && tentCounts.size() == 4, "two to five small tents, got " + tentCounts);
        helper.succeed();
    }

    /** Built one chunk at a time, as world generation does, a camp comes out the same as built whole. */
    @GameTest(template = "empty_camp", batch = "campChunks")
    public static void campsMatchChunkByChunk(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos door = helper.absolutePos(new BlockPos(20, 3, 5));
        GeneratedBuildingPiece piece = piece(4, door, Direction.NORTH, 0.15f);
        ground(helper);
        build(level, piece, BoundingBox.infinite());
        Map<BlockPos, BlockState> whole = new HashMap<>();
        helper.forEveryBlockInStructure(p -> whole.put(p.immutable(), helper.getBlockState(p)));
        ground(helper);
        BoundingBox box = piece.getBoundingBox();
        // Parts much smaller than a chunk, so that borders run through tents, the lookout's ladder and the gate.
        int part = 3;
        for (int x = box.minX(); x <= box.maxX(); x += part) {
            for (int z = box.minZ(); z <= box.maxZ(); z += part) {
                build(level, piece, new BoundingBox(x, level.getMinBuildHeight(), z, x + part - 1, level.getMaxBuildHeight(), z + part - 1));
            }
        }
        List<String> differences = new ArrayList<>();
        helper.forEveryBlockInStructure(p -> {
            if (helper.getBlockState(p).getBlock() != whole.get(p).getBlock()) {
                differences.add(p.toShortString() + " " + whole.get(p) + " vs " + helper.getBlockState(p));
            }
        });
        helper.assertTrue(differences.isEmpty(), differences.size() + " differences, first: " + differences.stream().limit(5).toList());
        helper.assertTrue(whole.values().stream().anyMatch(s -> s.is(Blocks.CAMPFIRE)), "the camp is there");
        helper.succeed();
    }

    /** Real camps, facing every way: the stash and leader in the leader's tent, guards on the ground or the lookout, loot in the barrels. */
    @GameTest(template = "empty_camp", batch = "campGuards", timeoutTicks = 400)
    public static void banditsHoldTheCamp(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Structure structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(CAMP);
        Encounter encounter = Encounters.get(Encounters.guarding(CAMP));
        helper.assertTrue(encounter != null, "camps are guarded");
        for (ResourceKey<LootTable> loot : List.of(LOOT, encounter.loot().getFirst())) {
            helper.assertTrue(level.getServer().reloadableRegistries().getLootTable(loot) != LootTable.EMPTY, loot + " exists");
            helper.assertTrue(CoinLootModifier.isChest(loot.location()), loot + " gets coins");
        }
        for (int seed = 1; seed <= 12; seed++) {
            Direction front = Direction.from2DDataValue(seed % 4);
            BlockPos door = helper.absolutePos(new BlockPos(20, 3, 20).relative(front, 15));
            String where = "camp " + seed + " facing " + front + ": ";
            GeneratedBuildingPiece piece = piece(seed, door, front, 0.1f);
            ground(helper);
            build(level, piece, BoundingBox.infinite());
            ChunkPos chunkPos = new ChunkPos(door);
            Place place = new Place(level.dimension(), CAMP, chunkPos.toLong());
            EncounterData data = EncounterData.get(level.getServer());
            data.forget(place);

            ChunkAccess chunk = level.getChunk(chunkPos.x, chunkPos.z);
            Map<Structure, StructureStart> oldStarts = new HashMap<>(chunk.getAllStarts());
            Map<Structure, LongSet> oldReferences = new HashMap<>();
            chunk.getAllReferences().forEach((s, refs) -> oldReferences.put(s, new LongOpenHashSet(refs)));
            ServerPlayer player = helper.makeMockServerPlayerInLevel();
            AABB area = AABB.of(piece.getBoundingBox()).inflate(8);
            try {
                chunk.setStartForStructure(structure, new StructureStart(structure, chunkPos, 0, new PiecesContainer(List.of(piece))));
                chunk.addReferenceForStructure(structure, chunkPos.toLong());
                player.setPos(door.getX() + 0.5, door.getY(), door.getZ() + 0.5);
                EncounterService.check(player);

                Site site = data.site(place);
                helper.assertTrue(site != null && site.status() == Status.GUARDED, where + "guarded");
                helper.assertValueEqual(site.stash(), piece.stashSpot(), where + "stash in the leader's tent");
                helper.assertTrue(level.getBlockState(site.stash()).is(ModBlocks.STASH.get()), where + "stash placed");
                helper.assertTrue(level.getEntity(site.leader()) instanceof Mob leader && leader.hasCustomName()
                        && leader.blockPosition().distSqr(site.stash()) <= 5 && leader.getY() == site.stash().getY(), where + "leader beside it");
                List<BlockPos> reachable = new SpotFinder(level, List.of(piece.getBoundingBox())).find(site.stash()).stream().map(SpotFinder.Spot::pos).toList();
                helper.assertTrue(Direction.Plane.HORIZONTAL.stream().anyMatch(side -> reachable.contains(site.stash().relative(side))),
                        where + "the stash can be walked up to");
                // Nobody can get on top of the tents or the palisade, only the lookout.
                BlockPos lookout = piece.layout().blueprint().points(Blueprint.REACH).stream().filter(p -> p.getY() > 1).findFirst()
                        .map(piece.layout()::world).orElse(null);
                for (BlockPos p : reachable) {
                    int up = p.getY() - door.getY();
                    helper.assertTrue(up <= 1 || up == Camps.LOOKOUT_FLOOR && lookout != null && p.distSqr(lookout) <= 18,
                            where + "can climb to " + piece.layout().blueprint().door().offset(p.subtract(door)).toShortString());
                }
                List<Mob> guards = level.getEntitiesOfClass(Mob.class, area, EncounterService::isGuard);
                helper.assertTrue(guards.size() > encounter.minGuards(), where + "bandits, got " + guards.size());
                for (Mob guard : guards) {
                    helper.assertTrue(reachable.contains(guard.blockPosition()), where + guard + " can be reached");
                }
                for (Map.Entry<BlockPos, BlockState> e : piece.layout().blueprint().blocks().entrySet()) {
                    if (e.getValue().is(Blocks.CHEST) || e.getValue().is(Blocks.BARREL)) {
                        helper.assertTrue(level.getBlockEntity(piece.layout().world(e.getKey())) instanceof RandomizableContainerBlockEntity box
                                && LOOT.equals(box.getLootTable()), where + "loot at " + e.getKey().toShortString());
                    }
                }
            } finally {
                level.getEntitiesOfClass(Mob.class, area, EncounterService::isGuard).forEach(Mob::discard);
                data.forget(place);
                chunk.setAllStarts(oldStarts);
                chunk.setAllReferences(oldReferences);
                player.discard();
            }
        }
        ground(helper);
        level.getEntitiesOfClass(ItemEntity.class, helper.getBounds()).forEach(ItemEntity::discard);
        helper.succeed();
    }

    // ---- Helpers ----

    /** Bare stone three deep, cleared of whatever stood there. */
    private static void ground(GameTestHelper helper) {
        helper.forEveryBlockInStructure(p -> {
            BlockPos at = helper.absolutePos(p);
            if (p.getY() <= 2) {
                helper.getLevel().setBlock(at, Blocks.STONE.defaultBlockState(), 2 | 16);
            } else if (p.getY() < 13 && !helper.getBlockState(p).isAir()) {
                helper.getLevel().setBlock(at, Blocks.AIR.defaultBlockState(), 2 | 16);
            }
        });
    }

    private static GeneratedBuildingPiece piece(long seed, BlockPos door, Direction front, float weathering) {
        BuildingType type = BuildingType.BANDIT_CAMP;
        var layout = BuildingPlacer.layout(BuildingPlacer.blueprint(type, seed, weathering), door, front);
        return new GeneratedBuildingPiece(type, seed, door, front, weathering, ResourceKey.create(Registries.PROCESSOR_LIST, CAMP), layout);
    }

    private static void build(ServerLevel level, GeneratedBuildingPiece piece, BoundingBox limit) {
        piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), level.getRandom(), limit,
                new ChunkPos(piece.getBoundingBox().getCenter()), piece.getBoundingBox().getCenter());
    }
}
