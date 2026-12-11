package dev.bobquest.test;

import java.util.List;

import dev.bobquest.Bobquest;
import dev.bobquest.Config;
import dev.bobquest.perk.PerkList;
import dev.bobquest.perk.PerkSlot;
import dev.bobquest.perk.PerkSupport;
import dev.bobquest.perk.Perks;
import dev.bobquest.skill.Skill;
import dev.bobquest.skill.SkillData;
import dev.bobquest.skill.SkillData.UnlockResult;
import dev.bobquest.skill.SkillEvents;
import dev.bobquest.skill.SkillService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

// Run with: gradlew runGameTestServer
@GameTestHolder(Bobquest.MODID)
@PrefixGameTestTemplate(false)
public class PerkTests {
    private static final BlockPos SPOT = new BlockPos(1, 1, 1);

    // ---- Unlock rules ----

    @GameTest(template = "empty")
    public static void unlockRulesFollowTheWeb(GameTestHelper helper) {
        SkillData data = new SkillData();
        helper.assertValueEqual(data.canUnlock(Perks.get(Skill.MINING, PerkSlot.ROOT)), UnlockResult.NO_POINTS, "root with no points");

        data.setLevel(Skill.MINING, 20); // 2 points
        helper.assertValueEqual(data.unlock(Perks.get(Skill.MINING, PerkSlot.A2)), UnlockResult.NOT_CONNECTED, "A2 before A1");
        helper.assertValueEqual(data.unlock(Perks.get(Skill.MINING, PerkSlot.ROOT)), UnlockResult.OK, "root");
        helper.assertValueEqual(data.unlock(Perks.get(Skill.MINING, PerkSlot.B1)), UnlockResult.OK, "B1");
        helper.assertValueEqual(data.unlock(Perks.get(Skill.MINING, PerkSlot.B1)), UnlockResult.ALREADY_UNLOCKED, "B1 twice");
        helper.assertValueEqual(data.unlock(Perks.get(Skill.MINING, PerkSlot.MID)), UnlockResult.NO_POINTS, "out of points");

        // Points from any skill can be spent in any tree. The middle perk is reachable from side B.
        data.setLevel(Skill.COOKING, 10);
        helper.assertValueEqual(data.unlock(Perks.get(Skill.MINING, PerkSlot.MID)), UnlockResult.OK, "MID from B1");
        helper.assertValueEqual(data.canUnlock(Perks.get(Skill.MINING, PerkSlot.CAP)), UnlockResult.LEVEL_TOO_LOW, "capstone needs 50");
        helper.assertValueEqual(data.canUnlock(Perks.get(Skill.MINING, PerkSlot.A3)), UnlockResult.LEVEL_TOO_LOW, "A3 needs 30");

        helper.assertValueEqual(data.resetPerks(), 3, "refund");
        helper.assertValueEqual(data.perkPointsUnspent(), 3, "points back");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void capstoneGivesMoreXp(GameTestHelper helper) {
        ServerPlayer player = perkPlayer(helper, new ItemStack(Items.IRON_PICKAXE), PerkList.MINING_HEART_OF_THE_MOUNTAIN);
        helper.setBlock(SPOT, Blocks.STONE);
        player.gameMode.destroyBlock(helper.absolutePos(SPOT));
        long expected = Math.round(5 * SkillService.CAPSTONE_XP_BONUS * Config.SKILL_XP_MULTIPLIER.get());
        helper.assertValueEqual(SkillService.data(player).xp(Skill.MINING), expected, "mining XP");
        helper.succeed();
    }

    // ---- Mining ----

    @GameTest(template = "empty_large")
    public static void veinMinerBreaksTheWholeVein(GameTestHelper helper) {
        List<BlockPos> vein = List.of(new BlockPos(3, 2, 3), new BlockPos(3, 3, 3), new BlockPos(4, 3, 3),
                new BlockPos(4, 4, 3), new BlockPos(5, 5, 4));
        for (BlockPos p : vein) {
            helper.setBlock(p, Blocks.IRON_ORE);
        }
        BlockPos loner = new BlockPos(1, 2, 1); // two blocks away: not part of the vein
        helper.setBlock(loner, Blocks.IRON_ORE);
        ServerPlayer player = perkPlayer(helper, new ItemStack(Items.IRON_PICKAXE), PerkList.MINING_VEIN_MINER);
        player.setShiftKeyDown(true);
        player.gameMode.destroyBlock(helper.absolutePos(vein.get(0)));

        helper.succeedWhen(() -> {
            for (BlockPos p : vein) {
                helper.assertBlockPresent(Blocks.AIR, p);
            }
            helper.assertBlockPresent(Blocks.IRON_ORE, loner);
            helper.assertValueEqual(SkillService.data(player).xp(Skill.MINING), 5 * scaled(60), "mining XP");
        });
    }

    @GameTest(template = "empty_large")
    public static void veinMinerNeedsSneaking(GameTestHelper helper) {
        helper.setBlock(new BlockPos(3, 2, 3), Blocks.IRON_ORE);
        helper.setBlock(new BlockPos(3, 3, 3), Blocks.IRON_ORE);
        ServerPlayer player = perkPlayer(helper, new ItemStack(Items.IRON_PICKAXE), PerkList.MINING_VEIN_MINER);
        player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(3, 2, 3)));
        helper.runAfterDelay(2, () -> {
            helper.assertBlockPresent(Blocks.IRON_ORE, new BlockPos(3, 3, 3));
            helper.succeed();
        });
    }

    @GameTest(template = "empty_large")
    public static void wideDigBreaksThreeByThree(GameTestHelper helper) {
        // A wall in the x/y plane at z = 4. The player stands in front of it, looking +z (south).
        for (int x = 2; x <= 4; x++) {
            for (int y = 2; y <= 4; y++) {
                helper.setBlock(new BlockPos(x, y, 4), Blocks.STONE);
            }
        }
        helper.setBlock(new BlockPos(2, 2, 4), Blocks.OBSIDIAN); // harder than stone: stays
        helper.setBlock(new BlockPos(3, 3, 5), Blocks.STONE); // behind the wall: stays

        ServerPlayer player = perkPlayer(helper, new ItemStack(Items.DIAMOND_PICKAXE), PerkList.MINING_WIDE_DIG);
        Vec3 stand = helper.absoluteVec(new Vec3(3.5, 2.0, 1.5));
        player.moveTo(stand.x, stand.y, stand.z, 0.0f, 0.0f); // yaw 0 faces +z
        player.setShiftKeyDown(true);
        helper.assertValueEqual(Direction.orderedByNearest(player)[0], Direction.SOUTH, "facing");
        player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(3, 3, 4)));

        helper.succeedWhen(() -> {
            for (int x = 2; x <= 4; x++) {
                for (int y = 2; y <= 4; y++) {
                    if (x != 2 || y != 2) {
                        helper.assertBlockPresent(Blocks.AIR, new BlockPos(x, y, 4));
                    }
                }
            }
            helper.assertBlockPresent(Blocks.OBSIDIAN, new BlockPos(2, 2, 4));
            helper.assertBlockPresent(Blocks.STONE, new BlockPos(3, 3, 5));
        });
    }

    @GameTest(template = "empty")
    public static void doubleOreAndSmeltingCapstone(GameTestHelper helper) {
        ServerPlayer player = perkPlayer(helper, new ItemStack(Items.IRON_PICKAXE),
                PerkList.MINING_DOUBLE_ORE, PerkList.MINING_HEART_OF_THE_MOUNTAIN);
        helper.setBlock(SPOT, Blocks.IRON_ORE);
        PerkSupport.forcedRolls = true;
        try {
            player.gameMode.destroyBlock(helper.absolutePos(SPOT));
        } finally {
            PerkSupport.forcedRolls = null;
        }
        helper.assertItemEntityCountIs(Items.IRON_INGOT, SPOT, 2.0, 2);
        helper.assertItemEntityNotPresent(Items.RAW_IRON, SPOT, 2.0);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void noBonusDropsFromPlacedOre(GameTestHelper helper) {
        ServerPlayer player = perkPlayer(helper, new ItemStack(Items.IRON_PICKAXE), PerkList.MINING_DOUBLE_ORE);
        helper.setBlock(SPOT, Blocks.IRON_ORE);
        SkillEvents.markPlaced(helper.getLevel(), helper.absolutePos(SPOT));
        PerkSupport.forcedRolls = true;
        try {
            player.gameMode.destroyBlock(helper.absolutePos(SPOT));
        } finally {
            PerkSupport.forcedRolls = null;
        }
        helper.assertItemEntityCountIs(Items.RAW_IRON, SPOT, 2.0, 1);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void spelunkerHalvesFallDamage(GameTestHelper helper) {
        // One player: a second mock player has the same name and would log the first one out.
        ServerPlayer player = perkPlayer(helper, ItemStack.EMPTY, PerkList.MINING_SPELUNKER);
        // New players can't be hurt for their first 60 ticks.
        helper.runAfterDelay(61, () -> {
            float full = player.getMaxHealth();
            player.hurt(player.damageSources().fall(), 8.0f);
            helper.assertValueEqual(player.getHealth(), full - 4.0f, "with spelunker");
            SkillService.data(player).resetPerks();
            player.invulnerableTime = 0;
            player.hurt(player.damageSources().fall(), 8.0f);
            helper.assertValueEqual(player.getHealth(), full - 12.0f, "without spelunker");
            helper.succeed();
        });
    }

    // ---- Woodcutting ----

    @GameTest(template = "empty_large")
    public static void timberFellsTreeAndReplants(GameTestHelper helper) {
        helper.setBlock(new BlockPos(3, 1, 3), Blocks.DIRT);
        for (int y = 2; y <= 6; y++) {
            helper.setBlock(new BlockPos(3, y, 3), Blocks.OAK_LOG);
        }
        List<BlockPos> leaves = List.of(new BlockPos(3, 7, 3), new BlockPos(2, 6, 3), new BlockPos(4, 6, 3));
        for (BlockPos p : leaves) {
            helper.setBlock(p, Blocks.OAK_LEAVES);
        }
        ServerPlayer player = perkPlayer(helper, new ItemStack(Items.IRON_AXE),
                PerkList.WOODCUTTING_TIMBER, PerkList.WOODCUTTING_REPLANTER, PerkList.WOODCUTTING_CLEAN_CUT);
        player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(3, 2, 3)));

        helper.succeedWhen(() -> {
            helper.assertBlockPresent(Blocks.OAK_SAPLING, new BlockPos(3, 2, 3));
            for (int y = 3; y <= 6; y++) {
                helper.assertBlockPresent(Blocks.AIR, new BlockPos(3, y, 3));
            }
            for (BlockPos p : leaves) {
                helper.assertBlockPresent(Blocks.AIR, p);
            }
            helper.assertValueEqual(SkillService.data(player).xp(Skill.WOODCUTTING), 5 * scaled(15), "woodcutting XP");
        });
    }

    @GameTest(template = "empty_large")
    public static void timberLeavesBuildingsAlone(GameTestHelper helper) {
        // Logs with no wild leaves nearby, like a cabin wall, are not a tree.
        for (int y = 2; y <= 4; y++) {
            helper.setBlock(new BlockPos(3, y, 3), Blocks.OAK_LOG);
        }
        ServerPlayer player = perkPlayer(helper, new ItemStack(Items.IRON_AXE), PerkList.WOODCUTTING_TIMBER);
        player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(3, 2, 3)));
        helper.runAfterDelay(2, () -> {
            helper.assertBlockPresent(Blocks.OAK_LOG, new BlockPos(3, 3, 3));
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void arboristGrowsSaplingsForHunger(GameTestHelper helper) {
        helper.setBlock(new BlockPos(1, 0, 1), Blocks.DIRT);
        helper.setBlock(SPOT, Blocks.OAK_SAPLING);
        ServerPlayer player = perkPlayer(helper, ItemStack.EMPTY, PerkList.WOODCUTTING_ARBORIST);
        BlockPos abs = helper.absolutePos(SPOT);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false);
        player.gameMode.useItemOn(player, helper.getLevel(), ItemStack.EMPTY, InteractionHand.MAIN_HAND, hit);
        helper.assertTrue(player.getFoodData().getExhaustionLevel() >= 3.0f, "arborist should cost hunger");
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

    private static long scaled(double baseXp) {
        return Math.round(baseXp * Config.SKILL_XP_MULTIPLIER.get());
    }

    @GameTest(template = "empty")
    public static void screenUnlocksSpendPoints(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        SkillData data = SkillService.data(player);
        var root = Perks.get(Skill.MINING, PerkSlot.ROOT);
        var next = Perks.get(Skill.MINING, PerkSlot.A1);
        helper.assertValueEqual(SkillService.unlockPerk(player, root), UnlockResult.NO_POINTS, "no points at level 1");
        data.setLevel(Skill.MINING, 10);
        helper.assertValueEqual(SkillService.unlockPerk(player, root), UnlockResult.OK, "one point at level 10");
        helper.assertTrue(data.hasPerk(root.id()), "root taken");
        helper.assertValueEqual(SkillService.unlockPerk(player, next), UnlockResult.NO_POINTS, "point spent");
        helper.assertValueEqual(SkillService.unlockPerk(player, root), UnlockResult.ALREADY_UNLOCKED, "can't take twice");
        helper.succeed();
    }
}
