package dev.bobquest.test;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import dev.bobquest.Bobquest;
import dev.bobquest.encounter.Encounters;
import dev.bobquest.gear.FoundGear;
import dev.bobquest.gear.Unique;
import dev.bobquest.gear.UniqueDrops;
import dev.bobquest.perk.PerkSupport;
import dev.bobquest.refill.Tries;
import dev.bobquest.registry.ModAttachments;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.PolarBear;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

// Run with: gradlew runGameTestServer
@GameTestHolder(Bobquest.MODID)
@PrefixGameTestTemplate(false)
public class UniqueTests {
    private static final BlockPos SPOT = new BlockPos(1, 1, 1);

    // ---- Finding them ----

    @GameTest(template = "empty")
    public static void newUniquesComeFirst(GameTestHelper helper) {
        ServerPlayer player = player(helper, null);
        helper.assertTrue(rollShare(player, false).isEmpty(), "an unlucky share has none");
        Set<Unique> found = player.getData(ModAttachments.UNIQUES.get());
        for (int i = 1; i <= Unique.values().length; i++) {
            Unique unique = Unique.of(rollShare(player, true).getItem(UniqueDrops.SLOT));
            helper.assertTrue(unique != null && found.contains(unique), "find " + i + " is a unique and remembered");
            helper.assertValueEqual(found.size(), i, "different uniques after " + i + " finds");
        }
        helper.assertFalse(rollShare(player, true).isEmpty(), "repeats come once all are found");
        helper.succeed();
    }

    private static SimpleContainer rollShare(ServerPlayer player, boolean lucky) {
        SimpleContainer share = new SimpleContainer(27);
        PerkSupport.forcedRolls = lucky;
        try {
            share.setItem(UniqueDrops.SLOT, UniqueDrops.roll(player, new Tries(), List.of(), 0, player.getRandom()));
        } finally {
            PerkSupport.forcedRolls = null;
        }
        return share;
    }

    @GameTest(template = "empty")
    public static void placesFavorTheirOwnUniques(GameTestHelper helper) {
        List<Unique> home = Encounters.get(Bobquest.id("graveyard")).uniques();
        helper.assertValueEqual(home, List.of(Unique.VESPER, Unique.SEXTONS_SPADE, Unique.LYCHGATE), "the graveyard's uniques");
        Map<Unique, Integer> counts = new EnumMap<>(Unique.class);
        for (int i = 0; i < 3000; i++) {
            counts.merge(UniqueDrops.pick(Set.of(), home, helper.getLevel().getRandom()), 1, Integer::sum);
        }
        helper.assertValueEqual(counts.size(), Unique.values().length, "every unique can turn up");
        helper.assertTrue(counts.get(Unique.VESPER) > 2 * counts.get(Unique.UPHEAVAL), "its own come more often: " + counts);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void uniquesAreNotFoundGear(GameTestHelper helper) {
        for (Unique unique : Unique.values()) {
            ItemStack stack = new ItemStack(unique.item());
            helper.assertFalse(FoundGear.isGear(stack), unique + " never gets a quality");
            helper.assertTrue(stack.isEnchantable(), unique + " can be enchanted");
            helper.assertTrue(stack.getItem().isValidRepairItem(stack, new ItemStack(Items.DIAMOND)), unique + " is repaired with diamonds");
            helper.assertValueEqual(stack.get(DataComponents.LORE).lines().size(), 1, unique + " tooltip lines");
        }
        helper.succeed();
    }

    // ---- Weapons ----

    @GameTest(template = "empty_large")
    public static void vesperBurstsUndead(GameTestHelper helper) {
        ServerPlayer player = player(helper, Unique.VESPER);
        Zombie slain = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(2, 2, 2));
        Zombie near = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(4, 2, 2));
        Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(2, 2, 4));
        slain.hurt(player.damageSources().playerAttack(player), 1000.0f);
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(near.getHealth() <= near.getMaxHealth() - 6.0f, "the other zombie is hurt: " + near.getHealth());
            helper.assertValueEqual(cow.getHealth(), cow.getMaxHealth(), "the cow's health");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void quietWordHitsHarderFromBehind(GameTestHelper helper) {
        helper.assertValueEqual(stab(helper, -1), 4.0f, "damage from behind");
        helper.assertValueEqual(stab(helper, 1), 2.0f, "damage from the front");
        helper.succeed();
    }

    /** Hits a cow that looks along +z for 2 damage, standing dz blocks along z from it. Returns the health it lost. */
    private static float stab(GameTestHelper helper, int dz) {
        ServerPlayer player = player(helper, Unique.QUIET_WORD);
        Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, SPOT);
        cow.setYHeadRot(0);
        player.moveTo(cow.getX(), cow.getY(), cow.getZ() + dz);
        cow.hurt(player.damageSources().playerAttack(player), 2.0f);
        float lost = cow.getMaxHealth() - cow.getHealth();
        cow.discard();
        return lost;
    }

    @GameTest(template = "empty_large")
    public static void upheavalThrowsOnChargedHits(GameTestHelper helper) {
        PolarBear thrown = helper.spawnWithNoFreeWill(EntityType.POLAR_BEAR, new BlockPos(2, 2, 2));
        PolarBear tapped = helper.spawnWithNoFreeWill(EntityType.POLAR_BEAR, new BlockPos(5, 2, 5));
        helper.runAfterDelay(5, () -> {
            double ground = thrown.getY();
            double otherGround = tapped.getY();
            ServerPlayer player = player(helper, Unique.UPHEAVAL);
            player.moveTo(thrown.getX() - 1, thrown.getY(), thrown.getZ());
            for (int i = 0; i < 30; i++) {
                player.doTick(); // charges the attack
            }
            player.attack(thrown);
            player.attack(tapped); // right after, so not charged
            helper.runAfterDelay(7, () -> {
                helper.assertTrue(thrown.getY() > ground + 1.5, "thrown up: " + (thrown.getY() - ground));
                helper.assertTrue(tapped.getY() < otherGround + 1.5, "a weak hit doesn't: " + (tapped.getY() - otherGround));
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty")
    public static void longwatchMarksItsTarget(GameTestHelper helper) {
        ServerPlayer archer = player(helper, null);
        Arrow arrow = new Arrow(helper.getLevel(), archer, new ItemStack(Items.ARROW), new ItemStack(Unique.LONGWATCH.item()));
        Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, SPOT);
        helper.assertTrue(near(lostTo(cow, () -> cow.hurt(archer.damageSources().arrow(arrow, archer), 1.0f)), 1.0f), "the arrow itself");
        helper.assertTrue(cow.hasEffect(MobEffects.GLOWING), "glows");
        ServerPlayer friend = player(helper, null);
        float lost = lostTo(cow, () -> cow.hurt(friend.damageSources().playerAttack(friend), 5.0f));
        helper.assertTrue(near(lost, 6.0f), "a friend's 5 damage hits for 6: " + lost);
        helper.succeed();
    }

    private static float lostTo(LivingEntity target, Runnable hit) {
        float before = target.getHealth();
        target.invulnerableTime = 0;
        hit.run();
        return before - target.getHealth();
    }

    private static boolean near(float a, float b) {
        return Math.abs(a - b) < 0.01f;
    }

    // ---- Tools ----

    @GameTest(template = "empty_large")
    public static void sextonsSpadeDigsThreeByThree(GameTestHelper helper) {
        for (int x = 2; x <= 4; x++) {
            for (int y = 2; y <= 4; y++) {
                helper.setBlock(new BlockPos(x, y, 4), Blocks.DIRT);
                helper.setBlock(new BlockPos(x, y, 5), Blocks.DIRT);
            }
        }
        helper.setBlock(new BlockPos(2, 2, 4), Blocks.STONE);
        ServerPlayer player = player(helper, Unique.SEXTONS_SPADE);
        Vec3 stand = helper.absoluteVec(new Vec3(3.5, 2.0, 1.5));
        player.moveTo(stand.x, stand.y, stand.z, 0.0f, 0.0f); // looking along +z
        player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(3, 3, 4)));
        helper.runAfterDelay(2, () -> {
            helper.assertBlockPresent(Blocks.AIR, new BlockPos(2, 4, 4));
            helper.assertBlockPresent(Blocks.AIR, new BlockPos(4, 2, 4));
            helper.assertBlockPresent(Blocks.STONE, new BlockPos(2, 2, 4));
            helper.assertBlockPresent(Blocks.DIRT, new BlockPos(3, 3, 5));
            player.setShiftKeyDown(true);
            player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(3, 3, 5)));
            helper.runAfterDelay(2, () -> {
                helper.assertBlockPresent(Blocks.AIR, new BlockPos(3, 3, 5));
                helper.assertBlockPresent(Blocks.DIRT, new BlockPos(2, 3, 5));
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty_large")
    public static void candlejackLightsTheDark(GameTestHelper helper) {
        // A solid block of stone with a two-high hole in it.
        BlockPos feet = new BlockPos(3, 2, 3);
        for (BlockPos p : BlockPos.betweenClosed(1, 1, 1, 5, 5, 5)) {
            helper.setBlock(p, p.equals(feet) || p.equals(feet.above()) ? Blocks.AIR : Blocks.STONE);
        }
        ServerPlayer player = player(helper, Unique.CANDLEJACK);
        player.getInventory().setItem(5, new ItemStack(Items.TORCH, 3));
        Vec3 stand = Vec3.atBottomCenterOf(helper.absolutePos(feet));
        helper.runAfterDelay(20, () -> { // once the light has settled
            player.moveTo(stand.x, stand.y, stand.z, 0.0f, 0.0f);
            player.gameMode.destroyBlock(helper.absolutePos(feet.above().south()));
            helper.runAfterDelay(10, () -> {
                helper.assertBlockPresent(Blocks.TORCH, feet);
                player.gameMode.destroyBlock(helper.absolutePos(feet.south()));
                helper.runAfterDelay(10, () -> {
                    player.moveTo(stand.x, stand.y, stand.z + 1, 0.0f, 0.0f); // one step into the new tunnel
                    player.gameMode.destroyBlock(helper.absolutePos(feet.south(2)));
                    helper.runAfterDelay(2, () -> {
                        helper.assertBlockPresent(Blocks.AIR, feet.south());
                        helper.assertValueEqual(player.getInventory().getItem(5).getCount(), 2, "torches left; it is light now");
                        helper.succeed();
                    });
                });
            });
        });
    }

    // ---- Armor ----

    @GameTest(template = "empty")
    public static void wornUniquesAreDiamondArmorWithAFixedLook(GameTestHelper helper) {
        ServerPlayer player = player(helper, null);
        Map<ArmorItem.Type, Item> diamond = Map.of(ArmorItem.Type.HELMET, Items.DIAMOND_HELMET, ArmorItem.Type.CHESTPLATE, Items.DIAMOND_CHESTPLATE,
                ArmorItem.Type.LEGGINGS, Items.DIAMOND_LEGGINGS, ArmorItem.Type.BOOTS, Items.DIAMOND_BOOTS);
        int worn = 0;
        for (Unique unique : Unique.values()) {
            if (!(unique.item() instanceof ArmorItem armor)) {
                continue;
            }
            worn++;
            ItemStack stack = new ItemStack(armor);
            ItemStack like = new ItemStack(diamond.get(armor.getType()));
            helper.assertValueEqual(armor.getDefense(), ((ArmorItem) like.getItem()).getDefense(), unique + " armor");
            helper.assertValueEqual(armor.getToughness(), ((ArmorItem) like.getItem()).getToughness(), unique + " toughness");
            helper.assertValueEqual(stack.getMaxDamage(), like.getMaxDamage(), unique + " durability");
            helper.assertTrue(stack.is(ItemTags.ARMOR_ENCHANTABLE) && stack.is(ItemTags.DURABILITY_ENCHANTABLE), unique + " takes armor enchantments");
            helper.assertFalse(stack.is(ItemTags.TRIMMABLE_ARMOR) || stack.is(ItemTags.DYEABLE), unique + " keeps its look");
            stack.inventoryTick(helper.getLevel(), player, 0, false);
            helper.assertTrue(stack.has(DataComponents.TRIM), unique + " has its trim");
        }
        helper.assertValueEqual(worn, 6, "armor uniques");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void lychgateHidesFromUndead(GameTestHelper helper) {
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, SPOT);
        LivingEntity spider = helper.spawnWithNoFreeWill(EntityType.SPIDER, SPOT);
        ServerPlayer player = player(helper, null);
        helper.assertValueEqual(player.getVisibilityPercent(zombie), 1.0, "seen by a zombie without it");
        wear(player, Unique.LYCHGATE);
        helper.assertValueEqual(player.getVisibilityPercent(zombie), 0.25, "seen by a zombie");
        helper.assertValueEqual(player.getVisibilityPercent(spider), 1.0, "seen by a spider");
        helper.succeed();
    }

    @GameTest(template = "empty_large")
    public static void magpiePullsItemsIn(GameTestHelper helper) {
        ServerPlayer player = player(helper, null);
        wear(player, Unique.MAGPIE);
        Vec3 stand = helper.absoluteVec(new Vec3(1.5, 2.0, 1.5));
        player.moveTo(stand.x, stand.y, stand.z);
        ItemEntity item = helper.spawnItem(Items.EMERALD, 5.5f, 2.0f, 1.5f);
        item.setDeltaMovement(Vec3.ZERO);
        player.setShiftKeyDown(true);
        player.doTick();
        helper.assertValueEqual(item.getDeltaMovement(), Vec3.ZERO, "the item's motion while sneaking");
        player.setShiftKeyDown(false);
        item.setPickUpDelay(20);
        player.doTick();
        helper.assertValueEqual(item.getDeltaMovement(), Vec3.ZERO, "the motion of an item just thrown");
        item.setNoPickUpDelay();
        helper.onEachTick(player::doTick);
        helper.succeedWhen(() -> helper.assertTrue(player.getInventory().countItem(Items.EMERALD) == 1, "the emerald comes to the player"));
    }

    @GameTest(template = "empty")
    public static void ossuaryGivesHeartsForKills(GameTestHelper helper) {
        ServerPlayer player = player(helper, null);
        wear(player, Unique.OSSUARY);
        player.doTick(); // the armor starts to count
        kill(helper, player, EntityType.COW);
        helper.assertValueEqual(player.getAbsorptionAmount(), 0.0f, "hearts for a cow");
        for (float hearts : new float[] {2, 4, 6, 8, 8}) {
            kill(helper, player, EntityType.ZOMBIE);
            helper.assertValueEqual(player.getAbsorptionAmount(), hearts, "extra health after another zombie");
        }
        player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        player.doTick();
        player.doTick();
        helper.assertValueEqual(player.getAbsorptionAmount(), 0.0f, "extra health without the armor");
        helper.succeed();
    }

    private static void kill(GameTestHelper helper, ServerPlayer player, EntityType<? extends Mob> type) {
        helper.spawnWithNoFreeWill(type, SPOT).hurt(player.damageSources().playerAttack(player), 1000.0f);
    }

    @GameTest(template = "empty")
    public static void nearMissDodgesOneHit(GameTestHelper helper) {
        ServerPlayer player = player(helper, null);
        wear(player, Unique.NEAR_MISS);
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, SPOT);
        helper.runAfterDelay(61, () -> { // new players can't be hurt at first
            helper.assertTrue(lostTo(player, () -> player.hurt(player.damageSources().magic(), 2.0f)) > 0, "magic doesn't miss");
            helper.assertValueEqual(lostTo(player, () -> player.hurt(player.damageSources().mobAttack(zombie), 6.0f)), 0.0f, "health lost to the first hit");
            helper.assertTrue(lostTo(player, () -> player.hurt(player.damageSources().mobAttack(zombie), 6.0f)) > 0, "the next one hits");
            player.setHealth(player.getMaxHealth());
            player.getPersistentData().remove("bobquest:near_miss_ready");
            Arrow arrow = new Arrow(helper.getLevel(), zombie, new ItemStack(Items.ARROW), null);
            helper.assertValueEqual(lostTo(player, () -> player.hurt(player.damageSources().arrow(arrow, zombie), 6.0f)), 0.0f, "health lost to an arrow");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void gossamerWalksThroughWebs(GameTestHelper helper) {
        ServerPlayer player = player(helper, null);
        helper.assertTrue(stepInWeb(helper, player) < 0.2, "a web slows you down");
        wear(player, Unique.GOSSAMER);
        helper.assertTrue(stepInWeb(helper, player) > 0.39, "but not in Gossamer");
        helper.assertTrue(player.getItemBySlot(EquipmentSlot.FEET).canWalkOnPowderedSnow(player), "and it walks on powder snow");
        helper.succeed();
    }

    /** How far a step of 0.4 blocks gets the player in a cobweb. */
    private static double stepInWeb(GameTestHelper helper, ServerPlayer player) {
        Vec3 stand = helper.absoluteVec(new Vec3(1.3, 2.0, 1.5));
        player.moveTo(stand.x, stand.y, stand.z);
        Blocks.COBWEB.defaultBlockState().entityInside(helper.getLevel(), player.blockPosition(), player);
        player.move(MoverType.SELF, new Vec3(0.4, 0, 0));
        return player.position().distanceTo(stand);
    }

    @GameTest(template = "empty_large")
    public static void longWayDownHurtsEnemiesInstead(GameTestHelper helper) {
        ServerPlayer player = player(helper, null);
        wear(player, Unique.LONG_WAY_DOWN);
        Mob ravager = helper.spawnWithNoFreeWill(EntityType.RAVAGER, new BlockPos(3, 2, 3));
        Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(5, 2, 3));
        helper.runAfterDelay(61, () -> {
            player.moveTo(ravager.getX() + 1, ravager.getY(), ravager.getZ());
            helper.assertValueEqual(lostTo(player, () -> player.hurt(player.damageSources().fall(), 50.0f)), 0.0f, "health lost by the player");
            helper.runAfterDelay(2, () -> {
                helper.assertValueEqual(ravager.getMaxHealth() - ravager.getHealth(), 20.0f, "health lost by the enemy");
                helper.assertValueEqual(cow.getHealth(), cow.getMaxHealth(), "the cow's health");
                helper.succeed();
            });
        });
    }

    // ---- Helpers ----

    private static void wear(ServerPlayer player, Unique unique) {
        player.setItemSlot(((ArmorItem) unique.item()).getEquipmentSlot(), new ItemStack(unique.item()));
    }


    /** A survival player holding the unique, or nothing for null. */
    private static ServerPlayer player(GameTestHelper helper, Unique unique) {
        ServerPlayer player = MockPlayers.join(helper);
        player.setGameMode(GameType.SURVIVAL);
        if (unique != null) {
            player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(unique.item()));
        }
        return player;
    }
}
