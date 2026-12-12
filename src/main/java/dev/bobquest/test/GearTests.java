package dev.bobquest.test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import dev.bobquest.Bobquest;
import dev.bobquest.gear.FoundGear;
import dev.bobquest.gear.GearBonus;
import dev.bobquest.gear.PlaceLoot;
import dev.bobquest.perk.PerkList;
import dev.bobquest.perk.SmithingPerks;
import dev.bobquest.perk.SmithingPerks.Quality;
import dev.bobquest.skill.SkillService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

// Run with: gradlew runGameTestServer
@GameTestHolder(Bobquest.MODID)
@PrefixGameTestTemplate(false)
public class GearTests {
    private static final BlockPos SPOT = new BlockPos(1, 1, 1);

    // ---- What chests give ----

    @GameTest(template = "empty")
    public static void stashesHoldFineAndSuperiorGear(GameTestHelper helper) {
        Vec3 spawn = Vec3.atCenterOf(helper.getLevel().getSharedSpawnPos());
        int[] near = countQualities(helper, "chests/stash_mid", spawn);
        int[] far = countQualities(helper, "chests/stash_mid", spawn.add(1_000_000, 0, 0));
        helper.assertTrue(near[Quality.FINE.ordinal()] > 0 && near[Quality.SUPERIOR.ordinal()] > 0, "both qualities turn up");
        helper.assertValueEqual(near[Quality.LEGENDARY.ordinal()] + far[Quality.LEGENDARY.ordinal()], 0, "Legendary finds");
        helper.assertTrue(far[Quality.SUPERIOR.ordinal()] > near[Quality.SUPERIOR.ordinal()], "more Superior gear far out");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void kitsStayPlain(GameTestHelper helper) {
        int[] found = countQualities(helper, "kits/iron", Vec3.atCenterOf(helper.getLevel().getSharedSpawnPos()));
        helper.assertValueEqual(found[Quality.FINE.ordinal()] + found[Quality.SUPERIOR.ordinal()], 0, "qualities in a kit");
        helper.succeed();
    }

    /** The hamlet's own loot is plain food and tools, so enchanted things can only come from the place. */
    @GameTest(template = "empty")
    public static void dungeonChestsHoldExtraLoot(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        DiscoveryTests.inStructure(helper, player, BuiltinStructures.DESERT_PYRAMID, () ->
                helper.assertTrue(countEnchanted(helper, player.position()) > 0, "a dungeon's chests hold extra loot"));
        DiscoveryTests.inStructure(helper, player, BuiltinStructures.SWAMP_HUT, () ->
                helper.assertValueEqual(countEnchanted(helper, player.position()), 0, "extra loot in a place of no kind"));
        helper.assertValueEqual(countEnchanted(helper, player.position()), 0, "extra loot outside any place");
        helper.succeed();
    }

    private static int countEnchanted(GameTestHelper helper, Vec3 where) {
        ServerLevel level = helper.getLevel();
        LootTable loot = level.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, Bobquest.id("chests/hamlet")));
        LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, where).create(LootContextParamSets.CHEST);
        int count = 0;
        for (int i = 0; i < 300; i++) {
            count += (int) loot.getRandomItems(params).stream().filter(s -> s.isEnchanted() || s.is(Items.ENCHANTED_BOOK)).count();
        }
        return count;
    }

    @GameTest(template = "empty")
    public static void placeLootGetsBetterFurtherOut(GameTestHelper helper) {
        List<ResourceKey<LootTable>> tables = List.of("near", "mid", "far").stream()
                .map(t -> ResourceKey.create(Registries.LOOT_TABLE, Bobquest.id("chests/place_" + t))).toList();
        PlaceLoot places = new PlaceLoot(TagKey.create(Registries.STRUCTURE, Bobquest.id("dungeons")), 1, tables);
        helper.assertValueEqual(places.tableAt(1.0), tables.get(0), "table at spawn");
        helper.assertValueEqual(places.tableAt(1.99), tables.get(0), "table short of the first step");
        helper.assertValueEqual(places.tableAt(2.0), tables.get(1), "table one step out");
        helper.assertValueEqual(places.tableAt(4.0), tables.get(2), "table past the last step");

        ServerPlayer player = player(helper);
        DiscoveryTests.inStructure(helper, player, BuiltinStructures.DESERT_PYRAMID, () -> {
            LootParams params = new LootParams.Builder(helper.getLevel())
                    .withParameter(LootContextParams.ORIGIN, player.position()).create(LootContextParamSets.CHEST);
            LootContext context = new LootContext.Builder(params).create(Optional.empty());
            for (int step = 0; step < tables.size(); step++) {
                List<ItemStack> found = new ArrayList<>();
                for (int i = 0; i < 200; i++) {
                    places.roll(context, player.blockPosition(), step + 1.0, found);
                }
                helper.assertValueEqual(found.size(), 200, "finds in 200 chests at step " + step);
                helper.assertValueEqual(found.stream().anyMatch(s -> s.is(Items.DIAMOND_SWORD)), step == 2, "diamond swords at step " + step);
            }
        });
        helper.succeed();
    }

    /** Rolls a table 300 times, counts its gear by quality and checks that exactly the Superior gear has a fitting bonus. */
    private static int[] countQualities(GameTestHelper helper, String table, Vec3 where) {
        ServerLevel level = helper.getLevel();
        LootTable loot = level.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, Bobquest.id(table)));
        LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, where).create(LootContextParamSets.CHEST);
        int[] counts = new int[Quality.values().length];
        for (int i = 0; i < 300; i++) {
            for (ItemStack stack : loot.getRandomItems(params)) {
                Quality quality = SmithingPerks.qualityOf(stack);
                GearBonus bonus = FoundGear.bonusOf(stack);
                helper.assertValueEqual(bonus != null, quality == Quality.SUPERIOR, "bonus on " + stack);
                if (quality != null) {
                    helper.assertTrue(FoundGear.isGear(stack), stack + " is gear");
                    helper.assertTrue(bonus == null || bonus.fits(stack), bonus + " fits " + stack);
                    counts[quality.ordinal()]++;
                }
            }
        }
        return counts;
    }

    @GameTest(template = "empty")
    public static void allGearHasABonusThatFits(GameTestHelper helper) {
        BuiltInRegistries.ITEM.stream().map(ItemStack::new).filter(FoundGear::isGear).forEach(
                stack -> helper.assertFalse(GearBonus.fitting(stack).isEmpty(), "no bonus fits " + stack));
        helper.assertTrue(GearBonus.fitting(new ItemStack(Items.SHEARS)).isEmpty(), "shears get none");
        helper.succeed();
    }

    // ---- What the items are worth ----

    @GameTest(template = "empty")
    public static void improvedArmorKeepsItsOwnArmor(GameTestHelper helper) {
        ItemStack found = new ItemStack(Items.IRON_CHESTPLATE);
        FoundGear.makeSuperior(found, GearBonus.VIGOR);
        helper.assertValueEqual(total(found, Attributes.ARMOR), 6.0 + 1.0, "found armor");
        helper.assertValueEqual(total(found, Attributes.MAX_HEALTH), 2.0, "extra health");
        helper.assertValueEqual(found.get(DataComponents.LORE).lines().size(), 2, "tooltip lines for quality and bonus");

        ServerPlayer smith = player(helper);
        SkillService.data(smith).grantPerk(PerkList.SMITHING_ARMORSMITH);
        ItemStack crafted = new ItemStack(Items.DIAMOND_CHESTPLATE);
        SmithingPerks.improve(smith, crafted, Quality.NONE);
        helper.assertValueEqual(total(crafted, Attributes.ARMOR), 8.0 + 1.0, "crafted armor");
        helper.assertValueEqual(total(crafted, Attributes.ARMOR_TOUGHNESS), 2.0, "its toughness");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void armorThatLostItsArmorGetsItBack(GameTestHelper helper) {
        // What improving armor stored in 0.1.0: only the bonus, not the armor's own points.
        ItemStack old = new ItemStack(Items.IRON_CHESTPLATE);
        SmithingPerks.applyQuality(old, Quality.FINE);
        ItemAttributeModifiers stored = old.get(DataComponents.ATTRIBUTE_MODIFIERS);
        old.set(DataComponents.ATTRIBUTE_MODIFIERS, new ItemAttributeModifiers(stored.modifiers().stream()
                .filter(e -> e.modifier().id().getNamespace().equals(Bobquest.MODID)).toList(), true));
        helper.assertValueEqual(total(old, Attributes.ARMOR), 6.0 + 0.5, "armor");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void netheriteUpgradesCount(GameTestHelper helper) {
        ItemStack diamond = new ItemStack(Items.DIAMOND_SWORD);
        FoundGear.makeSuperior(diamond, GearBonus.REACH);
        ItemStack netherite = diamond.transmuteCopy(Items.NETHERITE_SWORD, 1); // what the smithing table does
        double plain = total(new ItemStack(Items.NETHERITE_SWORD), Attributes.ATTACK_DAMAGE);
        helper.assertValueEqual(total(netherite, Attributes.ATTACK_DAMAGE), plain + 1.5, "damage");
        helper.assertValueEqual(FoundGear.bonusOf(netherite), GearBonus.REACH, "bonus after the upgrade");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void twoPiecesAddUp(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        double before = player.getMaxHealth();
        for (ItemStack stack : List.of(new ItemStack(Items.IRON_HELMET), new ItemStack(Items.IRON_BOOTS))) {
            FoundGear.makeSuperior(stack, GearBonus.VIGOR);
            player.setItemSlot(player.getEquipmentSlotForItem(stack), stack);
        }
        player.doTick();
        helper.assertValueEqual((double) player.getMaxHealth(), before + 4.0, "max health with two Vigor pieces");
        helper.succeed();
    }

    // ---- Bonuses in a fight ----

    @GameTest(template = "empty")
    public static void embersBurnAndFrostSlows(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Cow burned = hit(helper, player, GearBonus.EMBERS, 1.0f);
        helper.assertTrue(burned.getRemainingFireTicks() > 0, "on fire");
        Cow slowed = hit(helper, player, GearBonus.FROST, 1.0f);
        helper.assertTrue(slowed.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "slowed");
        helper.assertFalse(slowed.getRemainingFireTicks() > 0, "Frost doesn't burn");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void arrowsCarryTheBowsBonus(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        ItemStack bow = new ItemStack(Items.BOW);
        FoundGear.makeSuperior(bow, GearBonus.FROST);
        Arrow arrow = new Arrow(helper.getLevel(), player, new ItemStack(Items.ARROW), bow);
        Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, SPOT);
        cow.hurt(helper.getLevel().damageSources().arrow(arrow, player), 1.0f);
        helper.assertTrue(cow.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "slowed by the arrow");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void leechingHealsOnKills(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        player.setHealth(10.0f);
        hit(helper, player, GearBonus.LEECHING, 1.0f);
        helper.assertValueEqual(player.getHealth(), 10.0f, "health after a hit");
        hit(helper, player, GearBonus.LEECHING, 1000.0f);
        helper.assertValueEqual(player.getHealth(), 12.0f, "health after a kill");
        helper.succeed();
    }

    /** Hits a new cow with an iron sword that has the bonus. */
    private static Cow hit(GameTestHelper helper, ServerPlayer player, GearBonus bonus, float damage) {
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        FoundGear.makeSuperior(sword, bonus);
        player.setItemSlot(EquipmentSlot.MAINHAND, sword);
        Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, SPOT);
        cow.hurt(helper.getLevel().damageSources().playerAttack(player), damage);
        return cow;
    }

    // ---- Helpers ----

    /** The sum of an item's modifiers of one attribute, as the game counts them. */
    private static double total(ItemStack stack, Holder<Attribute> attribute) {
        return stack.getAttributeModifiers().modifiers().stream().filter(e -> e.attribute().equals(attribute))
                .mapToDouble(e -> e.modifier().amount()).sum();
    }

    private static ServerPlayer player(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        return player;
    }
}
