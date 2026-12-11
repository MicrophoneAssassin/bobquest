package dev.bobquest.test;

import dev.bobquest.Bobquest;
import dev.bobquest.Config;
import dev.bobquest.perk.EnchantingPerks;
import dev.bobquest.perk.PerkList;
import dev.bobquest.perk.SmithingPerks;
import dev.bobquest.perk.SmithingPerks.Quality;
import dev.bobquest.skill.Skill;
import dev.bobquest.skill.SkillData;
import dev.bobquest.skill.SkillService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.GrindstoneEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

// Run with: gradlew runGameTestServer
@GameTestHolder(Bobquest.MODID)
@PrefixGameTestTemplate(false)
public class CraftingSkillTests {
    private static final BlockPos SPOT = new BlockPos(1, 1, 1);

    // ---- Smithing ----

    @GameTest(template = "empty")
    public static void craftingGearGivesXpAndBonuses(GameTestHelper helper) {
        ServerPlayer player = perkPlayer(helper, PerkList.SMITHING_WEAPONSMITH, PerkList.SMITHING_REINFORCED);
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        ItemStack crafted = sword.copy(); // Inventory.add empties the stack it's given
        player.getInventory().add(sword);
        NeoForge.EVENT_BUS.post(new PlayerEvent.ItemCraftedEvent(player, crafted, new SimpleContainer(9)));
        helper.assertValueEqual(SkillService.data(player).xp(Skill.SMITHING), scaled(50), "smithing XP");
        helper.succeedWhen(() -> {
            ItemStack made = findSword(player);
            helper.assertTrue(made != null && SmithingPerks.qualityOf(made) == Quality.NONE, "sword should be marked as smithed");
            helper.assertValueEqual(made.getMaxDamage(), (int) Math.round(250 * 1.25), "reinforced durability");
            helper.assertValueEqual(bonus(made, "smith_damage"), 1.0, "weaponsmith damage");
        });
    }

    @GameTest(template = "empty")
    public static void legendaryArmorGetsEverything(GameTestHelper helper) {
        ServerPlayer player = perkPlayer(helper, PerkList.SMITHING_ARMORSMITH);
        ItemStack chest = new ItemStack(Items.IRON_CHESTPLATE);
        SmithingPerks.improve(player, chest, Quality.LEGENDARY);
        helper.assertValueEqual(SmithingPerks.qualityOf(chest), Quality.LEGENDARY, "quality");
        helper.assertValueEqual(bonus(chest, "smith_armor_chest"), 1.0 + 2.0, "armor bonus");
        helper.assertValueEqual(bonus(chest, "smith_toughness_chest"), 1.0, "toughness");
        helper.assertValueEqual(chest.getMaxDamage(), (int) Math.round(240 * 1.5), "durability");
        helper.assertTrue(chest.has(DataComponents.LORE), "quality shows in the tooltip");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void plainCraftsStayPlain(GameTestHelper helper) {
        ServerPlayer player = perkPlayer(helper);
        ItemStack pick = new ItemStack(Items.IRON_PICKAXE);
        SmithingPerks.improve(player, pick, Quality.NONE);
        helper.assertFalse(pick.has(DataComponents.CUSTOM_DATA), "no perks, no changes");
        helper.succeed();
    }

    // ---- Anvils ----

    @GameTest(template = "empty")
    public static void overchargeAndThriftyRepairs(GameTestHelper helper) {
        ServerPlayer player = perkPlayer(helper);
        Holder<Enchantment> sharpness = enchantment(helper, Enchantments.SHARPNESS);
        AnvilMenu anvil = new AnvilMenu(1, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(SPOT)));
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.enchant(sharpness, 5);
        ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
        EnchantmentHelper.updateEnchantments(book, e -> e.set(sharpness, 5));
        anvil.getSlot(0).set(sword);
        anvil.getSlot(1).set(book);
        anvil.createResult();
        helper.assertValueEqual(EnchantmentHelper.getItemEnchantmentLevel(sharpness, anvil.getSlot(2).getItem()), 5, "normal max");
        int plainCost = anvil.getCost();

        SkillData data = SkillService.data(player);
        data.grantPerk(PerkList.ENCHANTING_OVERCHARGE);
        data.grantPerk(PerkList.SMITHING_THRIFTY_REPAIRS);
        anvil.createResult();
        helper.assertValueEqual(EnchantmentHelper.getItemEnchantmentLevel(sharpness, anvil.getSlot(2).getItem()), 6, "overcharged");
        helper.assertTrue(anvil.getCost() < plainCost || plainCost <= 1, "thrifty cost " + anvil.getCost() + " vs " + plainCost);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void tooExpensiveLimits(GameTestHelper helper) {
        ServerPlayer player = perkPlayer(helper);
        helper.assertValueEqual(EnchantingPerks.tooExpensiveAt(player), 40, "vanilla");
        SkillService.data(player).grantPerk(PerkList.ENCHANTING_FRUGAL_ANVIL);
        helper.assertValueEqual(EnchantingPerks.tooExpensiveAt(player), 60, "frugal");
        SkillService.data(player).grantPerk(PerkList.SMITHING_THRIFTY_REPAIRS);
        helper.assertValueEqual(EnchantingPerks.tooExpensiveAt(player), 86, "frugal and thrifty");
        // Building the menus applies every mixin, so a broken injection fails here.
        new SmithingMenu(2, player.getInventory(), ContainerLevelAccess.NULL);
        new EnchantmentMenu(3, player.getInventory(), ContainerLevelAccess.NULL);
        helper.succeed();
    }

    // ---- Enchanting ----

    @GameTest(template = "empty")
    public static void enchantingGivesXpAndThriftyRefunds(GameTestHelper helper) {
        ServerPlayer player = perkPlayer(helper, PerkList.ENCHANTING_THRIFTY_ENCHANTER);
        player.giveExperienceLevels(30);
        helper.setBlock(SPOT, Blocks.ENCHANTING_TABLE); // without a table the menu closes itself
        EnchantmentMenu menu = new EnchantmentMenu(4, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(SPOT)));
        player.containerMenu = menu;
        menu.getSlot(1).set(new ItemStack(Items.LAPIS_LAZULI, 3));
        menu.getSlot(0).set(new ItemStack(Items.IRON_SWORD));
        int cost = menu.costs[0];
        helper.assertTrue(cost > 0, "the table should offer an enchantment");
        helper.assertTrue(menu.clickMenuButton(player, 0), "enchanting should work");
        helper.succeedWhen(() -> {
            helper.assertValueEqual(SkillService.data(player).xp(Skill.ENCHANTING), scaled(cost * 10.0), "enchanting XP");
            // If the test menu closes, its lapis goes back to the inventory, so count both.
            int lapis = menu.getSlot(1).getItem().getCount() + player.getInventory().countItem(Items.LAPIS_LAZULI);
            helper.assertValueEqual(lapis, 3, "one lapis spent, one refunded");
        });
    }

    @GameTest(template = "empty")
    public static void disenchanterDoublesGrindstoneXp(GameTestHelper helper) {
        ServerPlayer player = perkPlayer(helper, PerkList.ENCHANTING_DISENCHANTER);
        GrindstoneEvent.OnTakeItem event = new GrindstoneEvent.OnTakeItem(ContainerLevelAccess.NULL, player,
                new ItemStack(Items.IRON_SWORD), ItemStack.EMPTY, 10);
        NeoForge.EVENT_BUS.post(event);
        helper.assertValueEqual(event.getXp(), 20, "grindstone XP");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void bookwormRaisesBookLevels(GameTestHelper helper) {
        Holder<Enchantment> sharpness = enchantment(helper, Enchantments.SHARPNESS);
        ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
        EnchantmentHelper.updateEnchantments(book, e -> e.set(sharpness, 2));
        EnchantingPerks.upgradeBook(book);
        helper.assertValueEqual(EnchantmentHelper.getEnchantmentsForCrafting(book).getLevel(sharpness), 3, "upgraded");
        EnchantmentHelper.updateEnchantments(book, e -> e.set(sharpness, 5));
        EnchantingPerks.upgradeBook(book);
        helper.assertValueEqual(EnchantmentHelper.getEnchantmentsForCrafting(book).getLevel(sharpness), 5, "capped at max");
        helper.succeed();
    }

    // ---- Helpers ----

    private static ServerPlayer perkPlayer(GameTestHelper helper, String... perks) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        SkillData data = SkillService.data(player);
        data.reset();
        for (String perk : perks) {
            data.grantPerk(perk);
        }
        return player;
    }

    private static ItemStack findSword(ServerPlayer player) {
        for (ItemStack stack : player.getInventory().items) {
            if (stack.is(Items.IRON_SWORD)) {
                return stack;
            }
        }
        return null;
    }

    private static Holder<Enchantment> enchantment(GameTestHelper helper, ResourceKey<Enchantment> key) {
        return helper.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(key);
    }

    /** The amount of one of our smithing modifiers on an item, or 0. */
    private static double bonus(ItemStack stack, String id) {
        ItemAttributeModifiers modifiers = stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        for (ItemAttributeModifiers.Entry entry : modifiers.modifiers()) {
            if (entry.modifier().id().equals(Bobquest.id(id))) {
                return entry.modifier().amount();
            }
        }
        return 0.0;
    }

    private static long scaled(double baseXp) {
        return Math.round(baseXp * Config.SKILL_XP_MULTIPLIER.get());
    }
}
