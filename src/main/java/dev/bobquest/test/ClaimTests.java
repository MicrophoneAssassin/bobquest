package dev.bobquest.test;

import dev.bobquest.Bobquest;
import dev.bobquest.economy.Coins;
import dev.bobquest.town.Nicknames;
import dev.bobquest.town.Town;
import dev.bobquest.town.TownLevel;
import dev.bobquest.town.TownProtection;
import dev.bobquest.town.TownService;
import dev.bobquest.town.TownUpkeep;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Claimed towns. Each test runs in its own batch, so no other test is running while a town's
 * border covers the area, and starts and ends with no towns (the test world is saved between runs).
 */
// Run with: gradlew runGameTestServer
@GameTestHolder(Bobquest.MODID)
@PrefixGameTestTemplate(false)
public class ClaimTests {
    private static final BlockPos SPOT = new BlockPos(2, 1, 2);

    @GameTest(template = "empty", batch = "town_border")
    public static void borderGrowsWithLevel(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        BlockPos c = helper.absolutePos(SPOT);
        Town town = found(helper, player, c);
        Level level = helper.getLevel();
        helper.assertTrue(town.contains(level.dimension(), c.offset(40, 0, 0)), "40 blocks out is inside at level 1");
        helper.assertFalse(town.contains(level.dimension(), c.offset(60, 0, 0)), "60 blocks out is outside at level 1");
        helper.assertTrue(town.contains(level.dimension(), c.offset(0, 50, 30)), "any height counts");
        TownService.setLevel(helper.getLevel().getServer(), town, 2);
        helper.assertTrue(town.contains(level.dimension(), c.offset(60, 0, 0)), "60 blocks out is inside at level 2");
        helper.assertFalse(town.contains(Level.NETHER, c), "other dimensions are outside");
        done(helper);
    }

    @GameTest(template = "empty", batch = "town_apart")
    public static void chartersMustBeFarApart(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        BlockPos c = helper.absolutePos(SPOT);
        found(helper, player, c);
        helper.assertTrue(TownService.found(player, helper.getLevel(), c.offset(150, 0, 0), "Too Close") == null, "150 blocks is too close");
        helper.assertTrue(TownService.found(player, helper.getLevel(), c.offset(TownService.MIN_DISTANCE + 1, 0, 0), "Far Enough") != null,
                "far enough");
        helper.assertValueEqual(TownService.towns(helper.getLevel().getServer()).all().size(), 2, "two towns");
        done(helper);
    }

    @GameTest(template = "empty", batch = "town_deliver")
    public static void deliveringFinishesAProject(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Town town = found(helper, player, helper.absolutePos(SPOT));
        player.getInventory().add(new ItemStack(Items.OAK_LOG, 64));
        player.getInventory().add(new ItemStack(Items.BIRCH_LOG, 6));
        player.getInventory().add(new ItemStack(Items.COBBLESTONE, 64));
        player.getInventory().add(new ItemStack(Items.TORCH, 10));
        Coins.give(player, 20);
        TownService.deliver(player, town);
        helper.assertValueEqual(town.level(), 1, "torches still missing");
        helper.assertValueEqual(town.delivered(0), 64, "logs in");
        helper.assertValueEqual(town.delivered(2), 10, "torches so far");
        helper.assertValueEqual(town.coinsDelivered(), 18, "coins in");
        helper.assertValueEqual(Coins.total(player), 2, "change kept");
        helper.assertValueEqual(player.getInventory().countItem(Items.BIRCH_LOG), 6, "extra logs kept");
        helper.assertValueEqual(TownService.deliver(player, town), 0, "nothing more to give");
        player.getInventory().add(new ItemStack(Items.TORCH, 6));
        TownService.deliver(player, town);
        helper.assertValueEqual(town.level(), 2, "levelled up");
        helper.assertValueEqual(town.delivered(0), 0, "next project starts empty");
        done(helper);
    }

    @GameTest(template = "empty", batch = "town_grief")
    public static void mobsCantWreckTownBlocks(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        found(helper, player, helper.absolutePos(SPOT));
        ServerLevel level = helper.getLevel();
        Zombie zombie = helper.spawn(EntityType.ZOMBIE, SPOT);
        helper.assertFalse(EventHooks.canEntityGrief(level, zombie), "no mob griefing in town");
        helper.assertTrue(EventHooks.canEntityGrief(level, player), "players aren't stopped");

        BlockPos stone = new BlockPos(4, 1, 4);
        helper.setBlock(stone, Blocks.STONE);
        BlockPos at = helper.absolutePos(stone);
        level.explode(null, at.getX() + 0.5, at.getY() + 1.5, at.getZ() + 0.5, 3.0f, Level.ExplosionInteraction.TNT);
        helper.assertBlockPresent(Blocks.STONE, stone);
        zombie.discard();

        TownService.towns(level.getServer()).clear();
        helper.assertTrue(EventHooks.canEntityGrief(level, helper.spawn(EntityType.ZOMBIE, SPOT)), "griefing back outside towns");
        done(helper);
    }

    @GameTest(template = "empty", batch = "town_spawns")
    public static void monstersDontSpawnInTown(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        found(helper, player, helper.absolutePos(SPOT));
        ServerLevel level = helper.getLevel();
        Zombie zombie = EntityType.ZOMBIE.create(level);
        BlockPos at = helper.absolutePos(SPOT);
        zombie.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        helper.assertValueEqual(check(zombie, level, MobSpawnType.NATURAL), MobSpawnEvent.PositionCheck.Result.FAIL, "natural spawn");
        helper.assertValueEqual(check(zombie, level, MobSpawnType.SPAWNER), MobSpawnEvent.PositionCheck.Result.DEFAULT, "spawners still work");
        var cow = EntityType.COW.create(level);
        cow.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        helper.assertValueEqual(check(cow, level, MobSpawnType.NATURAL), MobSpawnEvent.PositionCheck.Result.DEFAULT, "animals still spawn");
        TownService.towns(level.getServer()).clear();
        helper.assertValueEqual(check(zombie, level, MobSpawnType.NATURAL), MobSpawnEvent.PositionCheck.Result.DEFAULT, "outside towns");
        done(helper);
    }

    private static MobSpawnEvent.PositionCheck.Result check(net.minecraft.world.entity.Mob mob, ServerLevel level, MobSpawnType type) {
        return NeoForge.EVENT_BUS.post(new MobSpawnEvent.PositionCheck(mob, level, type, null)).getResult();
    }

    @GameTest(template = "empty", batch = "town_fire")
    public static void fireGoesOutInTown(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        found(helper, player, helper.absolutePos(SPOT));
        helper.setBlock(new BlockPos(4, 1, 4), Blocks.OAK_PLANKS);
        helper.setBlock(new BlockPos(5, 1, 4), Blocks.NETHERRACK);
        helper.assertTrue(TownProtection.fireGoesOut(helper.getLevel(), helper.absolutePos(new BlockPos(4, 2, 4))), "fire on planks goes out");
        helper.assertFalse(TownProtection.fireGoesOut(helper.getLevel(), helper.absolutePos(new BlockPos(5, 2, 4))), "netherrack keeps burning");
        done(helper);
    }

    @GameTest(template = "empty", batch = "town_golems")
    public static void levelThreeTownsGetGolems(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Town town = found(helper, player, helper.absolutePos(SPOT));
        var server = helper.getLevel().getServer();
        helper.assertTrue(TownUpkeep.keepGolems(server, town) == null, "no golems at level 1");
        TownService.setLevel(server, town, TownLevel.GOLEMS);
        IronGolem golem = TownUpkeep.keepGolems(server, town);
        helper.assertTrue(golem != null, "a golem came");
        helper.assertTrue(golem.isPlayerCreated(), "it never turns on players");
        helper.assertTrue(TownUpkeep.keepGolems(server, town) == null, "the next one waits");
        var wolf = CompanionTests.wolf(helper, player);
        helper.assertTrue(dev.bobquest.party.Companions.spares(wolf, golem), "companions leave it alone");
        wolf.discard();
        golem.discard();
        done(helper);
    }

    @GameTest(template = "empty", batch = "town_nick")
    public static void nicknamesShowInsideTheTown(GameTestHelper helper) {
        ServerPlayer founder = player(helper);
        ServerPlayer other = player(helper);
        Town town = found(helper, founder, founder.blockPosition());
        String name = other.getGameProfile().getName();
        helper.assertFalse(TownService.setNickname(other, town, other.getUUID(), name, "Self Made"), "only the founder gives nicknames");
        helper.assertTrue(TownService.setNickname(founder, town, other.getUUID(), name, "the §cBrave"), "founder can");
        helper.assertValueEqual(town.nickname(other.getUUID()), "the cBrave", "formatting codes are stripped");
        helper.assertValueEqual(other.getDisplayName().getString(), "the cBrave", "shown in town");
        helper.assertValueEqual(Nicknames.SERVER.get(other.getUUID()), "the cBrave", "tracked");
        TownService.setNickname(founder, town, other.getUUID(), name, "");
        helper.assertValueEqual(other.getDisplayName().getString(), name, "taken away");
        done(helper);
    }

    @GameTest(template = "empty", batch = "town_manage")
    public static void onlyTheFounderRenamesButAnyoneHelps(GameTestHelper helper) {
        ServerPlayer founder = player(helper);
        ServerPlayer other = player(helper);
        Town town = found(helper, founder, helper.absolutePos(SPOT));
        helper.assertFalse(TownService.rename(other, town, "Mine Now"), "others can't rename");
        helper.assertTrue(TownService.rename(founder, town, "  New   Haven "), "founder can");
        helper.assertValueEqual(town.name(), "New Haven", "name cleaned up");
        other.getInventory().add(new ItemStack(Items.COBBLESTONE, 5));
        helper.assertValueEqual(TownService.deliver(other, town), 5, "anyone can deliver");
        done(helper);
    }

    @GameTest(template = "empty", batch = "town_commands")
    public static void commandsRaiseTowns(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        BlockPos c = helper.absolutePos(SPOT);
        Town town = found(helper, player, c);
        player.moveTo(c.getX() + 0.5, c.getY(), c.getZ() + 0.5);
        var server = helper.getLevel().getServer();
        var operator = player.createCommandSourceStack().withPermission(2);
        server.getCommands().performPrefixedCommand(player.createCommandSourceStack().withPermission(0), "bobquest townupgrade");
        helper.assertValueEqual(town.level(), 1, "level after a player without permission tries");
        server.getCommands().performPrefixedCommand(operator, "bobquest townupgrade");
        helper.assertValueEqual(town.level(), 2, "level after upgrading the town stood in");
        var console = server.createCommandSourceStack();
        server.getCommands().performPrefixedCommand(console, "bobquest townupgrade testville");
        helper.assertValueEqual(town.level(), 3, "level after upgrading by name");
        server.getCommands().performPrefixedCommand(console, "bobquest townupgrade all");
        helper.assertValueEqual(town.level(), 4, "level after upgrading every town");
        server.getCommands().performPrefixedCommand(console, "bobquest townlevel 5 Testville");
        server.getCommands().performPrefixedCommand(console, "bobquest townupgrade all");
        helper.assertValueEqual(town.level(), 5, "level stays at the top");
        done(helper);
    }

    // ---- Helpers ----

    static ServerPlayer player(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.join(helper);
        player.setGameMode(GameType.SURVIVAL);
        return player;
    }

    /** Clears every town, then founds one with its charter at {@code pos}. */
    static Town found(GameTestHelper helper, ServerPlayer founder, BlockPos pos) {
        TownService.towns(helper.getLevel().getServer()).clear();
        Town town = TownService.found(founder, helper.getLevel(), pos, "Testville");
        helper.assertTrue(town != null, "town founded");
        return town;
    }

    static void done(GameTestHelper helper) {
        TownService.towns(helper.getLevel().getServer()).clear();
        TownUpkeep.refreshNicknames(helper.getLevel().getServer());
        helper.succeed();
    }
}
