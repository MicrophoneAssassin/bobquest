package dev.bobquest.test;

import java.util.List;

import dev.bobquest.Bobquest;
import dev.bobquest.Config;
import dev.bobquest.economy.Coin;
import dev.bobquest.economy.Coins;
import dev.bobquest.economy.ExchangeBlock;
import dev.bobquest.perk.PerkSupport;
import dev.bobquest.region.Regions;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

// Run with: gradlew runGameTestServer
@GameTestHolder(Bobquest.MODID)
@PrefixGameTestTemplate(false)
public class EconomyTests {
    private static final BlockPos SPOT = new BlockPos(1, 1, 1);

    // ---- Coins ----

    @GameTest(template = "empty")
    public static void amountsBecomeTheFewestCoins(GameTestHelper helper) {
        List<ItemStack> stacks = Coins.stacksFor(200);
        helper.assertValueEqual(stacks.size(), 3, "three stacks");
        helper.assertTrue(stacks.get(0).is(Coin.GOLD.item()) && stacks.get(0).getCount() == 2, "2 gold");
        helper.assertTrue(stacks.get(1).is(Coin.SILVER.item()) && stacks.get(1).getCount() == 4, "4 silver");
        helper.assertTrue(stacks.get(2).is(Coin.COPPER.item()) && stacks.get(2).getCount() == 2, "2 copper");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void payingMakesChange(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        player.getInventory().add(new ItemStack(Coin.GOLD.item()));
        helper.assertTrue(Coins.take(player, 10), "can pay 10 from a gold coin");
        helper.assertValueEqual(Coins.total(player), 71, "change");
        helper.assertValueEqual(count(player, Coin.GOLD.item()), 0, "gold spent");
        helper.assertValueEqual(count(player, Coin.SILVER.item()), 7, "silver change");
        helper.assertValueEqual(count(player, Coin.COPPER.item()), 8, "copper change");
        helper.assertFalse(Coins.take(player, 72), "can't pay more than they have");
        helper.assertValueEqual(Coins.total(player), 71, "nothing taken");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void coinsCraftUpAndDown(GameTestHelper helper) {
        var recipes = helper.getLevel().getRecipeManager();
        for (String id : new String[] {"silver_coin", "gold_coin", "copper_coin_from_silver_coin", "silver_coin_from_gold_coin", "coin_exchange"}) {
            helper.assertTrue(recipes.byKey(Bobquest.id(id)).isPresent(), "recipe " + id);
        }
        helper.succeed();
    }

    // ---- Where coins come from ----

    @GameTest(template = "empty")
    public static void chestsHoldCoins(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        LootTable table = level.getServer().reloadableRegistries().getLootTable(BuiltInLootTables.SIMPLE_DUNGEON);
        LootParams params = new LootParams.Builder(level)
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(level.getSharedSpawnPos()))
                .create(LootContextParamSets.CHEST);
        int value = table.getRandomItems(params).stream().mapToInt(Coins::value).sum();
        helper.assertTrue(value >= 4 && value <= 16, "4 to 16 copper at spawn, got " + value);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void chestCoinsGrowWithDanger(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos far = level.getSharedSpawnPos().east(1_000_000);
        int danger = Regions.danger(level, far);
        LootTable table = level.getServer().reloadableRegistries().getLootTable(BuiltInLootTables.SIMPLE_DUNGEON);
        LootParams params = new LootParams.Builder(level)
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(far)).create(LootContextParamSets.CHEST);
        int value = table.getRandomItems(params).stream().mapToInt(Coins::value).sum();
        helper.assertValueEqual(danger, Config.DANGER_MAX.get(), "danger far out");
        helper.assertTrue(value >= 4 * danger && value <= 16 * danger, "4 to 16 copper times " + danger + ", got " + value);
        helper.succeed();
    }

    /** Some mods (and the jungle temple) give pots and dispensers a chest's loot table. */
    @GameTest(template = "empty")
    public static void potsAndDispensersHoldNoCoins(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        LootTable table = level.getServer().reloadableRegistries().getLootTable(BuiltInLootTables.SIMPLE_DUNGEON);
        LootParams params = new LootParams.Builder(level)
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(helper.absolutePos(SPOT)))
                .create(LootContextParamSets.CHEST);
        for (Block block : List.of(Blocks.CHEST, Blocks.BARREL, Blocks.DECORATED_POT, Blocks.DISPENSER, Blocks.DROPPER)) {
            helper.setBlock(SPOT, block);
            int value = table.getRandomItems(params).stream().mapToInt(Coins::value).sum();
            boolean chest = block == Blocks.CHEST || block == Blocks.BARREL;
            helper.assertTrue(chest == value > 0, block + " got " + value + " copper");
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void hostileMobsDropCoins(GameTestHelper helper) {
        helper.assertTrue(killZombie(helper, false) > 0, "a killed zombie drops coins");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void spawnerMobsDropNoCoins(GameTestHelper helper) {
        helper.assertValueEqual(killZombie(helper, true), 0, "spawner zombie coins");
        helper.succeed();
    }

    // ---- The exchange ----

    @GameTest(template = "empty")
    public static void sellingEmeraldsIsCappedPerDay(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        int cap = Config.EMERALDS_PER_DAY.get();
        ItemStack emeralds = new ItemStack(Items.EMERALD, cap + 4);
        helper.assertValueEqual(ExchangeBlock.sell(player, emeralds), cap, "sold up to the cap");
        helper.assertValueEqual(emeralds.getCount(), 4, "the rest stay in hand");
        helper.assertValueEqual(Coins.total(player), cap * Config.EMERALD_SELL_COPPER.get(), "paid");
        helper.assertValueEqual(ExchangeBlock.remaining(player), 0, "none left today");
        helper.assertValueEqual(ExchangeBlock.sell(player, emeralds), 0, "refused once capped");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void buyingEmeraldsTakesCoins(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        int price = Config.EMERALD_BUY_COPPER.get();
        Coins.give(player, price * 2 + 3);
        helper.assertValueEqual(ExchangeBlock.buy(player, 64), 2, "as many as affordable");
        helper.assertValueEqual(count(player, Items.EMERALD), 2, "emeralds received");
        helper.assertValueEqual(Coins.total(player), 3, "change left");
        helper.assertValueEqual(ExchangeBlock.buy(player, 1), 0, "too poor for another");
        helper.succeed();
    }

    // ---- Helpers ----

    private static ServerPlayer player(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.join(helper);
        player.setGameMode(GameType.SURVIVAL);
        player.getInventory().clearContent();
        return player;
    }

    private static int count(ServerPlayer player, Item item) {
        return player.getInventory().countItem(item);
    }

    /** Kills a zombie with a forced coin roll and returns the copper value of coins it dropped. */
    static int killZombie(GameTestHelper helper, boolean fromSpawner) {
        ServerPlayer player = player(helper);
        Zombie zombie = helper.spawn(EntityType.ZOMBIE, SPOT);
        if (fromSpawner) {
            zombie.getPersistentData().putBoolean(Bobquest.MODID + ":from_spawner", true);
        }
        PerkSupport.forcedRolls = true;
        try {
            zombie.hurt(player.damageSources().playerAttack(player), 1000.0f);
        } finally {
            PerkSupport.forcedRolls = null;
        }
        helper.assertFalse(zombie.isAlive(), "zombie should die");
        AABB area = new AABB(zombie.blockPosition()).inflate(2);
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, area).stream()
                .filter(item -> item.tickCount == 0)
                .mapToInt(item -> Coins.value(item.getItem()))
                .sum();
    }
}
