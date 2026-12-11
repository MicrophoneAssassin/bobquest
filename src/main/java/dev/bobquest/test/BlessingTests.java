package dev.bobquest.test;

import dev.bobquest.Bobquest;
import dev.bobquest.blessing.Blessing;
import dev.bobquest.blessing.Blessings;
import dev.bobquest.blessing.ShrineBlock;
import dev.bobquest.registry.ModBlocks;
import dev.bobquest.skill.Skill;
import dev.bobquest.skill.SkillService;
import dev.bobquest.structure.StarterTavern;
import dev.bobquest.structure.gen.Blueprint;
import dev.bobquest.structure.gen.BuildingType;
import dev.bobquest.structure.gen.Shrines;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.EffectCures;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

// Run with: gradlew runGameTestServer
@GameTestHolder(Bobquest.MODID)
@PrefixGameTestTemplate(false)
public class BlessingTests {
    private static final BlockPos SPOT = new BlockPos(2, 1, 2);

    @GameTest(template = "empty")
    public static void prayingReplacesTheBlessing(GameTestHelper helper) {
        ServerPlayer player = PartyTests.player(helper);
        BlockPos altar = helper.absolutePos(SPOT);
        helper.getLevel().setBlockAndUpdate(altar, ModBlocks.SHRINE.get().defaultBlockState().setValue(ShrineBlock.BLESSING, Blessing.WARD));
        helper.assertTrue(ShrineBlock.pray(player, altar, helper.getLevel().getBlockState(altar).getValue(ShrineBlock.BLESSING)), "blessed");
        helper.assertValueEqual(Blessings.current(player), Blessing.WARD, "carries Ward");
        helper.assertTrue(player.getEffect(Blessing.WARD.effect()).isInfiniteDuration(), "lasts until death");
        helper.assertFalse(ShrineBlock.pray(player, altar, Blessing.WARD), "the same blessing again does nothing");
        helper.assertTrue(ShrineBlock.pray(player, altar, Blessing.WIND), "a different shrine");
        helper.assertValueEqual(Blessings.current(player), Blessing.WIND, "carries Wind");
        helper.assertFalse(Blessings.has(player, Blessing.WARD), "Ward is gone: one at a time");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void milkAndTotemsKeepTheBlessing(GameTestHelper helper) {
        ServerPlayer player = PartyTests.player(helper);
        Blessings.bless(player, Blessing.HUNT);
        player.removeEffectsCuredBy(EffectCures.MILK);
        player.removeEffectsCuredBy(EffectCures.PROTECTED_BY_TOTEM);
        helper.assertTrue(Blessings.has(player, Blessing.HUNT), "still blessed");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void attributeBlessings(GameTestHelper helper) {
        ServerPlayer player = PartyTests.player(helper);
        double armor = player.getAttributeValue(Attributes.ARMOR);
        double speed = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
        Blessings.bless(player, Blessing.WARD);
        helper.assertValueEqual(player.getAttributeValue(Attributes.ARMOR), armor + 2, "Ward: +2 armor");
        Blessings.bless(player, Blessing.WIND);
        helper.assertValueEqual(player.getAttributeValue(Attributes.ARMOR), armor, "Ward's armor goes with it");
        helper.assertTrue(Math.abs(player.getAttributeValue(Attributes.MOVEMENT_SPEED) - speed * 1.1) < 1e-6, "Wind: 10% faster");
        Blessings.bless(player, Blessing.STONE);
        helper.assertTrue(Math.abs(player.getAttributeValue(Attributes.BLOCK_BREAK_SPEED) - 1.2) < 1e-6, "Stone: mines 20% faster");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void huntHitsHarder(GameTestHelper helper) {
        ServerPlayer player = PartyTests.player(helper);
        Blessings.bless(player, Blessing.HUNT);
        Pig pig = helper.spawn(EntityType.PIG, SPOT);
        pig.hurt(player.damageSources().playerAttack(player), 5.0f);
        helper.assertValueEqual(pig.getHealth(), 10.0f - 5.5f, "10% more damage");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void learningGivesMoreXp(GameTestHelper helper) {
        ServerPlayer player = PartyTests.player(helper);
        SkillService.grant(player, Skill.MINING, 100);
        Blessings.bless(player, Blessing.LEARNING);
        SkillService.grant(player, Skill.MINING, 100);
        helper.assertValueEqual(SkillService.data(player).xp(Skill.MINING), 210L, "100 plain, then 110 blessed");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void nightAndHearthTick(GameTestHelper helper) {
        ServerPlayer player = PartyTests.player(helper);
        Blessings.bless(player, Blessing.NIGHT);
        Blessing.NIGHT.effect().value().applyEffectTick(player, 0);
        helper.assertTrue(player.hasEffect(MobEffects.NIGHT_VISION), "Night: sees in the dark");

        Blessings.bless(player, Blessing.HEARTH);
        player.setHealth(10);
        player.tickCount = Blessings.HEARTH_INTERVAL * 7;
        player.getFoodData().setFoodLevel(Blessings.HEARTH_MIN_FOOD);
        Blessing.HEARTH.effect().value().applyEffectTick(player, 0);
        helper.assertValueEqual(player.getHealth(), 10.0f, "no healing while hungry");
        player.getFoodData().setFoodLevel(20);
        Blessing.HEARTH.effect().value().applyEffectTick(player, 0);
        helper.assertValueEqual(player.getHealth(), 10.0f + Blessings.HEARTH_HEAL, "Hearth heals when fed");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void wildShrinesHoldTheRightBlessings(GameTestHelper helper) {
        Set<Blessing> found = EnumSet.noneOf(Blessing.class);
        for (long seed = 0; seed < 200; seed++) {
            Blueprint b = BuildingType.SHRINE.generate(seed);
            Blessing blessing = Shrines.blessingIn(b);
            helper.assertTrue(blessing != null, "seed " + seed + " has an altar");
            helper.assertValueEqual(blessing, Shrines.blessingOf(seed), "blessingOf matches the build, seed " + seed);
            helper.assertFalse(blessing.atSpawn(), "seed " + seed + ": " + blessing + " is only at spawn");
            found.add(blessing);
        }
        helper.assertValueEqual(found.size(), 5, "all five wild blessings turn up: " + found);
        RandomSource random = RandomSource.create(42);
        for (int i = 0; i < 200; i++) {
            Blessing near = Shrines.blessingOf(Shrines.seed(random, new BlockPos(300, 0, -200)));
            helper.assertFalse(near.rare(), "no " + near + " near spawn");
        }
        helper.succeed();
    }

    @GameTest(template = "empty_tavern")
    public static void spawnShrinesFaceTheTavern(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // A tavern whose lower corner would be at (4, 1, 11): shrines go 4 to 9 blocks north of it.
        BlockPos spawn = helper.absolutePos(new BlockPos(4 + 4, 1 + 1, 11 + 6));
        List<BlockPos> altars = StarterTavern.buildShrines(level, spawn);
        List<Blessing> expected = List.of(Blessing.STONE, Blessing.WARD, Blessing.HEARTH);
        helper.assertValueEqual(altars.size(), 3, "three shrines");
        for (int i = 0; i < 3; i++) {
            BlockPos altar = altars.get(i);
            BlockState state = level.getBlockState(altar);
            helper.assertTrue(state.is(ModBlocks.SHRINE.get()), "altar " + i + " placed at " + altar);
            helper.assertValueEqual(state.getValue(ShrineBlock.BLESSING), expected.get(i), "altar " + i + " blessing");
            BlockPos front = altar.south();
            helper.assertTrue(level.getBlockState(front).isAir() && level.getBlockState(front.above()).isAir(),
                    "room to stand in front of altar " + i);
            helper.assertTrue(level.getBlockState(front.below()).isSolid(), "floor in front of altar " + i);
        }
        helper.succeed();
    }
}
