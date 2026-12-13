package dev.bobquest.gear;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import dev.bobquest.magic.Focuses;
import dev.bobquest.perk.SmithingPerks;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.ShieldItem;

/**
 * The one special bonus a Superior find has. Those with an attribute work by themselves once on the item;
 * the others are read from the item in {@link GearEvents} or, for wands and staffs, {@link Focuses}.
 */
public enum GearBonus {
    EMBERS,
    FROST,
    LEECHING,
    THRIFT,
    QUICKENING,
    REACH(Attributes.ENTITY_INTERACTION_RANGE, 0.5, Operation.ADD_VALUE),
    HASTE(Attributes.BLOCK_BREAK_SPEED, 0.10, Operation.ADD_MULTIPLIED_BASE),
    LONG_ARM(Attributes.BLOCK_INTERACTION_RANGE, 1.0, Operation.ADD_VALUE),
    VIGOR(Attributes.MAX_HEALTH, 2.0, Operation.ADD_VALUE),
    STURDY(Attributes.KNOCKBACK_RESISTANCE, 0.10, Operation.ADD_VALUE),
    SWIFTNESS(Attributes.MOVEMENT_SPEED, 0.05, Operation.ADD_MULTIPLIED_BASE),
    SOFT_LANDING(Attributes.SAFE_FALL_DISTANCE, 3.0, Operation.ADD_VALUE),
    DEEP_BREATH(Attributes.OXYGEN_BONUS, 1.0, Operation.ADD_VALUE);

    /** Null for bonuses that aren't an attribute. */
    final Holder<Attribute> attribute;
    final double amount;
    final Operation operation;

    GearBonus() {
        this(null, 0, null);
    }

    GearBonus(Holder<Attribute> attribute, double amount, Operation operation) {
        this.attribute = attribute;
        this.amount = amount;
        this.operation = operation;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public Component title() {
        return Component.translatable("bobquest.bonus." + id());
    }

    public Component description() {
        return Component.translatable("bobquest.bonus." + id() + ".desc");
    }

    /** The bonus with this id, or null. */
    public static GearBonus byId(String id) {
        for (GearBonus bonus : values()) {
            if (bonus.id().equals(id)) {
                return bonus;
            }
        }
        return null;
    }

    public boolean fits(ItemStack stack) {
        return switch (this) {
            case EMBERS, FROST, LEECHING -> SmithingPerks.isWeapon(stack) || isRanged(stack);
            case THRIFT, QUICKENING -> Focuses.isFocus(stack);
            case REACH -> SmithingPerks.isWeapon(stack);
            case HASTE, LONG_ARM -> isTool(stack);
            case VIGOR -> SmithingPerks.isArmor(stack);
            case STURDY -> stack.getItem() instanceof ShieldItem
                    || isArmor(stack, EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS);
            case SWIFTNESS -> isArmor(stack, EquipmentSlot.LEGS, EquipmentSlot.FEET);
            case SOFT_LANDING -> isArmor(stack, EquipmentSlot.FEET);
            case DEEP_BREATH -> isArmor(stack, EquipmentSlot.HEAD);
        };
    }

    public static List<GearBonus> fitting(ItemStack stack) {
        List<GearBonus> fitting = new ArrayList<>();
        for (GearBonus bonus : values()) {
            if (bonus.fits(stack)) {
                fitting.add(bonus);
            }
        }
        return fitting;
    }

    /** Where an item has to be worn or held for its bonus to work. */
    static EquipmentSlotGroup slots(ItemStack stack) {
        if (stack.getItem() instanceof ArmorItem armor) {
            return EquipmentSlotGroup.bySlot(armor.getEquipmentSlot());
        }
        return stack.getItem() instanceof ShieldItem ? EquipmentSlotGroup.HAND : EquipmentSlotGroup.MAINHAND;
    }

    static boolean isRanged(ItemStack stack) {
        return stack.getItem() instanceof ProjectileWeaponItem;
    }

    static boolean isTool(ItemStack stack) {
        return stack.is(ItemTags.PICKAXES) || stack.is(ItemTags.SHOVELS) || stack.is(ItemTags.HOES);
    }

    private static boolean isArmor(ItemStack stack, EquipmentSlot... slots) {
        return stack.getItem() instanceof ArmorItem armor && List.of(slots).contains(armor.getEquipmentSlot());
    }
}
