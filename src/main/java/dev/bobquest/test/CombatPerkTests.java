package dev.bobquest.test;

import dev.bobquest.Bobquest;
import dev.bobquest.perk.CombatPerks;
import dev.bobquest.perk.PerkList;
import dev.bobquest.perk.PerkSupport;
import dev.bobquest.skill.SkillData;
import dev.bobquest.skill.SkillService;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.CriticalHitEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

// Run with: gradlew runGameTestServer
@GameTestHolder(Bobquest.MODID)
@PrefixGameTestTemplate(false)
public class CombatPerkTests {
    private static final BlockPos SPOT = new BlockPos(1, 1, 1);
    private static final BlockPos NEXT = new BlockPos(2, 1, 1);

    // ---- Blades ----

    @GameTest(template = "empty")
    public static void keenEdgeAndExecutioner(GameTestHelper helper) {
        ServerPlayer player = perkPlayer(helper, Items.IRON_SWORD, PerkList.BLADES_KEEN_EDGE, PerkList.BLADES_EXECUTIONER);
        Pig healthy = helper.spawn(EntityType.PIG, SPOT);
        hit(player, healthy, 4.0f);
        assertHealth(helper, healthy, 10.0f - 4.0f * 1.05f, "keen edge");

        Pig weak = helper.spawn(EntityType.PIG, NEXT);
        weak.setHealth(2.0f); // below 25%
        hit(player, weak, 1.0f);
        assertHealth(helper, weak, 2.0f - 1.0f * 1.05f * 1.5f, "executioner");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void swordCritsMakeTargetsBleed(GameTestHelper helper) {
        ServerPlayer player = perkPlayer(helper, Items.IRON_SWORD, PerkList.BLADES_BLEED);
        Pig pig = helper.spawn(EntityType.PIG, SPOT);
        crit(player, pig);
        hit(player, pig, 2.0f);
        helper.assertTrue(CombatPerks.isBleeding(pig), "pig should bleed after a crit");
        // 3 bleed ticks of 1 damage each, one second apart.
        helper.succeedWhen(() -> assertHealth(helper, pig, 10.0f - 2.0f - 3.0f, "after bleeding"));
    }

    @GameTest(template = "empty")
    public static void plainHitsDontBleed(GameTestHelper helper) {
        ServerPlayer player = perkPlayer(helper, Items.IRON_SWORD, PerkList.BLADES_BLEED);
        Pig pig = helper.spawn(EntityType.PIG, SPOT);
        hit(player, pig, 2.0f);
        helper.assertFalse(CombatPerks.isBleeding(pig), "no crit, no bleed");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void momentumBuildsOnKills(GameTestHelper helper) {
        ServerPlayer player = perkPlayer(helper, Items.IRON_SWORD, PerkList.BLADES_MOMENTUM);
        Pig first = helper.spawn(EntityType.PIG, SPOT);
        hit(player, first, 100.0f);
        helper.assertFalse(first.isAlive(), "first pig should die");
        Pig second = helper.spawn(EntityType.PIG, NEXT);
        hit(player, second, 4.0f);
        assertHealth(helper, second, 10.0f - 4.0f * 1.1f, "one stack of momentum");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void quickDrawSpeedsUpSwords(GameTestHelper helper) {
        ServerPlayer player = perkPlayer(helper, Items.IRON_SWORD, PerkList.BLADES_QUICK_DRAW);
        NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(player));
        helper.assertTrue(player.getAttribute(Attributes.ATTACK_SPEED).hasModifier(Bobquest.id("quick_draw")), "sword in hand");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_AXE));
        NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(player));
        helper.assertFalse(player.getAttribute(Attributes.ATTACK_SPEED).hasModifier(Bobquest.id("quick_draw")), "axe in hand");
        helper.succeed();
    }

    // ---- Axes ----

    @GameTest(template = "empty")
    public static void heavyBlowsAndBerserk(GameTestHelper helper) {
        ServerPlayer player = perkPlayer(helper, Items.IRON_AXE, PerkList.AXES_HEAVY_BLOWS, PerkList.AXES_BERSERK);
        Pig calm = helper.spawn(EntityType.PIG, SPOT);
        hit(player, calm, 4.0f);
        assertHealth(helper, calm, 10.0f - 4.0f * 1.05f, "heavy blows");

        player.setHealth(8.0f); // below half
        Pig angry = helper.spawn(EntityType.PIG, NEXT);
        hit(player, angry, 4.0f);
        assertHealth(helper, angry, 10.0f - 4.0f * 1.05f * 1.2f, "berserk");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void sunderIgnoresArmorOnCrits(GameTestHelper helper) {
        ServerPlayer player = perkPlayer(helper, Items.IRON_AXE, PerkList.AXES_SUNDER);
        Husk husk = armoredHusk(helper, SPOT);
        crit(player, husk);
        hit(player, husk, 10.0f);
        assertHealth(helper, husk, husk.getMaxHealth() - 10.0f, "all damage gets through");

        Husk other = armoredHusk(helper, NEXT);
        CombatPerks.clearAttack();
        hit(player, other, 10.0f);
        helper.assertTrue(other.getHealth() > other.getMaxHealth() - 10.0f, "armor works without a crit");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void armorCrusherLowersArmor(GameTestHelper helper) {
        ServerPlayer player = perkPlayer(helper, Items.IRON_AXE, PerkList.AXES_ARMOR_CRUSHER);
        Husk husk = helper.spawn(EntityType.HUSK, SPOT);
        int before = husk.getArmorValue();
        hit(player, husk, 1.0f);
        helper.assertValueEqual(husk.getArmorValue(), Math.max(0, before - 2), "armor after crush");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void cleaveHitsANearbyEnemy(GameTestHelper helper) {
        ServerPlayer player = perkPlayer(helper, Items.IRON_AXE, PerkList.AXES_CLEAVE);
        Pig pig = helper.spawn(EntityType.PIG, SPOT);
        Husk husk = helper.spawn(EntityType.HUSK, NEXT);
        hit(player, pig, 8.0f);
        helper.assertTrue(husk.getHealth() < husk.getMaxHealth(), "the husk should take cleave damage");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void bloodlustHealsOnKill(GameTestHelper helper) {
        ServerPlayer player = perkPlayer(helper, Items.IRON_AXE, PerkList.AXES_BLOODLUST);
        player.setHealth(10.0f);
        Pig pig = helper.spawn(EntityType.PIG, SPOT);
        hit(player, pig, 100.0f);
        helper.assertValueEqual(player.getHealth(), 14.0f, "health after the kill");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void headsmanDropsHeads(GameTestHelper helper) {
        ServerPlayer player = perkPlayer(helper, Items.IRON_AXE, PerkList.AXES_HEADSMAN);
        Husk husk = helper.spawn(EntityType.HUSK, SPOT);
        PerkSupport.forcedRolls = true;
        try {
            hit(player, husk, 100.0f);
        } finally {
            PerkSupport.forcedRolls = null;
        }
        helper.assertItemEntityPresent(Items.ZOMBIE_HEAD, SPOT, 3.0);
        helper.succeed();
    }

    // ---- Helpers ----

    private static ServerPlayer perkPlayer(GameTestHelper helper, Item weapon, String... perks) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(weapon));
        SkillData data = SkillService.data(player);
        data.reset();
        for (String perk : perks) {
            data.grantPerk(perk);
        }
        return player;
    }

    private static Husk armoredHusk(GameTestHelper helper, BlockPos pos) {
        Husk husk = helper.spawn(EntityType.HUSK, pos);
        husk.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
        return husk;
    }

    /** A melee hit as the player, without the full attack swing. */
    private static void hit(ServerPlayer player, LivingEntity target, float amount) {
        target.invulnerableTime = 0;
        target.hurt(player.damageSources().playerAttack(player), amount);
    }

    /** Tells the perks the player's next hit on the target is a critical, as a real attack would. */
    private static void crit(ServerPlayer player, LivingEntity target) {
        NeoForge.EVENT_BUS.post(new CriticalHitEvent(player, target, 1.5f, true));
    }

    private static void assertHealth(GameTestHelper helper, LivingEntity entity, float expected, String what) {
        helper.assertTrue(Math.abs(entity.getHealth() - expected) < 0.01f,
                what + ": expected health " + expected + ", was " + entity.getHealth());
    }
}
