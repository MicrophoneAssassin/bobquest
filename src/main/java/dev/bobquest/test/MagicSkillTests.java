package dev.bobquest.test;

import dev.bobquest.Bobquest;
import dev.bobquest.Config;
import dev.bobquest.perk.PerkList;
import dev.bobquest.perk.PerkSupport;
import dev.bobquest.skill.Skill;
import dev.bobquest.skill.SkillEvents;
import dev.bobquest.skill.SkillService;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.capabilities.magic.SummonManager;
import io.redspace.ironsspellbooks.entity.mobs.SummonedPolarBear;
import io.redspace.ironsspellbooks.entity.spells.shield.ShieldEntity;
import io.redspace.ironsspellbooks.registries.ItemRegistry;
import io.redspace.ironsspellbooks.registries.MobEffectRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Sorcery and Mending: where their XP comes from and what their perks do. */
@GameTestHolder(Bobquest.MODID)
@PrefixGameTestTemplate(false)
public class MagicSkillTests {
    private static final BlockPos SPOT = new BlockPos(2, 1, 2);
    /** New players can't be hurt for 60 ticks. */
    private static final int VULNERABLE = 61;

    // ---- Sorcery ----

    @GameTest(template = "empty")
    public static void spellsTrainSorcery(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, SPOT);
        pig.hurt(spell(player), 4);
        assertXp(helper, player, Skill.SORCERY, 4 * 6, "damage");
        pig.invulnerableTime = 0;
        pig.hurt(spell(player), 100);
        assertXp(helper, player, Skill.SORCERY, 4 * 6 + 10 * 6 + 10 * 2.5, "and a kill");
        assertXp(helper, player, Skill.BLADES, 0, "Blades");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void sorceryPerksRaiseDamage(GameTestHelper helper) {
        ServerPlayer player = player(helper, PerkList.SORCERY_KINDLED, PerkList.SORCERY_OPENING_SALVO, PerkList.SORCERY_WILD_SURGE);
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, SPOT);
        try {
            PerkSupport.forcedRolls = false;
            pig.hurt(spell(player), 2);
            near(helper, pig.getHealth(), 10 - 2 * 1.05 * 1.25, "unhurt target");
            float before = pig.getHealth();
            pig.invulnerableTime = 0;
            PerkSupport.forcedRolls = true;
            pig.hurt(spell(player), 2);
            near(helper, pig.getHealth(), before - 2 * 1.05 * 1.5, "hurt target and a surge");
        } finally {
            PerkSupport.forcedRolls = null;
        }
        helper.succeed();
    }

    @GameTest(template = "empty_large")
    public static void spellKillsBurstAndGiveMana(GameTestHelper helper) {
        ServerPlayer player = player(helper, PerkList.SORCERY_VOLATILE, PerkList.SORCERY_MANA_SIPHON);
        at(helper, player, 1.5, 1.5);
        Zombie killed = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, SPOT);
        Zombie beside = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, SPOT.east());
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, SPOT.south());
        MagicData.getPlayerMagicData(player).setMana(10);
        // The same spell hits both, so the second zombie is briefly immune when the burst comes.
        beside.hurt(spell(player), 5);
        float before = beside.getHealth();
        killed.hurt(spell(player), 100);
        near(helper, MagicData.getPlayerMagicData(player).getMana(), 25, "mana");
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(beside.getHealth() < before - 2, "the burst hurt the zombie beside it");
            helper.assertValueEqual(pig.getHealth(), pig.getMaxHealth(), "the pig's health");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void sorceryPerksHelpCasting(GameTestHelper helper) {
        ServerPlayer player = player(helper, PerkList.SORCERY_DEEP_RESERVES, PerkList.SORCERY_SWIFT_WORDS,
                PerkList.SORCERY_STEADY_FLOW, PerkList.MENDING_LOYAL_COMPANIONS);
        NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(player));
        near(helper, player.getAttributeValue(AttributeRegistry.MAX_MANA), 130, "max mana");
        near(helper, player.getAttributeValue(AttributeRegistry.CAST_TIME_REDUCTION), 1.15, "cast time");
        near(helper, player.getAttributeValue(AttributeRegistry.COOLDOWN_REDUCTION), 1.15, "cooldowns");
        near(helper, player.getAttributeValue(AttributeRegistry.SUMMON_DAMAGE), 1.25, "summon damage");
        helper.succeed();
    }

    // ---- Mending: healing ----

    @GameTest(template = "empty")
    public static void healingTrainsMending(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        AbstractSpell heal = SpellRegistry.HEAL_SPELL.get();
        float amount = heal.getSpellPower(1, player);
        player.setHealth(5);
        cast(player, heal);
        near(helper, player.getHealth(), 5 + amount, "health");
        assertXp(helper, player, Skill.MENDING, amount * 9, "health given back");
        long before = SkillService.data(player).xp(Skill.MENDING);
        player.setHealth(19);
        cast(player, heal);
        helper.assertValueEqual(SkillService.data(player).xp(Skill.MENDING) - before, scaled(9), "XP for the one missing point");
        cast(player, heal);
        helper.assertValueEqual(SkillService.data(player).xp(Skill.MENDING) - before, scaled(9), "no XP at full health");
        helper.succeed();
    }

    @GameTest(template = "empty_large")
    public static void healingPerks(GameTestHelper helper) {
        ServerPlayer healer = player(helper, PerkList.MENDING_GENTLE_HANDS, PerkList.MENDING_TRIAGE, PerkList.MENDING_LASTING_CARE,
                PerkList.MENDING_OVERFLOW, PerkList.MENDING_SHARED_RELIEF);
        ServerPlayer friend = player(helper);
        PartyTests.party(healer, friend);
        at(helper, healer, 1.5, 1.5);
        at(helper, friend, 3.5, 3.5);
        AbstractSpell heal = SpellRegistry.HEAL_SPELL.get();
        double total = heal.getSpellPower(1, healer) * 1.1 * 1.3;
        healer.setHealth(2);
        friend.setHealth(2);
        cast(healer, heal);
        near(helper, healer.getHealth(), 2 + total, "stronger below half health");
        near(helper, friend.getHealth(), 2 + total / 2, "the party member gets half");
        assertXp(helper, healer, Skill.MENDING, total * 9 + total / 2 * 9, "both count");
        helper.assertTrue(healer.hasEffect(MobEffects.REGENERATION), "regeneration");
        helper.assertFalse(healer.hasEffect(MobEffects.ABSORPTION), "nothing to spare");
        healer.setHealth(19);
        cast(healer, heal);
        near(helper, healer.getAbsorptionAmount(), 4, "two golden hearts");
        PartyTests.disband(healer, friend);
        helper.succeed();
    }

    @GameTest(template = "empty_large", timeoutTicks = 200)
    public static void lifekeeperSavesAPartyMember(GameTestHelper helper) {
        ServerPlayer healer = player(helper, PerkList.MENDING_LIFEKEEPER);
        ServerPlayer friend = player(helper);
        PartyTests.party(healer, friend);
        helper.runAfterDelay(VULNERABLE, () -> {
            at(helper, healer, 1.5, 1.5);
            at(helper, friend, 3.5, 3.5);
            friend.hurt(friend.damageSources().starve(), 100);
            helper.assertTrue(friend.isAlive(), "saved");
            near(helper, friend.getHealth(), 6, "three hearts");
            friend.invulnerableTime = 0;
            friend.hurt(friend.damageSources().starve(), 100);
            helper.assertFalse(friend.isAlive(), "only once in a while");
            PartyTests.disband(healer, friend);
            helper.succeed();
        });
    }

    // ---- Mending: protection. Fortify reaches 8 blocks, so these run apart from other tests. ----

    @GameTest(template = "empty_large", batch = "protection", timeoutTicks = 200)
    public static void protectiveSpellsTrainMending(GameTestHelper helper) {
        ServerPlayer caster = player(helper);
        ServerPlayer friend = player(helper);
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, SPOT);
        helper.runAfterDelay(VULNERABLE, () -> {
            at(helper, caster, 1.5, 1.5);
            at(helper, friend, 3.5, 3.5);
            cast(caster, SpellRegistry.FORTIFY_SPELL.get());
            helper.assertTrue(friend.getAbsorptionAmount() >= 4, "Fortify reaches the other player");
            friend.hurt(zombie.damageSources().mobAttack(zombie), 3);
            assertXp(helper, caster, Skill.MENDING, 3 * 8, "Fortify stopped 3");
            assertXp(helper, friend, Skill.MENDING, 0, "the one protected");

            SkillService.data(caster).reset();
            caster.removeAllEffects();
            caster.setAbsorptionAmount(0);
            cast(caster, SpellRegistry.OAKSKIN_SPELL.get());
            caster.hurt(zombie.damageSources().mobAttack(zombie), 10);
            assertXp(helper, caster, Skill.MENDING, 10 * 0.2 * 8, "Oakskin stopped a fifth of 10");

            SkillService.data(caster).reset();
            ShieldEntity wall = wall(helper, caster);
            wall.takeDamage(zombie.damageSources().mobAttack(zombie), 5, null);
            assertXp(helper, caster, Skill.MENDING, 5 * 8, "the wall stopped 5");
            wall.takeDamage(friend.damageSources().playerAttack(friend), 5, null);
            assertXp(helper, caster, Skill.MENDING, 5 * 8, "players don't count");
            wall.discard();
            helper.succeed();
        });
    }

    @GameTest(template = "empty_large", batch = "protection")
    public static void perksRaiseSpellLevels(GameTestHelper helper) {
        ServerPlayer caster = player(helper, PerkList.MENDING_STRONG_BARRIERS);
        at(helper, caster, 2.5, 2.5);
        AbstractSpell fortify = SpellRegistry.FORTIFY_SPELL.get();
        cast(caster, fortify);
        helper.assertValueEqual(caster.getEffect(MobEffectRegistry.FORTIFY).getAmplifier(), (int) fortify.getSpellPower(3, caster) - 1, "Fortify two levels up");
        SkillService.data(caster).grantPerk(PerkList.SORCERY_GRAND_SORCERER);
        ShieldEntity wall = wall(helper, caster);
        near(helper, wall.getHealth(), 10 + SpellRegistry.SHIELD_SPELL.get().getSpellPower(4, caster), "and the capstone's one more");
        wall.discard();
        helper.succeed();
    }

    // ---- Mending: summons ----

    @GameTest(template = "empty_large")
    public static void summonsTrainMending(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        at(helper, player, 1.5, 1.5);
        SummonedPolarBear bear = bear(helper, player);
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, SPOT.east());
        bear.doHurtTarget(pig); // 6 damage
        near(helper, pig.getHealth(), 4, "the bear's bite");
        assertXp(helper, player, Skill.MENDING, 6 * 3, "half for damage");
        pig.invulnerableTime = 0;
        bear.doHurtTarget(pig);
        assertXp(helper, player, Skill.MENDING, 6 * 3 + 6 * 3 + 10 * 1.25, "half for a kill");
        assertXp(helper, player, Skill.SORCERY, 0, "Sorcery");

        ServerPlayer other = player(helper);
        bear.hurt(spell(other), 5);
        assertXp(helper, other, Skill.SORCERY, 0, "hurting a player's summon");
        bear.discard();
        helper.succeed();
    }

    @GameTest(template = "empty_large")
    public static void summonPerks(GameTestHelper helper) {
        ServerPlayer player = player(helper, PerkList.MENDING_LOYAL_COMPANIONS, PerkList.MENDING_LIFE_BOND, PerkList.SORCERY_KINDLED);
        at(helper, player, 1.5, 1.5);
        NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(player));
        SummonedPolarBear bear = bear(helper, player);
        near(helper, bear.getMaxHealth(), 30 * 1.25, "the bear's max health");
        near(helper, bear.getHealth(), 30 * 1.25, "the bear's health");
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, SPOT.east());
        player.setHealth(10);
        bear.doHurtTarget(pig);
        near(helper, pig.getHealth(), 10 - 6 * 1.25, "a quarter more damage, and none from Sorcery");
        near(helper, player.getHealth(), 10 + 6 * 1.25 * 0.15, "the summoner is healed");
        bear.discard();
        helper.succeed();
    }

    // ---- Shared kills ----

    @GameTest(template = "empty_large")
    public static void staffHoldersShareKillsInTheirBetterSkill(GameTestHelper helper) {
        ServerPlayer killer = player(helper);
        ServerPlayer mender = player(helper);
        ServerPlayer sorcerer = player(helper);
        PartyTests.party(killer, mender, sorcerer);
        at(helper, killer, 1.5, 1.5);
        at(helper, mender, 3.5, 3.5);
        at(helper, sorcerer, 3.5, 1.5);
        for (ServerPlayer each : new ServerPlayer[] {mender, sorcerer}) {
            each.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ItemRegistry.GRAYBEARD_STAFF.get()));
        }
        SkillService.data(mender).setXp(Skill.MENDING, 100);
        helper.spawnWithNoFreeWill(EntityType.PIG, SPOT).hurt(spell(killer), 100);
        assertXp(helper, mender, Skill.MENDING, 100 + 12.5, "Mending is higher");
        assertXp(helper, sorcerer, Skill.SORCERY, 12.5, "Sorcery when neither is");
        PartyTests.disband(killer, mender, sorcerer);
        helper.succeed();
    }

    // ---- Digging spells ----

    @GameTest(template = "empty")
    public static void diggingSpellsDontTrainMining(GameTestHelper helper) {
        ServerPlayer player = miner(helper);
        BlockPos ore = helper.absolutePos(SPOT);
        MagicTests.standOver(player, ore);
        helper.setBlock(SPOT, Blocks.COAL_ORE);
        PerkSupport.forcedRolls = true;
        try {
            MagicTests.dig(player);
        } finally {
            PerkSupport.forcedRolls = null;
        }
        helper.assertBlockPresent(Blocks.AIR, SPOT);
        int coal = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(ore).inflate(1),
                e -> e.getItem().is(Items.COAL)).stream().mapToInt(e -> e.getItem().getCount()).sum();
        helper.assertValueEqual(coal, 1, "coal, not doubled by the perk");
        assertXp(helper, player, Skill.MINING, 0, "Mining");

        helper.setBlock(SPOT, Blocks.COAL_ORE);
        SkillEvents.markPlaced(helper.getLevel(), ore);
        MagicTests.dig(player);
        helper.assertFalse(SkillEvents.isPlaced(helper.getLevel(), ore), "the placed mark is gone with the block");
        helper.setBlock(SPOT, Blocks.COAL_ORE);
        player.gameMode.destroyBlock(ore);
        helper.assertTrue(SkillService.data(player).xp(Skill.MINING) > 0, "the pickaxe itself still trains Mining");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void theHammerSpellDoesntTrainMining(GameTestHelper helper) {
        ServerPlayer player = miner(helper);
        BlockPos stone = helper.absolutePos(SPOT);
        MagicTests.standOver(player, stone);
        helper.setBlock(SPOT, Blocks.STONE);
        cast(player, SpellRegistry.SPECTRAL_HAMMER_SPELL.get());
        helper.assertBlockPresent(Blocks.STONE, SPOT); // it falls a moment later
        helper.runAfterDelay(20, () -> {
            helper.assertBlockPresent(Blocks.AIR, SPOT);
            assertXp(helper, player, Skill.MINING, 0, "Mining");
            helper.succeed();
        });
    }

    // ---- Helpers ----

    private static ServerPlayer player(GameTestHelper helper, String... perks) {
        ServerPlayer player = PartyTests.player(helper);
        for (String perk : perks) {
            SkillService.data(player).grantPerk(perk);
        }
        return player;
    }

    private static ServerPlayer miner(GameTestHelper helper) {
        ServerPlayer player = player(helper, PerkList.MINING_DOUBLE_ORE);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
        return player;
    }

    /** Damage from a spell that names its caster as what hit. */
    private static DamageSource spell(ServerPlayer caster) {
        return SpellRegistry.SONIC_BOOM_SPELL.get().getDamageSource(caster);
    }

    /** Casts a level 1 spell the way a spellbook does, free and without a cooldown. */
    private static void cast(ServerPlayer caster, AbstractSpell spell) {
        spell.castSpell(caster.level(), 1, caster, CastSource.COMMAND, false);
    }

    private static ShieldEntity wall(GameTestHelper helper, ServerPlayer caster) {
        cast(caster, SpellRegistry.SHIELD_SPELL.get());
        return helper.getLevel().getEntitiesOfClass(ShieldEntity.class, caster.getBoundingBox().inflate(5)).getFirst();
    }

    private static SummonedPolarBear bear(GameTestHelper helper, ServerPlayer owner) {
        SummonedPolarBear bear = new SummonedPolarBear(helper.getLevel(), owner);
        bear.setNoAi(true);
        bear.setPos(helper.absoluteVec(Vec3.atBottomCenterOf(SPOT)));
        helper.getLevel().addFreshEntity(bear);
        SummonManager.setOwner(bear, owner);
        return bear;
    }

    private static void at(GameTestHelper helper, ServerPlayer player, double x, double z) {
        Vec3 pos = helper.absoluteVec(new Vec3(x, 1, z));
        player.moveTo(pos.x, pos.y, pos.z);
    }

    /** XP is rounded at each gain, so a few gains can be a point off. */
    private static void assertXp(GameTestHelper helper, ServerPlayer player, Skill skill, double base, String what) {
        long xp = SkillService.data(player).xp(skill);
        helper.assertTrue(Math.abs(xp - scaled(base)) <= (base == 0 ? 0 : 1), what + ": expected " + scaled(base) + " " + skill.id() + " XP, got " + xp);
    }

    private static void near(GameTestHelper helper, double actual, double expected, String what) {
        helper.assertTrue(Math.abs(actual - expected) < 0.02, what + ": expected " + expected + ", got " + actual);
    }

    private static long scaled(double baseXp) {
        return Math.round(baseXp * Config.SKILL_XP_MULTIPLIER.get());
    }
}
