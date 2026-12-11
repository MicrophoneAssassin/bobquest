package dev.bobquest.test;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import dev.bobquest.Bobquest;
import dev.bobquest.castle.Castle;
import dev.bobquest.castle.CastleBuilds;
import dev.bobquest.castle.CastleDecor;
import dev.bobquest.castle.CastleGoal;
import dev.bobquest.castle.CastleProtection;
import dev.bobquest.castle.CastleService;
import dev.bobquest.castle.CastleSite;
import dev.bobquest.castle.CastleUpkeep;
import dev.bobquest.castle.CastleWing;
import dev.bobquest.economy.Coins;
import dev.bobquest.journal.Travel;
import dev.bobquest.journal.TravelPoint;
import dev.bobquest.registry.ModBlocks;
import dev.bobquest.structure.gen.Blueprint;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The castle. The design is checked as blueprints; the rest builds a real castle far from the other
 * tests, each in its own batch, and forgets it again afterwards.
 */
// Run with: gradlew runGameTestServer
@GameTestHolder(Bobquest.MODID)
@PrefixGameTestTemplate(false)
public class CastleTests {
    /** Where the test castles' gates go. */
    private static final int FAR = 1200;

    /** At every stage of the gatehouse you can walk from the gate to the steward and into each wing. */
    @GameTest(template = "empty")
    public static void castleCanBeWalkedThrough(GameTestHelper helper) {
        List<String> problems = new ArrayList<>();
        for (int stage = 0; stage <= CastleWing.GATEHOUSE.stages().size(); stage++) {
            Blueprint b = CastleBuilds.whole(Map.of(CastleWing.GATEHOUSE, stage));
            // The yard's bare ground isn't part of the blueprint.
            for (int x = CastleBuilds.MIN.getX(); x <= CastleBuilds.MAX.getX(); x++) {
                for (int z = CastleBuilds.MIN.getZ() - 1; z <= CastleBuilds.MAX.getZ(); z++) {
                    b.setIfEmpty(x, 0, z, Blocks.GRASS_BLOCK.defaultBlockState());
                }
            }
            Set<BlockPos> reached = GeneratedBuildingTests.walk(b);
            for (BlockPos p : b.points(Blueprint.REACH)) {
                if (!reached.contains(p)) {
                    problems.add("stage " + stage + ": can't reach " + p.toShortString());
                }
            }
            if (stage == CastleWing.GATEHOUSE.stages().size()) {
                // Restored: the tower floors, the room over the gate, its roof and the wall walks.
                for (BlockPos p : List.of(new BlockPos(24, 9, 3), new BlockPos(32, 9, 3), new BlockPos(32, 14, 3), new BlockPos(14, 9, 3),
                        new BlockPos(50, 9, 3), new BlockPos(4, 9, 4), new BlockPos(60, 14, 4))) {
                    if (!reached.contains(p)) {
                        problems.add("restored: can't reach " + p.toShortString());
                    }
                }
            }
        }
        helper.assertTrue(problems.isEmpty(), problems.size() + " problems, first: " + problems.stream().limit(8).toList());
        helper.succeed();
    }

    /** Wings never claim the same spot, and each stage of a wing covers every spot of the others, so nothing of the old one stays. */
    @GameTest(template = "empty")
    public static void wingStagesReplaceEachOther(GameTestHelper helper) {
        Map<BlockPos, CastleWing> owner = new HashMap<>();
        for (CastleWing wing : CastleWing.values()) {
            Set<BlockPos> first = null;
            for (int stage = 0; stage <= wing.stages().size(); stage++) {
                Set<BlockPos> covered = new HashSet<>();
                for (BlockPos p : CastleBuilds.wing(wing, stage, new EnumMap<>(CastleDecor.class)).blocks().keySet()) {
                    if (p.getY() >= 1) {
                        covered.add(p);
                    }
                }
                if (first == null) {
                    first = covered;
                }
                helper.assertTrue(first.equals(covered), wing.id() + " stage " + stage + " covers the same spots as the ruin");
            }
            for (BlockPos p : first) {
                CastleWing other = owner.put(p, wing);
                helper.assertTrue(other == null, wing.id() + " overlaps " + other + " at " + p.toShortString());
            }
        }
        CastleBuilds.grounds().blocks().forEach((p, state) -> helper.assertTrue(p.getY() < 1 || state.isAir() || !owner.containsKey(p),
                "the grounds reach into " + owner.get(p) + " at " + p.toShortString()));
        helper.succeed();
    }

    /** Every banner and lamp of every option hangs on or stands on something. */
    @GameTest(template = "empty")
    public static void furnitureIsHeldUp(GameTestHelper helper) {
        for (CastleDecor slot : CastleDecor.values()) {
            for (int option = 0; option < slot.options().size(); option++) {
                Map<CastleDecor, Integer> chosen = new EnumMap<>(CastleDecor.class);
                chosen.put(slot, option);
                Blueprint b = CastleBuilds.wing(slot.wing(), slot.wing().stages().size(), chosen);
                for (Map.Entry<BlockPos, BlockState> e : CastleBuilds.decor(slot, option).entrySet()) {
                    BlockState state = e.getValue();
                    helper.assertTrue(b.get(e.getKey()) == state, slot.id() + " is in place at " + e.getKey().toShortString());
                    BlockPos holder = slot == CastleDecor.LIGHTS
                            ? state.getValue(LanternBlock.HANGING) ? e.getKey().above() : e.getKey().below()
                            : e.getKey().relative(state.getValue(net.minecraft.world.level.block.WallBannerBlock.FACING).getOpposite());
                    BlockState held = b.get(holder);
                    helper.assertTrue(held != null && held.isSolid(), slot.id() + " at " + e.getKey().toShortString() + " has nothing to hold it");
                }
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "castle_site", timeoutTicks = 400)
    public static void sitesAreTheRightDistanceFromSpawn(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CastleSite.Site site = CastleSite.find(level, RandomSource.create(7));
        helper.assertTrue(site != null, "found a site");
        BlockPos spawn = level.getSharedSpawnPos();
        double distance = Math.sqrt(Math.pow(site.gate().getX() - spawn.getX(), 2) + Math.pow(site.gate().getZ() - spawn.getZ(), 2));
        helper.assertTrue(distance >= CastleSite.MIN_DISTANCE && distance <= CastleSite.MAX_DISTANCE, "the gate is " + (int) distance + " blocks from spawn");
        // The gate faces spawn: stepping out of it brings you closer.
        BlockPos out = site.gate().relative(site.front(), 10);
        double after = Math.sqrt(Math.pow(out.getX() - spawn.getX(), 2) + Math.pow(out.getZ() - spawn.getZ(), 2));
        helper.assertTrue(after < distance, "the gate faces spawn");
        helper.succeed();
    }

    /** On real overworld terrain, several seeds each offer a dry, fairly level site. */
    @GameTest(template = "empty", batch = "castle_terrain", timeoutTicks = 1200)
    public static void realTerrainHasGoodSites(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var registries = level.registryAccess();
        var generator = registries.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.NORMAL)
                .createWorldDimensions().get(LevelStem.OVERWORLD).orElseThrow().generator();
        var settings = ((NoiseBasedChunkGenerator) generator).generatorSettings().value();
        for (long seed = 1; seed <= 3; seed++) {
            RandomState state = RandomState.create(settings, registries.lookupOrThrow(Registries.NOISE), seed);
            CastleSite.Candidate best = CastleSite.rank(generator, state, level, BlockPos.ZERO, RandomSource.create(seed)).getFirst();
            Bobquest.LOGGER.info("Castle site for seed {}: {}", seed, best);
            helper.assertTrue(best.score() < 8, "seed " + seed + ": the best site is too rough or wet, " + best);
        }
        helper.succeed();
    }

    /** A hill, a hole, a pond and trees under the castle are gone afterwards, and the edge slopes into what was there. */
    @GameTest(template = "empty", batch = "castle_ground", timeoutTicks = 400)
    public static void theGroundIsLevelledFirst(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        build(helper, Direction.NORTH);
        BlockPos gate = Castle.get(level.getServer()).world(CastleBuilds.GATE);
        // Roughen the land: all local to the gate, which is at (32, 1, -4) of the design.
        BlockPos hill = gate.offset(20, 0, 55), pond = gate.offset(-18, -1, 10), beyond = gate.offset(0, 0, -8);
        fill(level, hill.offset(-6, 0, -6), hill.offset(6, 20, 6), Blocks.STONE.defaultBlockState());
        fill(level, pond.offset(-4, -1, -4), pond.offset(4, 0, 4), Blocks.WATER.defaultBlockState());
        fill(level, beyond.offset(-3, 0, -3), beyond.offset(3, 15, 1), Blocks.DIRT.defaultBlockState());
        fill(level, gate.offset(5, 0, 14), gate.offset(5, 25, 14), Blocks.OAK_LOG.defaultBlockState());
        CastleService.build(level, gate, Direction.NORTH);
        CastleService.setStage(level.getServer(), CastleWing.GATEHOUSE, 3);

        Castle castle = Castle.get(level.getServer());
        Blueprint grounds = CastleBuilds.whole(Map.of(CastleWing.GATEHOUSE, 3));
        for (int x = CastleBuilds.MIN.getX(); x <= CastleBuilds.MAX.getX(); x++) {
            for (int z = CastleBuilds.MIN.getZ(); z <= CastleBuilds.MAX.getZ(); z++) {
                BlockPos local = new BlockPos(x, 0, z);
                if (grounds.get(local) == null) {
                    helper.assertTrue(level.getBlockState(castle.world(local)).is(Blocks.GRASS_BLOCK), "grass at " + local.toShortString()
                            + ", not " + level.getBlockState(castle.world(local)));
                }
                for (int y = 1; y <= CastleBuilds.MAX.getY(); y++) {
                    BlockPos up = new BlockPos(x, y, z);
                    BlockState want = grounds.get(up);
                    if (want == null || want.isAir()) {
                        helper.assertTrue(level.getBlockState(castle.world(up)).isAir(), "air at " + up.toShortString()
                                + ", not " + level.getBlockState(castle.world(up)));
                    }
                }
            }
        }
        // Eight blocks out from the gate the bank may be at most eight high.
        helper.assertTrue(level.getBlockState(beyond.above(9)).isAir(), "the bank slopes down to the gate");
        helper.assertFalse(level.getBlockState(beyond.above(2)).isAir(), "but isn't flattened");
        done(helper);
    }

    private static void fill(ServerLevel level, BlockPos from, BlockPos to, BlockState state) {
        BlockPos.betweenClosed(from, to).forEach(p -> level.setBlock(p, state, 2));
    }

    /** Whichever way it faces, the castle lands where its data says. */
    @GameTest(template = "empty", batch = "castle_turned", timeoutTicks = 400)
    public static void castleStandsWhereItsDataSays(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (Direction front : List.of(Direction.EAST, Direction.SOUTH)) {
            Castle castle = build(helper, front);
            CastleService.setStage(level.getServer(), CastleWing.GATEHOUSE, 3);
            helper.assertTrue(level.getBlockState(castle.world(CastleBuilds.STEWARD)).is(ModBlocks.STEWARD_TABLE.get()), "the steward's table, facing " + front);
            helper.assertTrue(level.getBlockState(castle.world(CastleBuilds.WAYSTONE)).is(ModBlocks.WAYSTONE.get()), "the waystone, facing " + front);
            CastleBuilds.decor(CastleDecor.BANNERS, 0).keySet().forEach(p -> helper.assertTrue(
                    level.getBlockState(castle.world(p)).is(Blocks.RED_WALL_BANNER), "a banner at " + p.toShortString() + ", facing " + front));
            BlockPos outside = castle.world(CastleBuilds.GATE).relative(front, 5);
            helper.assertTrue(castle.contains(level, outside), "the ground before the gate is protected");
            helper.assertFalse(castle.contains(level, outside.relative(front, 20)), "further out isn't");
        }
        done(helper);
    }

    @GameTest(template = "empty", batch = "castle_protect", timeoutTicks = 400)
    public static void nobodyChangesTheCastleByHand(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Castle castle = build(helper, Direction.NORTH);
        ServerPlayer player = ClaimTests.player(helper);
        BlockPos yard = castle.world(CastleBuilds.COURTYARD);
        player.teleportTo(yard.getX() + 0.5, yard.getY(), yard.getZ() + 0.5);

        BlockPos ground = yard.below();
        BlockState before = level.getBlockState(ground);
        helper.assertFalse(player.gameMode.destroyBlock(ground), "can't dig in the yard");
        helper.assertTrue(level.getBlockState(ground) == before, "the ground is untouched");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIRT, 8));
        player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(ground.north(2).getCenter(), Direction.UP, ground.north(2), false));
        helper.assertTrue(level.getBlockState(ground.north(2).above()).isAir(), "can't build in the yard");
        helper.assertValueEqual(player.getMainHandItem().getCount(), 8, "dirt kept");

        // A spot just past the grounds is free to dig.
        BlockPos outside = castle.world(CastleBuilds.GATE).relative(Direction.NORTH, Castle.MARGIN + 2).below();
        helper.assertFalse(CastleProtection.blocks(player, outside), "outside is free");

        BlockPos wall = castle.world(new BlockPos(14, 1, 3));
        BlockState stone = level.getBlockState(wall);
        level.explode(player, wall.getX() + 0.5, wall.getY() + 1, wall.getZ() - 1.5, 4f, Level.ExplosionInteraction.TNT);
        helper.assertTrue(level.getBlockState(wall) == stone, "explosions break nothing, not even a player's");
        Zombie zombie = EntityType.ZOMBIE.create(level);
        zombie.moveTo(yard.getX() + 0.5, yard.getY(), yard.getZ() + 0.5);
        helper.assertFalse(EventHooks.canEntityGrief(level, zombie), "no mob griefing");

        // Monsters spawn in the ruin by themselves, but not once it's cleared.
        helper.assertFalse(spawnBlocked(level, zombie), "monsters spawn in the ruin");
        CastleService.setStage(level.getServer(), CastleWing.GATEHOUSE, 1);
        helper.assertTrue(spawnBlocked(level, zombie), "but not once it's cleared");
        player.discard();
        done(helper);
    }

    private static boolean spawnBlocked(ServerLevel level, Zombie zombie) {
        var event = new MobSpawnEvent.PositionCheck(zombie, level, MobSpawnType.NATURAL, null);
        NeoForge.EVENT_BUS.post(event);
        return event.getResult() == MobSpawnEvent.PositionCheck.Result.FAIL;
    }

    /** The whole loop: find it, work through the gatehouse's stages, and get what it unlocks. */
    @GameTest(template = "empty", batch = "castle_restore", timeoutTicks = 400)
    public static void theGroupRestoresTheGatehouse(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        Castle castle = build(helper, Direction.NORTH);
        ServerPlayer player = ClaimTests.player(helper);
        CastleWing gate = CastleWing.GATEHOUSE;

        CastleService.record(server, CastleGoal.Type.KILL, 5);
        helper.assertValueEqual(castle.count(gate, 0), 0, "nothing counts before the castle is found");
        BlockPos yard = castle.world(CastleBuilds.COURTYARD);
        player.teleportTo(yard.getX() + 0.5, yard.getY(), yard.getZ() + 0.5);
        CastleUpkeep.check(player, castle);
        helper.assertTrue(castle.found(), "found by walking in");
        helper.assertTrue(CastleService.atSteward(player), "the yard is by the steward");

        // Clear the grounds: a real kill, then the rest.
        Zombie zombie = EntityType.ZOMBIE.create(level);
        zombie.moveTo(yard.getX() + 2.5, yard.getY(), yard.getZ() + 0.5);
        level.addFreshEntity(zombie);
        zombie.hurt(level.damageSources().playerAttack(player), 1000f);
        helper.assertValueEqual(castle.count(gate, 0), 1, "a monster killed on the grounds counts");
        helper.assertTrue(CastleUpkeep.sendSquatter(level, castle) != null, "squatters come while kills are wanted");
        CastleService.record(server, CastleGoal.Type.KILL, 50);
        helper.assertTrue(CastleUpkeep.sendSquatter(level, castle) == null, "and stop when there are enough");
        player.getInventory().add(new ItemStack(Items.TORCH, 40));
        helper.assertValueEqual(CastleService.deliver(player, gate), 32, "torches handed in");
        helper.assertValueEqual(player.getInventory().countItem(Items.TORCH), 8, "spare torches kept");
        helper.assertValueEqual(castle.stage(gate), 1, "cleared");
        helper.assertTrue(level.getBlockState(castle.world(new BlockPos(12, 1, 0))).is(Blocks.SCAFFOLDING), "scaffolding is up");

        // Rebuild the walls.
        for (int i = 0; i < 3; i++) {
            player.getInventory().add(new ItemStack(i == 0 ? Items.MOSSY_STONE_BRICKS : Items.STONE_BRICKS, 64));
        }
        player.getInventory().add(new ItemStack(Items.OAK_LOG, 64));
        player.getInventory().add(new ItemStack(Items.BIRCH_LOG, 32));
        Coins.give(player, 60);
        CastleService.deliver(player, gate);
        helper.assertValueEqual(castle.stage(gate), 1, "meals still missing");
        helper.assertValueEqual(Coins.total(player), 6, "spare coins kept");
        CastleService.record(server, CastleGoal.Type.COOK, 12);
        helper.assertValueEqual(castle.stage(gate), 2, "walls rebuilt");
        helper.assertTrue(level.getBlockState(castle.world(new BlockPos(14, 8, 3))).is(Blocks.STONE_BRICKS), "the wall is whole");
        helper.assertTrue(Travel.point(server, TravelPoint.CASTLE_KEY) == null, "no travel point yet");
        helper.assertFalse(CastleService.furnish(player, CastleDecor.BANNERS, 1), "no furniture yet");

        // Fit out the gate.
        player.getInventory().add(new ItemStack(Items.IRON_INGOT, 32));
        player.getInventory().add(new ItemStack(Items.BLUE_WOOL, 24));
        Coins.give(player, 102);
        CastleService.record(server, CastleGoal.Type.DISCOVER, 5);
        CastleService.deliver(player, gate);
        helper.assertTrue(castle.restored(gate), "restored");
        TravelPoint point = Travel.point(server, TravelPoint.CASTLE_KEY);
        helper.assertTrue(point != null && Travel.knows(server, ClaimTests.player(helper).getUUID(), point), "everyone can travel there");

        // Furniture: bought once, then free to switch.
        BlockPos banner = castle.world(new BlockPos(24, 7, -2));
        helper.assertTrue(level.getBlockState(banner).is(Blocks.RED_WALL_BANNER), "red banners to start with");
        helper.assertFalse(CastleService.furnish(player, CastleDecor.BANNERS, 1), "can't afford blue");
        Coins.give(player, 30);
        helper.assertTrue(CastleService.furnish(player, CastleDecor.BANNERS, 1), "blue bought");
        helper.assertTrue(level.getBlockState(banner).is(Blocks.BLUE_WALL_BANNER), "blue banners up");
        helper.assertValueEqual(Coins.total(player), 3, "paid");
        helper.assertTrue(CastleService.furnish(player, CastleDecor.BANNERS, 0) && CastleService.furnish(player, CastleDecor.BANNERS, 1), "switching is free");

        // It all survives a save.
        Castle loaded = load(castle, helper);
        helper.assertTrue(loaded.restored(gate) && loaded.found() && loaded.chosen(CastleDecor.BANNERS) == 1
                && loaded.owns(CastleDecor.BANNERS, 1) && !loaded.owns(CastleDecor.BANNERS, 2), "saved and loaded");
        helper.assertValueEqual(loaded.world(CastleBuilds.STEWARD), castle.world(CastleBuilds.STEWARD), "in the same place");
        player.discard();
        done(helper);
    }

    @GameTest(template = "empty", batch = "castle_move", timeoutTicks = 400)
    public static void playersAreMovedOutOfNewWalls(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Castle castle = build(helper, Direction.NORTH);
        ServerPlayer player = ClaimTests.player(helper);
        // In the ruin this is open air; restored, it's inside the wall over the gate.
        BlockPos in = castle.world(new BlockPos(32, 7, 3));
        player.teleportTo(in.getX() + 0.5, in.getY(), in.getZ() + 0.5);
        CastleService.setStage(level.getServer(), CastleWing.GATEHOUSE, 2);
        helper.assertTrue(level.noCollision(player), "the player isn't in a wall");
        player.discard();
        done(helper);
    }

    @GameTest(template = "empty", batch = "castle_map", timeoutTicks = 400)
    public static void playersGetTheMapOnce(GameTestHelper helper) {
        ServerPlayer before = ClaimTests.player(helper);
        helper.assertFalse(CastleService.giveMap(before), "no castle, no map");
        build(helper, Direction.NORTH);
        helper.assertTrue(CastleService.giveMap(before), "a map to the castle");
        helper.assertFalse(CastleService.giveMap(before), "only once");
        helper.assertValueEqual(before.getInventory().countItem(Items.FILLED_MAP), 1, "in the pack");
        before.discard();
        done(helper);
    }

    private static Castle load(Castle castle, GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        return Castle.load(castle.save(new CompoundTag(), registries), registries);
    }

    private static Castle build(GameTestHelper helper, Direction front) {
        ServerLevel level = helper.getLevel();
        // Load the chunk first: an unloaded one says its ground is at the bottom of the world.
        int y = level.getChunk(new BlockPos(FAR + 200, 0, FAR + 200)).getHeight(Heightmap.Types.WORLD_SURFACE, FAR + 200, FAR + 200) + 1;
        return CastleService.build(level, new BlockPos(FAR, y, FAR), front);
    }

    private static void done(GameTestHelper helper) {
        CastleService.setStage(helper.getLevel().getServer(), CastleWing.GATEHOUSE, 0);
        Castle.get(helper.getLevel().getServer()).clear();
        helper.succeed();
    }
}
