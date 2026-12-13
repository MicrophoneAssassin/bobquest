package dev.bobquest.gear;

import java.util.ArrayList;
import java.util.List;

import dev.bobquest.Bobquest;
import dev.bobquest.magic.Focuses;
import dev.bobquest.perk.SmithingPerks;
import dev.bobquest.perk.SmithingPerks.Quality;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

/**
 * Gear found in chests and stashes: it can be Fine, or Superior with one {@link GearBonus}.
 * Legendary is never found; that stays a smith's work.
 */
public final class FoundGear {
    static final String BONUS_TAG = "bobquest_bonus";

    private FoundGear() {
    }

    /** Weapons, armor, shields, digging tools, wands and staffs. Shears, rods and the like stay plain, and so do uniques. */
    public static boolean isGear(ItemStack stack) {
        return Unique.of(stack) == null && (SmithingPerks.isArmor(stack) || SmithingPerks.isWeapon(stack)
                || GearBonus.isRanged(stack) || GearBonus.isTool(stack) || stack.getItem() instanceof ShieldItem
                || Focuses.isFocus(stack));
    }

    /** Rolls a find's quality. Leaves anything that isn't gear, or already has a quality, alone. */
    static void roll(ItemStack stack, double fineChance, double superiorChance, RandomSource random) {
        if (!isGear(stack) || SmithingPerks.qualityOf(stack) != null) {
            return;
        }
        double roll = random.nextDouble();
        if (roll < superiorChance) {
            List<GearBonus> bonuses = GearBonus.fitting(stack);
            makeSuperior(stack, bonuses.isEmpty() ? null : bonuses.get(random.nextInt(bonuses.size())));
        } else if (roll < superiorChance + fineChance) {
            SmithingPerks.applyQuality(stack, Quality.FINE);
        }
    }

    /** Makes a plain item Superior, with a bonus unless it is null. */
    public static void makeSuperior(ItemStack stack, GearBonus bonus) {
        SmithingPerks.applyQuality(stack, Quality.SUPERIOR);
        if (bonus == null) {
            return;
        }
        if (bonus.attribute != null) {
            // The slot is in the id so that two pieces with the same bonus add up.
            String id = "found_" + bonus.id() + "_" + GearBonus.slots(stack).getSerializedName();
            stack.set(DataComponents.ATTRIBUTE_MODIFIERS, SmithingPerks.modifiers(stack).withModifierAdded(bonus.attribute,
                    new AttributeModifier(Bobquest.id(id), bonus.amount, bonus.operation), GearBonus.slots(stack)));
        }
        List<Component> lore = new ArrayList<>(stack.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines());
        lore.add(Component.translatable("bobquest.bonus.line", bonus.title(), bonus.description())
                .withStyle(style -> style.withColor(ChatFormatting.LIGHT_PURPLE).withItalic(false)));
        stack.set(DataComponents.LORE, new ItemLore(lore));
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putString(BONUS_TAG, bonus.id()));
    }

    /** The item's bonus, or null. */
    public static GearBonus bonusOf(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null || !data.contains(BONUS_TAG) ? null : GearBonus.byId(data.copyTag().getString(BONUS_TAG));
    }
}
