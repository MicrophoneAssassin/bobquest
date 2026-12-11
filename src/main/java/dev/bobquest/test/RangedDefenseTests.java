package dev.bobquest.test;

import dev.bobquest.Bobquest;
import dev.bobquest.Config;
import dev.bobquest.perk.PerkList;
import dev.bobquest.perk.PerkSupport;
import dev.bobquest.skill.Skill;
import dev.bobquest.skill.SkillData;
import dev.bobquest.skill.SkillService;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

// Run with: gradlew runGameTestServer
@GameTestHolder(Bobquest.MODID)
@PrefixGameTestTemplate(false)
public class RangedDefenseTests {
    private static final BlockPos SPOT = new BlockPos(1, 1, 1);
    /** New players can't be hurt for their first 60 ticks. */
    private static final int SPAWN_PROTECTION = 61;

    // ---- Archery ----

    @GameTest(template = "empty")
    public static void arrowHitsGiveArcheryXp(GameTestHelper helper) {
        ServerPlayer player = perkPlayer(helper);
        Pig pig = helper.spawn(EntityType.PIG, SPOT);
        shoot(player, pig, 4.0f, pig.getY() + 0.2);
        helper.assertValueEqual(SkillService.data(player).xp(Skill.ARCHERY), scaled(4 * 6), "archery XP");
        helper.assertValueEqual(SkillService.data(player).xp(Skill.BLADES), 0L, "no melee XP");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void steadyAimAndHeadshots(GameTestHelper helper) {
        ServerPlayer player = perkPlayer(helper, PerkList.ARCHERY_STEADY_AIM, PerkList.ARCHERY_HEADSHOT);
        Pig body = helper.spawn(EntityType.PIG, SPOT);
        shoot(player, body, 4.0f, body.getY() + 0.2);
        assertHealth(helper, body, 10.0f - 4.0f * 1.05f, "body shot");

        Pig head = helper.spawn(EntityType.PIG, new BlockPos(2, 1, 1));
        shoot(player, head, 4.0f, head.getEyeY());
        assertHealth(helper, head, 10.0f - 4.0f * 1.05f * 1.5f, "headshot");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void longShotsHitHarder(GameTestHelper helper) {
        ServerPlayer player = perkPlayer(helper, PerkList.ARCHERY_LONG_SHOT);
        Pig pig = helper.spawn(EntityType.PIG, SPOT);
        Arrow arrow = arrowAt(player, pig, pig.getY() + 0.2);
        // Shot from 30 blocks away: 20 blocks past the start of the bonus, +40%.
        arrow.getPersistentData().putDouble(Bobquest.MODID + ":shot_from_x", pig.getX() + 30);
        arrow.getPersistentData().putDouble(Bobquest.MODID + ":shot_from_y", pig.getY());
        arrow.getPersistentData().putDouble(Bobquest.MODID + ":shot_from_z", pig.getZ());
        pig.hurt(player.damageSources().arrow(arrow, player), 4.0f);
        assertHealth(helper, pig, 10.0f - 4.0f * 1.4f, "long shot");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void fletcherRefundsArrowsAndDeadeyePierces(GameTestHelper helper) {
        ServerPlayer player = perkPlayer(helper, PerkList.ARCHERY_FLETCHER, PerkList.ARCHERY_DEADEYE);
        Arrow arrow = new Arrow(helper.getLevel(), player, new ItemStack(Items.ARROW), null);
        arrow.setCritArrow(true);
        PerkSupport.forcedRolls = true;
        try {
            helper.getLevel().addFreshEntity(arrow);
        } finally {
            PerkSupport.forcedRolls = null;
        }
        helper.assertValueEqual(player.getInventory().countItem(Items.ARROW), 1, "refunded arrows");
        helper.assertValueEqual(arrow.pickup, AbstractArrow.Pickup.CREATIVE_ONLY, "refunded arrow can't be picked up");
        helper.assertValueEqual((int) arrow.getPierceLevel(), 1, "pierce level");
        arrow.discard();
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void volleyFiresTwoMoreArrows(GameTestHelper helper) {
        ServerPlayer player = perkPlayer(helper, PerkList.ARCHERY_VOLLEY);
        Arrow arrow = new Arrow(helper.getLevel(), player, new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
        arrow.shootFromRotation(player, 0.0f, 0.0f, 0.0f, 3.0f, 1.0f);
        PerkSupport.forcedRolls = true;
        try {
            helper.getLevel().addFreshEntity(arrow);
        } finally {
            PerkSupport.forcedRolls = null;
        }
        helper.succeedWhen(() -> helper.assertValueEqual(
                helper.getLevel().getEntities(EntityType.ARROW, a -> a.getOwner() == player).size(), 3, "arrows in flight"));
    }

    // ---- Defense ----

    @GameTest(template = "empty")
    public static void mobHitsGiveDefenseXp(GameTestHelper helper) {
        ServerPlayer player = perkPlayer(helper);
        Husk husk = helper.spawn(EntityType.HUSK, SPOT);
        helper.runAfterDelay(SPAWN_PROTECTION, () -> {
            player.hurt(player.damageSources().mobAttack(husk), 4.0f);
            helper.assertValueEqual(SkillService.data(player).xp(Skill.DEFENSE), scaled(4 * 5), "defense XP");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void toughenedAndUnshakable(GameTestHelper helper) {
        ServerPlayer player = perkPlayer(helper, PerkList.DEFENSE_TOUGHENED, PerkList.DEFENSE_UNSHAKABLE);
        NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(player));
        helper.assertValueEqual(player.getAttributeValue(Attributes.ARMOR), 1.0, "armor");
        helper.assertValueEqual(player.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), 0.5, "knockback resistance");
        SkillService.data(player).resetPerks();
        NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(player));
        helper.assertValueEqual(player.getAttributeValue(Attributes.ARMOR), 0.0, "armor after reset");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void thickSkinNeedsFullArmor(GameTestHelper helper) {
        ServerPlayer player = perkPlayer(helper, PerkList.DEFENSE_THICK_SKIN);
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.LEATHER_CHESTPLATE));
        player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.LEATHER_LEGGINGS));
        player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.LEATHER_BOOTS));
        helper.runAfterDelay(SPAWN_PROTECTION, () -> {
            // Starving ignores armor, so only the perk changes the number.
            player.hurt(player.damageSources().starve(), 10.0f);
            assertHealth(helper, player, 20.0f - 9.0f, "with a full set");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void secondWindAndLastStand(GameTestHelper helper) {
        ServerPlayer player = perkPlayer(helper, PerkList.DEFENSE_SECOND_WIND, PerkList.DEFENSE_LAST_STAND);
        helper.runAfterDelay(SPAWN_PROTECTION, () -> {
            player.hurt(player.damageSources().starve(), 15.0f);
            helper.assertTrue(player.hasEffect(MobEffects.REGENERATION), "second wind should start regeneration");
            player.invulnerableTime = 0;
            player.hurt(player.damageSources().starve(), 100.0f);
            helper.assertTrue(player.isAlive(), "last stand should save the player");
            assertHealth(helper, player, 2.0f, "left at one heart");
            helper.succeed();
        });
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

    /** An arrow owned by the player, sitting at the given height beside the target and not moving. */
    private static Arrow arrowAt(ServerPlayer player, LivingEntity target, double y) {
        Arrow arrow = new Arrow(player.level(), player, new ItemStack(Items.ARROW), null);
        arrow.setPos(new Vec3(target.getX(), y, target.getZ()));
        arrow.setDeltaMovement(Vec3.ZERO);
        return arrow;
    }

    private static void shoot(ServerPlayer player, LivingEntity target, float amount, double y) {
        target.invulnerableTime = 0;
        target.hurt(player.damageSources().arrow(arrowAt(player, target, y), player), amount);
    }

    private static long scaled(double baseXp) {
        return Math.round(baseXp * Config.SKILL_XP_MULTIPLIER.get());
    }

    private static void assertHealth(GameTestHelper helper, LivingEntity entity, float expected, String what) {
        helper.assertTrue(Math.abs(entity.getHealth() - expected) < 0.01f,
                what + ": expected health " + expected + ", was " + entity.getHealth());
    }
}
