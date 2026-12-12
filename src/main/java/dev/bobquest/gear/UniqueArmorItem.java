package dev.bobquest.gear;

import dev.bobquest.Bobquest;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.armortrim.ArmorTrim;
import net.minecraft.world.item.armortrim.TrimMaterial;
import net.minecraft.world.item.armortrim.TrimPattern;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.Level;

/** A {@link Unique} that is worn: diamond stats, with a vanilla look in a fixed color and a vanilla trim. */
public final class UniqueArmorItem extends ArmorItem {
    private static final ResourceLocation WARD_ID = Bobquest.id("ossuary_ward");

    /** What the armor texture is multiplied with, without alpha. */
    public final int color;
    private final ResourceKey<TrimPattern> pattern;
    private final ResourceKey<TrimMaterial> trim;

    UniqueArmorItem(Holder<ArmorMaterial> look, Type type, int color, ResourceKey<TrimPattern> pattern, ResourceKey<TrimMaterial> trim,
            Properties properties) {
        super(look, type, properties.durability(type.getDurability(33))); // as diamond armor
        this.color = color;
        this.pattern = pattern;
        this.trim = trim;
    }

    /** Trims come from data packs, so they aren't known yet when the item is made. The item gets its own once a player has it. */
    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity holder, int slot, boolean selected) {
        if (!level.isClientSide() && !stack.has(DataComponents.TRIM)) {
            var patterns = level.registryAccess().registryOrThrow(Registries.TRIM_PATTERN);
            var materials = level.registryAccess().registryOrThrow(Registries.TRIM_MATERIAL);
            patterns.getHolder(pattern).ifPresent(p -> materials.getHolder(trim).ifPresent(m ->
                    stack.set(DataComponents.TRIM, new ArmorTrim(m, p, false))));
        }
    }

    /** Ossuary makes room for the hearts it gives. */
    @Override
    public ItemAttributeModifiers getDefaultAttributeModifiers() {
        ItemAttributeModifiers modifiers = super.getDefaultAttributeModifiers();
        return this != Unique.OSSUARY.item() ? modifiers : modifiers.withModifierAdded(Attributes.MAX_ABSORPTION,
                new AttributeModifier(WARD_ID, UniqueArmorEvents.MAX_WARD, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.CHEST);
    }

    /** Gossamer walks on top of powder snow, as leather boots do. Cobwebs and bushes are in PlayerMixin. */
    @Override
    public boolean canWalkOnPowderedSnow(ItemStack stack, LivingEntity wearer) {
        return this == Unique.GOSSAMER.item();
    }
}
