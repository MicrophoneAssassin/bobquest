package dev.bobquest.test;

import java.util.ArrayList;
import java.util.List;

import dev.bobquest.Bobquest;
import dev.bobquest.Config;
import dev.bobquest.alchemy.Alchemy;
import dev.bobquest.alchemy.AlchemyBrewing;
import dev.bobquest.perk.PerkList;
import dev.bobquest.perk.PerkSupport;
import dev.bobquest.skill.Skill;
import dev.bobquest.skill.SkillData;
import dev.bobquest.skill.SkillService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionBrewing;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

// Run with: gradlew runGameTestServer
@GameTestHolder(Bobquest.MODID)
@PrefixGameTestTemplate(false)
public class AlchemyTests {
    private static final BlockPos SPOT = new BlockPos(1, 1, 1);

    // ---- Brewing ----

    @GameTest(template = "empty")
    public static void waterAndIngredientBrewItsEffect(GameTestHelper helper) {
        ItemStack potion = brew(helper, Items.POPPY);
        helper.assertTrue(AlchemyBrewing.isBrew(potion), "poppy on water makes an ingredient potion");
        assertEffects(helper, potion, MobEffects.REGENERATION);
        helper.assertValueEqual(effect(potion, MobEffects.REGENERATION).getDuration(), 45 * 20, "regeneration from the data map");
        helper.assertValueEqual(effect(brew(helper, Items.DANDELION), MobEffects.DIG_SPEED).getDuration(), 180 * 20,
                "helpful effects default to 3 minutes");
        helper.assertTrue(helper.getLevel().potionBrewing().isIngredient(new ItemStack(Items.DANDELION)), "flowers go in the stand");
        helper.assertFalse(helper.getLevel().potionBrewing().isIngredient(new ItemStack(Items.DIRT)), "dirt doesn't");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void secondIngredientAddsASecondEffect(GameTestHelper helper) {
        PotionBrewing brewing = helper.getLevel().potionBrewing();
        ItemStack speed = brew(helper, Items.SWEET_BERRIES);
        ItemStack both = brewing.mix(new ItemStack(Items.DANDELION), speed);
        assertEffects(helper, both, MobEffects.MOVEMENT_SPEED, MobEffects.DIG_SPEED);
        helper.assertFalse(brewing.hasMix(speed, new ItemStack(Items.SWEET_BERRIES)), "the same effect twice does nothing");
        helper.assertFalse(brewing.hasMix(both, new ItemStack(Items.POPPY)), "two effects is the most");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void redstoneGlowstoneAndGunpowderWork(GameTestHelper helper) {
        PotionBrewing brewing = helper.getLevel().potionBrewing();
        ItemStack speed = brew(helper, Items.SWEET_BERRIES);
        ItemStack longer = brewing.mix(new ItemStack(Items.REDSTONE), speed);
        helper.assertValueEqual(effect(longer, MobEffects.MOVEMENT_SPEED).getDuration(), 8 * 60 * 20, "extended to 8 minutes");
        helper.assertFalse(brewing.hasMix(longer, new ItemStack(Items.GLOWSTONE_DUST)), "only one upgrade");
        ItemStack stronger = brewing.mix(new ItemStack(Items.GLOWSTONE_DUST), speed);
        helper.assertValueEqual(effect(stronger, MobEffects.MOVEMENT_SPEED).getAmplifier(), 1, "level II");
        ItemStack splash = brewing.mix(new ItemStack(Items.GUNPOWDER), longer);
        helper.assertTrue(splash.is(Items.SPLASH_POTION), "gunpowder makes a splash potion");
        helper.assertValueEqual(effect(splash, MobEffects.MOVEMENT_SPEED).getDuration(), 8 * 60 * 20, "splash keeps the upgrade");
        ItemStack lingering = brewing.mix(new ItemStack(Items.DRAGON_BREATH), splash);
        helper.assertTrue(lingering.is(Items.LINGERING_POTION), "dragon's breath makes a lingering potion");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void vanillaBrewingIsUnchanged(GameTestHelper helper) {
        PotionBrewing brewing = helper.getLevel().potionBrewing();
        ItemStack awkward = brewing.mix(new ItemStack(Items.NETHER_WART), water());
        helper.assertTrue(awkward.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(Potions.AWKWARD), "awkward");
        ItemStack swiftness = brewing.mix(new ItemStack(Items.SUGAR), awkward);
        helper.assertTrue(swiftness.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(Potions.SWIFTNESS), "swiftness");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void brewingStandBrewsIngredientPotions(GameTestHelper helper) {
        helper.setBlock(SPOT, Blocks.BREWING_STAND);
        BrewingStandBlockEntity stand = (BrewingStandBlockEntity) helper.getBlockEntity(SPOT);
        stand.setItem(0, water());
        stand.setItem(3, new ItemStack(Items.CORNFLOWER));
        stand.setItem(4, new ItemStack(Items.BLAZE_POWDER));
        helper.succeedWhen(() -> {
            ItemStack result = stand.getItem(0);
            helper.assertTrue(AlchemyBrewing.isBrew(result), "still brewing");
            assertEffects(helper, result, MobEffects.JUMP);
            helper.assertTrue(stand.getItem(3).isEmpty(), "the cornflower was used");
        });
    }

    // ---- XP and learning ----

    @GameTest(template = "empty")
    public static void takingAPotionGivesXpOnce(GameTestHelper helper) {
        ServerPlayer player = alchemist(helper);
        ItemStack potion = brew(helper, Items.POPPY);
        take(player, potion);
        helper.assertValueEqual(SkillService.data(player).xp(Skill.ALCHEMY), scaled(25 + 100), "brew XP and first-brew bonus");
        take(player, potion);
        helper.assertValueEqual(SkillService.data(player).xp(Skill.ALCHEMY), scaled(25 + 100), "the same potion counts once");
        take(player, brew(helper, Items.POPPY));
        helper.assertValueEqual(SkillService.data(player).xp(Skill.ALCHEMY), scaled(25 + 100 + 25), "no bonus the second time");
        take(player, water());
        helper.assertValueEqual(SkillService.data(player).xp(Skill.ALCHEMY), scaled(150), "water gives nothing");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void tastingTeachesAnIngredient(GameTestHelper helper) {
        ServerPlayer player = alchemist(helper);
        ItemStack flowers = new ItemStack(Items.DANDELION, 3);
        player.setItemInHand(InteractionHand.MAIN_HAND, flowers);
        Alchemy.taste(player, flowers);
        helper.assertTrue(Alchemy.data(player).knows(Items.DANDELION), "learned the dandelion");
        helper.assertTrue(player.hasEffect(MobEffects.DIG_SPEED), "a taste of haste");
        helper.assertValueEqual(flowers.getCount(), 2, "one was eaten");
        helper.assertValueEqual(SkillService.data(player).xp(Skill.ALCHEMY), scaled(50), "discovery XP");
        player.getCooldowns().removeCooldown(Items.DANDELION);
        Alchemy.taste(player, flowers);
        helper.assertValueEqual(SkillService.data(player).xp(Skill.ALCHEMY), scaled(50), "only the first time");
        helper.succeed();
    }

    // ---- Perks ----

    @GameTest(template = "empty")
    public static void potentAndShiftClickTakeChangeTheRealPotion(GameTestHelper helper) {
        ServerPlayer player = alchemist(helper, PerkList.ALCHEMY_POTENT);
        ItemStack potion = brew(helper, Items.SWEET_BERRIES);
        player.getInventory().setItem(0, potion);
        EventHooks.onPlayerBrewedPotion(player, potion.copy());
        helper.assertValueEqual(effect(potion, MobEffects.MOVEMENT_SPEED).getDuration(), 4500, "25% longer");
        helper.assertTrue(AlchemyBrewing.isCredited(potion), "credited");
        ItemStack splash = helper.getLevel().potionBrewing().mix(new ItemStack(Items.GUNPOWDER), potion);
        helper.assertValueEqual(effect(splash, MobEffects.MOVEMENT_SPEED).getDuration(), 3600, "the next step starts fresh");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void potentKeepsAVanillaPotionsName(GameTestHelper helper) {
        ServerPlayer player = alchemist(helper, PerkList.ALCHEMY_POTENT);
        ItemStack swiftness = PotionContents.createItemStack(Items.POTION, Potions.SWIFTNESS);
        String name = swiftness.getHoverName().getString();
        take(player, swiftness);
        helper.assertValueEqual(effect(swiftness, MobEffects.MOVEMENT_SPEED).getDuration(), 4500, "25% longer");
        helper.assertValueEqual(swiftness.getHoverName().getString(), name, "name kept");
        ItemStack splash = helper.getLevel().potionBrewing().mix(new ItemStack(Items.GUNPOWDER), swiftness);
        helper.assertTrue(splash.is(Items.SPLASH_POTION), "can still become a splash potion");
        helper.assertValueEqual(effect(splash, MobEffects.MOVEMENT_SPEED).getDuration(), 4500, "with its effects");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void purityAndToxicologyChangeEffects(GameTestHelper helper) {
        PotionBrewing brewing = helper.getLevel().potionBrewing();
        ServerPlayer pure = alchemist(helper, PerkList.ALCHEMY_PURITY);
        ItemStack mixed = brewing.mix(new ItemStack(Items.LILY_OF_THE_VALLEY), brew(helper, Items.SWEET_BERRIES));
        take(pure, mixed);
        assertEffects(helper, mixed, MobEffects.MOVEMENT_SPEED);

        ServerPlayer toxic = alchemist(helper, PerkList.ALCHEMY_TOXICOLOGY);
        ItemStack poison = brew(helper, Items.LILY_OF_THE_VALLEY);
        take(toxic, poison);
        helper.assertValueEqual(effect(poison, MobEffects.POISON).getDuration(), 45 * 20 * 3 / 2, "poison 50% longer");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void concentrateExperimenterAndGrandAlchemist(GameTestHelper helper) {
        ServerPlayer player = alchemist(helper, PerkList.ALCHEMY_CONCENTRATE, PerkList.ALCHEMY_EXPERIMENTER,
                PerkList.ALCHEMY_GRAND_ALCHEMIST);
        ItemStack potion = brew(helper, Items.CORNFLOWER);
        PerkSupport.forcedRolls = true;
        try {
            take(player, potion);
        } finally {
            PerkSupport.forcedRolls = null;
        }
        helper.assertValueEqual(effect(potion, MobEffects.JUMP).getAmplifier(), 1, "one level stronger");
        helper.assertTrue(Alchemy.data(player).knows(Items.CORNFLOWER), "brewing taught the cornflower");
        int potions = 0;
        for (ItemStack stack : player.getInventory().items) {
            if (stack.is(Items.POTION)) {
                potions++;
            }
        }
        helper.assertValueEqual(potions, 1, "an extra potion");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void gathererDoublesPickedIngredients(GameTestHelper helper) {
        ServerPlayer player = alchemist(helper, PerkList.ALCHEMY_GATHERER);
        helper.setBlock(SPOT.below(), Blocks.GRASS_BLOCK);
        helper.setBlock(SPOT, Blocks.POPPY);
        PerkSupport.forcedRolls = true;
        try {
            player.gameMode.destroyBlock(helper.absolutePos(SPOT));
        } finally {
            PerkSupport.forcedRolls = null;
        }
        helper.assertItemEntityCountIs(Items.POPPY, SPOT, 2.0, 2);
        helper.succeed();
    }

    @GameTest(template = "empty_large", timeoutTicks = 100)
    public static void splashExpertReachesFarther(GameTestHelper helper) {
        ServerPlayer player = alchemist(helper, PerkList.ALCHEMY_SPLASH_EXPERT);
        Pig near = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(3, 1, 3));
        Pig far = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(8, 1, 3));
        ItemStack slowness = helper.getLevel().potionBrewing().mix(new ItemStack(Items.GUNPOWDER), brew(helper, Items.SLIME_BALL));
        ThrownPotion thrown = new ThrownPotion(helper.getLevel(), player);
        thrown.setItem(slowness);
        Vec3 drop = helper.absoluteVec(new Vec3(3.5, 2.5, 3.5));
        thrown.setPos(drop.x, drop.y, drop.z);
        thrown.setDeltaMovement(0, -0.5, 0);
        helper.getLevel().addFreshEntity(thrown);

        AreaEffectCloud cloud = new AreaEffectCloud(helper.getLevel(), drop.x, drop.y, drop.z);
        cloud.setOwner(player);
        cloud.setRadius(3.0f);
        helper.getLevel().addFreshEntity(cloud);
        helper.assertValueEqual(cloud.getRadius(), 4.5f, "lingering cloud is 50% wider");
        cloud.discard();

        helper.succeedWhen(() -> {
            helper.assertTrue(near.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "the near pig is splashed");
            helper.assertTrue(far.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "5 blocks away is splashed too");
        });
    }

    // ---- Helpers ----

    private static ServerPlayer alchemist(GameTestHelper helper, String... perks) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        SkillData data = SkillService.data(player);
        data.reset();
        Alchemy.data(player).reset();
        for (String perk : perks) {
            data.grantPerk(perk);
        }
        return player;
    }

    private static ItemStack water() {
        return PotionContents.createItemStack(Items.POTION, Potions.WATER);
    }

    private static ItemStack brew(GameTestHelper helper, Item ingredient) {
        return helper.getLevel().potionBrewing().mix(new ItemStack(ingredient), water());
    }

    /** Takes a potion out of a brewing stand by clicking it, as the player. */
    private static void take(ServerPlayer player, ItemStack potion) {
        player.containerMenu.setCarried(potion);
        EventHooks.onPlayerBrewedPotion(player, potion);
        player.containerMenu.setCarried(ItemStack.EMPTY);
    }

    private static MobEffectInstance effect(ItemStack potion, Holder<MobEffect> effect) {
        for (MobEffectInstance instance : potion.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).getAllEffects()) {
            if (instance.getEffect().equals(effect)) {
                return instance;
            }
        }
        throw new AssertionError("no " + effect.getRegisteredName() + " on " + potion);
    }

    @SafeVarargs
    private static void assertEffects(GameTestHelper helper, ItemStack potion, Holder<MobEffect>... expected) {
        List<Holder<MobEffect>> actual = new ArrayList<>();
        for (MobEffectInstance instance : potion.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).getAllEffects()) {
            actual.add(instance.getEffect());
        }
        helper.assertValueEqual(actual, List.of(expected), "effects");
    }

    private static long scaled(double baseXp) {
        return Math.round(baseXp * Config.SKILL_XP_MULTIPLIER.get());
    }
}
