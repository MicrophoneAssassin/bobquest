package dev.bobquest.gear;

import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

import com.mojang.serialization.Codec;

import dev.bobquest.registry.ModArmorMaterials;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.armortrim.TrimMaterials;
import net.minecraft.world.item.armortrim.TrimPatterns;
import net.minecraft.world.item.component.ItemLore;

/**
 * Named items found in the stashes of guarded places and the main chests of big dungeons ({@link UniqueDrops}). Each is
 * its own item with diamond stats and one effect of its own, in {@link UniqueEvents} or, for armor,
 * {@link UniqueArmorEvents}. They never get a quality or a found bonus.
 */
public enum Unique implements StringRepresentable {
    VESPER,
    QUIET_WORD,
    UPHEAVAL,
    LONGWATCH,
    SEXTONS_SPADE,
    CANDLEJACK,
    LYCHGATE,
    MAGPIE,
    OSSUARY,
    NEAR_MISS,
    GOSSAMER,
    LONG_WAY_DOWN;

    public static final Codec<Unique> CODEC = StringRepresentable.fromEnum(Unique::values);

    private Supplier<Item> item;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    @Override
    public String getSerializedName() {
        return id();
    }

    public Item item() {
        return item.get();
    }

    /** Called once by the item registry. */
    public void bind(Supplier<Item> item) {
        this.item = item;
    }

    public boolean isTool() {
        return this == SEXTONS_SPADE || this == CANDLEJACK;
    }

    /** Whether someone has this piece of armor on. */
    public boolean isWornBy(LivingEntity entity) {
        return item.get() instanceof ArmorItem armor && entity.getItemBySlot(armor.getEquipmentSlot()).is(armor);
    }

    /** The unique a stack is, or null. */
    public static Unique of(ItemStack stack) {
        for (Unique unique : values()) {
            if (stack.is(unique.item())) {
                return unique;
            }
        }
        return null;
    }

    /** The unique with this id, or null. */
    public static Unique byId(String id) {
        for (Unique unique : values()) {
            if (unique.id().equals(id)) {
                return unique;
            }
        }
        return null;
    }

    /** Makes the item, for the item registry. */
    public Item create() {
        Item.Properties properties = new Item.Properties().rarity(Rarity.EPIC)
                .component(DataComponents.LORE, new ItemLore(List.of(Component.translatable("item.bobquest." + id() + ".desc")
                        .withStyle(style -> style.withColor(ChatFormatting.LIGHT_PURPLE).withItalic(false)))));
        return switch (this) {
            case VESPER -> new SwordItem(Tiers.DIAMOND, properties.attributes(SwordItem.createAttributes(Tiers.DIAMOND, 3, -2.4f)));
            // A dagger: 5 damage instead of 7, but two hits a second.
            case QUIET_WORD -> new SwordItem(Tiers.DIAMOND, properties.attributes(SwordItem.createAttributes(Tiers.DIAMOND, 1, -2.0f)));
            case UPHEAVAL -> new AxeItem(Tiers.DIAMOND, properties.attributes(AxeItem.createAttributes(Tiers.DIAMOND, 5.0f, -3.0f)));
            case LONGWATCH -> new BowItem(properties.durability(Tiers.DIAMOND.getUses())) {
                @Override
                public boolean isValidRepairItem(ItemStack stack, ItemStack repair) {
                    return repair.is(Items.DIAMOND);
                }
            };
            case SEXTONS_SPADE -> new ShovelItem(Tiers.DIAMOND, properties.attributes(ShovelItem.createAttributes(Tiers.DIAMOND, 1.5f, -3.0f)));
            case CANDLEJACK -> new PickaxeItem(Tiers.DIAMOND, properties.attributes(PickaxeItem.createAttributes(Tiers.DIAMOND, 1.0f, -2.8f)));
            case LYCHGATE -> new UniqueArmorItem(ModArmorMaterials.TINTED_IRON, ArmorItem.Type.HELMET, 0x566B4B,
                    TrimPatterns.SILENCE, TrimMaterials.QUARTZ, properties);
            case MAGPIE -> new UniqueArmorItem(ModArmorMaterials.TINTED_LEATHER, ArmorItem.Type.HELMET, 0x2A2A34,
                    TrimPatterns.EYE, TrimMaterials.GOLD, properties);
            case OSSUARY -> new UniqueArmorItem(ModArmorMaterials.TINTED_IRON, ArmorItem.Type.CHESTPLATE, 0xF0E6C8,
                    TrimPatterns.RIB, TrimMaterials.NETHERITE, properties);
            case NEAR_MISS -> new UniqueArmorItem(ModArmorMaterials.TINTED_LEATHER, ArmorItem.Type.LEGGINGS, 0x7A2226,
                    TrimPatterns.WAYFINDER, TrimMaterials.COPPER, properties);
            case GOSSAMER -> new UniqueArmorItem(ModArmorMaterials.TINTED_CHAIN, ArmorItem.Type.BOOTS, 0xE4E8F6,
                    TrimPatterns.FLOW, TrimMaterials.AMETHYST, properties);
            case LONG_WAY_DOWN -> new UniqueArmorItem(ModArmorMaterials.TINTED_LEATHER, ArmorItem.Type.BOOTS, 0x35507E,
                    TrimPatterns.BOLT, TrimMaterials.GOLD, properties);
        };
    }
}
