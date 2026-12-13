package dev.bobquest.test;

import java.util.List;

import dev.bobquest.Bobquest;
import dev.bobquest.Config;
import dev.bobquest.command.TestingCommand;
import dev.bobquest.gear.FoundGear;
import dev.bobquest.gear.GearBonus;
import dev.bobquest.magic.Focuses;
import dev.bobquest.magic.WandItem;
import dev.bobquest.magic.Wands;
import dev.bobquest.perk.PerkList;
import dev.bobquest.perk.PerkSupport;
import dev.bobquest.perk.SmithingPerks;
import dev.bobquest.perk.SmithingPerks.Quality;
import dev.bobquest.skill.Skill;
import dev.bobquest.skill.SkillService;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.util.Utils;
import io.redspace.ironsspellbooks.compat.Curios;
import io.redspace.ironsspellbooks.entity.spells.AbstractMagicProjectile;
import io.redspace.ironsspellbooks.gui.overlays.SpellSelection;
import io.redspace.ironsspellbooks.registries.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Wands and staffs: what they cast, what it costs, and where they come from. */
@GameTestHolder(Bobquest.MODID)
@PrefixGameTestTemplate(false)
public class WandTests {
    /** New players can't be hurt for 60 ticks. */
    private static final int VULNERABLE = 61;
    /** Where the starting spellbook's spells are. */
    private static final int FIREBOLT = 0;
    private static final int ICICLE = 1;
    private static final int HEAL = 2;

    // ---- Casting ----

    @GameTest(template = "empty")
    public static void healingWandHealsForManaAndMendingXp(GameTestHelper helper) {
        ServerPlayer player = mage(helper);
        ItemStack wand = hold(player, wand("healing_wand"));
        pick(player, HEAL);
        player.getFoodData().setFoodLevel(10); // no healing by itself
        player.setHealth(5);
        helper.assertTrue(use(player), "cast");
        helper.runAfterDelay(3, () -> {
            near(helper, player.getHealth(), 5 + 5 * 1.2, "health after the stronger Heal");
            float mana = MagicData.getPlayerMagicData(player).getMana();
            helper.assertTrue(mana >= 70 && mana < 75, "30 mana spent, left: " + mana);
            helper.assertValueEqual(wand.getDamageValue(), 1, "wear");
            helper.assertValueEqual(SkillService.data(player).xp(Skill.MENDING), Math.round(6 * 9 * Config.SKILL_XP_MULTIPLIER.get()), "Mending XP");
            helper.assertFalse(use(player), "cast again while cooling down");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void wandsOnlyCastTheirElement(GameTestHelper helper) {
        ServerPlayer player = mage(helper);
        hold(player, wand("ice_wand"));
        pick(player, FIREBOLT);
        helper.assertFalse(use(player), "an Ice Wand cast Firebolt");
        pick(player, ICICLE);
        helper.assertTrue(use(player), "an Ice Wand casts Icicle");
        helper.assertValueEqual(MagicData.getPlayerMagicData(player).getCastingSpellId(), "irons_spellbooks:icicle", "spell");

        ServerPlayer bookless = mage(helper);
        Utils.setPlayerSpellbookStack(bookless, ItemStack.EMPTY);
        hold(bookless, wand("fire_wand"));
        helper.assertFalse(use(bookless), "cast without a spellbook");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void wandsNeedMana(GameTestHelper helper) {
        ServerPlayer player = mage(helper);
        ItemStack wand = hold(player, wand("fire_wand"));
        MagicData.getPlayerMagicData(player).setMana(5);
        helper.assertFalse(use(player), "cast with too little mana");
        helper.assertValueEqual(wand.getDamageValue(), 0, "wear without a cast");
        helper.succeed();
    }

    /** The whole idea: book, then wand, then staff. Firebolt does 6 from a book. */
    @GameTest(template = "empty_large")
    public static void bookThenWandThenStaff(GameTestHelper helper) {
        ServerPlayer player = mage(helper);
        stand(helper, player, 2.5, 1.5);
        near(helper, shootFromBook(helper, player), 6, "from the book");
        ItemStack ice = hold(player, wand("ice_wand"));
        near(helper, shootFromBook(helper, player), 6, "with a wand of another element");
        helper.assertValueEqual(ice.getDamageValue(), 0, "its wear");
        for (Quality quality : Quality.values()) {
            ItemStack wand = wand("fire_wand");
            SmithingPerks.applyQuality(wand, quality);
            hold(player, wand);
            near(helper, shoot(helper, player), 6 * (1.2 + 0.05 * quality.ordinal()), "from a wand, " + quality);
            ItemStack staff = new ItemStack(ItemRegistry.GRAYBEARD_STAFF.get());
            SmithingPerks.applyQuality(staff, quality);
            hold(player, staff);
            near(helper, shootFromBook(helper, player), 6 * (1.4 + 0.05 * quality.ordinal()), "with a staff, " + quality);
        }
        hold(player, new ItemStack(ItemRegistry.PYRIUM_STAFF.get()));
        near(helper, shootFromBook(helper, player), 6 * 1.4 * 1.15, "with a staff of fire");
        hold(player, ItemStack.EMPTY);
        near(helper, shootFromBook(helper, player), 6, "from the book again");
        helper.succeed();
    }

    /** The cast key with a wand in hand is as good as a right-click, so it wears the wand too. */
    @GameTest(template = "empty_large")
    public static void everyCastWearsTheWandOrStaff(GameTestHelper helper) {
        ServerPlayer player = mage(helper);
        stand(helper, player, 2.5, 1.5);
        for (ItemStack stack : List.of(wand("fire_wand"), new ItemStack(ItemRegistry.GRAYBEARD_STAFF.get()))) {
            ItemStack held = hold(player, stack);
            near(helper, shootFromBook(helper, player), 6 * (Wands.isWand(held) ? 1.2 : 1.4), "damage with " + held);
            helper.assertValueEqual(held.getDamageValue(), 1, "wear of " + held);
        }
        helper.assertFalse(Utils.getPlayerSpellbookStack(player).isDamageableItem(), "spellbooks wear out");
        helper.succeed();
    }

    /** Continuous spells take effect every half second, but count as one cast. */
    @GameTest(template = "empty_large", timeoutTicks = 200)
    public static void continuousSpellsWearOnce(GameTestHelper helper) {
        ServerPlayer player = mage(helper);
        stand(helper, player, 2.5, 1.5);
        ItemStack wand = hold(player, wand("fire_wand"));
        AbstractSpell breath = SpellRegistry.FIRE_BREATH_SPELL.get();
        helper.assertTrue(breath.attemptInitiateCast(ItemStack.EMPTY, 1, player.level(), player, CastSource.SPELLBOOK, true, "spellbook"), "cast");
        helper.runAfterDelay(35, () -> {
            helper.assertTrue(MagicData.getPlayerMagicData(player).isCasting(), "still breathing fire");
            helper.assertValueEqual(wand.getDamageValue(), 0, "wear halfway");
            Utils.serverSideCancelCast(player);
            helper.assertValueEqual(wand.getDamageValue(), 1, "wear after it stops");
            helper.succeed();
        });
    }

    @GameTest(template = "empty_large")
    public static void thriftAndQuickeningMakeCastingCheaper(GameTestHelper helper) {
        ServerPlayer player = mage(helper);
        stand(helper, player, 2.5, 1.5);
        MagicData magic = MagicData.getPlayerMagicData(player);
        for (ItemStack plain : List.of(wand("fire_wand"), new ItemStack(ItemRegistry.GRAYBEARD_STAFF.get()))) {
            for (GearBonus bonus : List.of(GearBonus.THRIFT, GearBonus.QUICKENING)) {
                ItemStack stack = plain.copy();
                FoundGear.makeSuperior(stack, bonus);
                hold(player, stack);
                magic.setMana(100);
                magic.getPlayerCooldowns().clearCooldowns();
                castFromBook(player);
                boolean thrift = bonus == GearBonus.THRIFT;
                near(helper, magic.getMana(), 100 - (thrift ? 8 : 10), "mana after Firebolt with " + bonus);
                helper.assertValueEqual(cooldown(magic), thrift ? 20 : 15, "cooldown with " + bonus);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty_large")
    public static void wandsAndStaffsWearOutAndCanBeMended(GameTestHelper helper) {
        ServerPlayer player = mage(helper);
        stand(helper, player, 2.5, 1.5);
        ItemStack essence = new ItemStack(ItemRegistry.ARCANE_ESSENCE.get());
        ItemStack ingot = new ItemStack(ItemRegistry.ARCANE_INGOT.get());
        ItemStack wand = wand("fire_wand");
        ItemStack staff = new ItemStack(ItemRegistry.GRAYBEARD_STAFF.get());
        helper.assertTrue(wand.getItem().isValidRepairItem(wand, essence), "Arcane Essence mends a wand");
        helper.assertTrue(staff.getItem().isValidRepairItem(staff, ingot), "an Arcane Ingot mends a staff");
        helper.assertFalse(staff.getItem().isValidRepairItem(staff, essence), "Arcane Essence mends a staff");
        helper.assertValueEqual(wand.getMaxDamage(), WandItem.USES, "casts of a wand");
        helper.assertValueEqual(staff.getMaxDamage(), Focuses.STAFF_USES, "casts of a plain staff");
        helper.assertValueEqual(new ItemStack(ItemRegistry.ICE_STAFF.get()).getMaxDamage(), Focuses.ELEMENT_STAFF_USES, "casts of an ice staff");
        for (ItemStack stack : List.of(wand, staff)) {
            double power = Wands.isWand(stack) ? 1.2 : 1.4;
            hold(player, stack).setDamageValue(stack.getMaxDamage() - 1);
            near(helper, shootFromBook(helper, player), 6 * power, "damage of the last cast");
            helper.assertTrue(player.getMainHandItem().isEmpty(), "worn out");
        }
        helper.succeed();
    }

    // ---- Who gets hit ----

    /** The test server has PvP off, which would spare strangers too. */
    @BeforeBatch(batch = "wand_spells")
    public static void allowPvp(ServerLevel level) {
        level.getServer().setPvpAllowed(true);
    }

    @AfterBatch(batch = "wand_spells")
    public static void forbidPvp(ServerLevel level) {
        level.getServer().setPvpAllowed(false);
    }

    @GameTest(template = "empty_large", batch = "wand_spells", timeoutTicks = 200)
    public static void wandsTrainSorceryAndSpareTheParty(GameTestHelper helper) {
        ServerPlayer caster = mage(helper);
        ServerPlayer friend = PartyTests.player(helper);
        ServerPlayer stranger = PartyTests.player(helper);
        PartyTests.party(caster, friend);
        hold(caster, wand("fire_wand"));
        helper.runAfterDelay(VULNERABLE, () -> {
            // One at a time in front of the caster, who looks along z.
            stand(helper, caster, 2.5, 1.0);
            stand(helper, friend, 2.5, 3.5);
            stand(helper, stranger, 0.8, 1.0);
            castAgain(caster);
            helper.runAfterDelay(10, () -> {
                helper.assertValueEqual(friend.getHealth(), friend.getMaxHealth(), "a party member's health");
                stand(helper, friend, 0.8, 1.0);
                stand(helper, stranger, 2.5, 3.5);
                castAgain(caster);
            });
            helper.runAfterDelay(20, () -> {
                helper.assertTrue(stranger.getHealth() < stranger.getMaxHealth(), "the stranger is hurt");
                helper.assertValueEqual(SkillService.data(caster).xp(Skill.SORCERY), 0L, "Sorcery XP from players");
                stand(helper, stranger, 0.8, 1.0);
                Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(2, 1, 3));
                castAgain(caster);
                helper.runAfterDelay(10, () -> {
                    helper.assertTrue(zombie.getHealth() < zombie.getMaxHealth(), "the zombie is hurt");
                    helper.assertTrue(SkillService.data(caster).xp(Skill.SORCERY) > 0, "Sorcery XP from the zombie");
                    helper.succeed();
                });
            });
        });
    }

    // ---- Where they come from ----

    @GameTest(template = "empty")
    public static void wandsCanBeCrafted(GameTestHelper helper) {
        for (var theme : java.util.Map.of("fire_wand", Items.BLAZE_POWDER, "ice_wand", Items.PACKED_ICE, "healing_wand", Items.GLISTERING_MELON_SLICE).entrySet()) {
            ItemStack no = ItemStack.EMPTY;
            ItemStack gold = new ItemStack(Items.GOLD_INGOT);
            CraftingInput grid = CraftingInput.of(3, 3, List.of(no, gold, new ItemStack(theme.getValue()),
                    no, new ItemStack(ItemRegistry.ARCANE_ESSENCE.get()), gold, new ItemStack(Items.STICK), no, no));
            ItemStack made = craft(helper, grid);
            helper.assertTrue(made.is(Wands.ALL.get(theme.getKey()).get()), theme.getKey() + " recipe made " + made);
        }
        helper.succeed();
    }

    /** Iron's own recipe made a staff from a shovel and some iron. */
    @GameTest(template = "empty")
    public static void staffsAreMadeFromWands(GameTestHelper helper) {
        ItemStack no = ItemStack.EMPTY;
        ItemStack essence = new ItemStack(ItemRegistry.ARCANE_ESSENCE.get());
        ItemStack ingot = new ItemStack(ItemRegistry.ARCANE_INGOT.get());
        ItemStack planks = new ItemStack(Items.CRIMSON_PLANKS);
        for (String id : Wands.ALL.keySet()) {
            helper.assertTrue(craft(helper, CraftingInput.of(3, 3, List.of(no, essence, ingot, essence, wand(id), essence,
                    new ItemStack(Items.DIAMOND), essence, no))).is(ItemRegistry.GRAYBEARD_STAFF.get()), "a staff from the " + id);
            helper.assertTrue(craft(helper, CraftingInput.of(2, 3, List.of(new ItemStack(Items.AMETHYST_SHARD), planks, planks, wand(id),
                    planks, ingot))).is(ItemRegistry.ARTIFICER_STAFF.get()), "a cane from the " + id);
        }
        helper.assertTrue(craft(helper, CraftingInput.of(1, 3, List.of(essence, new ItemStack(Items.WOODEN_SHOVEL), new ItemStack(Items.IRON_INGOT)))).isEmpty(),
                "the old recipe is gone");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void smithsMakeBetterWands(GameTestHelper helper) {
        ServerPlayer player = PartyTests.player(helper);
        SkillService.data(player).grantPerk(PerkList.SMITHING_MASTERWORK_WEAPONS);
        ItemStack crafted = wand("ice_wand");
        player.getInventory().add(crafted.copy());
        try {
            PerkSupport.forcedRolls = true;
            NeoForge.EVENT_BUS.post(new PlayerEvent.ItemCraftedEvent(player, crafted, new SimpleContainer(9)));
            PerkSupport.endOfTick();
        } finally {
            PerkSupport.forcedRolls = null;
        }
        ItemStack made = player.getInventory().items.stream().filter(Wands::isWand).findFirst().orElse(ItemStack.EMPTY);
        helper.assertValueEqual(SmithingPerks.qualityOf(made), Quality.SUPERIOR, "quality");
        helper.assertTrue(FoundGear.bonusOf(made) == null, "only found wands have a bonus");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void dangerousPlacesHoldWands(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(level.getSharedSpawnPos()))
                .create(LootContextParamSets.CHEST);
        for (String id : List.of("stash_near", "stash_mid", "stash_far", "place_near", "place_mid", "place_far")) {
            LootTable table = level.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, Bobquest.id("chests/" + id)));
            long wands = 0;
            for (int i = 0; i < 300; i++) {
                wands += table.getRandomItems(params).stream().filter(Wands::isWand).count();
            }
            helper.assertTrue(wands > 0 && wands < 150, wands + " wands in 300 of " + id);
        }
        helper.succeed();
    }

    // ---- Helpers ----

    /** A survival player with full mana and the starting spellbook. Iron's takes isCreative() at its word, so these say no. */
    private static ServerPlayer mage(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.join(helper, false);
        player.setGameMode(GameType.SURVIVAL);
        TestingCommand.giveKit(player, "mage");
        player.getInventory().clearContent();
        SkillService.data(player).reset();
        MagicData.getPlayerMagicData(player).setMana(100);
        pick(player, FIREBOLT);
        return player;
    }

    /** Picks a spell of the starting spellbook on the wheel. */
    private static void pick(ServerPlayer player, int index) {
        MagicData.getPlayerMagicData(player).getSyncedData().setSpellSelection(new SpellSelection(Curios.SPELLBOOK_SLOT, index));
    }

    private static ItemStack craft(GameTestHelper helper, CraftingInput grid) {
        ServerLevel level = helper.getLevel();
        return level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, level)
                .map(recipe -> recipe.value().assemble(grid, level.registryAccess())).orElse(ItemStack.EMPTY);
    }

    private static ItemStack wand(String id) {
        return new ItemStack(Wands.ALL.get(id).get());
    }

    private static ItemStack hold(ServerPlayer player, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.doTick(); // its attributes start to count
        return player.getMainHandItem();
    }

    /** Right-clicks. Returns whether that started a cast, which Iron's finishes in its own tick. */
    private static boolean use(ServerPlayer player) {
        return player.getMainHandItem().use(player.level(), player, InteractionHand.MAIN_HAND).getResult().consumesAction();
    }

    /** What Iron's does in the tick after an instant spell is started. */
    private static void finish(ServerPlayer player) {
        AbstractSpell spell = SpellRegistry.FIREBOLT_SPELL.get();
        MagicData magic = MagicData.getPlayerMagicData(player);
        spell.castSpell(player.level(), 1, player, magic.getCastSource(), true);
        spell.onServerCastComplete(player.level(), 1, player, magic, false);
    }

    /** Casts Firebolt with the cast key. */
    private static void castFromBook(ServerPlayer player) {
        if (!Utils.serverSideInitiateCast(player)) {
            throw new IllegalStateException("the book didn't cast");
        }
        finish(player);
    }

    /** Casts Firebolt by right-clicking with the wand, without waiting for the last one's cooldown. */
    private static void castAgain(ServerPlayer player) {
        MagicData.getPlayerMagicData(player).getPlayerCooldowns().clearCooldowns();
        if (!use(player)) {
            throw new IllegalStateException("the wand didn't cast");
        }
        finish(player);
    }

    /** Right-clicks with the held wand and returns the Firebolt's damage. */
    private static float shoot(GameTestHelper helper, ServerPlayer player) {
        castAgain(player);
        return takeBolt(helper, player);
    }

    /** Casts Firebolt with the cast key and returns its damage. */
    private static float shootFromBook(GameTestHelper helper, ServerPlayer player) {
        castFromBook(player);
        return takeBolt(helper, player);
    }

    private static float takeBolt(GameTestHelper helper, ServerPlayer player) {
        AbstractMagicProjectile bolt = helper.getLevel().getEntitiesOfClass(AbstractMagicProjectile.class,
                player.getBoundingBox().inflate(3), e -> e.getOwner() == player).getFirst();
        float damage = bolt.getDamage();
        bolt.discard();
        MagicData.getPlayerMagicData(player).getPlayerCooldowns().clearCooldowns();
        MagicData.getPlayerMagicData(player).setMana(100);
        player.doTick(); // what broke stops counting
        return damage;
    }

    private static int cooldown(MagicData magic) {
        return magic.getPlayerCooldowns().getSpellCooldowns().get("irons_spellbooks:firebolt").getSpellCooldown();
    }

    /** Puts a player somewhere in the test area, looking along z. */
    private static void stand(GameTestHelper helper, ServerPlayer player, double x, double z) {
        Vec3 pos = helper.absoluteVec(new Vec3(x, 1, z));
        Vec3 ahead = helper.absoluteVec(new Vec3(x, 1, z + 1)).subtract(pos);
        player.moveTo(pos.x, pos.y, pos.z, (float) Math.toDegrees(Math.atan2(-ahead.x, ahead.z)), 5);
    }

    private static void near(GameTestHelper helper, double actual, double expected, String what) {
        helper.assertTrue(Math.abs(actual - expected) < 0.02, what + ": expected " + expected + ", got " + actual);
    }
}
