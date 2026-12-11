package dev.bobquest.test;

import dev.bobquest.Bobquest;
import dev.bobquest.Config;
import dev.bobquest.cooking.CookingPotBlockEntity;
import dev.bobquest.cooking.Meals;
import dev.bobquest.perk.PerkList;
import dev.bobquest.registry.ModBlocks;
import dev.bobquest.skill.Skill;
import dev.bobquest.skill.SkillData;
import dev.bobquest.skill.SkillService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

// Run with: gradlew runGameTestServer
@GameTestHolder(Bobquest.MODID)
@PrefixGameTestTemplate(false)
public class CookingTests {
    private static final BlockPos HEAT = new BlockPos(1, 1, 1);
    private static final BlockPos POT = HEAT.above();

    // ---- The cooking pot ----

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void potCooksAMealOverHeat(GameTestHelper helper) {
        ServerPlayer player = cook(helper);
        CookingPotBlockEntity pot = pot(helper, true);
        addAll(pot, player, Items.BEEF, Items.POTATO, Items.CARROT);
        helper.succeedWhen(() -> {
            helper.assertTrue(pot.meal().is(meal("hearty_stew")), "hearty stew is ready");
            helper.assertValueEqual(pot.meal().getCount(), 2, "two servings");
            helper.assertTrue(pot.ingredients().isEmpty(), "ingredients used up");
            helper.assertValueEqual(SkillService.data(player).xp(Skill.COOKING), scaled(60 + 100), "cook XP and first-meal bonus");
            helper.assertValueEqual(Meals.data(player).timesCooked(meal("hearty_stew")), 1, "counted");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void potNeedsHeat(GameTestHelper helper) {
        ServerPlayer player = cook(helper);
        CookingPotBlockEntity pot = pot(helper, false);
        addAll(pot, player, Items.BEEF, Items.POTATO, Items.CARROT);
        helper.runAfterDelay(220, () -> {
            helper.assertTrue(pot.meal().isEmpty(), "nothing cooks without heat");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void sousChefCooksTwiceAsFast(GameTestHelper helper) {
        ServerPlayer player = cook(helper, PerkList.COOKING_SOUS_CHEF);
        CookingPotBlockEntity pot = pot(helper, true);
        addAll(pot, player, Items.MUTTON, Items.POTATO, Items.BROWN_MUSHROOM);
        helper.runAfterDelay(110, () -> {
            helper.assertTrue(pot.meal().is(meal("miners_broth")), "ready in half the time");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void potHandsBackIngredientsAndBottles(GameTestHelper helper) {
        ServerPlayer player = cook(helper);
        CookingPotBlockEntity pot = pot(helper, false);
        ItemStack honey = new ItemStack(Items.HONEY_BOTTLE);
        pot.add(player, honey);
        helper.assertTrue(honey.isEmpty(), "the honey went in");
        helper.assertTrue(player.getInventory().contains(new ItemStack(Items.GLASS_BOTTLE)), "the bottle came back");
        helper.assertFalse(pot.accepts(new ItemStack(Items.DIRT)), "dirt is no ingredient");
        player.setShiftKeyDown(true);
        pot.use(player);
        helper.assertTrue(pot.ingredients().isEmpty(), "taken back out");
        helper.assertTrue(player.getInventory().contains(new ItemStack(Items.HONEY_BOTTLE)), "honey returned");
        helper.succeed();
    }

    // ---- Meal buffs ----

    @GameTest(template = "empty")
    public static void oneMealBuffAtATime(GameTestHelper helper) {
        ServerPlayer player = cook(helper);
        Meals.ate(player, new ItemStack(meal("hearty_stew")));
        helper.assertValueEqual(player.getEffect(MobEffects.HEALTH_BOOST).getDuration(), 480 * 20, "8 minute buff");
        Meals.ate(player, new ItemStack(meal("miners_broth")));
        helper.assertTrue(player.hasEffect(MobEffects.DIG_SPEED), "new buff");
        helper.assertFalse(player.hasEffect(MobEffects.HEALTH_BOOST), "old buff replaced");
        Meals.ate(player, new ItemStack(Items.RABBIT_STEW));
        helper.assertTrue(player.hasEffect(MobEffects.MOVEMENT_SPEED), "vanilla stews give buffs too");
        helper.assertFalse(player.hasEffect(MobEffects.DIG_SPEED), "and replace the last one");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void masterChefKeepsTwoBuffs(GameTestHelper helper) {
        ServerPlayer player = cook(helper, PerkList.COOKING_MASTER_CHEF);
        Meals.ate(player, new ItemStack(meal("hearty_stew")));
        Meals.ate(player, new ItemStack(meal("miners_broth")));
        helper.assertTrue(player.hasEffect(MobEffects.HEALTH_BOOST) && player.hasEffect(MobEffects.DIG_SPEED), "two buffs");
        Meals.ate(player, new ItemStack(meal("hunters_ragout")));
        helper.assertFalse(player.hasEffect(MobEffects.HEALTH_BOOST), "the oldest ends");
        helper.assertTrue(player.hasEffect(MobEffects.DIG_SPEED) && player.hasEffect(MobEffects.MOVEMENT_SPEED), "the newest two stay");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void homeCookGourmetAndSignatureDish(GameTestHelper helper) {
        ServerPlayer player = cook(helper, PerkList.COOKING_HOME_COOK, PerkList.COOKING_GOURMET, PerkList.COOKING_SIGNATURE_DISH);
        Meals.ate(player, new ItemStack(meal("miners_broth")));
        MobEffectInstance haste = player.getEffect(MobEffects.DIG_SPEED);
        helper.assertValueEqual(haste.getDuration(), 528 * 20, "10% longer");
        helper.assertValueEqual(haste.getAmplifier(), 1, "one level stronger");
        Meals.data(player).countCooked(meal("hearty_stew"));
        Meals.ate(player, new ItemStack(meal("hearty_stew")));
        helper.assertTrue(player.getEffect(MobEffects.HEALTH_BOOST).isInfiniteDuration(), "the favorite lasts until death");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void feastBuffsPartyMembersNearby(GameTestHelper helper) {
        ServerPlayer host = cook(helper, PerkList.COOKING_FEAST);
        ServerPlayer guest = cook(helper);
        ServerPlayer faraway = cook(helper);
        ServerPlayer stranger = cook(helper);
        PartyTests.party(host, guest, faraway);
        place(helper, host, new Vec3(1.5, 1, 1.5));
        place(helper, guest, new Vec3(4.5, 1, 1.5));
        place(helper, stranger, new Vec3(2.5, 1, 1.5));
        place(helper, faraway, new Vec3(1.5, 1, 30.5));
        Meals.ate(host, new ItemStack(meal("spiced_pork")));
        helper.assertTrue(guest.hasEffect(MobEffects.DAMAGE_BOOST), "a party member 3 blocks away shares the meal");
        helper.assertFalse(faraway.hasEffect(MobEffects.DAMAGE_BOOST), "a party member far away does not");
        helper.assertFalse(stranger.hasEffect(MobEffects.DAMAGE_BOOST), "someone outside the party does not");
        PartyTests.disband(host, guest, faraway);
        helper.succeed();
    }

    // ---- Eating and hunger perks ----

    @GameTest(template = "empty")
    public static void preserverFillsYouUpMore(GameTestHelper helper) {
        ServerPlayer player = cook(helper, PerkList.COOKING_PRESERVER);
        player.getFoodData().setFoodLevel(0);
        ItemStack steak = new ItemStack(Items.COOKED_BEEF);
        player.getFoodData().eat(steak.get(DataComponents.FOOD));
        NeoForge.EVENT_BUS.post(new LivingEntityUseItemEvent.Finish(player, steak, 0, ItemStack.EMPTY));
        helper.assertValueEqual(player.getFoodData().getFoodLevel(), 8 + 2, "20% more food");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void ironStomachBlocksFoodPoisoning(GameTestHelper helper) {
        ServerPlayer tough = cook(helper, PerkList.COOKING_IRON_STOMACH);
        ServerPlayer normal = cook(helper);
        for (ServerPlayer player : new ServerPlayer[] {tough, normal}) {
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.ROTTEN_FLESH));
            player.startUsingItem(InteractionHand.MAIN_HAND);
            player.addEffect(new MobEffectInstance(MobEffects.HUNGER, 600));
            player.stopUsingItem();
        }
        helper.assertFalse(tough.hasEffect(MobEffects.HUNGER), "iron stomach");
        helper.assertTrue(normal.hasEffect(MobEffects.HUNGER), "without the perk");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void trailRationsSlowHunger(GameTestHelper helper) {
        ServerPlayer player = cook(helper, PerkList.COOKING_TRAIL_RATIONS);
        player.getFoodData().setExhaustion(0);
        NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(player));
        player.getFoodData().addExhaustion(1.0f);
        NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(player));
        helper.assertValueEqual(player.getFoodData().getExhaustionLevel(), 0.85f, "15% less exhaustion");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void smeltingFoodGivesCookingXp(GameTestHelper helper) {
        ServerPlayer player = cook(helper);
        NeoForge.EVENT_BUS.post(new PlayerEvent.ItemSmeltedEvent(player, new ItemStack(Items.COOKED_BEEF, 4)));
        helper.assertValueEqual(SkillService.data(player).xp(Skill.COOKING), scaled(4 * 5), "5 XP a piece");
        helper.succeed();
    }

    // ---- Helpers ----

    private static ServerPlayer cook(GameTestHelper helper, String... perks) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        SkillData data = SkillService.data(player);
        data.reset();
        Meals.data(player).reset();
        for (String perk : perks) {
            data.grantPerk(perk);
        }
        return player;
    }

    private static CookingPotBlockEntity pot(GameTestHelper helper, boolean heated) {
        helper.setBlock(HEAT, heated ? Blocks.MAGMA_BLOCK : Blocks.STONE);
        helper.setBlock(POT, ModBlocks.COOKING_POT.get());
        return (CookingPotBlockEntity) helper.getBlockEntity(POT);
    }

    private static void addAll(CookingPotBlockEntity pot, ServerPlayer player, Item... items) {
        for (Item item : items) {
            pot.add(player, new ItemStack(item));
        }
    }

    private static Item meal(String id) {
        return ModBlocks.MEALS.get(id).get();
    }

    private static void place(GameTestHelper helper, ServerPlayer player, Vec3 relative) {
        Vec3 pos = helper.absoluteVec(relative);
        player.moveTo(pos.x, pos.y, pos.z);
    }

    private static long scaled(double baseXp) {
        return Math.round(baseXp * Config.SKILL_XP_MULTIPLIER.get());
    }
}
