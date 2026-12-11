package dev.bobquest.test;

import java.util.ArrayList;
import java.util.List;

import dev.bobquest.Bobquest;
import dev.bobquest.Config;
import dev.bobquest.perk.PerkList;
import dev.bobquest.perk.PerkSupport;
import dev.bobquest.skill.Skill;
import dev.bobquest.skill.SkillData;
import dev.bobquest.skill.SkillEvents;
import dev.bobquest.skill.SkillService;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemFishedEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

// Run with: gradlew runGameTestServer
@GameTestHolder(Bobquest.MODID)
@PrefixGameTestTemplate(false)
public class FarmFishTests {
    private static final BlockPos SPOT = new BlockPos(1, 1, 1);

    // ---- Farming ----

    @GameTest(template = "empty")
    public static void grownCropsGiveXpEvenWhenPlanted(GameTestHelper helper) {
        ServerPlayer player = perkPlayer(helper, ItemStack.EMPTY);
        plantWheat(helper, SPOT, true);
        SkillEvents.markPlaced(helper.getLevel(), helper.absolutePos(SPOT));
        player.gameMode.destroyBlock(helper.absolutePos(SPOT));
        helper.assertValueEqual(SkillService.data(player).xp(Skill.FARMING), scaled(10), "farming XP");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void unripeCropsGiveNothing(GameTestHelper helper) {
        ServerPlayer player = perkPlayer(helper, ItemStack.EMPTY);
        plantWheat(helper, SPOT, false);
        player.gameMode.destroyBlock(helper.absolutePos(SPOT));
        helper.assertValueEqual(SkillService.data(player).xp(Skill.FARMING), 0L, "farming XP");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void hoeReplantsCrops(GameTestHelper helper) {
        ServerPlayer player = perkPlayer(helper, new ItemStack(Items.IRON_HOE), PerkList.FARMING_REPLANT);
        plantWheat(helper, SPOT, true);
        player.gameMode.destroyBlock(helper.absolutePos(SPOT));
        helper.assertBlockProperty(SPOT, CropBlock.AGE, 0);
        helper.succeed();
    }

    @GameTest(template = "empty_large")
    public static void scytheHarvestsThreeByThree(GameTestHelper helper) {
        ServerPlayer player = perkPlayer(helper, new ItemStack(Items.IRON_HOE), PerkList.FARMING_SCYTHE);
        for (int x = 2; x <= 4; x++) {
            for (int z = 2; z <= 4; z++) {
                plantWheat(helper, new BlockPos(x, 1, z), true);
            }
        }
        player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(3, 1, 3)));
        helper.succeedWhen(() -> {
            for (int x = 2; x <= 4; x++) {
                for (int z = 2; z <= 4; z++) {
                    helper.assertBlockPresent(Blocks.AIR, new BlockPos(x, 1, z));
                }
            }
            helper.assertValueEqual(SkillService.data(player).xp(Skill.FARMING), 9 * scaled(10), "farming XP");
        });
    }

    @GameTest(template = "empty")
    public static void bountifulHarvestDoublesDrops(GameTestHelper helper) {
        ServerPlayer player = perkPlayer(helper, ItemStack.EMPTY, PerkList.FARMING_BOUNTIFUL_HARVEST);
        plantWheat(helper, SPOT, true);
        PerkSupport.forcedRolls = true;
        try {
            player.gameMode.destroyBlock(helper.absolutePos(SPOT));
        } finally {
            PerkSupport.forcedRolls = null;
        }
        helper.assertItemEntityCountIs(Items.WHEAT, SPOT, 2.0, 2);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void breedingGivesXpTwinsAndShortWaits(GameTestHelper helper) {
        ServerPlayer player = perkPlayer(helper, ItemStack.EMPTY, PerkList.FARMING_TWINS, PerkList.FARMING_ANIMAL_HANDLER);
        Cow mother = helper.spawn(EntityType.COW, SPOT);
        Cow father = helper.spawn(EntityType.COW, new BlockPos(2, 1, 1));
        mother.setInLove(player);
        father.setInLove(player);
        PerkSupport.forcedRolls = true;
        try {
            mother.spawnChildFromBreeding(helper.getLevel(), father);
        } finally {
            PerkSupport.forcedRolls = null;
        }
        helper.succeedWhen(() -> {
            long babies = helper.getLevel().getEntities(EntityType.COW, c -> c.isBaby() && c.distanceTo(mother) < 4).size();
            helper.assertValueEqual(babies, 2L, "calves");
            helper.assertTrue(mother.getAge() <= 3000 && father.getAge() <= 3000, "parents can breed again sooner");
            helper.assertValueEqual(SkillService.data(player).xp(Skill.FARMING), scaled(25), "farming XP");
        });
    }

    @GameTest(template = "empty")
    public static void masterFarmerNeverTramples(GameTestHelper helper) {
        ServerPlayer player = perkPlayer(helper, ItemStack.EMPTY, PerkList.FARMING_MASTER_FARMER);
        helper.setBlock(SPOT, Blocks.FARMLAND);
        BlockPos abs = helper.absolutePos(SPOT);
        boolean canceled = NeoForge.EVENT_BUS.post(new BlockEvent.FarmlandTrampleEvent(
                helper.getLevel(), abs, Blocks.FARMLAND.defaultBlockState(), 2.0f, player)).isCanceled();
        helper.assertTrue(canceled, "trampling should be stopped");
        helper.succeed();
    }

    // ---- Fishing ----

    @GameTest(template = "empty")
    public static void catchesGiveFishingXp(GameTestHelper helper) {
        ServerPlayer player = perkPlayer(helper, new ItemStack(Items.FISHING_ROD));
        fish(player, new ItemStack(Items.COD));
        helper.assertValueEqual(SkillService.data(player).xp(Skill.FISHING), scaled(60), "fish");
        fish(player, new ItemStack(Items.NAME_TAG));
        helper.assertValueEqual(SkillService.data(player).xp(Skill.FISHING), scaled(60) + scaled(150), "treasure");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void bigCatchAndHotCatch(GameTestHelper helper) {
        ServerPlayer player = perkPlayer(helper, new ItemStack(Items.FISHING_ROD),
                PerkList.FISHING_BIG_CATCH, PerkList.FISHING_HOT_CATCH);
        ItemStack cod = new ItemStack(Items.COD);
        // Mock players stand near the world origin, and the test world is saved between runs,
        // so count only the cooked cod that appears during this catch.
        int before = countNear(helper, player, Items.COOKED_COD);
        PerkSupport.forcedRolls = true;
        try {
            fish(player, cod);
        } finally {
            PerkSupport.forcedRolls = null;
        }
        helper.assertTrue(cod.isEmpty(), "the raw catch is replaced");
        helper.assertValueEqual(countNear(helper, player, Items.COOKED_COD) - before, 2, "cooked cod reeled in");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void rodPerksAddLuckAndSpeedBites(GameTestHelper helper) {
        ServerPlayer player = perkPlayer(helper, new ItemStack(Items.FISHING_ROD),
                PerkList.FISHING_TREASURE_SENSE, PerkList.FISHING_LUCKY_LINE, PerkList.FISHING_PATIENT_ANGLER);
        FishingHook hook = new FishingHook(player, helper.getLevel(), 0, 0);
        hook.timeUntilLured = 100;
        PerkSupport.forcedRolls = true;
        try {
            NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(player));
        } finally {
            PerkSupport.forcedRolls = null;
        }
        helper.assertValueEqual(player.getAttributeValue(Attributes.LUCK), 2.0, "luck with a rod");
        helper.assertValueEqual(hook.timeUntilLured, 99, "bite timer");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(player));
        helper.assertValueEqual(player.getAttributeValue(Attributes.LUCK), 0.0, "luck without a rod");
        hook.discard();
        helper.succeed();
    }

    // ---- Helpers ----

    private static ServerPlayer perkPlayer(GameTestHelper helper, ItemStack mainHand, String... perks) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, mainHand);
        SkillData data = SkillService.data(player);
        data.reset();
        for (String perk : perks) {
            data.grantPerk(perk);
        }
        return player;
    }

    private static void plantWheat(GameTestHelper helper, BlockPos pos, boolean grown) {
        helper.setBlock(pos.below(), Blocks.FARMLAND);
        CropBlock wheat = (CropBlock) Blocks.WHEAT;
        helper.setBlock(pos, wheat.getStateForAge(grown ? wheat.getMaxAge() : 2));
    }

    private static void fish(ServerPlayer player, ItemStack... catches) {
        FishingHook hook = new FishingHook(player, player.level(), 0, 0);
        List<ItemStack> drops = new ArrayList<>(List.of(catches));
        NeoForge.EVENT_BUS.post(new ItemFishedEvent(drops, 1, hook));
        hook.discard();
    }

    private static int countNear(GameTestHelper helper, ServerPlayer player, Item item) {
        int total = 0;
        for (ItemEntity entity : helper.getLevel().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(1.5))) {
            if (entity.getItem().is(item)) {
                total += entity.getItem().getCount();
            }
        }
        return total;
    }

    private static long scaled(double baseXp) {
        return Math.round(baseXp * Config.SKILL_XP_MULTIPLIER.get());
    }
}
