package dev.bobquest.test;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import dev.bobquest.blessing.Blessing;
import dev.bobquest.blessing.Blessings;
import dev.bobquest.blessing.ShrineBlock;
import dev.bobquest.castle.CastlePerks;
import dev.bobquest.castle.CastleRooms;
import dev.bobquest.castle.MasterAnvilBlock;
import dev.bobquest.cooking.CookingPotBlockEntity;
import dev.bobquest.economy.ExchangeBlock;
import dev.bobquest.perk.CookingPerks;
import dev.bobquest.skill.Skill;
import dev.bobquest.skill.SkillService;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.player.AnvilRepairEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import dev.bobquest.Bobquest;
import dev.bobquest.artifact.Artifact;
import dev.bobquest.artifact.PedestalBlock;
import dev.bobquest.castle.Castle;
import dev.bobquest.castle.CastleBuilds;
import dev.bobquest.castle.CastleDecor;
import dev.bobquest.castle.CastleGoal;
import dev.bobquest.castle.CastleProtection;
import dev.bobquest.castle.CastleService;
import dev.bobquest.castle.CastleSite;
import dev.bobquest.castle.CastleStatues;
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
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.EnchantingTableBlock;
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

    /** At every stage you can walk from the gate to the steward and everything that matters in each wing. */
    @GameTest(template = "empty")
    public static void castleCanBeWalkedThrough(GameTestHelper helper) {
        List<String> problems = new ArrayList<>();
        for (int stage = 0; stage <= CastleWing.GATEHOUSE.stages().size(); stage++) {
            Map<CastleWing, Integer> stages = new EnumMap<>(CastleWing.class);
            for (CastleWing wing : CastleWing.values()) {
                stages.put(wing, Math.min(stage, wing.stages().size()));
            }
            Blueprint b = CastleBuilds.whole(stages);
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
                // Restored: the tower floors, the room over the gate, its roof, the wall walks and the back towers.
                for (BlockPos p : List.of(new BlockPos(24, 9, 3), new BlockPos(32, 9, 3), new BlockPos(32, 14, 3), new BlockPos(14, 9, 3),
                        new BlockPos(50, 9, 3), new BlockPos(4, 9, 4), new BlockPos(60, 14, 4),
                        new BlockPos(3, 9, 30), new BlockPos(61, 9, 30), new BlockPos(32, 9, 57), new BlockPos(4, 14, 56), new BlockPos(60, 1, 56))) {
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
        List<Set<BlockPos>> grounds = new ArrayList<>();
        for (boolean whole : new boolean[]{false, true}) {
            Set<BlockPos> covered = new HashSet<>();
            CastleBuilds.grounds(whole).blocks().forEach((p, state) -> {
                helper.assertTrue(p.getY() < 1 || !owner.containsKey(p), "the grounds reach into " + owner.get(p) + " at " + p.toShortString());
                if (p.getY() >= 1) {
                    covered.add(p);
                }
            });
            grounds.add(covered);
        }
        helper.assertTrue(grounds.get(0).equals(grounds.get(1)), "whole walls replace all of the ruined ones");
        helper.succeed();
    }

    /** Every banner, lamp and carpet of every option hangs on or stands on something. */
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
                    if (!(state.getBlock() instanceof LanternBlock || state.getBlock() instanceof CarpetBlock
                            || state.getBlock() instanceof net.minecraft.world.level.block.WallBannerBlock)) {
                        continue;
                    }
                    BlockPos holder = state.getBlock() instanceof CarpetBlock ? e.getKey().below() : state.getBlock() instanceof LanternBlock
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
        MagicTests.standOver(player, ground);
        MagicTests.dig(player);
        helper.assertTrue(level.getBlockState(ground) == before, "nor with a digging spell");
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

    /** Placed in the world, every block of the restored castle is where the design says: nothing falls off or goes out. */
    @GameTest(template = "empty", batch = "castle_whole", timeoutTicks = 400)
    public static void theWholeCastleHoldsTogether(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Castle castle = build(helper, Direction.EAST);
        Map<CastleWing, Integer> stages = new EnumMap<>(CastleWing.class);
        BlockPos backWall = castle.world(new BlockPos(32, 8, 57));
        for (CastleWing wing : CastleWing.values()) {
            helper.assertFalse(castle.whole(), "not whole before " + wing.id());
            CastleService.setStage(level.getServer(), wing, wing.stages().size());
            stages.put(wing, wing.stages().size());
        }
        helper.assertTrue(castle.whole(), "whole");
        helper.assertTrue(level.getBlockState(backWall).is(Blocks.STONE_BRICKS), "the back wall stands again");
        helper.runAfterDelay(30, () -> {
            CastleBuilds.whole(stages).blocks().forEach((p, want) -> {
                BlockState have = level.getBlockState(castle.world(p));
                helper.assertTrue(have.is(want.getBlock()) || want.isAir() && have.isAir(), "at " + p.toShortString() + " " + have + ", not " + want);
                helper.assertTrue(have.canSurvive(level, castle.world(p)), have + " at " + p.toShortString() + " can't stay");
            });
            // The windows' panes join up, also when the glass is switched.
            ServerPlayer player = ClaimTests.player(helper);
            Coins.give(player, 54);
            helper.assertTrue(CastleService.furnish(player, CastleDecor.CHAPEL_GLASS, 1), "yellow windows");
            BlockState pane = level.getBlockState(castle.world(new BlockPos(53, 8, 27)));
            helper.assertTrue(pane.is(Blocks.YELLOW_STAINED_GLASS_PANE)
                    && net.minecraft.world.level.block.PipeBlock.PROPERTY_BY_DIRECTION.entrySet().stream()
                    .filter(e -> e.getKey().getAxis().isHorizontal() && pane.getValue(e.getValue())).count() == 2,
                    "joined on both sides: " + pane);
            CastleService.setStage(level.getServer(), CastleWing.HALL, 0);
            CastleBuilds.grounds(false).blocks().forEach((p, want) -> helper.assertTrue(level.getBlockState(castle.world(p)).is(want.getBlock())
                    || want.isAir() && level.getBlockState(castle.world(p)).isAir(), "ruined walls again at " + p.toShortString()));
            player.discard();
            done(helper);
        });
    }

    /** The other wings wait for the grounds to be cleared, then count what players do anywhere. */
    @GameTest(template = "empty", batch = "castle_goals", timeoutTicks = 400)
    public static void wingsCountWhatPlayersDo(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        Castle castle = build(helper, Direction.NORTH);
        ServerPlayer player = ClaimTests.player(helper);
        CastleUpkeep.check(at(player, castle.world(CastleBuilds.COURTYARD)), castle);
        player.getInventory().add(new ItemStack(Items.STONE_BRICKS, 64));
        helper.assertValueEqual(CastleService.deliver(player, CastleWing.HALL), 0, "nothing for the hall before the grounds are cleared");
        CastleService.setStage(server, CastleWing.GATEHOUSE, CastleWing.CLEARED);
        helper.assertValueEqual(CastleService.deliver(player, CastleWing.HALL), 64, "then stone bricks");

        CastleService.setStage(server, CastleWing.CHAPEL, 1);
        CastleService.setStage(server, CastleWing.LIBRARY, 1);
        CastleService.setStage(server, CastleWing.FORGE, 1);
        Zombie zombie = EntityType.ZOMBIE.create(level);
        BlockPos here = helper.absolutePos(new BlockPos(1, 1, 1));
        zombie.moveTo(here.getX() + 0.5, here.getY(), here.getZ() + 0.5);
        level.addFreshEntity(zombie);
        zombie.hurt(level.damageSources().playerAttack(player), 1000f);
        helper.assertValueEqual(castle.count(CastleWing.CHAPEL, 2), 1, "undead killed away from the castle count for the chapel");

        SkillService.grant(player, Skill.MINING, 100_000);
        int levels = SkillService.data(player).level(Skill.MINING);
        helper.assertTrue(castle.count(CastleWing.LIBRARY, 2) > 0 && castle.count(CastleWing.LIBRARY, 2) <= levels, "skill levels count for the library");

        NeoForge.EVENT_BUS.post(new PlayerEvent.ItemCraftedEvent(player, new ItemStack(Items.STONE_PICKAXE), new SimpleContainer(9)));
        helper.assertValueEqual(castle.count(CastleWing.FORGE, 2), 0, "stone tools don't count for the forge");
        NeoForge.EVENT_BUS.post(new PlayerEvent.ItemCraftedEvent(player, new ItemStack(Items.IRON_PICKAXE), new SimpleContainer(9)));
        helper.assertValueEqual(castle.count(CastleWing.FORGE, 2), 1, "iron ones do");
        player.discard();
        done(helper);
    }

    /** What each restored wing gives: something for everyone anywhere, and something to use at the castle. */
    @GameTest(template = "empty", batch = "castle_perks", timeoutTicks = 400)
    public static void restoredWingsHelpEveryone(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        Castle castle = build(helper, Direction.SOUTH);
        ServerPlayer player = ClaimTests.player(helper);

        // Great Hall: longer meals, hot pots and hearths that are lit again.
        double meal = CookingPerks.buffDurationFactor(player);
        CastleService.setStage(server, CastleWing.HALL, 1);
        helper.assertValueEqual(CookingPerks.buffDurationFactor(player), meal, "no change until it's fitted out");
        CastleService.setStage(server, CastleWing.HALL, 2);
        helper.assertValueEqual(CookingPerks.buffDurationFactor(player), meal * CastlePerks.MEAL_DURATION, "meal buffs last longer");
        BlockPos hearth = castle.world(CastleRooms.HEARTHS.get(0));
        helper.assertTrue(level.getBlockEntity(hearth.above()) instanceof CookingPotBlockEntity pot && pot.heated(), "a hot cooking pot");
        level.setBlockAndUpdate(hearth, level.getBlockState(hearth).setValue(CampfireBlock.LIT, false));
        CastleUpkeep.relight(level, castle);
        helper.assertTrue(level.getBlockState(hearth).getValue(CampfireBlock.LIT), "the hearth is lit again");

        // Chapel: altars, and two blessings at once, the older one making room.
        Blessings.bless(player, Blessing.WARD);
        Blessings.bless(player, Blessing.STONE);
        helper.assertValueEqual(Blessings.all(player), List.of(Blessing.STONE), "one blessing at first");
        CastleService.setStage(server, CastleWing.CHAPEL, 2);
        CastleRooms.ALTARS.forEach((p, blessing) -> helper.assertTrue(
                level.getBlockState(castle.world(p)).getOptionalValue(ShrineBlock.BLESSING).orElse(null) == blessing, "an altar for " + blessing));
        Blessings.bless(player, Blessing.NIGHT);
        helper.assertValueEqual(Blessings.all(player), List.of(Blessing.STONE, Blessing.NIGHT), "two blessings");
        Blessings.bless(player, Blessing.HUNT);
        helper.assertValueEqual(Blessings.all(player), List.of(Blessing.NIGHT, Blessing.HUNT), "the oldest goes");

        // Library: more XP and an enchanting table at full power.
        long before = SkillService.data(player).xp(Skill.FISHING);
        SkillService.grant(player, Skill.FISHING, 100);
        helper.assertValueEqual(SkillService.data(player).xp(Skill.FISHING) - before, 100L, "plain XP");
        CastleService.setStage(server, CastleWing.LIBRARY, 2);
        SkillService.grant(player, Skill.FISHING, 100);
        helper.assertValueEqual(SkillService.data(player).xp(Skill.FISHING) - before, 210L, "10% more XP");
        BlockPos table = castle.world(CastleRooms.ENCHANTING_TABLE);
        long shelves = EnchantingTableBlock.BOOKSHELF_OFFSETS.stream().filter(o -> EnchantingTableBlock.isValidBookShelf(level, table, o)).count();
        helper.assertTrue(level.getBlockState(table).is(Blocks.ENCHANTING_TABLE) && shelves >= 15, shelves + " shelves round the enchanting table");

        // Forge: better gear odds, repairs for coins and an anvil that doesn't wear out.
        helper.assertValueEqual(CastlePerks.gearQuality(server), 1.0, "plain odds");
        CastleService.setStage(server, CastleWing.FORGE, 2);
        helper.assertValueEqual(CastlePerks.gearQuality(server), CastlePerks.GEAR_QUALITY, "better odds");
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.setDamageValue(1001);
        helper.assertValueEqual(MasterAnvilBlock.price(sword), 26, "1 copper for every 40 durability");
        helper.assertFalse(MasterAnvilBlock.repair(player, sword), "can't pay");
        Coins.give(player, 30);
        helper.assertTrue(MasterAnvilBlock.repair(player, sword) && !sword.isDamaged(), "mended");
        helper.assertValueEqual(Coins.total(player), 4, "paid");
        helper.assertFalse(MasterAnvilBlock.repair(player, sword), "nothing left to mend");
        sword.setDamageValue(100);
        BlockPos anvil = castle.world(CastleRooms.MASTER_ANVIL);
        player.teleportTo(anvil.getX() + 0.5, anvil.getY(), anvil.getZ() + 2.5);
        player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        BlockHitResult hit = new BlockHitResult(anvil.getCenter(), Direction.UP, anvil, false);
        player.gameMode.useItemOn(player, level, sword, InteractionHand.MAIN_HAND, hit);
        helper.assertTrue(sword.isDamaged(), "using it only says the price");
        player.setShiftKeyDown(true);
        player.gameMode.useItemOn(player, level, sword, InteractionHand.MAIN_HAND, hit);
        player.setShiftKeyDown(false);
        helper.assertFalse(sword.isDamaged(), "sneaking pays");
        var wear = new AnvilRepairEvent(player, sword, sword, ItemStack.EMPTY);
        NeoForge.EVENT_BUS.post(wear);
        helper.assertValueEqual(wear.getBreakChance(), 0f, "anvils at the castle don't wear out");

        // Candles can't be snuffed out by hand.
        CastleService.setStage(server, CastleWing.CHAPEL, 2);
        BlockPos candle = castle.world(new BlockPos(53, 2, 42));
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.gameMode.useItemOn(player, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, new BlockHitResult(candle.getCenter(), Direction.UP, candle, false));
        helper.assertTrue(level.getBlockState(candle).getValue(net.minecraft.world.level.block.CandleBlock.LIT), "the candles still burn");

        // Treasury: twice the emeralds, and the vault, which is saved and spills when the castle is forgotten.
        int limit = ExchangeBlock.limit(player);
        CastleService.setStage(server, CastleWing.TREASURY, 2);
        helper.assertValueEqual(ExchangeBlock.limit(player), limit * 2, "twice as many emeralds a day");
        helper.assertTrue(level.getBlockState(castle.world(CastleRooms.EXCHANGE)).is(ModBlocks.EXCHANGE.get()), "a coin exchange");
        helper.assertTrue(level.getBlockState(castle.world(CastleRooms.VAULT)).is(ModBlocks.CASTLE_VAULT.get()), "the vault");
        castle.vault().setItem(53, new ItemStack(Items.NETHER_STAR, 3));
        helper.assertTrue(castle.isDirty(), "the vault is saved when it changes");
        helper.assertValueEqual(load(castle, helper).vault().getItem(53).getCount(), 3, "what's in the vault is saved");
        BlockPos door = castle.world(CastleRooms.VAULT);
        player.discard();
        CastleService.setStage(server, CastleWing.GATEHOUSE, 0);
        CastleService.forget(server);
        var dropped = level.getEntitiesOfClass(ItemEntity.class, new AABB(door).inflate(4), e -> e.getItem().is(Items.NETHER_STAR));
        helper.assertValueEqual(dropped.stream().mapToInt(e -> e.getItem().getCount()).sum(), 3, "the vault spills out");
        dropped.forEach(ItemEntity::discard);
        helper.assertTrue(castle.vault().isEmpty() && CastlePerks.skillXp(server) == 1.0, "nothing left behind");
        helper.succeed();
    }

    private static ServerPlayer at(ServerPlayer player, BlockPos pos) {
        player.teleportTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        return player;
    }

    private static Castle load(Castle castle, GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        return Castle.load(castle.save(new CompoundTag(), registries), registries);
    }

    /** An artifact set on its own pedestal raises its statue for good; anything else only gets an answer. */
    @GameTest(template = "empty", batch = "castle_artifacts", timeoutTicks = 400)
    public static void artifactsRaiseTheirStatues(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        // Facing east, so statues have to turn with the castle.
        Castle castle = build(helper, Direction.EAST);
        for (Artifact artifact : Artifact.values()) {
            BlockState pedestal = level.getBlockState(castle.world(CastleStatues.spot(artifact)));
            helper.assertTrue(pedestal.is(ModBlocks.ARTIFACT_PEDESTAL.get()) && pedestal.getValue(PedestalBlock.ARTIFACT) == artifact,
                    "a pedestal for " + artifact.id());
            assertStatue(helper, castle, artifact, false);
        }

        ServerPlayer player = ClaimTests.player(helper);
        BlockPos bell = castle.world(CastleStatues.spot(Artifact.DROWNED_BELL));
        BlockPos crown = castle.world(CastleStatues.spot(Artifact.BANDIT_KINGS_CROWN));
        usePedestal(player, crown, new ItemStack(Artifact.DROWNED_BELL.item()));
        helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "artifacts kept at the wrong pedestal");
        helper.assertValueEqual(castle.artifactCount(), 0, "artifacts placed at the wrong pedestal");
        usePedestal(player, bell, player.getMainHandItem());
        helper.assertTrue(player.getMainHandItem().isEmpty(), "the artifact is taken");
        helper.assertTrue(castle.has(Artifact.DROWNED_BELL), "the castle remembers it");
        helper.assertValueEqual(castle.brought(Artifact.DROWNED_BELL).by(), player.getGameProfile().getName(), "who brought it");
        assertStatue(helper, castle, Artifact.DROWNED_BELL, true);
        usePedestal(player, bell, new ItemStack(Artifact.DROWNED_BELL.item()));
        helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "a second bell kept");

        for (Artifact artifact : Artifact.values()) {
            CastleService.setArtifact(server, artifact, "Bob", List.of("Ann", "Cy"));
        }
        // Rebuilding the grounds, as when the last wing is restored, leaves the statues standing.
        for (CastleWing wing : CastleWing.values()) {
            CastleService.setStage(server, wing, wing.stages().size());
        }
        helper.assertTrue(castle.whole(), "the castle is whole");
        for (Artifact artifact : Artifact.values()) {
            assertStatue(helper, castle, artifact, true);
        }

        Castle loaded = Castle.load(castle.save(new CompoundTag(), level.registryAccess()), level.registryAccess());
        for (Artifact artifact : Artifact.values()) {
            helper.assertTrue(castle.brought(artifact).equals(loaded.brought(artifact)), artifact.id() + " is saved");
        }

        CastleService.setArtifact(server, Artifact.HOLLOW_STAR, null, List.of());
        helper.assertFalse(castle.has(Artifact.HOLLOW_STAR), "taken off again");
        assertStatue(helper, castle, Artifact.HOLLOW_STAR, false);
        for (CastleWing wing : CastleWing.values()) {
            CastleService.setStage(server, wing, 0);
        }
        player.discard();
        done(helper);
    }

    /** A castle saved before there were artifacts gets its pedestals once, and nothing else changes. */
    @GameTest(template = "empty", batch = "castle_pedestals", timeoutTicks = 400)
    public static void olderCastlesGetPedestals(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Castle built = build(helper, Direction.NORTH);
        CompoundTag tag = built.save(new CompoundTag(), level.registryAccess());
        tag.remove("pedestals");
        tag.remove("artifacts");
        Castle old = Castle.load(tag, level.registryAccess());
        for (Artifact artifact : Artifact.values()) {
            BlockPos p = CastleStatues.spot(artifact);
            fill(level, old.world(p.offset(-1, 0, -1)), old.world(p.offset(1, 0, 1)), Blocks.AIR.defaultBlockState());
        }
        BlockPos steward = old.world(CastleBuilds.STEWARD);
        CastleService.addPedestals(level, old);
        for (Artifact artifact : Artifact.values()) {
            helper.assertTrue(level.getBlockState(old.world(CastleStatues.spot(artifact))).is(ModBlocks.ARTIFACT_PEDESTAL.get()),
                    "a pedestal for " + artifact.id());
        }
        helper.assertTrue(level.getBlockState(steward).is(ModBlocks.STEWARD_TABLE.get()), "the steward's table is still there");
        level.setBlock(old.world(CastleStatues.spot(Artifact.HOLLOW_STAR)), Blocks.AIR.defaultBlockState(), 2);
        CastleService.addPedestals(level, old);
        helper.assertTrue(level.getBlockState(old.world(CastleStatues.spot(Artifact.HOLLOW_STAR))).isAir(), "only once");
        done(helper);
    }

    private static void usePedestal(ServerPlayer player, BlockPos pos, ItemStack stack) {
        player.teleportTo(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 2.5);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.gameMode.useItemOn(player, player.serverLevel(), stack, InteractionHand.MAIN_HAND,
                new BlockHitResult(pos.getCenter(), Direction.UP, pos, false));
    }

    /** The space over a pedestal holds exactly its statue, or nothing. */
    private static void assertStatue(GameTestHelper helper, Castle castle, Artifact artifact, boolean there) {
        BlockPos spot = CastleStatues.spot(artifact);
        CastleStatues.statue(artifact, there).blocks().forEach((p, state) -> {
            BlockState found = helper.getLevel().getBlockState(castle.world(p));
            helper.assertTrue(found.is(state.getBlock()), artifact.id() + " has " + state + " at " + p.subtract(spot).toShortString() + ", not " + found);
            helper.assertTrue(Math.abs(p.getX() - spot.getX()) <= 1 && Math.abs(p.getZ() - spot.getZ()) <= 1
                    && p.getY() > spot.getY() && p.getY() <= spot.getY() + CastleStatues.HEIGHT, artifact.id() + " keeps to its space");
        });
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
