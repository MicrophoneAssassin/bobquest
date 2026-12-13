package dev.bobquest.test;

import dev.bobquest.Bobquest;
import dev.bobquest.command.TestingCommand;
import dev.bobquest.inventory.ContainerSort;
import dev.bobquest.perk.PerkList;
import dev.bobquest.perk.Perks;
import dev.bobquest.skill.SkillData;
import dev.bobquest.skill.SkillService;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import dev.bobquest.artifact.Artifact;
import dev.bobquest.gear.Unique;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

// Run with: gradlew runGameTestServer
@GameTestHolder(Bobquest.MODID)
@PrefixGameTestTemplate(false)
public class InventoryTests {

    @GameTest(template = "empty")
    public static void sortMergesAndOrdersChest(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.join(helper);
        player.setGameMode(GameType.SURVIVAL);
        player.getInventory().clearContent();
        player.getInventory().setItem(0, new ItemStack(Items.DIRT, 5));
        SimpleContainer chest = new SimpleContainer(27);
        chest.setItem(3, new ItemStack(Items.STONE, 40));
        chest.setItem(7, new ItemStack(Items.DIAMOND, 2));
        chest.setItem(12, new ItemStack(Items.STONE, 40));
        chest.setItem(20, new ItemStack(Items.DIAMOND_SWORD));
        chest.setItem(26, new ItemStack(Items.DIAMOND_SWORD));

        ContainerSort.sort(ChestMenu.threeRows(1, player.getInventory(), chest));

        helper.assertTrue(chest.getItem(0).is(Items.STONE) && chest.getItem(0).getCount() == 64, "full stone stack first");
        helper.assertTrue(chest.getItem(1).is(Items.STONE) && chest.getItem(1).getCount() == 16, "stone remainder next");
        helper.assertTrue(chest.getItem(2).is(Items.DIAMOND) && chest.getItem(2).getCount() == 2, "diamonds after stone");
        helper.assertTrue(chest.getItem(3).is(Items.DIAMOND_SWORD) && chest.getItem(4).is(Items.DIAMOND_SWORD),
                "unstackable swords kept apart");
        for (int i = 5; i < 27; i++) {
            helper.assertTrue(chest.getItem(i).isEmpty(), "slot " + i + " empty after sort");
        }
        helper.assertTrue(player.getInventory().getItem(0).is(Items.DIRT) && player.getInventory().getItem(0).getCount() == 5,
                "player inventory untouched");
        helper.succeed();
    }

    // ---- Testing commands ----

    @GameTest(template = "empty")
    public static void bonusPointsAndFreeGrants(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.join(helper);
        SkillData data = SkillService.data(player);
        data.reset();
        data.addBonusPoints(3);
        helper.assertValueEqual(data.perkPointsUnspent(), 3, "bonus points count as unspent");
        helper.assertTrue(TestingCommand.grantFree(player, Perks.byId(PerkList.WOODCUTTING_CLEAN_CUT)), "granted out of order");
        helper.assertTrue(data.hasPerk(PerkList.WOODCUTTING_CLEAN_CUT), "perk unlocked");
        helper.assertValueEqual(data.perkPointsUnspent(), 3, "a free grant costs no points");
        data.addBonusPoints(-10);
        helper.assertValueEqual(data.bonusPoints(), 0, "bonus never goes below zero");
        data.reset();
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void kitsFillTheInventory(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.join(helper);
        player.getInventory().clearContent();
        helper.assertValueEqual(TestingCommand.giveKit(player, "adventurer"), 13, "adventurer stacks");
        helper.assertTrue(player.getInventory().countItem(Items.IRON_SWORD) == 1, "iron sword");
        player.getInventory().clearContent();
        helper.assertTrue(TestingCommand.giveKit(player, "crafter") == 27, "crafter fills a chest exactly");
        helper.assertTrue(player.getInventory().countItem(Items.BREWING_STAND) == 1, "brewing stand");
        player.getInventory().clearContent();
        helper.succeed();
    }

    /** Every box holds what it should, and the whole kit fits in an empty inventory. */
    @GameTest(template = "empty")
    public static void testKitFitsTheInventory(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.join(helper);
        player.getInventory().clearContent();
        TestingCommand.giveKit(player, "test");
        int boxed = 0;
        int boxes = 0;
        for (ItemStack stack : player.getInventory().items) {
            var contents = stack.get(DataComponents.CONTAINER);
            if (contents != null && contents.nonEmptyItems().iterator().hasNext()) {
                boxes++;
                boxed += (int) contents.nonEmptyStream().filter(inside -> Unique.of(inside) != null).count();
            }
        }
        helper.assertValueEqual(boxes, 5, "filled boxes");
        helper.assertValueEqual(boxed, Unique.values().length, "uniques in boxes");
        helper.assertTrue(player.getInventory().getFreeSlot() >= 0, "room to spare");
        player.getInventory().clearContent();
        TestingCommand.giveKit(player, "artifacts");
        for (Artifact artifact : Artifact.values()) {
            helper.assertValueEqual(player.getInventory().countItem(artifact.item()), 1, artifact.id());
        }
        player.getInventory().clearContent();
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void ironKitCommandEquipsEveryone(GameTestHelper helper) {
        ServerPlayer bare = MockPlayers.join(helper);
        ServerPlayer armored = MockPlayers.join(helper);
        bare.getInventory().clearContent();
        armored.getInventory().clearContent();
        armored.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));

        // A tag, so players in other tests running at the same time get nothing
        bare.addTag("iron_kit_test");
        armored.addTag("iron_kit_test");
        var server = helper.getLevel().getServer();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "bobquest kit iron @a[tag=iron_kit_test]");

        for (ServerPlayer player : new ServerPlayer[]{bare, armored}) {
            helper.assertTrue(player.getItemBySlot(EquipmentSlot.CHEST).is(Items.IRON_CHESTPLATE), "chestplate worn");
            helper.assertTrue(player.getItemBySlot(EquipmentSlot.LEGS).is(Items.IRON_LEGGINGS), "leggings worn");
            helper.assertTrue(player.getItemBySlot(EquipmentSlot.FEET).is(Items.IRON_BOOTS), "boots worn");
            helper.assertTrue(player.getOffhandItem().is(Items.SHIELD), "shield in the off hand");
            helper.assertValueEqual(player.getInventory().countItem(Items.IRON_SWORD), 1, "iron swords");
            helper.assertValueEqual(player.getInventory().countItem(Items.IRON_PICKAXE), 1, "iron pickaxes");
            helper.assertValueEqual(player.getInventory().countItem(Items.BOW), 1, "bows");
            helper.assertValueEqual(player.getInventory().countItem(Items.ARROW), 128, "arrows");
            helper.assertValueEqual(player.getInventory().countItem(Items.COOKED_BEEF), 32, "steak");
        }
        helper.assertTrue(bare.getItemBySlot(EquipmentSlot.HEAD).is(Items.IRON_HELMET), "helmet worn");
        helper.assertTrue(armored.getItemBySlot(EquipmentSlot.HEAD).is(Items.DIAMOND_HELMET), "own helmet stays on");
        helper.assertValueEqual(armored.getInventory().countItem(Items.IRON_HELMET), 1, "spare helmet in the inventory");
        bare.getInventory().clearContent();
        armored.getInventory().clearContent();
        helper.succeed();
    }
}
