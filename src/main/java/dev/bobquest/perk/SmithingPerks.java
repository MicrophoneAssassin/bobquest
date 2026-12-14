package dev.bobquest.perk;

import java.util.ArrayList;
import java.util.List;

import dev.bobquest.Bobquest;
import dev.bobquest.castle.CastlePerks;
import dev.bobquest.gear.Unique;
import dev.bobquest.magic.Focuses;
import dev.bobquest.skill.SkillService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.ItemLore;

/**
 * Effects of the Smithing perk tree: crafted gear quality and bonuses, and cheaper anvils.
 *
 * <p>The crafting event can hand us a copy of the result (shift-click crafting), so bonuses are
 * applied at the end of the tick to the matching fresh item in the player's hand or inventory.
 * Identical fresh items are interchangeable, so it doesn't matter which one gets them.
 */
public final class SmithingPerks {
    public enum Quality {
        NONE(1.0, 0, 0, 0, ChatFormatting.WHITE),
        FINE(1.10, 0.5, 0.5, 0.05, ChatFormatting.GREEN),
        SUPERIOR(1.25, 1.0, 1.5, 0.10, ChatFormatting.AQUA),
        LEGENDARY(1.50, 2.0, 3.0, 0.15, ChatFormatting.GOLD);

        final double durability;
        final double armor;
        final double damage;
        /** Added to a wand's or staff's spell power. */
        final double spellPower;
        final ChatFormatting color;

        Quality(double durability, double armor, double damage, double spellPower, ChatFormatting color) {
            this.durability = durability;
            this.armor = armor;
            this.damage = damage;
            this.spellPower = spellPower;
            this.color = color;
        }

        public String key() {
            return "bobquest.quality." + name().toLowerCase();
        }
    }

    static final double FINE_CHANCE = 0.25;
    static final double SUPERIOR_CHANCE = 0.10;
    static final double LEGENDARY_CHANCE = 0.03;
    static final double ARMORSMITH_ARMOR = 1.0;
    static final double WEAPONSMITH_DAMAGE = 1.0;
    static final double BALANCED_SPEED = 0.10;
    static final double REINFORCED_DURABILITY = 1.25;
    static final double LEGENDARY_TOUGHNESS = 1.0;
    static final double LEGENDARY_SPEED = 0.10;
    static final double THRIFTY_REPAIRS = 0.7;
    /** Marks gear that already got its smithing bonuses. */
    public static final String QUALITY_TAG = "bobquest_quality";

    private SmithingPerks() {
    }

    public static boolean isArmor(ItemStack stack) {
        return stack.getItem() instanceof ArmorItem;
    }

    /** Simply Swords' blades are only in the tag for what takes weapon enchantments. Staffs have qualities of their own. */
    public static boolean isWeapon(ItemStack stack) {
        return stack.is(ItemTags.SWORDS) || stack.is(ItemTags.AXES) || stack.is(Items.MACE) || stack.is(Items.TRIDENT)
                || stack.is(ItemTags.WEAPON_ENCHANTABLE) && !Focuses.isFocus(stack);
    }

    public static boolean isGear(ItemStack stack) {
        return isArmor(stack) || isWeapon(stack) || stack.isDamageableItem();
    }

    /** Smithing XP for crafting a piece of gear, by its material. */
    public static double craftXp(ItemStack stack) {
        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        if (path.startsWith("netherite_")) {
            return 300;
        }
        if (path.startsWith("diamond_")) {
            return 150;
        }
        if (path.startsWith("iron_") || path.startsWith("chainmail_")) {
            return 50;
        }
        if (path.startsWith("golden_")) {
            return 30;
        }
        if (path.startsWith("turtle_")) {
            return 60;
        }
        if (path.startsWith("leather_") || path.startsWith("stone_")) {
            return 12;
        }
        if (path.startsWith("wooden_")) {
            return 5;
        }
        return 20; // bows, crossbows, shields, shears, rods and the like
    }

    // ---- Quality ----

    static Quality rollQuality(Player player, ItemStack stack, RandomSource random) {
        double luck = CastlePerks.gearQuality(player.getServer());
        if (SkillService.hasPerk(player, PerkList.SMITHING_LEGENDARY_SMITH) && PerkSupport.roll(random, LEGENDARY_CHANCE * luck)) {
            return Quality.LEGENDARY;
        }
        boolean masterwork = isArmor(stack) && SkillService.hasPerk(player, PerkList.SMITHING_MASTERWORK_ARMOR)
                || (isWeapon(stack) || Focuses.isFocus(stack)) && SkillService.hasPerk(player, PerkList.SMITHING_MASTERWORK_WEAPONS);
        if (masterwork && PerkSupport.roll(random, SUPERIOR_CHANCE * luck)) {
            return Quality.SUPERIOR;
        }
        if (SkillService.hasPerk(player, PerkList.SMITHING_APPRENTICE_SMITH) && PerkSupport.roll(random, FINE_CHANCE * luck)) {
            return Quality.FINE;
        }
        return Quality.NONE;
    }

    /** Called after a player crafts gear: finds the new item at the end of the tick and improves it. */
    public static void onCrafted(ServerPlayer player, ItemStack crafted) {
        // A unique only comes out of a grid when two are combined to repair them; that is no smith's work.
        if (crafted.isEmpty() || !isGear(crafted) || Unique.of(crafted) != null) {
            return;
        }
        ItemStack template = crafted.copy();
        PerkSupport.later(() -> {
            ItemStack target = findFresh(player, template);
            if (target != null) {
                improve(player, target, rollQuality(player, target, player.getRandom()));
            }
        });
    }

    static ItemStack findFresh(Player player, ItemStack template) {
        List<ItemStack> candidates = new ArrayList<>();
        candidates.add(player.containerMenu.getCarried());
        candidates.addAll(player.getInventory().items);
        candidates.addAll(player.getInventory().offhand);
        for (ItemStack stack : candidates) {
            if (ItemStack.isSameItemSameComponents(stack, template)) {
                return stack;
            }
        }
        return null;
    }

    public static Quality qualityOf(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null || !data.contains(QUALITY_TAG)) {
            return null;
        }
        return Quality.values()[Math.min(Quality.values().length - 1, data.copyTag().getInt(QUALITY_TAG))];
    }

    /** Applies the crafter's perks and the rolled quality. Leaves the item untouched if nothing applies. */
    public static void improve(Player player, ItemStack stack, Quality quality) {
        boolean armor = isArmor(stack);
        boolean weapon = isWeapon(stack);
        double armorBonus = quality.armor;
        double damageBonus = quality.damage;
        double speedBonus = quality == Quality.LEGENDARY ? LEGENDARY_SPEED : 0;
        double durability = quality.durability;
        if (armor && SkillService.hasPerk(player, PerkList.SMITHING_ARMORSMITH)) {
            armorBonus += ARMORSMITH_ARMOR;
        }
        if (weapon && SkillService.hasPerk(player, PerkList.SMITHING_WEAPONSMITH)) {
            damageBonus += WEAPONSMITH_DAMAGE;
        }
        if (weapon && SkillService.hasPerk(player, PerkList.SMITHING_BALANCED)) {
            speedBonus += BALANCED_SPEED;
        }
        if (SkillService.hasPerk(player, PerkList.SMITHING_REINFORCED)) {
            durability *= REINFORCED_DURABILITY;
        }
        apply(stack, quality, armorBonus, damageBonus, speedBonus, durability);
    }

    /** Gives an item a quality without any smith's perks, as for gear found in chests. */
    public static void applyQuality(ItemStack stack, Quality quality) {
        apply(stack, quality, quality.armor, quality.damage, quality == Quality.LEGENDARY ? LEGENDARY_SPEED : 0, quality.durability);
    }

    /** The attributes this kind of item has by itself. Armor keeps them in the item, not in a component. */
    @SuppressWarnings("deprecation")
    public static ItemAttributeModifiers ownModifiers(ItemStack stack) {
        ItemAttributeModifiers own = stack.getItem().components().getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        return own.modifiers().isEmpty() ? stack.getItem().getDefaultAttributeModifiers() : own;
    }

    /** The stack's attributes to add to. Armor starts from its own ones, which would be lost once any are stored. */
    public static ItemAttributeModifiers modifiers(ItemStack stack) {
        ItemAttributeModifiers stored = stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        return stored.modifiers().isEmpty() ? ownModifiers(stack) : stored;
    }

    private static void apply(ItemStack stack, Quality quality, double armorBonus, double damageBonus, double speedBonus, double durability) {
        boolean armor = isArmor(stack);
        boolean weapon = isWeapon(stack);
        boolean changes = quality != Quality.NONE || durability > 1.0
                || armor && armorBonus > 0 || weapon && (damageBonus > 0 || speedBonus > 0);
        if (!changes) {
            return;
        }

        ItemAttributeModifiers modifiers = modifiers(stack);
        if (armor) {
            EquipmentSlot slot = ((ArmorItem) stack.getItem()).getEquipmentSlot();
            EquipmentSlotGroup group = EquipmentSlotGroup.bySlot(slot);
            if (armorBonus > 0) {
                modifiers = modifiers.withModifierAdded(Attributes.ARMOR, new AttributeModifier(
                        Bobquest.id("smith_armor_" + slot.getName()), armorBonus, AttributeModifier.Operation.ADD_VALUE), group);
            }
            if (quality == Quality.LEGENDARY) {
                modifiers = modifiers.withModifierAdded(Attributes.ARMOR_TOUGHNESS, new AttributeModifier(
                        Bobquest.id("smith_toughness_" + slot.getName()), LEGENDARY_TOUGHNESS, AttributeModifier.Operation.ADD_VALUE), group);
            }
        } else if (weapon) {
            if (damageBonus > 0) {
                modifiers = modifiers.withModifierAdded(Attributes.ATTACK_DAMAGE, new AttributeModifier(
                        Bobquest.id("smith_damage"), damageBonus, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND);
            }
            if (speedBonus > 0) {
                modifiers = modifiers.withModifierAdded(Attributes.ATTACK_SPEED, new AttributeModifier(
                        Bobquest.id("smith_speed"), speedBonus, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL), EquipmentSlotGroup.MAINHAND);
            }
        } else if (Focuses.isFocus(stack) && quality.spellPower > 0) {
            modifiers = modifiers.withModifierAdded(Focuses.power(stack), new AttributeModifier(
                    Bobquest.id("smith_spell_power"), quality.spellPower, AttributeModifier.Operation.ADD_MULTIPLIED_BASE), EquipmentSlotGroup.MAINHAND);
        }
        stack.set(DataComponents.ATTRIBUTE_MODIFIERS, modifiers);
        if (stack.isDamageableItem() && durability > 1.0) {
            stack.set(DataComponents.MAX_DAMAGE, (int) Math.round(stack.getMaxDamage() * durability));
        }
        if (quality != Quality.NONE) {
            stack.set(DataComponents.LORE, new ItemLore(List.of(
                    Component.translatable(quality.key()).withStyle(style -> style.withColor(quality.color).withItalic(false)))));
        }
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putInt(QUALITY_TAG, quality.ordinal()));
    }

    // ---- Anvils (Thrifty Repairs) ----

    /** Anvil level cost after Thrifty Repairs. */
    public static int anvilCost(Player player, int cost) {
        if (cost > 1 && player != null && SkillService.hasPerk(player, PerkList.SMITHING_THRIFTY_REPAIRS)) {
            return Math.max(1, (int) Math.round(cost * THRIFTY_REPAIRS));
        }
        return cost;
    }
}
