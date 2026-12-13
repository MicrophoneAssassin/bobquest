package dev.bobquest.test;

import java.util.List;

import dev.bobquest.Bobquest;
import dev.bobquest.command.TestingCommand;
import dev.bobquest.discovery.Discovery;
import dev.bobquest.discovery.Place;
import dev.bobquest.economy.Coins;
import dev.bobquest.magic.Spells;
import dev.bobquest.magic.StarterMagic;
import dev.bobquest.magic.Wands;
import dev.bobquest.perk.SmithingPerks;
import dev.bobquest.skill.Skill;
import dev.bobquest.skill.SkillService;
import io.redspace.ironsspellbooks.IronsSpellbooks;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import io.redspace.ironsspellbooks.api.util.Utils;
import io.redspace.ironsspellbooks.damage.DamageSources;
import io.redspace.ironsspellbooks.entity.spells.acid_orb.AcidOrb;
import io.redspace.ironsspellbooks.entity.spells.poison_cloud.PoisonCloud;
import io.redspace.ironsspellbooks.registries.ItemRegistry;
import io.redspace.ironsspellbooks.registries.MobEffectRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** How Iron's Spells 'n Spellbooks fits in: party safety, weapon skills, places and loot. */
@GameTestHolder(Bobquest.MODID)
@PrefixGameTestTemplate(false)
public class MagicTests {
    private static final BlockPos SPOT = new BlockPos(2, 1, 2);
    /** New players can't be hurt for 60 ticks. */
    private static final int VULNERABLE = 61;

    // ---- The starter pack ----

    @GameTest(template = "empty")
    public static void everyoneStartsWithAMagesPackOnce(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.join(helper);
        player.getInventory().clearContent();
        helper.assertTrue(StarterMagic.welcome(player), "handed over the first time");
        ItemStack book = Utils.getPlayerSpellbookStack(player);
        helper.assertTrue(book != null && book.is(ItemRegistry.COPPER_SPELL_BOOK.get()), "the spellbook is worn");
        List<String> spells = ISpellContainer.get(book).getActiveSpells().stream()
                .map(slot -> slot.getSpell().getSpellResource().getPath() + " " + slot.getLevel()).toList();
        helper.assertValueEqual(spells, List.of("firebolt 1", "icicle 1", "heal 1"), "spells in the book");
        helper.assertValueEqual(player.getInventory().countItem(Wands.ALL.get("fire_wand").get()), 1, "wands");
        helper.assertValueEqual(player.getInventory().countItem(ItemRegistry.GRAYBEARD_STAFF.get()), 0, "staffs are for later");
        helper.assertFalse(StarterMagic.welcome(player), "only once");
        TestingCommand.giveKit(player, StarterMagic.KIT);
        helper.assertValueEqual(player.getInventory().countItem(ItemRegistry.COPPER_SPELL_BOOK.get()), 1, "a second book goes in the inventory");
        helper.succeed();
    }

    // ---- Party members ----

    /** The test server has PvP off, which would spare strangers too. */
    @BeforeBatch(batch = "party_spells")
    public static void allowPvp(ServerLevel level) {
        level.getServer().setPvpAllowed(true);
    }

    @AfterBatch(batch = "party_spells")
    public static void forbidPvp(ServerLevel level) {
        level.getServer().setPvpAllowed(false);
    }

    @GameTest(template = "empty_large", batch = "party_spells", timeoutTicks = 200)
    public static void spellsSparePartyMembers(GameTestHelper helper) {
        withParty(helper, (caster, friend, stranger) -> {
            DamageSource ray = SpellRegistry.RAY_OF_FROST_SPELL.get().getDamageSource(caster);
            helper.assertFalse(DamageSources.applyDamage(friend, 4, ray), "a spell hurt a party member");
            helper.assertTrue(DamageSources.applyDamage(stranger, 4, ray), "a spell hurts a stranger");
            // Earthquake and a few others hurt without asking who is a friend.
            helper.assertFalse(friend.hurt(SpellRegistry.EARTHQUAKE_SPELL.get().getDamageSource(caster), 4), "a quake hurt a party member");
            helper.assertValueEqual(friend.getHealth(), friend.getMaxHealth(), "the friend's health");
            helper.assertTrue(friend.hurt(caster.damageSources().playerAttack(caster), 1), "other attacks work as before");
            helper.succeed();
        });
    }

    @GameTest(template = "empty_large", batch = "party_spells", timeoutTicks = 200)
    public static void cloudsAndSplashesSparePartyMembers(GameTestHelper helper) {
        withParty(helper, (caster, friend, stranger) -> {
            Vec3 middle = friend.position().add(stranger.position()).scale(0.5);
            PoisonCloud cloud = new PoisonCloud(helper.getLevel());
            cloud.setOwner(caster);
            cloud.setRadius(3);
            cloud.setDuration(60);
            cloud.setDamage(1);
            cloud.moveTo(middle);
            helper.getLevel().addFreshEntity(cloud);

            AcidOrb orb = new AcidOrb(helper.getLevel(), caster);
            orb.setRendLevel(1);
            orb.setRendDuration(200);
            // It flies at the stranger from a step away, and the splash reaches the friend.
            Vec3 towards = helper.absoluteVec(new Vec3(4.2, 1, 4.5)).subtract(helper.absoluteVec(new Vec3(4.2, 1, 3.0)));
            orb.moveTo(stranger.position().subtract(towards).add(0, 1.2, 0));
            orb.setDeltaMovement(towards.normalize().scale(0.5));
            helper.getLevel().addFreshEntity(orb);

            helper.runAfterDelay(40, () -> {
                helper.assertTrue(stranger.hasEffect(MobEffects.POISON), "the cloud poisons a stranger");
                helper.assertFalse(friend.hasEffect(MobEffects.POISON), "the cloud poisoned a party member");
                helper.assertTrue(stranger.hasEffect(MobEffectRegistry.REND), "acid eats a stranger's armor");
                helper.assertFalse(friend.hasEffect(MobEffectRegistry.REND), "acid ate a party member's armor");
                cloud.discard();
                helper.succeed();
            });
        });
    }

    // ---- Weapons ----

    /** Many spells name the caster as what hit, which looks like a sword blow. */
    @GameTest(template = "empty")
    public static void spellsAreNotSwordBlows(GameTestHelper helper) {
        ServerPlayer player = PartyTests.player(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, SPOT);
        DamageSource boom = SpellRegistry.SONIC_BOOM_SPELL.get().getDamageSource(player);
        helper.assertTrue(Spells.isSpell(boom) && boom.getDirectEntity() == player, "a spell from the caster themselves");
        helper.assertFalse(Spells.isSpell(player.damageSources().playerAttack(player)), "a sword blow isn't a spell");
        helper.assertTrue(DamageSources.applyDamage(zombie, 5, boom), "the spell hits");
        helper.assertValueEqual(SkillService.data(player).xp(Skill.BLADES), 0L, "Blades XP from a spell");
        zombie.invulnerableTime = 0;
        zombie.hurt(player.damageSources().playerAttack(player), 2);
        helper.assertTrue(SkillService.data(player).xp(Skill.BLADES) > 0, "Blades XP from the sword");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void improvedRobesKeepTheirMagic(GameTestHelper helper) {
        ItemStack robe = new ItemStack(ItemRegistry.PYROMANCER_HELMET.get());
        double before = maxMana(robe);
        helper.assertTrue(before > 0, "a pyromancer's hood gives mana");
        SmithingPerks.applyQuality(robe, SmithingPerks.Quality.SUPERIOR);
        helper.assertValueEqual(maxMana(robe), before, "mana from a Superior hood");
        helper.succeed();
    }

    private static double maxMana(ItemStack stack) {
        double[] sum = {0};
        stack.forEachModifier(EquipmentSlot.HEAD, (attribute, modifier) -> {
            if (attribute.is(AttributeRegistry.MAX_MANA.getKey())) {
                sum[0] += modifier.amount();
            }
        });
        return sum[0];
    }

    // ---- Places and loot ----

    @GameTest(template = "empty")
    public static void magicPlacesCanBeDiscovered(GameTestHelper helper) {
        var structures = helper.getLevel().registryAccess().registryOrThrow(Registries.STRUCTURE);
        List<ResourceLocation> places = structures.keySet().stream().filter(id -> id.getNamespace().equals(IronsSpellbooks.MODID)).toList();
        helper.assertTrue(places.size() >= 9, "Iron's structures are there");
        for (ResourceLocation id : places) {
            helper.assertTrue(structures.getHolderOrThrow(ResourceKey.create(Registries.STRUCTURE, id)).is(Discovery.DISCOVERABLE), id + " is discoverable");
            helper.assertFalse(Place.name(id).getString().startsWith("place."), id + " has a name");
        }
        helper.succeed();
    }

    /** The citadel's bookshelves are over a hundred barrels; only Iron's chests are treasure. */
    @GameTest(template = "empty")
    public static void magicBookshelvesHoldNoCoins(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        LootTable table = table(level, "irons_spellbooks:chests/generic_magic_treasure");
        for (Block block : List.of(Blocks.CHEST, Blocks.BARREL)) {
            helper.setBlock(SPOT, block);
            int coins = table.getRandomItems(chest(level, helper.absolutePos(SPOT))).stream().mapToInt(Coins::value).sum();
            helper.assertTrue(block == Blocks.CHEST == coins > 0, block + " got " + coins + " copper");
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void ourChestsCanHoldScrolls(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (String id : List.of("ruins", "bandit_camp", "alchemist", "stash_near", "stash_mid", "stash_far", "place_near", "place_mid", "place_far")) {
            LootTable table = table(level, "bobquest:chests/" + id);
            int scrolls = 0;
            for (int i = 0; i < 200; i++) {
                scrolls += (int) table.getRandomItems(chest(level, level.getSharedSpawnPos())).stream().filter(s -> s.is(ItemRegistry.SCROLL.get())).count();
            }
            helper.assertTrue(scrolls > 0, "scrolls in 200 of " + id);
        }
        helper.succeed();
    }

    /** Digging by spell asks like a pickaxe does, so the castle, charters and waystones are safe from it. */
    static void dig(ServerPlayer player) {
        var spell = SpellRegistry.TOUCH_DIG.get();
        spell.onCast(player.level(), 5, player, CastSource.COMMAND, MagicData.getPlayerMagicData(player));
    }

    @GameTest(template = "empty")
    public static void theDiggingSpellDigs(GameTestHelper helper) {
        ServerPlayer player = PartyTests.player(helper);
        helper.setBlock(SPOT, Blocks.STONE);
        standOver(player, helper.absolutePos(SPOT));
        dig(player);
        helper.assertBlockPresent(Blocks.AIR, SPOT);
        helper.succeed();
    }

    /** Puts a player on a block, looking straight down at it. */
    static void standOver(ServerPlayer player, BlockPos ground) {
        player.moveTo(ground.getX() + 0.5, ground.getY() + 1, ground.getZ() + 0.5, 0, 90);
    }

    private static LootTable table(ServerLevel level, String id) {
        return level.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.parse(id)));
    }

    private static LootParams chest(ServerLevel level, BlockPos pos) {
        return new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos)).create(LootContextParamSets.CHEST);
    }

    private interface Scene {
        void play(ServerPlayer caster, ServerPlayer friend, ServerPlayer stranger);
    }

    /** A caster, a member of their party and a stranger, side by side, once they can be hurt. */
    private static void withParty(GameTestHelper helper, Scene scene) {
        ServerPlayer caster = PartyTests.player(helper);
        ServerPlayer friend = PartyTests.player(helper);
        ServerPlayer stranger = PartyTests.player(helper);
        PartyTests.party(caster, friend);
        line(helper, caster, friend, stranger);
        helper.runAfterDelay(VULNERABLE, () -> {
            line(helper, caster, friend, stranger);
            scene.play(caster, friend, stranger);
        });
    }

    private static void line(GameTestHelper helper, ServerPlayer caster, ServerPlayer friend, ServerPlayer stranger) {
        at(helper, caster, 1.5, 1.5);
        at(helper, friend, 3.0, 4.5);
        at(helper, stranger, 4.2, 4.5);
    }

    private static void at(GameTestHelper helper, ServerPlayer player, double x, double z) {
        Vec3 pos = helper.absoluteVec(new Vec3(x, 1, z));
        player.moveTo(pos.x, pos.y, pos.z);
    }
}
