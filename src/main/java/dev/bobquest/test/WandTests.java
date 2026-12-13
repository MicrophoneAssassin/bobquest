package dev.bobquest.test;

import java.util.List;

import dev.bobquest.Bobquest;
import dev.bobquest.Config;
import dev.bobquest.command.TestingCommand;
import dev.bobquest.gear.FoundGear;
import dev.bobquest.gear.GearBonus;
import dev.bobquest.magic.WandItem;
import dev.bobquest.magic.Wands;
import dev.bobquest.perk.PerkList;
import dev.bobquest.perk.PerkSupport;
import dev.bobquest.perk.SmithingPerks;
import dev.bobquest.perk.SmithingPerks.Quality;
import dev.bobquest.skill.Skill;
import dev.bobquest.skill.SkillService;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import io.redspace.ironsspellbooks.api.util.Utils;
import io.redspace.ironsspellbooks.entity.spells.AbstractMagicProjectile;
import io.redspace.ironsspellbooks.registries.ComponentRegistry;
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

/** Wands: what they cast, what it costs, and where they come from. */
@GameTestHolder(Bobquest.MODID)
@PrefixGameTestTemplate(false)
public class WandTests {
    /** New players can't be hurt for 60 ticks. */
    private static final int VULNERABLE = 61;

    // ---- Casting ----

    @GameTest(template = "empty")
    public static void healingWandHealsForManaAndMendingXp(GameTestHelper helper) {
        ServerPlayer player = mage(helper);
        ItemStack wand = hold(player, "healing_wand");
        player.getFoodData().setFoodLevel(10); // no healing by itself
        player.setHealth(5);
        helper.assertTrue(use(player, InteractionHand.MAIN_HAND), "cast with no spellbook");
        helper.runAfterDelay(3, () -> {
            near(helper, player.getHealth(), 5 + 5 * 0.8, "health after the weaker Heal");
            float mana = MagicData.getPlayerMagicData(player).getMana();
            helper.assertTrue(mana >= 70 && mana < 75, "30 mana spent, left: " + mana);
            helper.assertValueEqual(wand.getDamageValue(), 1, "wear");
            helper.assertValueEqual(SkillService.data(player).xp(Skill.MENDING), Math.round(4 * 9 * Config.SKILL_XP_MULTIPLIER.get()), "Mending XP");
            near(helper, player.getAttributeValue(AttributeRegistry.SPELL_POWER), 1, "spell power after the cast");
            helper.assertTrue(player.getCooldowns().isOnCooldown(wand.getItem()), "the wand shows the cooldown");
            helper.assertFalse(use(player, InteractionHand.MAIN_HAND), "cast again while cooling down");
            helper.succeed();
        });
    }

    /** Iron's staffs cast what is picked on the spell wheel, here Firebolt, the first spell of the book. */
    @GameTest(template = "empty")
    public static void wandsCastTheirOwnSpellInEitherHand(GameTestHelper helper) {
        ServerPlayer player = mage(helper);
        TestingCommand.giveKit(player, "mage");
        for (InteractionHand hand : InteractionHand.values()) {
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
            player.setItemInHand(hand, wand("ice_wand"));
            helper.assertTrue(use(player, hand), "cast from the " + hand);
            MagicData magic = MagicData.getPlayerMagicData(player);
            helper.assertValueEqual(magic.getCastingSpellId(), "irons_spellbooks:icicle", "spell from the " + hand);
            finish(player, spell("ice_wand"));
            magic.getPlayerCooldowns().clearCooldowns();
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void wandsNeedMana(GameTestHelper helper) {
        ServerPlayer player = mage(helper);
        ItemStack wand = hold(player, "fire_wand");
        MagicData.getPlayerMagicData(player).setMana(5);
        helper.assertFalse(use(player, InteractionHand.MAIN_HAND), "cast with too little mana");
        helper.assertValueEqual(wand.getDamageValue(), 0, "wear without a cast");
        helper.succeed();
    }

    @GameTest(template = "empty_large")
    public static void qualityMakesWandsStronger(GameTestHelper helper) {
        ServerPlayer player = mage(helper);
        stand(helper, player, 2.5, 1.5);
        for (Quality quality : Quality.values()) {
            ItemStack wand = hold(player, "fire_wand");
            SmithingPerks.applyQuality(wand, quality);
            near(helper, shoot(helper, player), 6 * List.of(0.8, 0.9, 1.0, 1.1).get(quality.ordinal()), quality + " Firebolt damage");
        }
        // A book's spells are as strong as ever with a wand in hand.
        helper.runAfterDelay(2, () -> {
            AbstractSpell spell = spell("fire_wand");
            ItemStack wand = hold(player, "fire_wand");
            spell.attemptInitiateCast(ItemStack.EMPTY, 1, player.level(), player, CastSource.SPELLBOOK, true, "spellbook");
            near(helper, finishShot(helper, player), 6, "Firebolt damage from a book");
            helper.assertValueEqual(wand.getDamageValue(), 0, "wear from a book's spell");
            helper.succeed();
        });
    }

    @GameTest(template = "empty_large")
    public static void thriftAndQuickeningMakeCastingCheaper(GameTestHelper helper) {
        ServerPlayer player = mage(helper);
        stand(helper, player, 2.5, 1.5);
        MagicData magic = MagicData.getPlayerMagicData(player);
        FoundGear.makeSuperior(hold(player, "fire_wand"), GearBonus.THRIFT);
        castNow(player, "fire_wand");
        near(helper, magic.getMana(), 100 - 8, "mana after a thrifty Firebolt");
        helper.assertValueEqual(cooldown(magic), 20, "normal cooldown");
        magic.getPlayerCooldowns().clearCooldowns();
        magic.setMana(100);
        FoundGear.makeSuperior(hold(player, "fire_wand"), GearBonus.QUICKENING);
        castNow(player, "fire_wand");
        near(helper, magic.getMana(), 100 - 10, "mana after a quick Firebolt");
        helper.assertValueEqual(cooldown(magic), 15, "quickened cooldown");
        helper.succeed();
    }

    @GameTest(template = "empty_large")
    public static void wandsWearOutAndCanBeMended(GameTestHelper helper) {
        ServerPlayer player = mage(helper);
        stand(helper, player, 2.5, 1.5);
        ItemStack wand = hold(player, "fire_wand");
        helper.assertTrue(wand.getItem().isValidRepairItem(wand, new ItemStack(ItemRegistry.ARCANE_ESSENCE.get())), "Arcane Essence mends it");
        wand.setDamageValue(WandItem.USES - 1);
        near(helper, shoot(helper, player), 4.8, "damage of its last cast");
        helper.assertTrue(player.getMainHandItem().isEmpty(), "worn out");
        helper.succeed();
    }

    /** Wands are no staffs, and nobody can take out or swap the spell. */
    @GameTest(template = "empty")
    public static void wandsKeepTheirSpell(GameTestHelper helper) {
        for (String id : Wands.ALL.keySet()) {
            ItemStack wand = wand(id);
            helper.assertFalse(wand.has(ComponentRegistry.CASTING_IMPLEMENT), id + " is a staff");
            helper.assertFalse(ISpellContainer.isSpellContainer(wand) || Utils.canImbue(wand), id + " can take another spell");
            helper.assertTrue(Utils.handleShriving(wand).isEmpty(), id + " can lose its spell");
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
        hold(caster, "fire_wand");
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
        ServerLevel level = helper.getLevel();
        for (var theme : java.util.Map.of("fire_wand", Items.BLAZE_POWDER, "ice_wand", Items.PACKED_ICE, "healing_wand", Items.GLISTERING_MELON_SLICE).entrySet()) {
            ItemStack no = ItemStack.EMPTY;
            ItemStack gold = new ItemStack(Items.GOLD_INGOT);
            CraftingInput grid = CraftingInput.of(3, 3, List.of(no, gold, new ItemStack(theme.getValue()),
                    no, new ItemStack(ItemRegistry.ARCANE_ESSENCE.get()), gold, new ItemStack(Items.STICK), no, no));
            ItemStack made = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, level)
                    .map(recipe -> recipe.value().assemble(grid, level.registryAccess())).orElse(no);
            helper.assertTrue(made.is(Wands.ALL.get(theme.getKey()).get()), theme.getKey() + " recipe made " + made);
        }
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

    /** A survival player with full mana. Iron's takes isCreative() at its word, so these say no. */
    private static ServerPlayer mage(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.join(helper, false);
        player.setGameMode(GameType.SURVIVAL);
        player.getInventory().clearContent();
        SkillService.data(player).reset();
        MagicData.getPlayerMagicData(player).setMana(100);
        return player;
    }

    private static ItemStack wand(String id) {
        return new ItemStack(Wands.ALL.get(id).get());
    }

    private static AbstractSpell spell(String id) {
        return Wands.ALL.get(id).get().spell();
    }

    private static ItemStack hold(ServerPlayer player, String id) {
        player.setItemInHand(InteractionHand.MAIN_HAND, wand(id));
        return player.getMainHandItem();
    }

    /** Right-clicks. Returns whether that started a cast, which Iron's finishes in its own tick. */
    private static boolean use(ServerPlayer player, InteractionHand hand) {
        return player.getItemInHand(hand).use(player.level(), player, hand).getResult().consumesAction();
    }

    /** What Iron's does in the tick after an instant spell is started. */
    private static void finish(ServerPlayer player, AbstractSpell spell) {
        MagicData magic = MagicData.getPlayerMagicData(player);
        spell.castSpell(player.level(), 1, player, magic.getCastSource(), true);
        spell.onServerCastComplete(player.level(), 1, player, magic, false);
    }

    private static void castNow(ServerPlayer player, String id) {
        if (!use(player, InteractionHand.MAIN_HAND)) {
            throw new IllegalStateException(id + " didn't cast");
        }
        finish(player, spell(id));
    }

    /** Casts Firebolt without waiting for the last one's cooldown. */
    private static void castAgain(ServerPlayer player) {
        MagicData.getPlayerMagicData(player).getPlayerCooldowns().clearCooldowns();
        castNow(player, "fire_wand");
    }

    /** Casts Firebolt from the held wand and returns the bolt's damage. */
    private static float shoot(GameTestHelper helper, ServerPlayer player) {
        helper.assertTrue(use(player, InteractionHand.MAIN_HAND), "cast");
        return finishShot(helper, player);
    }

    private static float finishShot(GameTestHelper helper, ServerPlayer player) {
        finish(player, spell("fire_wand"));
        AbstractMagicProjectile bolt = helper.getLevel().getEntitiesOfClass(AbstractMagicProjectile.class,
                player.getBoundingBox().inflate(3), e -> e.getOwner() == player).getFirst();
        float damage = bolt.getDamage();
        bolt.discard();
        MagicData.getPlayerMagicData(player).getPlayerCooldowns().clearCooldowns();
        MagicData.getPlayerMagicData(player).setMana(100);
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
