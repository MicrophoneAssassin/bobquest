package dev.bobquest.test;

import dev.bobquest.Bobquest;
import dev.bobquest.Config;
import dev.bobquest.skill.Skill;
import dev.bobquest.skill.SkillCurve;
import dev.bobquest.skill.SkillData;
import dev.bobquest.skill.SkillEvents;
import dev.bobquest.skill.SkillService;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

// Run with: gradlew runGameTestServer
@GameTestHolder(Bobquest.MODID)
@PrefixGameTestTemplate(false)
public class SkillTests {
    private static final BlockPos SPOT = new BlockPos(1, 1, 1);

    // ---- Curve and perk points ----

    @GameTest(template = "empty")
    public static void curveTakesAbout200kXpToMaster(GameTestHelper helper) {
        long total = SkillCurve.xpToMaster();
        helper.assertTrue(total > 195_000 && total < 205_000, "mastery should cost about 200,000 XP, got " + total);
        for (int level = 1; level <= SkillCurve.MAX_LEVEL; level++) {
            helper.assertValueEqual(SkillCurve.levelForXp(SkillCurve.totalXpForLevel(level)), level, "level round trip");
            if (level < SkillCurve.MAX_LEVEL) {
                helper.assertTrue(SkillCurve.costOfNextLevel(level) % 5 == 0, "level costs should be round numbers");
            }
        }
        // Halfway level arrives at about 17% of total XP (about 3.4 of 20 hours).
        double halfway = (double) SkillCurve.totalXpForLevel(25) / total;
        helper.assertTrue(halfway > 0.15 && halfway < 0.19, "level 25 should be about 17% of mastery, got " + halfway);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void perkPointEveryTenLevels(GameTestHelper helper) {
        SkillData data = new SkillData();
        data.setLevel(Skill.MINING, 30);
        data.setLevel(Skill.WOODCUTTING, 19);
        data.setLevel(Skill.COOKING, 50);
        helper.assertValueEqual(data.perkPointsEarned(), 3 + 1 + 5, "perk points");
        helper.assertValueEqual(data.level(Skill.MINING), 30, "set level");
        data.setXp(Skill.MINING, Long.MAX_VALUE);
        helper.assertValueEqual(data.level(Skill.MINING), SkillCurve.MAX_LEVEL, "XP is capped at mastery");
        helper.succeed();
    }

    // ---- Gathering ----

    @GameTest(template = "empty")
    public static void miningOreWithPickaxeGivesXp(GameTestHelper helper) {
        ServerPlayer player = survivalPlayer(helper, new ItemStack(Items.IRON_PICKAXE));
        breakAt(helper, player, Blocks.IRON_ORE);
        assertXp(helper, player, Skill.MINING, 60);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningOreByHandGivesNoXp(GameTestHelper helper) {
        ServerPlayer player = survivalPlayer(helper, ItemStack.EMPTY);
        breakAt(helper, player, Blocks.IRON_ORE);
        assertXp(helper, player, Skill.MINING, 0);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void choppingLogGivesWoodcuttingXp(GameTestHelper helper) {
        ServerPlayer player = survivalPlayer(helper, new ItemStack(Items.IRON_AXE));
        breakAt(helper, player, Blocks.OAK_LOG);
        assertXp(helper, player, Skill.WOODCUTTING, 15);
        assertXp(helper, player, Skill.MINING, 0);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void placedBlocksGiveNoXp(GameTestHelper helper) {
        ServerPlayer player = survivalPlayer(helper, new ItemStack(Items.IRON_PICKAXE));
        helper.setBlock(SPOT, Blocks.DIAMOND_ORE);
        BlockPos abs = helper.absolutePos(SPOT);
        SkillEvents.markPlaced(helper.getLevel(), abs);
        player.gameMode.destroyBlock(abs);
        assertXp(helper, player, Skill.MINING, 0);
        helper.assertFalse(SkillEvents.isPlaced(helper.getLevel(), abs), "marker should be cleared once broken");
        helper.succeed();
    }

    // ---- Combat ----

    @GameTest(template = "empty")
    public static void swordHitGivesBladesXp(GameTestHelper helper) {
        ServerPlayer player = survivalPlayer(helper, new ItemStack(Items.IRON_SWORD));
        Pig pig = helper.spawn(EntityType.PIG, SPOT);
        pig.hurt(player.damageSources().playerAttack(player), 4.0f);
        assertXp(helper, player, Skill.BLADES, 4 * 6);
        assertXp(helper, player, Skill.AXES, 0);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void killingWithAxeGivesAxesXpAndKillBonus(GameTestHelper helper) {
        ServerPlayer player = survivalPlayer(helper, new ItemStack(Items.IRON_AXE));
        Pig pig = helper.spawn(EntityType.PIG, SPOT);
        pig.hurt(player.damageSources().playerAttack(player), 100.0f);
        helper.assertFalse(pig.isAlive(), "pig should die");
        // Damage is capped at the pig's 10 max health: 10 x 6, plus a 10 x 2.5 kill bonus.
        long expected = scaled(10 * 6) + scaled(10 * 2.5);
        helper.assertValueEqual(SkillService.data(player).xp(Skill.AXES), expected, "axes XP");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void spawnerMobsGiveAQuarter(GameTestHelper helper) {
        ServerPlayer player = survivalPlayer(helper, new ItemStack(Items.IRON_SWORD));
        Pig pig = helper.spawn(EntityType.PIG, SPOT);
        pig.getPersistentData().putBoolean(Bobquest.MODID + ":from_spawner", true);
        pig.hurt(player.damageSources().playerAttack(player), 100.0f);
        long expected = scaled(10 * 6 * 0.25) + scaled(10 * 2.5 * 0.25);
        helper.assertValueEqual(SkillService.data(player).xp(Skill.BLADES), expected, "spawner mob XP");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void bareHandsGiveNoCombatXp(GameTestHelper helper) {
        ServerPlayer player = survivalPlayer(helper, ItemStack.EMPTY);
        Pig pig = helper.spawn(EntityType.PIG, SPOT);
        pig.hurt(player.damageSources().playerAttack(player), 4.0f);
        assertXp(helper, player, Skill.BLADES, 0);
        assertXp(helper, player, Skill.AXES, 0);
        helper.succeed();
    }

    // ---- Commands ----

    @GameTest(template = "empty")
    public static void commandsSetLevelAndXpRate(GameTestHelper helper) {
        ServerPlayer player = survivalPlayer(helper, ItemStack.EMPTY);
        var server = helper.getLevel().getServer();
        // The mock player isn't in the server's player list, so target it as @s from its own source.
        var source = player.createCommandSourceStack().withPermission(2).withSuppressedOutput();

        server.getCommands().performPrefixedCommand(source, "bobquest skill set @s mining 30");
        helper.assertValueEqual(SkillService.data(player).level(Skill.MINING), 30, "skill set");

        server.getCommands().performPrefixedCommand(source, "bobquest reset @s");
        helper.assertValueEqual(SkillService.data(player).level(Skill.MINING), 1, "reset");

        double before = Config.SKILL_XP_MULTIPLIER.get();
        server.getCommands().performPrefixedCommand(source, "bobquest xprate 10");
        double after = Config.SKILL_XP_MULTIPLIER.get();
        Config.SKILL_XP_MULTIPLIER.set(before);
        Config.SKILL_XP_MULTIPLIER.save(); // the command saved 10 to the config file; put it back
        helper.assertValueEqual(after, 10.0, "xprate");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void testingCommandsReachEveryPlayer(GameTestHelper helper) {
        ServerPlayer one = survivalPlayer(helper, ItemStack.EMPTY);
        ServerPlayer two = survivalPlayer(helper, ItemStack.EMPTY);
        var spot = helper.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 1, 1.5));
        one.setPos(spot);
        two.setPos(spot);
        var server = helper.getLevel().getServer();
        var source = one.createCommandSourceStack().withPermission(2).withSuppressedOutput();

        // Only the two of them: other tests' players are online too.
        String both = "@a[distance=..0.5]";
        server.getCommands().performPrefixedCommand(source, "bobquest skill set " + both + " all 30");
        server.getCommands().performPrefixedCommand(source, "bobquest perk grant " + both + " all");
        for (ServerPlayer player : java.util.List.of(one, two)) {
            helper.assertValueEqual(SkillService.data(player).level(Skill.MINING), 30, "skill set");
            helper.assertTrue(SkillService.data(player).hasPerk(dev.bobquest.perk.PerkList.WOODCUTTING_TIMBER), "perk grant");
        }
        helper.succeed();
    }

    // ---- Helpers ----

    private static ServerPlayer survivalPlayer(GameTestHelper helper, ItemStack mainHand) {
        ServerPlayer player = MockPlayers.join(helper);
        player.setGameMode(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, mainHand);
        SkillService.data(player).reset();
        return player;
    }

    private static void breakAt(GameTestHelper helper, ServerPlayer player, Block block) {
        helper.setBlock(SPOT, block);
        player.gameMode.destroyBlock(helper.absolutePos(SPOT));
    }

    /** Expected XP after the server's multiplier, rounded the same way SkillService does. */
    private static long scaled(double baseXp) {
        return Math.round(baseXp * Config.SKILL_XP_MULTIPLIER.get());
    }

    private static void assertXp(GameTestHelper helper, ServerPlayer player, Skill skill, double baseXp) {
        helper.assertValueEqual(SkillService.data(player).xp(skill), scaled(baseXp), skill.id() + " XP");
    }
}
